package ir.karajrent.x.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.karajrent.x.KarajRentApp
import ir.karajrent.x.data.entities.BenchmarkResultEntity
import ir.karajrent.x.network.ConnectionDiagnostics
import ir.karajrent.x.network.HostCheck
import ir.karajrent.x.providers.core.ProviderHealth
import ir.karajrent.x.settings.SearchPreferences
import ir.karajrent.x.work.ScanWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ListingFilter(
    val maxDeposit: Long? = null, val maxRent: Long? = null, val minArea: Int? = null, val minBedrooms: Int? = null, val district: String? = null,
    val fullMortgageOnly: Boolean = false, val parkingOnly: Boolean = false, val elevatorOnly: Boolean = false, val favoritesOnly: Boolean = false,
    val text: String = "", val sort: String = "NEW",
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    val c = (app as KarajRentApp).container

    val prefs = c.settings.flow
    val providerStates = c.providers.states.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val usage = c.db.providers().observeUsage(c.quota.period()).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val progress = c.coordinator.progress
    val runs = c.db.scans().observeRuns().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val listingCount = c.db.listings().observeCount().stateIn(viewModelScope, SharingStarted.Lazily, 0)

    /** "New in the last 24h" with a rolling boundary: the cutoff is refreshed hourly so it
     *  does not freeze at whatever moment the ViewModel was created. */
    val newToday = flow {
        while (true) { emit(System.currentTimeMillis() - 86_400_000); delay(3_600_000) }
    }.flatMapLatest { since -> c.db.listings().observeNewSince(since) }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)
    val pendingQueue = c.db.scans().observePending().stateIn(viewModelScope, SharingStarted.Lazily, 0)
    val rawCount = c.db.scans().observeRawCount().stateIn(viewModelScope, SharingStarted.Lazily, 0)
    val domains = c.db.scans().observeDomains().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val districts = c.db.listings().observeDistricts().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val duplicates = c.db.listings().observePendingDuplicates().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val benchmarks = c.db.benchmarks().observe().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val net = c.network.observe().stateIn(viewModelScope, SharingStarted.Eagerly, c.network.current())

    private val _filter = MutableStateFlow(ListingFilter())
    val filter: StateFlow<ListingFilter> = _filter
    /** Only ads posted within the freshness window (max 30 days) are shown; older ones drop off automatically. */
    val listings = combine(_filter, prefs) { f, p -> f to p }.flatMapLatest { (f, p) ->
        val since = System.currentTimeMillis() - p.freshDays.coerceIn(1, SearchPreferences.MAX_AGE_DAYS) * 86_400_000L
        c.db.listings().observeFiltered(f.maxDeposit, f.maxRent, f.minArea, f.minBedrooms, f.district, f.fullMortgageOnly, f.parkingOnly, f.elevatorOnly, f.favoritesOnly, f.text.trim(), f.sort,
            since, p.requireDate)
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun setFilter(f: ListingFilter) { _filter.value = f }
    fun applyBudgetToFilter() { val p = prefs.value; _filter.value = _filter.value.copy(maxDeposit = p.maxDepositToman, maxRent = p.maxRentToman, minArea = p.minAreaM2, minBedrooms = p.minBedrooms) }

    fun listing(id: Long) = c.db.listings().observe(id)
    fun sources(id: Long) = c.db.listings().observeSources(id)
    fun prices(id: Long) = c.db.listings().observePrices(id)
    fun toggleFavorite(id: Long) = viewModelScope.launch { c.db.listings().get(id)?.let { c.db.listings().update(it.copy(favorite = !it.favorite)) } }
    fun hide(id: Long) = viewModelScope.launch { c.db.listings().get(id)?.let { c.db.listings().update(it.copy(hidden = true)) } }
    fun resolveDuplicate(id: Long, merge: Boolean) = viewModelScope.launch { c.ingestor.mergeCandidate(id, merge) }

    suspend fun testKey(id: String, key: String): ProviderHealth {
        val h = c.providers.testAndSave(id, key)
        c.pool.rebalance()
        return h
    }
    fun retest(id: String) = viewModelScope.launch { c.providers.retest(id); c.pool.rebalance() }
    fun remove(id: String) = viewModelScope.launch { c.providers.remove(id); c.pool.rebalance() }
    fun masked(id: String) = c.providers.masked(id)
    fun rebalance() = viewModelScope.launch { c.pool.rebalance() }

    fun updatePrefs(block: (SearchPreferences) -> SearchPreferences) {
        val before = prefs.value
        c.settings.update(block)
        val after = prefs.value
        if (before.autoScanHours != after.autoScanHours || before.wifiOnly != after.wifiOnly) ScanWorker.schedule(getApplication(), after.autoScanHours, after.wifiOnly)
    }

    fun scanNow() { ScanWorker.runNow(getApplication(), prefs.value.wifiOnly) }

    private val _benchRunning = MutableStateFlow(false)
    val benchRunning: StateFlow<Boolean> = _benchRunning
    fun runBenchmark() = viewModelScope.launch {
        _benchRunning.value = true
        runCatching { c.benchmark.run(providerStates.value.filter { it.connected && !it.keyless && it.role != "DISABLED" }.map { it.providerId }) }
        c.pool.rebalance()
        _benchRunning.value = false
    }

    private val _diag = MutableStateFlow<List<HostCheck>?>(null)
    val diag: StateFlow<List<HostCheck>?> = _diag
    fun runDiagnostics() = viewModelScope.launch { _diag.value = null; _diag.value = ConnectionDiagnostics.run() }

    suspend fun exportBackup(uri: Uri, pw: CharArray) = runCatching { c.backup.export(uri, pw) }
    suspend fun importBackup(uri: Uri, pw: CharArray) = runCatching { c.backup.import(uri, pw) }
    fun wipeKeys() = viewModelScope.launch { providerStates.value.forEach { c.providers.remove(it.providerId) }; c.vault.wipeAll() }
    fun latestBench(list: List<BenchmarkResultEntity>) = list.groupBy { it.providerId }.mapValues { it.value.maxBy { b -> b.runAt } }
}
