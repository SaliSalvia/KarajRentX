package ir.karajrent.x.providers.core

import ir.karajrent.x.provider_catalog.ProviderDescriptor
import kotlinx.coroutines.CancellationException

/** Shared behaviour: timing, health check via a tiny real search, credit accounting. */
abstract class BaseProvider(final override val descriptor: ProviderDescriptor, protected val apiKey: String) : SearchProvider {

    protected abstract suspend fun doSearch(request: NormalizedSearchRequest): List<NormalizedResult>

    override suspend fun search(request: NormalizedSearchRequest): ProviderSearchResponse {
        val started = System.currentTimeMillis()
        val capped = request.copy(maxResults = request.maxResults.coerceIn(1, descriptor.maxResultsPerQuery))
        val results = doSearch(capped)
            .map { it.copy(url = ProviderHttp.unwrapRedirect(it.url)) }
            .filter { it.url.startsWith("http") }
            .distinctBy { it.url }
            .map { it.copy(sourceEngine = it.sourceEngine ?: descriptor.id) }
        return ProviderSearchResponse(descriptor.id, request.query, results, System.currentTimeMillis() - started, descriptor.creditsPerSearch)
    }

    override suspend fun validateConnection(): ProviderHealth {
        val started = System.currentTimeMillis()
        return try {
            search(NormalizedSearchRequest(query = "اجاره آپارتمان کرج", maxResults = 1, includeContent = false))
            ProviderHealth(HealthStatus.HEALTHY, "اتصال برقرار است", System.currentTimeMillis() - started)
        } catch (c: CancellationException) { throw c } catch (e: Throwable) {
            healthFrom(e, System.currentTimeMillis() - started)
        }
    }
}
