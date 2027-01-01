package ir.karajrent.x.providers.firecrawl

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Firecrawl API v2.
 *
 * Why the old adapter failed to connect: it called v1 with `lang="fa"` and `country="ir"`. Firecrawl validates
 * `country` against its supported geo list and answers 400 for unsupported values, which the app showed as
 * "حساب هنوز کامل فعال نشده". v2 is used now with only documented fields; the Persian query text already
 * keeps results in Persian, and the date window replaces the country filter for freshness.
 */
class FirecrawlProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("firecrawl"), apiKey) {
    private val base = "https://api.firecrawl.dev/v2"
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject().put("query", request.query).put("limit", request.maxResults)
            .put("sources", JSONArray().put(JSONObject().put("type", "web")))
            .put("ignoreInvalidURLs", true)
        request.freshDays?.let { d -> body.put("tbs", if (d <= 1) "qdr:d" else if (d <= 7) "qdr:w" else "qdr:m") }
        val text = ProviderHttp.postJson("$base/search", headers, body)
        ProviderHttp.failIfErrorBody(text, listOf(apiKey))
        val json = JSONObject(text)
        // v2: data.web[] ; tolerate v1-style data[]
        val data = json.arr("data", "web") ?: json.arr("data") ?: JSONArray()
        return data.objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: it.obj("metadata")?.str("title") ?: "",
                it.str("description", "snippet") ?: "", it.str("markdown"), it.str("date", "publishedDate"))
        }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val body = JSONObject().put("url", url).put("formats", JSONArray().put("markdown")).put("onlyMainContent", true)
        val text = ProviderHttp.postJson("$base/scrape", headers, body)
        ProviderHttp.failIfErrorBody(text, listOf(apiKey))
        val data = JSONObject(text).obj("data") ?: return null
        val meta = data.obj("metadata")
        val og = meta?.str("ogImage", "og:image")
        val published = meta?.str("publishedTime", "article:published_time", "datePublished", "modifiedTime")
        return ExtractedPage(url, meta?.str("title", "ogTitle"), data.str("markdown") ?: return null, listOfNotNull(og), published)
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val d = JSONObject(ProviderHttp.get("$base/team/credit-usage", headers)).obj("data") ?: return null
        val remaining = listOf("remainingCredits", "remaining_credits").map { d.optDouble(it, Double.NaN) }.firstOrNull { !it.isNaN() } ?: return null
        val plan = listOf("planCredits", "plan_credits").map { d.optDouble(it, Double.NaN) }.firstOrNull { !it.isNaN() }
        return UsageSnapshot(plan?.let { it - remaining }, plan, remaining, authoritative = true)
    }

}
