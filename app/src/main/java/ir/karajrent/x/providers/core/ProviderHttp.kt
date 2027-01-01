package ir.karajrent.x.providers.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class FailureKind { AUTH, QUOTA, RATE_LIMIT, TRANSIENT, BAD_RESPONSE, CONFIG }

class ProviderException(val kind: FailureKind, val httpCode: Int, message: String, val retryAfterSec: Long? = null) : IOException(message)

/** Shared HTTP layer for all adapters. Never logs headers or keys. */
object ProviderHttp {
    private val JSON = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun postJson(url: String, headers: Map<String, String>, body: JSONObject): String =
        execute(Request.Builder().url(url).post(body.toString().toRequestBody(JSON)), headers)

    suspend fun get(url: String, headers: Map<String, String>, query: Map<String, String> = emptyMap()): String {
        val b = url.toHttpUrl().newBuilder()
        query.forEach { (k, v) -> b.addQueryParameter(k, v) }
        return execute(Request.Builder().url(b.build()).get(), headers)
    }

    private suspend fun execute(builder: Request.Builder, headers: Map<String, String>): String = withContext(Dispatchers.IO) {
        headers.forEach { (k, v) -> builder.header(k, v) }
        builder.header("User-Agent", "KarajRentX/1.0 (Android)")
        val response = try { client.newCall(builder.build()).execute() } catch (e: IOException) {
            throw ProviderException(FailureKind.TRANSIENT, 0, "network: ${e.javaClass.simpleName}")
        }
        response.use { r ->
            val text = r.body?.string().orEmpty()
            if (r.isSuccessful) return@withContext text
            val retry = r.header("Retry-After")?.toLongOrNull()
            val lower = text.lowercase()
            val kind = when {
                r.code == 401 -> FailureKind.AUTH
                r.code == 403 && ("quota" in lower || "credit" in lower || "limit" in lower) -> FailureKind.QUOTA
                r.code == 403 -> FailureKind.AUTH
                r.code == 402 -> FailureKind.QUOTA
                r.code == 429 && ("quota" in lower || "credit" in lower || "plan" in lower || "exceed" in lower) -> FailureKind.QUOTA
                r.code == 429 -> FailureKind.RATE_LIMIT
                r.code == 400 || r.code == 404 || r.code == 422 -> FailureKind.CONFIG
                r.code >= 500 -> FailureKind.TRANSIENT
                else -> FailureKind.BAD_RESPONSE
            }
            throw ProviderException(kind, r.code, "HTTP ${r.code}", retry)
        }
    }
}

/** Tolerant JSON helpers so a small schema change at a provider does not crash parsing. */
fun JSONObject.str(vararg keys: String): String? {
    for (k in keys) { val v = optString(k, ""); if (v.isNotBlank() && v != "null") return v }
    return null
}
fun JSONObject.arr(vararg path: String): JSONArray? {
    var cur: Any? = this
    for (p in path) cur = (cur as? JSONObject)?.opt(p) ?: return null
    return cur as? JSONArray
}
fun JSONObject.obj(vararg path: String): JSONObject? {
    var cur: Any? = this
    for (p in path) cur = (cur as? JSONObject)?.opt(p) ?: return null
    return cur as? JSONObject
}
inline fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

fun healthFrom(e: Throwable, latency: Long = 0): ProviderHealth = when ((e as? ProviderException)?.kind) {
    FailureKind.AUTH -> ProviderHealth(HealthStatus.INVALID_KEY, "کلید نامعتبر است یا دسترسی ندارد", latency)
    FailureKind.QUOTA -> ProviderHealth(HealthStatus.QUOTA_EXHAUSTED, "اعتبار این سرویس تمام شده است", latency)
    FailureKind.RATE_LIMIT -> ProviderHealth(HealthStatus.RATE_LIMITED, "محدودیت موقت تعداد درخواست؛ کمی بعد دوباره تلاش می‌شود", latency)
    FailureKind.CONFIG -> ProviderHealth(HealthStatus.NEEDS_SETUP, "حساب این سرویس هنوز کامل فعال نشده است", latency)
    FailureKind.TRANSIENT -> ProviderHealth(HealthStatus.UNREACHABLE, "اتصال برقرار نشد؛ اینترنت یا VPN را بررسی کنید", latency)
    else -> ProviderHealth(HealthStatus.UNKNOWN, "پاسخ غیرمنتظره از سرویس", latency)
}
