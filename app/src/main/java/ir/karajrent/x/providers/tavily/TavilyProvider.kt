package ir.karajrent.x.providers.tavily

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject

class TavilyProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("tavily"), apiKey) {
    private val base = "https://api.tavily.com"
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject()
            .put("query", request.query)
            .put("max_results", request.maxResults)
            .put("search_depth", "basic")
            .put("include_images", false)
            .put("country", "iran")
        request.freshDays?.let { d ->
            // Official Tavily values (no "days" parameter exists in the REST API).
            body.put("time_range", when { d <= 1 -> "day"; d <= 7 -> "week"; d <= 31 -> "month"; else -> "year" })
        }
        val json = JSONObject(ProviderHttp.postJson("$base/search", headers, body))
        return json.arr("results").objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("content") ?: "", it.str("raw_content", "content"), it.str("published_date"))
        }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val json = JSONObject(ProviderHttp.postJson("$base/extract", headers, JSONObject().put("urls", JSONArray().put(url))))
        val r = json.arr("results").objects().firstOrNull() ?: return null
        val images = r.optJSONArray("images")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        return ExtractedPage(url, null, r.str("raw_content") ?: return null, images)
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val json = JSONObject(ProviderHttp.get("$base/usage", headers))
        val key = json.obj("key") ?: json.obj("account") ?: return null
        val used = key.optDouble("usage", Double.NaN).takeIf { !it.isNaN() } ?: key.optDouble("plan_usage", Double.NaN).takeIf { !it.isNaN() }
        val limit = key.optDouble("limit", Double.NaN).takeIf { !it.isNaN() } ?: key.optDouble("plan_limit", Double.NaN).takeIf { !it.isNaN() }
        return UsageSnapshot(used, limit, if (used != null && limit != null) limit - used else null, authoritative = true)
    }
}
