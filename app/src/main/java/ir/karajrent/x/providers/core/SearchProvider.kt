package ir.karajrent.x.providers.core

import ir.karajrent.x.provider_catalog.ProviderDescriptor

/** Common contract every adapter implements. Output is always normalized to the shared data model. */
interface SearchProvider {
    val descriptor: ProviderDescriptor
    suspend fun validateConnection(): ProviderHealth
    suspend fun search(request: NormalizedSearchRequest): ProviderSearchResponse
    suspend fun getUsage(): UsageSnapshot? = null
    /** Only providers that really support extraction override this. */
    suspend fun extract(url: String): ExtractedPage? = null
}

data class NormalizedSearchRequest(
    val query: String,
    val maxResults: Int = 10,
    val language: String = "fa",
    val country: String = "ir",
    val location: String = "Karaj, Alborz, Iran",
    val freshDays: Int? = 30,
    val includeContent: Boolean = true,
    val page: Int = 1,
)

data class NormalizedResult(
    val url: String,
    val title: String,
    val snippet: String,
    val content: String? = null,
    val publishedAt: String? = null,
    val imageUrl: String? = null,
    val sourceEngine: String? = null,
)

data class ProviderSearchResponse(
    val providerId: String,
    val query: String,
    val results: List<NormalizedResult>,
    val latencyMs: Long,
    val creditsUsed: Double,
)

data class ExtractedPage(val url: String, val title: String?, val text: String, val imageUrls: List<String> = emptyList(), val publishedAt: String? = null)

enum class HealthStatus { HEALTHY, INVALID_KEY, QUOTA_EXHAUSTED, RATE_LIMITED, UNREACHABLE, NEEDS_SETUP, UNKNOWN }

data class ProviderHealth(val status: HealthStatus, val messageFa: String, val latencyMs: Long = 0)

data class UsageSnapshot(
    val used: Double?,
    val limit: Double?,
    val remaining: Double?,
    /** true when it came from the provider's official usage endpoint, false when estimated locally. */
    val authoritative: Boolean,
    val unitFa: String = "اعتبار",
)
