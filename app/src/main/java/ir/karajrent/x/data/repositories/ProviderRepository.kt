package ir.karajrent.x.data.repositories

import ir.karajrent.x.data.database.ProviderDao
import ir.karajrent.x.data.entities.ProviderStateEntity
import ir.karajrent.x.orchestration.QuotaManager
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.HealthStatus
import ir.karajrent.x.providers.core.ProviderFactory
import ir.karajrent.x.providers.core.ProviderHealth
import ir.karajrent.x.providers.core.SearchProvider
import ir.karajrent.x.security.ApiVault

/** Connect = test the key live; only a working key is stored (encrypted) and added to the pool. */
class ProviderRepository(private val dao: ProviderDao, private val vault: ApiVault, private val quota: QuotaManager) {
    val states = dao.observeAll()

    /** Keys of the six retired providers (Exa, Jina, Brave, Bright Data, LangSearch, SERPHouse) are erased from the vault. */
    fun purgeRetiredKeys() = ProviderRegistry.removedIds.forEach { vault.remove(it) }

    fun adapter(id: String): SearchProvider? {
        if (!ProviderRegistry.isKnown(id)) return null
        val key = vault.get(id) ?: return null
        return ProviderFactory.create(id, key)
    }

    fun keylessAdapter(id: String): SearchProvider? = if (ProviderRegistry.find(id)?.supportsKeylessMode == true) ProviderFactory.create(id, "") else null

    suspend fun testAndSave(id: String, apiKey: String): ProviderHealth {
        val key = apiKey.trim()
        if (key.length < 8) return ProviderHealth(HealthStatus.INVALID_KEY, "کلید کوتاه‌تر از حد معمول است")
        val adapter = ProviderFactory.create(id, key)
        val health = adapter.validateConnection()
        if (health.status == HealthStatus.HEALTHY || health.status == HealthStatus.RATE_LIMITED) {
            vault.put(id, key)
            val existing = dao.get(id)
            dao.upsert((existing ?: ProviderStateEntity(id, connected = true, status = health.status.name, statusMessage = health.messageFa, role = "FALLBACK"))
                .copy(connected = true, keyless = false, status = health.status.name, statusMessage = health.messageFa, consecutiveFailures = 0, circuitOpenUntil = 0,
                    role = if (existing?.role == "PRIMARY") "PRIMARY" else "FALLBACK", lastCheckedAt = System.currentTimeMillis()))
            runCatching { adapter.getUsage() }.getOrNull()?.let { quota.applySnapshot(id, it) }
        }
        return health
    }

    suspend fun retest(id: String): ProviderHealth {
        val a = adapter(id) ?: return ProviderHealth(HealthStatus.INVALID_KEY, "کلیدی ثبت نشده")
        val h = a.validateConnection()
        dao.get(id)?.let { p ->
            dao.upsert(p.copy(status = h.status.name, statusMessage = h.messageFa, lastCheckedAt = System.currentTimeMillis(),
                consecutiveFailures = if (h.status == HealthStatus.HEALTHY) 0 else p.consecutiveFailures,
                circuitOpenUntil = if (h.status == HealthStatus.HEALTHY) 0 else p.circuitOpenUntil,
                role = if (h.status == HealthStatus.HEALTHY && p.role == "DISABLED") "FALLBACK" else if (h.status == HealthStatus.INVALID_KEY) "DISABLED" else p.role))
        }
        if (h.status == HealthStatus.HEALTHY) runCatching { a.getUsage() }.getOrNull()?.let { quota.applySnapshot(id, it) }
        return h
    }

    suspend fun enableKeyless(id: String, enabled: Boolean) {
        if (!enabled) { if (dao.get(id)?.keyless == true) dao.delete(id); return }
        if (dao.get(id)?.connected == true && !dao.get(id)!!.keyless) return
        dao.upsert(ProviderStateEntity(id, connected = true, keyless = true, status = HealthStatus.HEALTHY.name, statusMessage = "فقط خواندن صفحات، بدون کلید", role = "EXTRACT_ONLY"))
    }

    suspend fun remove(id: String) { vault.remove(id); dao.delete(id) }

    fun masked(id: String) = vault.masked(id)
}
