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
        "serper" to "google.serper.dev", "you" to "ydc-index.io", "tavily" to "api.tavily.com", "firecrawl" to "api.firecrawl.dev",
        "serpapi" to "serpapi.com", "linkup" to "api.linkup.so", "valyu" to "api.valyu.ai", "apify" to "api.apify.com",
        "searchapi" to "www.searchapi.io", "scraperapi" to "api.scraperapi.com",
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
