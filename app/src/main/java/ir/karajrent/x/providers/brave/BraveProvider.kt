package ir.karajrent.x.providers.brave

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

class BraveProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("brave"), apiKey) {
    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val q = mutableMapOf("q" to request.query, "count" to request.maxResults.coerceAtMost(20).toString(), "search_lang" to request.language,
            "country" to "ALL", "offset" to (request.page - 1).toString(), "extra_snippets" to "true")
        request.freshDays?.let { q["freshness"] = if (it <= 7) "pw" else "pm" }
        val json = JSONObject(ProviderHttp.get("https://api.search.brave.com/res/v1/web/search",
            mapOf("X-Subscription-Token" to apiKey, "Accept" to "application/json"), q))
        return json.arr("web", "results").objects().map {
            val extra = it.optJSONArray("extra_snippets")?.let { a -> (0 until a.length()).joinToString("\n") { i -> a.optString(i) } }
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("description") ?: "", extra, it.str("page_age", "age"), it.obj("thumbnail")?.str("src"))
        }
    }
}
