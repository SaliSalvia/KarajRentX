package ir.karajrent.x.providers.valyu

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Valyu — web search with date range and source boosting. Free monthly credits, no card. */
class ValyuProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("valyu"), apiKey) {
    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject().put("query", request.query).put("search_type", "web")
            .put("max_num_results", request.maxResults.coerceAtMost(20)).put("response_length", "short")
            .put("relevance_threshold", 0.45)
            .put("instructions", "Individual apartment/house RENT or MORTGAGE (رهن و اجاره) ads in Karaj, Alborz, Iran. Exclude sale ads, news, blog posts, guides and other cities.")
            .put("source_biases", JSONObject().put("divar.ir", 5).put("sheypoor.com", 4).put("kilid.com", 3).put("melkradar.com", 3).put("ihome.ir", 2))
            .put("excluded_sources", JSONArray(listOf("isna.ir", "irna.ir", "tasnimnews.com", "mehrnews.com", "farsnews.ir", "yjc.ir")))
        request.freshDays?.let {
            body.put("start_date", LocalDate.now().minusDays(it.toLong()).toString()).put("end_date", LocalDate.now().toString())
        }
        val text = ProviderHttp.postJson("https://api.valyu.ai/v1/search", mapOf("X-API-Key" to apiKey), body, slow = true)
        val json = JSONObject(text)
        if (json.has("success") && !json.optBoolean("success", true)) ProviderHttp.failIfErrorBody(text, listOf(apiKey))
        return json.arr("results").objects().map {
            val content = it.str("content")
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("description") ?: content?.take(400).orEmpty(), content,
                it.str("publication_date", "date"))
        }
    }
}
