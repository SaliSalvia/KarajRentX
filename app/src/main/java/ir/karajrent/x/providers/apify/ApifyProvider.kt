package ir.karajrent.x.providers.apify

import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Apify — runs the official "Google Search Results Scraper" actor synchronously.
 * Free plan: $5 of platform usage every month, no card (roughly 2,000+ result pages).
 */
class ApifyProvider(apiKey: String) : BaseProvider(ProviderRegistry.get("apify"), apiKey) {
    private val headers get() = mapOf("Authorization" to "Bearer $apiKey")
    private val base = "https://api.apify.com/v2"

    override suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult> {
        val input = JSONObject().put("queries", request.query).put("maxPagesPerQuery", 1)
            .put("countryCode", "ir").put("searchLanguage", "fa").put("mobileResults", false).put("saveHtml", false)
        request.freshDays?.let { input.put("quickDateRange", "d$it") }
        val text = ProviderHttp.postJson("$base/acts/apify~google-search-scraper/run-sync-get-dataset-items?timeout=150&clean=true", headers, input, slow = true)
        val pages = if (text.trimStart().startsWith("[")) JSONArray(text) else { ProviderHttp.failIfErrorBody(text, listOf(apiKey)); JSONArray() }
        return pages.objects().flatMap { page ->
            page.arr("organicResults").objects().map {
                NormalizedResult(it.str("url") ?: "", it.str("title") ?: "", it.str("description") ?: "", publishedAt = it.str("date"), sourceEngine = "apify:google")
            }
        }.take(request.maxResults.coerceAtLeast(10))
    }

    /** A real actor run costs money and ~20 s; checking the account is enough to prove the token works. */
    override suspend fun validateConnection(): ProviderHealth {
        val started = System.currentTimeMillis()
        return try {
            ProviderHttp.get("$base/users/me", headers)
            ProviderHealth(HealthStatus.HEALTHY, "اتصال برقرار است", System.currentTimeMillis() - started)
        } catch (c: kotlinx.coroutines.CancellationException) { throw c } catch (e: Throwable) { healthFrom(e, System.currentTimeMillis() - started) }
    }

    override suspend fun getUsage(): UsageSnapshot? {
        val d = JSONObject(ProviderHttp.get("$base/users/me/limits", headers)).obj("data") ?: return null
        val used = d.obj("current")?.optDouble("monthlyUsageUsd", Double.NaN)?.takeIf { !it.isNaN() }
        val limit = d.obj("limits")?.optDouble("maxMonthlyUsageUsd", Double.NaN)?.takeIf { !it.isNaN() }
        if (used == null && limit == null) return null
        return UsageSnapshot(used, limit, if (used != null && limit != null) limit - used else null, authoritative = true, unitFa = "دلار")
    }
}
