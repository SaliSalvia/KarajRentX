package ir.karajrent.x.discovery

enum class ShardKind { EXCLUSIVE, CONTROL }
data class PlannedQuery(val query: String, val kind: ShardKind, val providerId: String)

/**
 * 85% exclusive queries (each engine gets its own angle) + 15% shared control queries run on every engine,
 * so engines can be compared on identical input. Ratio adapts from measured yield.
 */
object QueryShardAllocator {
    /** Each engine slot gets an angle: 1 = general/owner ads, 2 = finance terms, 3 = local districts/SERP/fresh sources. */
    fun angleOf(query: String): Int = when {
        listOf("ودیعه", "رهن کامل", "قابل تبدیل", "زیر", "کمتر از").any { it in query } -> 2
        query.startsWith("site:") || DistrictDictionary.detect(query) != null || "جدید" in query || "امروز" in query || "فوری" in query -> 3
        else -> 1
    }

    fun allocate(queries: List<String>, engines: List<String>, controlRatio: Double = 0.15, seed: Long = System.currentTimeMillis() / 86_400_000): List<PlannedQuery> {
        if (engines.isEmpty()) return emptyList()
        val rnd = java.util.Random(seed)
        val shuffled = queries.shuffled(rnd)
        val controlCount = (shuffled.size * controlRatio).toInt().coerceAtLeast(1).coerceAtMost(shuffled.size)
        val control = shuffled.take(controlCount)
        val exclusive = shuffled.drop(controlCount)
        val out = ArrayList<PlannedQuery>()
        control.forEach { q -> engines.forEach { e -> out += PlannedQuery(q, ShardKind.CONTROL, e) } }
        val load = IntArray(engines.size)
        exclusive.forEach { q ->
            val preferredSlot = (angleOf(q) - 1).coerceAtMost(engines.size - 1)
            // keep the angle unless that engine is overloaded vs others
            val idx = if (load[preferredSlot] <= (load.minOrNull() ?: 0) + 2) preferredSlot else load.indices.minBy { load[it] }
            load[idx]++
            out += PlannedQuery(q, ShardKind.EXCLUSIVE, engines[idx])
        }
        return out
    }

    /** Adapt control ratio: more control when engines disagree a lot (need more comparison), less when stable. */
    fun adaptControlRatio(previous: Double, scoreSpread: Double): Double = (previous + if (scoreSpread > 0.3) 0.03 else -0.02).coerceIn(0.08, 0.30)
}
