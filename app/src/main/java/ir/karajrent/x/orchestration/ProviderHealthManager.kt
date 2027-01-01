package ir.karajrent.x.orchestration

import ir.karajrent.x.data.database.ProviderDao
import ir.karajrent.x.data.entities.ProviderStateEntity
import ir.karajrent.x.providers.core.FailureKind
import ir.karajrent.x.providers.core.HealthStatus
import ir.karajrent.x.providers.core.ProviderException

/**
 * Applies failure rules: auth errors leave the rotation, exhausted quota disables, transient errors back off.
 * An empty result is NOT a failure.
 */
class ProviderHealthManager(private val dao: ProviderDao) {
    suspend fun onSuccess(id: String) {
        val p = dao.get(id) ?: return
        dao.upsert(p.copy(consecutiveFailures = 0, circuitOpenUntil = 0, status = HealthStatus.HEALTHY.name, statusMessage = "فعال و سالم", lastCheckedAt = System.currentTimeMillis()))
    }

    /** Returns true when the provider must be removed from the primary pool now. */
    suspend fun onFailure(id: String, e: Throwable): Boolean {
        val p = dao.get(id) ?: return true
        val ex = e as? ProviderException
        val failures = p.consecutiveFailures + 1
        val now = System.currentTimeMillis()
        val updated = when (ex?.kind) {
            FailureKind.AUTH -> p.copy(status = HealthStatus.INVALID_KEY.name, statusMessage = "کلید نامعتبر شد؛ از چرخه خارج شد", role = "DISABLED", slot = null)
            FailureKind.QUOTA -> p.copy(status = HealthStatus.QUOTA_EXHAUSTED.name, statusMessage = "اعتبار تمام شد؛ تا دوره بعد غیرفعال", role = "DISABLED", slot = null,
                circuitOpenUntil = now + 24 * 3_600_000L)
            FailureKind.RATE_LIMIT -> p.copy(status = HealthStatus.RATE_LIMITED.name, statusMessage = "محدودیت موقت؛ با تأخیر تلاش می‌شود",
                consecutiveFailures = failures, circuitOpenUntil = CircuitBreaker.openUntil(maxOf(failures, CircuitBreaker.OPEN_AFTER), now, ex.retryAfterSec))
            FailureKind.CONFIG -> p.copy(status = HealthStatus.NEEDS_SETUP.name, statusMessage = "حساب سرویس نیاز به فعال‌سازی دارد", consecutiveFailures = failures,
                circuitOpenUntil = CircuitBreaker.openUntil(failures + 2, now))
            else -> p.copy(status = HealthStatus.UNREACHABLE.name, statusMessage = "خطای موقت اتصال ($failures)", consecutiveFailures = failures,
                circuitOpenUntil = CircuitBreaker.openUntil(failures, now))
        }.copy(lastCheckedAt = now)
        dao.upsert(updated)
        return updated.role == "DISABLED" || CircuitBreaker.isOpen(updated.circuitOpenUntil, now)
    }

    fun usable(p: ProviderStateEntity, now: Long = System.currentTimeMillis()) =
        p.connected && !p.keyless && p.role != "DISABLED" && !CircuitBreaker.isOpen(p.circuitOpenUntil, now) &&
            p.status !in setOf(HealthStatus.INVALID_KEY.name, HealthStatus.QUOTA_EXHAUSTED.name)
}
