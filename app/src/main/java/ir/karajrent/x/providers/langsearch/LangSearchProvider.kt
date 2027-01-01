package ir.karajrent.x.providers.langsearch

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

class LangSearchProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("langsearch"), apiKey) {
    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val freshness = when (val d = request.freshDays) { null -> "noLimit"; in 0..1 -> "oneDay"; in 2..7 -> "oneWeek"; in 8..31 -> "oneMonth"; else -> "oneYear" }
        val body = JSONObject().put("query", request.query).put("freshness", freshness)
            .put("summary", request.includeContent).put("count", request.maxResults.coerceAtMost(10))
        val json = JSONObject(ProviderHttp.postJson("https://api.langsearch.com/v1/web-search", mapOf("Authorization" to "Bearer $apiKey"), body))
        val code = json.optInt("code", 200)
        if (code == 401 || code == 403) throw ProviderException(FailureKind.AUTH, code, "auth")
        if (code == 429) throw ProviderException(FailureKind.RATE_LIMIT, code, "rate limit")
        return json.arr("data", "webPages", "value").objects().map {
            NormalizedResult(it.str("url") ?: "", it.str("name") ?: "", it.str("snippet") ?: "", it.str("summary"), it.str("datePublished", "dateLastCrawled"))
        }
    }
}
