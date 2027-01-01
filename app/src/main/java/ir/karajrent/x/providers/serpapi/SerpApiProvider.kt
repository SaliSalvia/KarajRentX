package ir.karajrent.x.providers.serpapi

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

/** SerpApi — live Google results. Free plan: 250 searches/month, no card. */
class SerpApiProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("serpapi"), apiKey) {
    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        // No gl/location: Iran is not in SerpApi's location list and an unknown value fails the whole request.
        val q = mutableMapOf("engine" to "google", "q" to request.query, "hl" to "fa", "num" to request.maxResults.toString(),
            "google_domain" to "google.com", "api_key" to apiKey)
        if (request.page > 1) q["start"] = ((request.page - 1) * request.maxResults).toString()
        request.freshDays?.let { d -> q["tbs"] = if (d <= 1) "qdr:d" else if (d <= 7) "qdr:w" else "qdr:m" }
        val text = ProviderHttp.get("https://serpapi.com/search.json", emptyMap(), q)
        val json = JSONObject(text)
        json.str("error")?.let { err ->
            // "Google hasn't returned any results for this query." is an empty result, not a failure.
            if ("any results" in err.lowercase()) return emptyList()
            ProviderHttp.failIfErrorBody(text, listOf(apiKey))
        }
        return json.arr("organic_results").objects().map {
            NormalizedResult(it.str("link") ?: "", it.str("title") ?: "", it.str("snippet") ?: "", publishedAt = it.str("date"),
                imageUrl = it.str("thumbnail"), sourceEngine = "serpapi:google")
        }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val j = JSONObject(ProviderHttp.get("https://serpapi.com/account.json", emptyMap(), mapOf("api_key" to apiKey)))
        val left = j.optDouble("total_searches_left", Double.NaN).takeIf { !it.isNaN() } ?: return null
        val limit = j.optDouble("searches_per_month", Double.NaN).takeIf { !it.isNaN() }
        val used = j.optDouble("this_month_usage", Double.NaN).takeIf { !it.isNaN() }
        return UsageSnapshot(used, limit, left, authoritative = true, unitFa = "جست‌وجو")
    }
}
