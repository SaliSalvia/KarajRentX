package ir.karajrent.x.orchestration

import ir.karajrent.x.data.entities.BenchmarkResultEntity
import ir.karajrent.x.data.entities.ProviderUsageEntity
import ir.karajrent.x.provider_catalog.ProviderRegistry

/**
 * Weighted score from real results, not marketing:
 * unique new listings 30%, Karaj relevance 25%, completeness 15%, source diversity 15%, speed/stability 10%, cost per useful result 5%.
 */
object ProviderScorer {
    fun score(id: String, usage: ProviderUsageEntity?, bench: BenchmarkResultEntity?): Double {
        val prior = ProviderRegistry.get(id).defaultPriority / 100.0
        if (usage == null && bench == null) return prior * 0.5
        val unique = bench?.let { (it.uniqueDiscovery / (it.queries * 3.0)).coerceAtMost(1.0) }
            ?: usage?.let { if (it.successfulRequests == 0) 0.0 else (it.uniqueListings.toDouble() / it.successfulRequests / 2).coerceAtMost(1.0) } ?: 0.0
        val relevance = bench?.persianRelevance ?: 0.5
        val completeness = bench?.extractionAccuracy ?: 0.5
        val diversity = bench?.let { (it.sourceDiversity / 10.0).coerceAtMost(1.0) } ?: 0.5
        val stability = usage?.let {
            val ok = if (it.requests == 0) 1.0 else it.successfulRequests.toDouble() / it.requests
            val lat = if (it.successfulRequests == 0) 1.0 else (1.0 - (it.totalLatencyMs / it.successfulRequests / 10_000.0)).coerceIn(0.0, 1.0)
            0.7 * ok + 0.3 * lat
        } ?: 0.7
        val cost = bench?.costEfficiency?.coerceAtMost(1.0) ?: 0.5
        val measured = 0.30 * unique + 0.25 * relevance + 0.15 * completeness + 0.15 * diversity + 0.10 * stability + 0.05 * cost
        // Blend in prior a little so a new provider is not ignored before it has data.
        return 0.85 * measured + 0.15 * prior
    }
}
