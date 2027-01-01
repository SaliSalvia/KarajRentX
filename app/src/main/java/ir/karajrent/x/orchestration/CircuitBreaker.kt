package ir.karajrent.x.orchestration

import kotlin.math.min
import kotlin.math.pow

/** Exponential backoff for transient failures: 1, 2, 4, 8 … minutes, capped at 6 hours. */
object CircuitBreaker {
    const val OPEN_AFTER = 3
    fun openUntil(consecutiveFailures: Int, now: Long = System.currentTimeMillis(), retryAfterSec: Long? = null): Long {
        if (retryAfterSec != null) return now + retryAfterSec * 1000
        if (consecutiveFailures < OPEN_AFTER) return 0
        val minutes = min(2.0.pow((consecutiveFailures - OPEN_AFTER).toDouble()), 360.0)
        return now + (minutes * 60_000).toLong()
    }
    fun isOpen(openUntil: Long, now: Long = System.currentTimeMillis()) = openUntil > now
}
