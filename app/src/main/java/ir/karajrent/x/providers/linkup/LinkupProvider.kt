package ir.karajrent.x.providers.linkup

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Linkup — AI web search with a real publication-date filter: with fromDate set, results whose date is unknown are
 * dropped by Linkup itself, which is exactly the "max 30 days old" rule. Free monthly top-up, no card.
 */
class LinkupProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("linkup"), apiKey) {
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val body = JSONObject().put("q", request.query).put("depth", "standard").put("outputType", "searchResults")
            .put("maxResults", request.maxResults)
            .put("excludeDomains", JSONArray(NEWS_DOMAINS))
        request.freshDays?.let { body.put("fromDate", LocalDate.now().minusDays(it.toLong()).toString()) }
        val json = JSONObject(ProviderHttp.postJson("https://api.linkup.so/v1/search", headers, body, slow = true))
        return json.arr("results").objects().map {
            val content = it.str("content")
            NormalizedResult(it.str("url") ?: "", it.str("name", "title") ?: "", content?.take(400) ?: "", content, it.str("publishedAt", "date"))
        }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val b = JSONObject(ProviderHttp.get("https://api.linkup.so/v1/credits/balance", headers)).optDouble("balance", Double.NaN)
        return if (b.isNaN()) null else UsageSnapshot(null, null, b, authoritative = true, unitFa = "دلار اعتبار")
    }

    companion object {
        val NEWS_DOMAINS = listOf("isna.ir", "irna.ir", "tasnimnews.com", "mehrnews.com", "farsnews.ir", "yjc.ir", "khabaronline.ir", "hamshahrionline.ir", "tabnak.ir", "entekhab.ir")
    }
}
