package ir.karajrent.x.providers.serper

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

class SerperProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("serper"), apiKey) {
    private val headers get() = mapOf("X-API-KEY" to apiKey)

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject().put("q", request.query).put("gl", request.country).put("hl", request.language)
            .put("num", request.maxResults).put("page", request.page).put("location", request.location)
        request.freshDays?.let { body.put("tbs", if (it <= 7) "qdr:w" else "qdr:m") }
        val json = JSONObject(ProviderHttp.postJson("https://google.serper.dev/search", headers, body))
        val organic = json.arr("organic").objects().map {
            NormalizedResult(it.str("link") ?: "", it.str("title") ?: "", it.str("snippet") ?: "", publishedAt = it.str("date"), sourceEngine = "serper:google")
        }
        val places = json.arr("places").objects().mapNotNull {
            val link = it.str("website") ?: return@mapNotNull null
            NormalizedResult(link, it.str("title") ?: "", it.str("address") ?: "", sourceEngine = "serper:places")
        }
        return organic + places
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val json = JSONObject(ProviderHttp.get("https://google.serper.dev/account", headers))
        val balance = json.optDouble("balance", Double.NaN).takeIf { !it.isNaN() } ?: return null
        return UsageSnapshot(null, null, balance, authoritative = true)
    }
}
