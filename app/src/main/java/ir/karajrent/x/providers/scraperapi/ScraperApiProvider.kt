package ir.karajrent.x.providers.scraperapi

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * ScraperAPI — 1,000 free credits every month, no card.
 * Main job here is deep crawling: it fetches listing pages through its own proxies when a site blocks the phone
 * (1 credit per page, 10 with JS rendering). Google search is available too but costs 25 credits, so it sits low
 * in the engine order.
 */
class ScraperApiProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("scraperapi"), apiKey) {
    private val base = "https://api.scraperapi.com"

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val q = mutableMapOf("api_key" to apiKey, "query" to request.query, "hl" to "fa", "num" to request.maxResults.toString())
        request.freshDays?.let { d -> q["tbs"] = if (d <= 1) "d" else if (d <= 7) "w" else "m" }
        val json = JSONObject(ProviderHttp.get("$base/structured/google/search", emptyMap(), q, slow = true))
        return json.arr("organic_results").objects().map {
            NormalizedResult(it.str("link", "url") ?: "", it.str("title") ?: "", it.str("snippet") ?: "", publishedAt = it.str("date"), sourceEngine = "scraperapi:google")
        }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val host = runCatching { java.net.URI(url).host.orEmpty() }.getOrDefault("")
        // Divar and Sheypoor render ad details client-side; ask for JS rendering only there.
        val render = listOf("divar.ir", "sheypoor.com").any { host.endsWith(it) }
        val q = mutableMapOf("api_key" to apiKey, "url" to url)
        if (render) q["render"] = "true"
        val html = ProviderHttp.get(base, emptyMap(), q, slow = true)
        val doc = Jsoup.parse(html, url)
        val published = doc.selectFirst("meta[property=article:published_time], meta[itemprop=datePublished], time[datetime]")
            ?.let { it.attr("content").ifBlank { it.attr("datetime") } }?.takeIf { it.isNotBlank() }
        doc.select("script:not([type=application/ld+json]), style, noscript, svg, nav, footer").remove()
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() } ?: doc.title()
        val text = doc.body()?.text().orEmpty()
        if (text.length < 80) return null
        val og = doc.selectFirst("meta[property=og:image]")?.absUrl("content")?.takeIf { it.isNotBlank() }
        return ExtractedPage(url, title, text.take(20_000), listOfNotNull(og), published)
    }

    /** The account endpoint is free; a search would spend 25 credits just to test the key. */
    override suspend fun validateConnection(): ProviderHealth {
        val started = System.currentTimeMillis()
        return try {
            ProviderHttp.get("$base/account", emptyMap(), mapOf("api_key" to apiKey))
            ProviderHealth(HealthStatus.HEALTHY, "اتصال برقرار است", System.currentTimeMillis() - started)
        } catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (e: Throwable) { healthFrom(e, System.currentTimeMillis() - started) }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val j = JSONObject(ProviderHttp.get("$base/account", emptyMap(), mapOf("api_key" to apiKey)))
        val used = j.optDouble("requestCount", Double.NaN).takeIf { !it.isNaN() }
        val limit = j.optDouble("requestLimit", Double.NaN).takeIf { !it.isNaN() }
        if (used == null && limit == null) return null
        return UsageSnapshot(used, limit, if (used != null && limit != null) limit - used else null, authoritative = true)
    }
}
