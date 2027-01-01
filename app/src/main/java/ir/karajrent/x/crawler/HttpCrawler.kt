package ir.karajrent.x.crawler

import ir.karajrent.x.providers.core.ProviderHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

data class FetchedPage(val url: String, val finalUrl: String, val html: String, val status: Int)

/** Polite direct fetch of public pages (no login, no protected content). */
object HttpCrawler {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Mobile Safari/537.36 KarajRentX/1.0"

    suspend fun fetch(url: String): FetchedPage? = withContext(Dispatchers.IO) {
        runCatching {
            ProviderHttp.client.newCall(Request.Builder().url(url).header("User-Agent", UA).header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.5").build())
                .execute().use { r ->
                    val type = r.header("Content-Type").orEmpty()
                    if (!type.contains("html") && type.isNotEmpty()) return@use null
                    val body = r.body?.source()?.let { s -> s.request(3_000_000); s.buffer.clone().readUtf8() } ?: return@use null
                    FetchedPage(url, r.request.url.toString(), body, r.code)
                }
        }.getOrNull()
    }
}
