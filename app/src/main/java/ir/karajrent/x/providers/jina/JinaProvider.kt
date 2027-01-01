package ir.karajrent.x.providers.jina

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

/** apiKey may be blank: then only the keyless Reader (extract) path is used. */
class JinaProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("jina"), apiKey) {
    private val keyless get() = apiKey.isBlank()
    private fun headers(extra: Map<String, String> = emptyMap()) = buildMap {
        put("Accept", "application/json")
        if (!keyless) put("Authorization", "Bearer $apiKey")
        putAll(extra)
    }

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        if (keyless) throw ProviderException(FailureKind.AUTH, 401, "search needs key")
        val json = JSONObject(ProviderHttp.get("https://s.jina.ai/", headers(if (request.includeContent) emptyMap() else mapOf("X-Respond-With" to "no-content")),
            mapOf("q" to request.query, "gl" to request.country.uppercase(), "hl" to request.language, "num" to request.maxResults.toString())))
        return json.arr("data").objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("description") ?: (it.str("content") ?: "").take(400), it.str("content"), it.str("date", "publishedTime"))
        }
    }

    override suspend fun validateConnection(): ProviderHealth {
        if (!keyless) return super.validateConnection()
        return try { extract("https://example.com"); ProviderHealth(HealthStatus.HEALTHY, "حالت بدون کلید (فقط خواندن صفحات) فعال است") }
        catch (e: Throwable) { healthFrom(e) }
    }

    override suspend fun extract(url: String): ExtractedPage? {
        val d = JSONObject(ProviderHttp.get("https://r.jina.ai/$url", headers())).obj("data") ?: return null
        val images = d.obj("images")?.let { o -> o.keys().asSequence().map { o.optString(it) }.toList() } ?: emptyList()
        return ExtractedPage(url, d.str("title"), d.str("content") ?: return null, images)
    }
}
