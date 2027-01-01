package ir.karajrent.x.providers.brightdata

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Bright Data needs a SERP "zone". The adapter discovers the user's active SERP zone automatically
 * so the user never has to know what a zone is.
 */
class BrightDataProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("brightdata"), apiKey) {
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")
    @Volatile private var zone: String? = null
    private var engineToggle = 0

    private suspend fun resolveZone(): String {
        zone?.let { return it }
        val zones = runCatching { JSONArray(ProviderHttp.get("https://api.brightdata.com/zone/get_active_zones", headers)) }.getOrNull()
        val found = zones.objects().firstOrNull { (it.str("type") ?: "").contains("serp") }?.str("name")
            ?: throw ProviderException(FailureKind.CONFIG, 0, "no serp zone")
        zone = found
        return found
    }

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val q = URLEncoder.encode(request.query, "UTF-8")
        // Alternate engines between calls for multi-engine coverage.
        val engine = listOf("google", "bing", "yandex", "duckduckgo")[engineToggle++ % 4]
        val target = when (engine) {
            "google" -> "https://www.google.com/search?q=$q&hl=fa&gl=ir&num=${request.maxResults}&brd_json=1"
            "bing" -> "https://www.bing.com/search?q=$q&setlang=fa&cc=IR&count=${request.maxResults}&brd_json=1"
            "yandex" -> "https://yandex.com/search/?text=$q&lr=10650&brd_json=1"
            else -> "https://duckduckgo.com/?q=$q&kl=ir-fa&brd_json=1"
        }
        val body = JSONObject().put("zone", resolveZone()).put("url", target).put("format", "raw")
        val json = JSONObject(ProviderHttp.postJson("https://api.brightdata.com/request", headers, body))
        // Each SERP engine wraps results differently (google: organic[], bing: web[], …).
        val rows = json.arr("organic")?.objects()
            ?: json.arr("web", "results")?.objects()
            ?: json.arr("web")?.objects()
            ?: json.arr("results", "web")?.objects()
            ?: json.arr("results")?.objects()
            ?: emptyList()
        return rows.map {
            NormalizedResult(it.str("link", "url") ?: "", it.str("title") ?: "", it.str("description", "snippet") ?: "", sourceEngine = "brightdata:$engine")
        }
    }
}
