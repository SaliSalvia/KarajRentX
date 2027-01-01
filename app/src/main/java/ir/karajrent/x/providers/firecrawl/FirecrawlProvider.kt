package ir.karajrent.x.providers.firecrawl

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject

class FirecrawlProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("firecrawl"), apiKey) {
    private val base = "https://api.firecrawl.dev/v1"
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject().put("query", request.query).put("limit", request.maxResults)
            .put("lang", request.language).put("country", request.country)
        request.freshDays?.let { body.put("tbs", if (it <= 7) "qdr:w" else "qdr:m") }
        val json = JSONObject(ProviderHttp.postJson("$base/search", headers, body))
        val data = json.arr("data") ?: json.arr("data", "web")
        return data.objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: it.obj("metadata")?.str("title") ?: "", it.str("description") ?: "", it.str("markdown"))
        }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val body = JSONObject().put("url", url).put("formats", JSONArray().put("markdown")).put("onlyMainContent", true)
        val data = JSONObject(ProviderHttp.postJson("$base/scrape", headers, body)).obj("data") ?: return null
        val og = data.obj("metadata")?.str("ogImage")
        return ExtractedPage(url, data.obj("metadata")?.str("title"), data.str("markdown") ?: return null, listOfNotNull(og))
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val d = JSONObject(ProviderHttp.get("$base/team/credit-usage", headers)).obj("data") ?: return null
        val remaining = d.optDouble("remaining_credits", Double.NaN).takeIf { !it.isNaN() } ?: return null
        val plan = d.optDouble("plan_credits", Double.NaN).takeIf { !it.isNaN() }
        return UsageSnapshot(plan?.let { it - remaining }, plan, remaining, authoritative = true)
    }
}
