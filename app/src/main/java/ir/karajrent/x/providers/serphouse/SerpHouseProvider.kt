package ir.karajrent.x.providers.serphouse

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONObject

class SerpHouseProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("serphouse"), apiKey) {
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey", "Accept" to "application/json")
    private var engineToggle = 0

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val domain = listOf("google.com", "bing.com")[engineToggle++ % 2]
        val data = JSONObject().put("q", request.query).put("domain", domain).put("loc", "Karaj,Alborz Province,Iran")
            .put("lang", request.language).put("device", "mobile").put("serp_type", "web").put("page", request.page.toString())
        request.freshDays?.let { data.put("date_range", if (it <= 7) "w" else "m") }
        val json = JSONObject(ProviderHttp.postJson("https://api.serphouse.com/serp/live", headers, JSONObject().put("data", data)))
        if (json.optString("status") == "error") {
            val msg = json.optString("msg").lowercase()
            throw ProviderException(if ("credit" in msg) FailureKind.QUOTA else if ("token" in msg || "auth" in msg) FailureKind.AUTH else FailureKind.CONFIG, 200, "serphouse error")
        }
        val organic = json.arr("results", "results", "organic") ?: json.arr("results", "organic")
        return organic.objects().map {
            NormalizedResult(it.str("link", "url") ?: "", it.str("title") ?: "", it.str("snippet", "description") ?: "", sourceEngine = "serphouse:${domain.substringBefore('.')}")
        }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val json = JSONObject(ProviderHttp.get("https://api.serphouse.com/account/info", headers))
        val r = json.obj("results") ?: return null
        val remaining = r.optDouble("remaining_credits", Double.NaN).takeIf { !it.isNaN() }
            ?: r.obj("credit")?.optDouble("remaining", Double.NaN)?.takeIf { !it.isNaN() } ?: return null
        return UsageSnapshot(null, null, remaining, authoritative = true)
    }
}
