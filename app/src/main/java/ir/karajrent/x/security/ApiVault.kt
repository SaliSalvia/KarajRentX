package ir.karajrent.x.security

import android.content.Context

/**
 * Encrypted credential vault. Keys are entered by the user, never bundled in the APK,
 * never logged, and can be replaced or wiped per provider without touching other data.
 */
class ApiVault(context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    fun put(providerId: String, apiKey: String) {
        prefs.edit().putString(providerId, KeystoreManager.encrypt(apiKey.trim())).apply()
    }

    fun get(providerId: String): String? = prefs.getString(providerId, null)?.let { runCatching { KeystoreManager.decrypt(it) }.getOrNull() }

    fun has(providerId: String): Boolean = prefs.contains(providerId)

    fun remove(providerId: String) { prefs.edit().remove(providerId).apply() }

    fun wipeAll() { prefs.edit().clear().apply() }

    /** Masked form for display: never the full key. */
    fun masked(providerId: String): String? = get(providerId)?.let { k -> if (k.length <= 8) "••••" else k.take(4) + "••••••" + k.takeLast(4) }
}
