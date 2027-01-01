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

/** [detail] is the provider's own error text (trimmed, keys redacted) so the user sees the real cause. */
class ProviderException(val kind: FailureKind, val httpCode: Int, message: String, val retryAfterSec: Long? = null, val detail: String? = null) : IOException(message)

/** Shared HTTP layer for all adapters. Never logs headers or keys. */
object ProviderHttp {
    private val JSON = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** For synchronous "run and wait" APIs (Apify actors, agentic search) that legitimately take > 60 s. */
    private val slowClient: OkHttpClient = client.newBuilder()
        .readTimeout(170, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun postJson(url: String, headers: Map<String, String>, body: JSONObject, slow: Boolean = false): String =
        execute(Request.Builder().url(url).post(body.toString().toRequestBody(JSON)), headers, slow)

    suspend fun get(url: String, headers: Map<String, String>, query: Map<String, String> = emptyMap(), slow: Boolean = false): String {
        val b = url.toHttpUrl().newBuilder()
        query.forEach { (k, v) -> b.addQueryParameter(k, v) }
        return execute(Request.Builder().url(b.build()).get(), headers, slow)
    }

    private suspend fun execute(builder: Request.Builder, headers: Map<String, String>, slow: Boolean = false): String = withContext(Dispatchers.IO) {
        headers.forEach { (k, v) -> builder.header(k, v) }
        builder.header("User-Agent", "KarajRentX/1.1.0 (Android)")
        val request = builder.build()
        val secrets = headers.values.map { it.removePrefix("Bearer ").trim() } +
            request.url.queryParameterNames.filter { it in setOf("api_key", "access_key", "token", "key") }.mapNotNull { request.url.queryParameter(it) }
        val response = try { (if (slow) slowClient else client).newCall(request).execute() } catch (e: IOException) {
            val why = when (e) {
                is java.net.UnknownHostException -> "نام سرور پیدا نشد (DNS/VPN)"
                is java.net.SocketTimeoutException -> "زمان انتظار تمام شد"
                is javax.net.ssl.SSLException -> "خطای SSL؛ احتمالاً فیلترینگ یا VPN ناپایدار"
                is java.net.ConnectException -> "اتصال به سرور برقرار نشد"
                else -> e.javaClass.simpleName
            }
            throw ProviderException(FailureKind.TRANSIENT, 0, "network: ${e.javaClass.simpleName}", detail = why)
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
            throw ProviderException(kind, r.code, "HTTP ${r.code}", retry, errorDetail(text, secrets))
        }
    }

    /** Pull a short human-readable message out of a provider error body, with any key material removed. */
    fun errorDetail(body: String, secrets: List<String> = emptyList()): String? {
        if (body.isBlank()) return null
        val msg = runCatching {
            val j = JSONObject(body)
            val e = j.opt("error")
            when {
                e is JSONObject -> e.str("message", "info", "detail", "type", "code")
                e is String && e.isNotBlank() -> e
                else -> j.str("message", "detail", "error_message", "info", "msg")
            } ?: (j.opt("detail") as? JSONArray)?.optJSONObject(0)?.str("msg")
        }.getOrNull() ?: body.takeIf { !it.trimStart().startsWith("<") }
        var out = msg?.replace(Regex("\\s+"), " ")?.trim()?.take(160) ?: return null
        secrets.filter { it.length >= 6 }.forEach { out = out.replace(it, "***") }
        return out.replace(Regex("""(?i)(api[_-]?key|token|access_key)=[^&\s]+"""), "$1=***")
    }

    /** Some APIs answer HTTP 200 with {"success": false, "error": ...}; turn that into a proper failure. */
    fun failIfErrorBody(text: String, secrets: List<String> = emptyList()) {
        val j = runCatching { JSONObject(text) }.getOrNull() ?: return
        val failed = (j.has("success") && !j.optBoolean("success", true)) || (j.has("error") && j.opt("error").let { it is JSONObject || (it is String && it.isNotBlank()) })
        if (!failed) return
        val d = errorDetail(text, secrets)
        val l = d.orEmpty().lowercase()
        val kind = when {
            "key" in l && ("invalid" in l || "missing" in l) || "unauthor" in l -> FailureKind.AUTH
            "limit" in l || "credit" in l || "quota" in l || "run out" in l || "usage" in l -> FailureKind.QUOTA
            else -> FailureKind.CONFIG
        }
        throw ProviderException(kind, 200, "error body", detail = d)
    }

    /** Google sometimes serves results as redirect links; keep the real destination. */
    fun unwrapRedirect(url: String): String = runCatching {
        val u = url.toHttpUrl()
        if (u.host.contains("google.") && (u.encodedPath == "/url" || u.encodedPath == "/goto")) u.queryParameter("url") ?: u.queryParameter("q") ?: url else url
    }.getOrDefault(url)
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

fun healthFrom(e: Throwable, latency: Long = 0): ProviderHealth {
    val pe = e as? ProviderException
    val code = pe?.httpCode?.takeIf { it > 0 }?.let { " (HTTP $it)" }.orEmpty()
    val detail = pe?.detail?.let { " — پاسخ سرویس: $it" }.orEmpty()
    return when (pe?.kind) {
        FailureKind.AUTH -> ProviderHealth(HealthStatus.INVALID_KEY, "کلید نامعتبر است یا دسترسی ندارد$code$detail", latency)
        FailureKind.QUOTA -> ProviderHealth(HealthStatus.QUOTA_EXHAUSTED, "اعتبار این سرویس تمام شده است$code$detail", latency)
        FailureKind.RATE_LIMIT -> ProviderHealth(HealthStatus.RATE_LIMITED, "محدودیت موقت تعداد درخواست؛ کمی بعد دوباره تلاش می‌شود$code", latency)
        FailureKind.CONFIG -> ProviderHealth(HealthStatus.NEEDS_SETUP, "درخواست را سرویس نپذیرفت$code$detail", latency)
        FailureKind.TRANSIENT -> ProviderHealth(HealthStatus.UNREACHABLE, "اتصال برقرار نشد$code؛ اینترنت یا VPN را بررسی کنید$detail", latency)
        else -> ProviderHealth(HealthStatus.UNKNOWN, "پاسخ غیرمنتظره از سرویس$code$detail", latency)
    }
}
