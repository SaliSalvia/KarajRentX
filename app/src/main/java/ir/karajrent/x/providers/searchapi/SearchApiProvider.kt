package ir.karajrent.x.providers.searchapi

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

/** SearchApi.io — Google results with time_period filter. 100 free searches at sign-up, no card. */
class SearchApiProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("searchapi"), apiKey) {
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val q = mutableMapOf("engine" to "google", "q" to request.query, "hl" to "fa", "num" to request.maxResults.toString())
        if (request.page > 1) q["page"] = request.page.toString()
        request.freshDays?.let { d -> q["time_period"] = if (d <= 1) "last_day" else if (d <= 7) "last_week" else "last_month" }
        val text = ProviderHttp.get("https://www.searchapi.io/api/v1/search", headers, q)
        val json = JSONObject(text)
        if (json.has("error") && json.arr("organic_results") == null) {
            if ("no results" in json.optString("error").lowercase()) return emptyList()
            ProviderHttp.failIfErrorBody(text, listOf(apiKey))
        }
        return json.arr("organic_results").objects().map {
            NormalizedResult(it.str("link") ?: "", it.str("title") ?: "", it.str("snippet") ?: "", publishedAt = it.str("date"),
                imageUrl = it.str("thumbnail"), sourceEngine = "searchapi:google")
        }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val a = JSONObject(ProviderHttp.get("https://www.searchapi.io/api/v1/me", headers)).obj("account") ?: return null
        val left = a.optDouble("remaining_searches", Double.NaN).takeIf { !it.isNaN() } ?: return null
        val used = a.optDouble("current_month_usage", Double.NaN).takeIf { !it.isNaN() }
        return UsageSnapshot(used, null, left, authoritative = true, unitFa = "جست‌وجو")
    }
}
