package ir.karajrent.x.orchestration

import android.content.Context
import androidx.room.withTransaction
import ir.karajrent.x.crawler.CrawlQueue
import ir.karajrent.x.crawler.HttpCrawler
import ir.karajrent.x.crawler.JsoupCrawler
import ir.karajrent.x.crawler.SitemapDiscovery
import ir.karajrent.x.crawler.WebViewCrawler
import ir.karajrent.x.data.database.AppDatabase
import ir.karajrent.x.data.entities.RawResultEntity
import ir.karajrent.x.data.entities.ScanRunEntity
import ir.karajrent.x.data.entities.SourceDomainEntity
import ir.karajrent.x.data.repositories.ListingIngestor
import ir.karajrent.x.data.repositories.ProviderRepository
import ir.karajrent.x.discovery.PlannedQuery
import ir.karajrent.x.discovery.QueryPlanner
import ir.karajrent.x.discovery.SourceDiscovery
import ir.karajrent.x.intelligence.ImageHasher
import ir.karajrent.x.intelligence.ListingClassifier
import ir.karajrent.x.intelligence.PostedDateParser
import ir.karajrent.x.intelligence.PropertyFingerprint
import ir.karajrent.x.provider_catalog.Capability
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.NormalizedSearchRequest
import ir.karajrent.x.providers.core.SearchProvider
import ir.karajrent.x.settings.SettingsStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class ScanProgress(
    val running: Boolean = false,
    val phaseFa: String = "",
    val queriesDone: Int = 0,
    val queriesTotal: Int = 0,
    val pagesFetched: Int = 0,
    val newListings: Int = 0,
    val engines: List<String> = emptyList(),
    val events: List<String> = emptyList(),
)

/**
 * Runs up to three engines in parallel, each independent: one engine's outage, quota or schema change
 * never stops the others. A failed engine is replaced from the fallback queue mid-scan.
 * All raw results, queue state and listings are written transactionally so nothing is lost on kill.
 */
class TripleEngineCoordinator(
    private val context: Context,
    private val db: AppDatabase,
    private val providers: ProviderRepository,
    private val pool: PrimaryPoolManager,
    private val fallback: FallbackManager,
    private val health: ProviderHealthManager,
    private val quota: QuotaManager,
    private val settings: SettingsStore,
    private val ingestor: ListingIngestor,
) {
    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress
    private val queue = CrawlQueue(db.scans())
    private val webView by lazy { WebViewCrawler(context) }
    /** Guards against overlapping scans (manual + periodic WorkManager runs can race). */
    private val scanMutex = Mutex()

    private fun event(msg: String) { _progress.value = _progress.value.copy(events = (listOf(msg) + _progress.value.events).take(40)) }

    suspend fun scan(): ScanProgress {
        if (!scanMutex.tryLock()) {
            event("یک اسکن دیگر در حال اجراست؛ این درخواست نادیده گرفته شد")
            return _progress.value
        }
        try {
            return doScan()
        } finally {
            scanMutex.unlock()
        }
    }

    private suspend fun doScan(): ScanProgress = coroutineScope {
        val prefs = settings.value
        val scans = db.scans()
        scans.markInterrupted()
        val primary = pool.rebalance()
        val engines = primary.map { it.providerId }.toMutableList()
        val runId = scans.insertRun(ScanRunEntity(startedAt = System.currentTimeMillis(), state = "RUNNING", engines = engines.joinToString(",")))
        _progress.value = ScanProgress(true, "برنامه‌ریزی جست‌وجو", engines = engines.map { ProviderRegistry.get(it).name })
        if (engines.isEmpty()) event("هیچ موتور جست‌وجوی فعالی نیست؛ فقط صف صفحات قبلی پردازش می‌شود")

        val plan = QueryPlanner.plan(prefs, engines, prefs.maxQueriesPerEngine, prefs.controlRatio)
        scans.updateRun(scans.run(runId)!!.copy(queriesPlanned = plan.size))
        _progress.value = _progress.value.copy(queriesTotal = plan.size, phaseFa = "اجرای هم‌زمان سه موتور")

        val done = AtomicInteger(0); val rawCount = AtomicInteger(0)
        val replaced = ConcurrentHashMap<String, String>()   // failedId -> replacementId
        val inUse = ConcurrentHashMap.newKeySet<String>().apply { addAll(engines) }

        // --- Phase 1: parallel, independent engines
        plan.groupBy { it.providerId }.map { (engineId, queries) ->
            async(Dispatchers.IO) {
                var currentId = engineId
                var adapter: SearchProvider? = providers.adapter(currentId)
                val limiter = Semaphore(1)
                for (pq in queries) {
                    if (!isActive) break
                    if (!quota.canSpend(currentId)) {
                        event("${adapter?.descriptor?.name ?: ProviderRegistry.get(currentId).name}: سقف مصرف انتخابی شما رسید")
                        val r = fallback.replacementFor(currentId, inUse, Capability.WEB_SEARCH) ?: break
                        inUse += r; replaced[currentId] = r; currentId = r; adapter = providers.adapter(r)
                        event("جایگزین: ${ProviderRegistry.get(r).name}")
                        // fall through: the in-flight query is NOT dropped, it runs on the replacement
                    }
                    val a = adapter ?: break
                    limiter.withPermit {
                        val started = System.currentTimeMillis()
                        try {
                            val res = a.search(NormalizedSearchRequest(pq.query, maxResults = 10, freshDays = prefs.freshDays))
                            quota.record(currentId, true, res.results.size, res.latencyMs)
                            health.onSuccess(currentId)
                            persistRaw(runId, currentId, pq, res.results)
                            rawCount.addAndGet(res.results.size)
                        } catch (c: CancellationException) { throw c } catch (e: Throwable) {
                            quota.record(currentId, false, 0, System.currentTimeMillis() - started)
                            val remove = health.onFailure(currentId, e)
                            if (remove) {
                                event("${a.descriptor.name} از چرخه خارج شد (${e.message})")
                                val r = fallback.replacementFor(currentId, inUse, Capability.WEB_SEARCH)
                                if (r != null) { inUse += r; replaced[currentId] = r; currentId = r; adapter = providers.adapter(r); event("Fallback فعال شد: ${ProviderRegistry.get(r).name}") }
                                else adapter = null
                            }
                        }
                        // Respect rate limit
                        delay((60_000L / ProviderRegistry.get(currentId).requestsPerMinute).coerceAtLeast(250))
                    }
                    val d = done.incrementAndGet()
                    _progress.value = _progress.value.copy(queriesDone = d)
                    scans.run(runId)?.let { scans.updateRun(it.copy(queriesDone = d, rawResults = rawCount.get())) }
                }
            }
        }.awaitAll()

        // --- Phase 2: crawl & extract locally
        _progress.value = _progress.value.copy(phaseFa = "دریافت و استخراج آگهی‌ها")
        val extractors = db.providers().all().filter { health.usable(it) || it.keyless }
            .map { it.providerId }.filter { Capability.EXTRACT in ProviderRegistry.get(it).capabilities || Capability.KEYLESS_EXTRACT in ProviderRegistry.get(it).capabilities }
        val pages = AtomicInteger(0); val newCount = AtomicInteger(0)
        val robotsCache = ConcurrentHashMap<String, SitemapDiscovery.Robots>()
        val sem = Semaphore(4)
        while (pages.get() < prefs.maxPagesPerScan && isActive) {
            val batch = queue.next(8)
            if (batch.isEmpty()) break
            batch.map { item ->
                async(Dispatchers.IO) {
                    sem.withPermit {
                        val robots = robotsCache.getOrPut(item.domain) { runCatching { SitemapDiscovery.robots(item.domain) }.getOrDefault(SitemapDiscovery.Robots(emptyList(), emptyList())) }
                        val path = runCatching { java.net.URI(item.url).path ?: "/" }.getOrDefault("/")
                        if (!SitemapDiscovery.allowed(robots, path)) { queue.skip(item.id); return@withPermit }
                        val ok = processPage(item.url, item.discoveredBy, item.depth, item.seedText, extractors, newCount, item.publishedHint)
                        if (ok) queue.done(item.id) else queue.failed(item.id, item.attempts >= 2)
                        val p = pages.incrementAndGet()
                        _progress.value = _progress.value.copy(pagesFetched = p, newListings = newCount.get())
                    }
                }
            }.awaitAll()
            scans.run(runId)?.let { scans.updateRun(it.copy(pagesFetched = pages.get(), newListings = newCount.get())) }
        }

        // Rebalance for next cycle (recovered providers return after re-test)
        pool.rebalance()
        val note = if (replaced.isEmpty()) "" else replaced.entries.joinToString("، ") { "${ProviderRegistry.get(it.key).name}→${ProviderRegistry.get(it.value).name}" }
        scans.run(runId)?.let { scans.updateRun(it.copy(finishedAt = System.currentTimeMillis(), state = "DONE", note = note)) }
        _progress.value = _progress.value.copy(running = false, phaseFa = "پایان اسکن")
        _progress.value
    }

    private suspend fun persistRaw(runId: Long, providerId: String, pq: PlannedQuery, results: List<ir.karajrent.x.providers.core.NormalizedResult>) {
        val maxAge = settings.value.freshDays.coerceIn(1, ir.karajrent.x.settings.SearchPreferences.MAX_AGE_DAYS)
        val now = System.currentTimeMillis()
        val useful = results.filter { !SourceDiscovery.isBlocked(it.url) && SourceDiscovery.looksLikeListing(it.url, it.title, it.snippet) }
            // The engine says it is older than the window → don't spend a fetch on it.
            .filter { r -> r.publishedAt?.let { PostedDateParser.parseHint(it, now) }?.let { now - it <= maxAge * 86_400_000L } ?: true }
        db.withTransaction {
            db.scans().insertRaw(results.map { RawResultEntity(scanId = runId, providerId = providerId, engine = it.sourceEngine ?: providerId, query = pq.query,
                shard = pq.kind.name, url = it.url, title = it.title.take(300), snippet = it.snippet.take(600), publishedAt = it.publishedAt) })
            queue.enqueue(useful.map { Triple(it.url, SourceDiscovery.priority(it.url, it.title, it.snippet), it.title + "\n" + (it.content ?: it.snippet)) }, providerId, 0,
                useful.associate { it.url to it.publishedAt })
            useful.map { PropertyFingerprint.domain(it.url) }.distinct().forEach { d ->
                val e = db.scans().domain(d)
                db.scans().upsertDomain((e ?: SourceDomainEntity(d)).copy(pagesSeen = (e?.pagesSeen ?: 0) + 1))
            }
        }
    }

    private suspend fun processPage(url: String, providerId: String, depth: Int, seed: String, extractors: List<String>, newCount: AtomicInteger,
                                    engineDate: String? = null): Boolean {
        val prefs = settings.value
        var fetched = HttpCrawler.fetch(url)
        var parsed = fetched?.let { JsoupCrawler.parse(it) }
        if ((parsed == null || parsed.needsJavascript) && prefs.useWebView) {
            webView.render(url)?.let { fetched = it; parsed = JsoupCrawler.parse(it) }
            db.scans().domain(PropertyFingerprint.domain(url))?.let { db.scans().upsertDomain(it.copy(needsJavascript = true)) }
        }
        var title = parsed?.title ?: ""
        var text = parsed?.text ?: ""
        var image = parsed?.imageUrl
        var pageDate: String? = null
        // Provider extraction when local fetch was blocked or too thin
        if (text.length < 200) for (ex in extractors) {
            val a = providers.adapter(ex) ?: providers.keylessAdapter(ex) ?: continue
            if (!quota.canSpend(ex)) continue
            val page = runCatching { a.extract(url) }.getOrNull() ?: continue
            quota.record(ex, true, 1, 0)
            title = page.title ?: title; text = page.text; image = image ?: page.imageUrls.firstOrNull(); pageDate = page.publishedAt; break
        }
        if (text.isBlank()) text = seed
        if (text.isBlank()) return false

        val canonical = PropertyFingerprint.canonicalUrl(parsed?.canonical ?: url)
        val hash = image?.let { ImageHasher.hashUrl(it) }
        val hints = (parsed?.publishedHints ?: emptyList()) + listOf(pageDate, engineDate)
        val verdict = ingestor.classify(url, title, text)
        val listing = if (verdict.kind == ListingClassifier.Kind.LISTING)
            ingestor.build(url, canonical, title, text, image, hash, hints, prefs.freshDays.coerceIn(1, ir.karajrent.x.settings.SearchPreferences.MAX_AGE_DAYS)) else null
        if (listing != null) {
            val r = ingestor.save(listing, url, providerId)
            if (r.isNew) { newCount.incrementAndGet(); quota.recordUnique(providerId, 1) }
            val d = PropertyFingerprint.domain(url)
            db.scans().domain(d)?.let { db.scans().upsertDomain(it.copy(listingsFound = it.listingsFound + if (r.isNew) 1 else 0)) }
        } else if (depth < 1 && verdict.kind == ListingClassifier.Kind.INDEX) {
            // Index page: discover individual ad links and next pages
            parsed?.doc?.let { doc ->
                val links = SourceDiscovery.extractCandidateLinks(doc, url)
                queue.enqueue(links.map { Triple(it, 1, "") }, providerId, depth + 1)
            }
            val d = PropertyFingerprint.domain(url)
            if (db.scans().domain(d)?.pagesSeen == 1) {
                runCatching { SitemapDiscovery.rentalUrls(SitemapDiscovery.robots(d), d, 30) }.getOrNull()?.let { urls ->
                    queue.enqueue(urls.map { Triple(it, 0, "") }, providerId, depth + 1)
                }
            }
        }
        return true
    }
}
