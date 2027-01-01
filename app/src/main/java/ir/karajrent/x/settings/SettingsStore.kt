package ir.karajrent.x.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SearchPreferences(
    val maxDepositToman: Long? = null,
    val maxRentToman: Long? = null,
    val fullMortgageToman: Long? = null,
    val minAreaM2: Int? = null,
    val minBedrooms: Int? = null,
    val districts: List<String> = emptyList(),
    val freshDays: Int = 30,
    val maxQueriesPerEngine: Int = 25,
    val maxPagesPerScan: Int = 120,
    /** Hard per-provider monthly request cap chosen by the user. Nothing is ever spent above it. */
    val monthlyRequestCap: Int = 300,
    val autoScanHours: Int = 0,
    val wifiOnly: Boolean = false,
    val useWebView: Boolean = true,
    /** Hide ads whose posting date could not be determined (they may be older than the window). */
    val requireDate: Boolean = true,
    val controlRatio: Double = 0.15,
    val onboarded: Boolean = false,
) {
    companion object { const val MAX_AGE_DAYS = 30 }
}

class SettingsStore(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(load())
    val flow: StateFlow<SearchPreferences> = _flow.asStateFlow()
    val value get() = _flow.value

    private fun lng(k: String) = if (p.contains(k)) p.getLong(k, 0) else null
    private fun int(k: String) = if (p.contains(k)) p.getInt(k, 0) else null

    private fun load() = SearchPreferences(
        lng("dep"), lng("rent"), lng("full"), int("area"), int("beds"),
        p.getString("districts", "")!!.split("|").filter { it.isNotBlank() },
        p.getInt("fresh", 30).coerceIn(1, SearchPreferences.MAX_AGE_DAYS), p.getInt("qpe", 25), p.getInt("pages", 120), p.getInt("cap", 300), p.getInt("auto", 0),
        p.getBoolean("wifi", false), p.getBoolean("webview", true), p.getBoolean("requireDate", true),
        p.getFloat("control", 0.15f).toDouble(), p.getBoolean("onboarded", false),
    )

    fun update(block: (SearchPreferences) -> SearchPreferences) {
        val n = block(_flow.value)
        p.edit().apply {
            fun putL(k: String, v: Long?) { if (v == null) remove(k) else putLong(k, v) }
            fun putI(k: String, v: Int?) { if (v == null) remove(k) else putInt(k, v) }
            putL("dep", n.maxDepositToman); putL("rent", n.maxRentToman); putL("full", n.fullMortgageToman)
            putI("area", n.minAreaM2); putI("beds", n.minBedrooms)
            putString("districts", n.districts.joinToString("|"))
            putInt("fresh", n.freshDays.coerceIn(1, SearchPreferences.MAX_AGE_DAYS)); putInt("qpe", n.maxQueriesPerEngine); putInt("pages", n.maxPagesPerScan); putInt("cap", n.monthlyRequestCap)
            putInt("auto", n.autoScanHours); putBoolean("wifi", n.wifiOnly); putBoolean("webview", n.useWebView)
            putBoolean("requireDate", n.requireDate)
            putFloat("control", n.controlRatio.toFloat()); putBoolean("onboarded", n.onboarded)
        }.apply()
        _flow.value = n
    }
}
