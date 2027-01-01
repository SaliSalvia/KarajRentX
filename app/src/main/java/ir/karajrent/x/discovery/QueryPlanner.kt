package ir.karajrent.x.discovery

import ir.karajrent.x.provider_catalog.Capability
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.settings.SearchPreferences

object QueryPlanner {
    /** Districts searched per scan when the user chose none; the window rotates so every Karaj neighbourhood is covered over a few scans. */
    const val DISTRICTS_PER_SCAN = 14

    fun districtsFor(prefs: SearchPreferences, now: Long = System.currentTimeMillis()): List<String> {
        if (prefs.districts.isNotEmpty()) return prefs.districts
        val all = DistrictDictionary.canonicalNames
        val start = ((now / (3 * 3_600_000L)) * DISTRICTS_PER_SCAN % all.size).toInt()
        return (0 until minOf(DISTRICTS_PER_SCAN, all.size)).map { all[(start + it) % all.size] }
    }

    fun plan(prefs: SearchPreferences, engines: List<String>, maxQueriesPerEngine: Int, controlRatio: Double, now: Long = System.currentTimeMillis()): List<PlannedQuery> {
        val districts = districtsFor(prefs, now)
        val all = QueryExpansionEngine.expand("کرج", districts, QueryExpansionEngine.Budget(prefs.maxDepositToman, prefs.maxRentToman, prefs.fullMortgageToman))
        val allocated = QueryShardAllocator.allocate(all, engines, controlRatio)
        return allocated.groupBy { it.providerId }.flatMap { (_, list) ->
            val control = list.filter { it.kind == ShardKind.CONTROL }
            control + list.filter { it.kind == ShardKind.EXCLUSIVE }.take((maxQueriesPerEngine - control.size).coerceAtLeast(0))
        }.map { it.copy(query = withExclusions(it.query, it.providerId)) }
    }

    /** Engines that understand Google operators get the sale / other-city / equipment noise removed at the source. */
    fun withExclusions(query: String, providerId: String): String {
        val d = ProviderRegistry.find(providerId) ?: return query
        if (Capability.SEARCH_OPERATORS !in d.capabilities) return query
        return "$query ${QueryExpansionEngine.negativeTitleTerms.joinToString(" ") { "-intitle:$it" }}"
    }
}
