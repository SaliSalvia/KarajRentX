package ir.karajrent.x.discovery

import ir.karajrent.x.settings.SearchPreferences

object QueryPlanner {
    fun plan(prefs: SearchPreferences, engines: List<String>, maxQueriesPerEngine: Int, controlRatio: Double): List<PlannedQuery> {
        val districts = prefs.districts.ifEmpty { DistrictDictionary.canonicalNames.take(12) }
        val all = QueryExpansionEngine.expand("کرج", districts, QueryExpansionEngine.Budget(prefs.maxDepositToman, prefs.maxRentToman, prefs.fullMortgageToman))
        val allocated = QueryShardAllocator.allocate(all, engines, controlRatio)
        return allocated.groupBy { it.providerId }.flatMap { (_, list) ->
            val control = list.filter { it.kind == ShardKind.CONTROL }
            control + list.filter { it.kind == ShardKind.EXCLUSIVE }.take((maxQueriesPerEngine - control.size).coerceAtLeast(0))
        }
    }
}
