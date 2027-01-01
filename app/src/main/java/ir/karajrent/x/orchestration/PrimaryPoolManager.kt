package ir.karajrent.x.orchestration

import ir.karajrent.x.data.database.BenchmarkDao
import ir.karajrent.x.data.database.ProviderDao
import ir.karajrent.x.data.entities.ProviderStateEntity
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.provider_catalog.SearchFamily

/**
 * Picks at most 3 primary engines, one per family where possible, by measured score.
 * Everything else goes to the fallback queue. Recovered providers return on the next cycle after re-test.
 */
class PrimaryPoolManager(private val dao: ProviderDao, private val bench: BenchmarkDao, private val health: ProviderHealthManager, private val quota: QuotaManager) {
    suspend fun rebalance(): List<ProviderStateEntity> {
        val all = dao.all()
        val now = System.currentTimeMillis()
        // Re-enable quota-disabled providers when a new period started and the breaker expired.
        val revived = all.map { p -> if (p.role == "DISABLED" && p.status == "QUOTA_EXHAUSTED" && p.circuitOpenUntil < now) p.copy(role = "FALLBACK", status = "UNKNOWN", statusMessage = "در انتظار تست مجدد") else p }
        val scored = revived.filter { health.usable(it, now) && quota.canSpend(it.providerId) }
            .map { it to ProviderScorer.score(it.providerId, quota.usage(it.providerId), bench.latest(it.providerId)) }
            .sortedWith(compareByDescending<Pair<ProviderStateEntity, Double>> { it.second }
                .thenBy { ProviderRegistry.preferredPrimary.indexOf(it.first.providerId).let { i -> if (i < 0) 99 else i } })

        val primary = mutableListOf<ProviderStateEntity>()
        // Pass 1: best of each family (diversity).
        for (family in SearchFamily.entries) {
            scored.firstOrNull { (p, _) -> ProviderRegistry.get(p.providerId).family == family && p !in primary }?.let { primary += it.first }
        }
        // Pass 2: fill remaining slots by score.
        scored.forEach { (p, _) -> if (primary.size < 3 && p !in primary) primary += p }
        val primaryIds = primary.sortedByDescending { p -> scored.first { it.first == p }.second }.take(3).map { it.providerId }

        val updated = revived.map { p ->
            val s = scored.firstOrNull { it.first.providerId == p.providerId }?.second ?: p.qualityScore
            when {
                p.providerId in primaryIds -> p.copy(role = "PRIMARY", slot = primaryIds.indexOf(p.providerId) + 1, qualityScore = s)
                p.role == "DISABLED" -> p.copy(slot = null)
                p.keyless -> p   // EXTRACT_ONLY helpers are never search engines; keep their role intact
                else -> p.copy(role = "FALLBACK", slot = null, qualityScore = s)
            }
        }
        dao.upsertAll(updated)
        return updated.filter { it.role == "PRIMARY" }.sortedBy { it.slot }
    }
}
