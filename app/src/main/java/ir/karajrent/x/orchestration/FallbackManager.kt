package ir.karajrent.x.orchestration

import ir.karajrent.x.data.database.BenchmarkDao
import ir.karajrent.x.data.database.ProviderDao
import ir.karajrent.x.provider_catalog.Capability
import ir.karajrent.x.provider_catalog.ProviderRegistry

/** Chooses a replacement by required capability and family first, then by score — not by the order keys were added. */
class FallbackManager(private val dao: ProviderDao, private val bench: BenchmarkDao, private val health: ProviderHealthManager, private val quota: QuotaManager) {
    private suspend fun scoreOf(id: String) = ProviderScorer.score(id, quota.usage(id), bench.latest(id))

    suspend fun replacementFor(failedId: String, exclude: Set<String>, needed: Capability = Capability.WEB_SEARCH): String? {
        val failedFamily = ProviderRegistry.get(failedId).family
        val candidates = dao.all()
            .filter { it.providerId !in exclude && it.providerId != failedId && it.role == "FALLBACK" && health.usable(it) }
            .filter { needed in ProviderRegistry.get(it.providerId).capabilities }
            .filter { quota.canSpend(it.providerId) }
            .map { Triple(it.providerId, ProviderRegistry.get(it.providerId).family == failedFamily, scoreOf(it.providerId)) }
        return candidates.sortedWith(compareByDescending<Triple<String, Boolean, Double>> { it.second }.thenByDescending { it.third }).firstOrNull()?.first
    }

    /** Fallback queue in its current smart order, for display. */
    suspend fun queue(): List<String> = dao.all().filter { it.role == "FALLBACK" }
        .map { it.providerId to scoreOf(it.providerId) }.sortedByDescending { it.second }.map { it.first }
}
