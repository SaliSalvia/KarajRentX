package ir.karajrent.x

import android.content.Context
import ir.karajrent.x.data.database.AppDatabase
import ir.karajrent.x.data.repositories.ListingIngestor
import ir.karajrent.x.data.repositories.ProviderRepository
import ir.karajrent.x.intelligence.SearchBenchmark
import ir.karajrent.x.network.NetworkMonitor
import ir.karajrent.x.orchestration.*
import ir.karajrent.x.security.ApiVault
import ir.karajrent.x.security.BackupManager
import ir.karajrent.x.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency graph (no DI framework needed for an app this size). */
class AppContainer(context: Context) {
    val db = AppDatabase.get(context)
    val settings = SettingsStore(context)
    val vault = ApiVault(context)
    val network = NetworkMonitor(context)
    val quota = QuotaManager(db.providers()) { settings.value.monthlyRequestCap }
    val health = ProviderHealthManager(db.providers())
    val providers = ProviderRepository(db.providers(), vault, quota)
    val pool = PrimaryPoolManager(db.providers(), db.benchmarks(), health, quota)
    val fallback = FallbackManager(db.providers(), db.benchmarks(), health, quota)
    val ingestor = ListingIngestor(db)
    val coordinator = TripleEngineCoordinator(context, db, providers, pool, fallback, health, quota, settings, ingestor)
    val benchmark = SearchBenchmark(db, providers, quota)
    val backup = BackupManager(context, db)

    init {
        providers.purgeRetiredKeys()
        // Re-check saved ads with the stricter rules once per start: drops news/guides/sale/other-city pages found by older versions.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { ingestor.purgeInvalid() } }
    }
}
