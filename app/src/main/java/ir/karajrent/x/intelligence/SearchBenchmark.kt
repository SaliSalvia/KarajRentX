package ir.karajrent.x.intelligence

import ir.karajrent.x.data.database.AppDatabase
import ir.karajrent.x.data.entities.BenchmarkResultEntity
import ir.karajrent.x.data.repositories.ProviderRepository
import ir.karajrent.x.discovery.DistrictDictionary
import ir.karajrent.x.discovery.SourceDiscovery
import ir.karajrent.x.orchestration.QuotaManager
import ir.karajrent.x.providers.core.NormalizedSearchRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Real Estate Search Benchmark: same fixed Karaj queries on each connected engine, scored on-device. */
class SearchBenchmark(private val db: AppDatabase, private val providers: ProviderRepository, private val quota: QuotaManager) {
    val queries = listOf(
        "اجاره آپارتمان در کرج", "رهن کامل زیر ۳۰۰ میلیون کرج", "اجاره منزل با ودیعه کمتر از ۱۵۰ میلیون کرج",
        "اجاره خانه در عظیمیه", "آپارتمان دوخوابه گوهردشت اجاره", "خانه ویلایی اجاره‌ای کرج", "اجاره با امکان تبدیل رهن کرج",
    )

    suspend fun run(providerIds: List<String>, onProgress: (String) -> Unit = {}): List<BenchmarkResultEntity> = coroutineScope {
        val runAt = System.currentTimeMillis()
        val perProvider = providerIds.map { id ->
            async(Dispatchers.IO) {
                val adapter = providers.adapter(id) ?: return@async null
                val urls = mutableListOf<String>(); val titles = mutableListOf<String>()
                var latency = 0L; var calls = 0; var priced = 0; var listingLike = 0; var relevanceSum = 0.0
                for (q in queries) {
                    if (!quota.canSpend(id)) break
                    val r = runCatching { adapter.search(NormalizedSearchRequest(q, maxResults = 10, includeContent = true)) }.getOrNull()
                    calls++
                    quota.record(id, r != null, r?.results?.size ?: 0, r?.latencyMs ?: 0)
                    r ?: continue
                    latency += r.latencyMs
                    r.results.forEach { res ->
                        urls += PropertyFingerprint.canonicalUrl(res.url); titles += res.title
                        val text = res.title + " " + res.snippet + " " + (res.content ?: "")
                        val rel = PersianNormalizer.persianRatio(text) * 0.5 + (if ("کرج" in PersianNormalizer.normalize(text) || DistrictDictionary.detect(text) != null) 0.5 else 0.0)
                        relevanceSum += rel
                        if (SourceDiscovery.looksLikeListing(res.url, res.title, res.snippet)) listingLike++
                        val t = RentParser.parse(text)
                        if (t.depositToman != null || t.rentMonthlyToman != null || t.fullMortgageToman != null) priced++
                    }
                }
                onProgress(adapter.descriptor.name)
                Triple(id, urls, listOf(latency, calls.toLong(), priced.toLong(), listingLike.toLong(), (relevanceSum * 1000).toLong()))
            }
        }.awaitAll().filterNotNull()

        val allUrls = perProvider.flatMap { it.second }
        val counts = allUrls.groupingBy { it }.eachCount()
        val out = perProvider.map { (id, urls, m) ->
            val total = urls.size.coerceAtLeast(1)
            val unique = urls.distinct().count { counts[it] == 1 }
            val domains = urls.map { PropertyFingerprint.domain(it) }.distinct().size
            val relevance = m[4] / 1000.0 / total
            val validity = m[3].toDouble() / total
            val accuracy = m[2].toDouble() / total
            val dupRatio = 1.0 - urls.distinct().size.toDouble() / total
            val credits = (m[1] * ir.karajrent.x.provider_catalog.ProviderRegistry.get(id).creditsPerSearch).coerceAtLeast(1.0)
            val cost = (m[3] / credits / 5.0).coerceAtMost(1.0)
            val overall = 0.30 * (unique / (queries.size * 3.0)).coerceAtMost(1.0) + 0.25 * relevance + 0.15 * accuracy + 0.15 * (domains / 10.0).coerceAtMost(1.0) +
                0.10 * (1 - dupRatio) + 0.05 * cost
            BenchmarkResultEntity(runAt = runAt, providerId = id, queries = queries.size, uniqueDiscovery = unique, persianRelevance = relevance, sourceDiversity = domains,
                listingValidity = validity, extractionAccuracy = accuracy, duplicateRatio = dupRatio, costEfficiency = cost,
                avgLatencyMs = if (m[1] == 0L) 0 else m[0] / m[1], overallScore = overall)
        }
        db.benchmarks().insert(out)
        out
    }
}
