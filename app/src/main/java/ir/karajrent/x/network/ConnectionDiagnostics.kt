package ir.karajrent.x.network

import ir.karajrent.x.provider_catalog.ProviderRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

data class HostCheck(val providerId: String, val name: String, val reachable: Boolean, val ms: Long)

/** Checks TCP reachability of each provider host (helps when some services are filtered without a VPN). */
object ConnectionDiagnostics {
    private val hosts = mapOf(
        "exa" to "api.exa.ai", "tavily" to "api.tavily.com", "firecrawl" to "api.firecrawl.dev", "jina" to "s.jina.ai",
        "you" to "ydc-index.io", "brave" to "api.search.brave.com", "brightdata" to "api.brightdata.com",
        "serper" to "google.serper.dev", "langsearch" to "api.langsearch.com", "serphouse" to "api.serphouse.com",
    )

    suspend fun run(): List<HostCheck> = coroutineScope {
        hosts.map { (id, host) ->
            async(Dispatchers.IO) {
                val t = System.currentTimeMillis()
                val ok = runCatching { Socket().use { it.connect(InetSocketAddress(host, 443), 6000) }; true }.getOrDefault(false)
                HostCheck(id, ProviderRegistry.get(id).name, ok, System.currentTimeMillis() - t)
            }
        }.awaitAll()
    }
}
