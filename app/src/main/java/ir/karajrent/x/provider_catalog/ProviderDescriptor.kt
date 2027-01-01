package ir.karajrent.x.provider_catalog

/**
 * Everything the user sees about a provider. Technical details (base URL, endpoints, auth header)
 * live only inside each adapter and are never exposed in the UI.
 */
data class ProviderDescriptor(
    val id: String,
    val order: Int,
    val name: String,
    val taglineFa: String,
    val freeTierFa: String,
    val keyUrl: String,
    val family: SearchFamily,
    val capabilities: Set<Capability>,
    val brandColor: Long,
    val monogram: String,
    val maxResultsPerQuery: Int,
    /** Estimated credits consumed per search call, used when no usage endpoint exists. */
    val creditsPerSearch: Double,
    /** Advertised free allowance per month (or one-off) in the provider's own credit unit. */
    val freeCredits: Double,
    val freeCreditsMonthly: Boolean,
    val requestsPerMinute: Int,
    val supportsKeylessMode: Boolean = false,
    val defaultPriority: Int = 50,
)
