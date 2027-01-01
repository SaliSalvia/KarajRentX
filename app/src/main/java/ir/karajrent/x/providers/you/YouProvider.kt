package ir.karajrent.x.providers.you

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

class YouProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("you"), apiKey) {
    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        // Keep the request minimal: "country"/"language" are closed enums and "IR"/"fa" are not
        // documented members — sending them can trigger a 422. The Persian query text already
        // determines the locale of the results.
        val q = mutableMapOf("query" to request.query, "count" to request.maxResults.toString())
        request.freshDays?.let { q["freshness"] = if (it <= 7) "week" else "month" }
        val json = JSONObject(ProviderHttp.get("https://ydc-index.io/v1/search", mapOf("X-API-Key" to apiKey), q))
        // Current schema: results.web[] / results.news[]; legacy schema: hits[]
        val web = json.arr("results", "web").objects() + json.arr("results", "news").objects() + json.arr("hits").objects()
        return web.map {
            val snippets = it.optJSONArray("snippets")?.let { a -> (0 until a.length()).joinToString("\n") { i -> a.optString(i) } }
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("description") ?: snippets.orEmpty().take(400), snippets,
                it.str("page_age", "age"), it.str("thumbnail_url"))
        }
    }
}
