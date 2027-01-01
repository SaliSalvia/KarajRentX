package ir.karajrent.x.orchestration

import ir.karajrent.x.data.database.ProviderDao
import ir.karajrent.x.data.entities.ProviderUsageEntity
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.UsageSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Conservative quota guard. Uses the provider's official usage endpoint when it exists,
 * otherwise estimates from successful calls and labels it as an estimate. Never exceeds the user's cap.
 * The app has no purchase or auto-recharge path at all.
 */
class QuotaManager(private val dao: ProviderDao, private val capProvider: () -> Int) {
    fun period(now: Long = System.currentTimeMillis()): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(now))

    suspend fun usage(id: String) = dao.usage(id, period()) ?: ProviderUsageEntity(id, period())

    /** Returns true when one more request is allowed. */
    suspend fun canSpend(id: String): Boolean {
        val u = usage(id)
        if (u.requests >= capProvider()) return false
        u.remainingAuthoritative?.let { if (it <= ProviderRegistry.get(id).creditsPerSearch) return false }
        val d = ProviderRegistry.get(id)
        val estRemaining = d.freeCredits - u.creditsEstimated
        return u.remainingAuthoritative != null || estRemaining > d.creditsPerSearch || !d.freeCreditsMonthly
    }

    suspend fun record(id: String, success: Boolean, results: Int, latencyMs: Long) {
        val u = usage(id)
        dao.upsertUsage(u.copy(
            requests = u.requests + 1,
            successfulRequests = u.successfulRequests + if (success) 1 else 0,
            creditsEstimated = u.creditsEstimated + if (success) ProviderRegistry.get(id).creditsPerSearch else 0.0,
            resultsReturned = u.resultsReturned + results,
            totalLatencyMs = u.totalLatencyMs + latencyMs,
            updatedAt = System.currentTimeMillis(),
        ))
    }

    suspend fun recordUnique(id: String, count: Int) { if (count > 0) usage(id).let { dao.upsertUsage(it.copy(uniqueListings = it.uniqueListings + count)) } }

    suspend fun applySnapshot(id: String, s: UsageSnapshot) {
        if (!s.authoritative) return
        usage(id).let { dao.upsertUsage(it.copy(remainingAuthoritative = s.remaining ?: s.limit?.let { l -> l - (s.used ?: 0.0) })) }
    }
}
