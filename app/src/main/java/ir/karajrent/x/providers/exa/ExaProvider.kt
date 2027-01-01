package ir.karajrent.x.providers.exa

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

class ExaProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("exa"), apiKey) {
    private val base = "https://api.exa.ai"
    private val headers get() = mapOf("x-api-key" to apiKey, "Accept" to "application/json")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject()
            .put("query", request.query)
            .put("numResults", request.maxResults)
            .put("type", "auto")
            .put("userLocation", request.country.uppercase())
        request.freshDays?.let { body.put("startPublishedDate", Instant.now().minus(it.toLong(), ChronoUnit.DAYS).toString()) }
        if (request.includeContent) body.put("contents", JSONObject().put("text", JSONObject().put("maxCharacters", 3000)))
        val json = JSONObject(ProviderHttp.postJson("$base/search", headers, body))
        return json.arr("results").objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", (it.str("text") ?: "").take(400), it.str("text"), it.str("publishedDate"), it.str("image"))
        }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val body = JSONObject().put("urls", JSONArray().put(url)).put("text", true)
        val r = JSONObject(ProviderHttp.postJson("$base/contents", headers, body)).arr("results").objects().firstOrNull() ?: return null
        return ExtractedPage(url, r.str("title"), r.str("text") ?: return null, listOfNotNull(r.str("image")))
    }
}
