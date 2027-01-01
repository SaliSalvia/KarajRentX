package ir.karajrent.x.crawler

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import kotlin.coroutines.resume

/** Off-screen WebView for pages that only render with JavaScript. Used sparingly. */
class WebViewCrawler(private val context: Context) {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun render(url: String, settleMs: Long = 2500): FetchedPage? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(25_000) {
            suspendCancellableCoroutine { cont ->
                val wv = WebView(context.applicationContext)
                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.settings.blockNetworkImage = true
                var done = false
                fun finish(result: FetchedPage?) { if (!done) { done = true; wv.stopLoading(); wv.destroy(); if (cont.isActive) cont.resume(result) } }
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, finishedUrl: String) {
                        Handler(Looper.getMainLooper()).postDelayed({
                            if (done) return@postDelayed
                            view.evaluateJavascript("document.documentElement.outerHTML") { raw ->
                                val html = runCatching { JSONTokener(raw).nextValue() as String }.getOrNull()
                                finish(html?.let { FetchedPage(url, finishedUrl, it, 200) })
                            }
                        }, settleMs)
                    }
                }
                cont.invokeOnCancellation { Handler(Looper.getMainLooper()).post { finish(null) } }
                wv.loadUrl(url)
            }
        }
    }
}
