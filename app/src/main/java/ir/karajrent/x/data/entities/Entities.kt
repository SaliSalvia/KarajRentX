package ir.karajrent.x.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tri-state for features: an ad that says nothing about parking is UNKNOWN, not NO. */
enum class Tri { YES, NO, UNKNOWN }

@Entity(tableName = "providers")
data class ProviderStateEntity(
    @PrimaryKey val providerId: String,
    val connected: Boolean,
    val keyless: Boolean = false,
    val status: String,            // HealthStatus name
    val statusMessage: String,
    val role: String,              // PRIMARY / FALLBACK / DISABLED
    val slot: Int? = null,         // 1..3 when PRIMARY
    val consecutiveFailures: Int = 0,
    val circuitOpenUntil: Long = 0,
    val lastCheckedAt: Long = 0,
    val qualityScore: Double = 0.5,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "provider_usage", primaryKeys = ["providerId", "period"])
data class ProviderUsageEntity(
    val providerId: String,
    val period: String,            // yyyy-MM
    val requests: Int = 0,
    val successfulRequests: Int = 0,
    val creditsEstimated: Double = 0.0,
    val resultsReturned: Int = 0,
    val uniqueListings: Int = 0,
    val totalLatencyMs: Long = 0,
    val remainingAuthoritative: Double? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "scan_runs")
data class ScanRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val state: String,             // RUNNING / DONE / INTERRUPTED / FAILED
    val queriesPlanned: Int = 0,
    val queriesDone: Int = 0,
    val rawResults: Int = 0,
    val pagesFetched: Int = 0,
    val newListings: Int = 0,
    val engines: String = "",
    val note: String = "",
)

/** Every raw result is kept forever, even if its provider later fails. */
@Entity(tableName = "raw_results", indices = [Index("url"), Index("scanId")])
data class RawResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scanId: Long,
    val providerId: String,
    val engine: String,
    val query: String,
    val shard: String,             // EXCLUSIVE / CONTROL
    val url: String,
    val title: String,
    val snippet: String,
    val publishedAt: String?,
    val foundAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "crawl_queue", indices = [Index(value = ["url"], unique = true)])
data class CrawlQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val domain: String,
    val discoveredBy: String,
    val depth: Int = 0,
    val state: String = "PENDING",  // PENDING / DONE / FAILED / SKIPPED
    val attempts: Int = 0,
    val priority: Int = 0,
    val seedText: String = "",
    /** Publish date reported by the search engine for this URL, if any (raw text, parsed later). */
    val publishedHint: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "source_domains")
data class SourceDomainEntity(
    @PrimaryKey val domain: String,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val pagesSeen: Int = 0,
    val listingsFound: Int = 0,
    val needsJavascript: Boolean = false,
    val blocked: Boolean = false,
)

@Entity(tableName = "listings", indices = [Index("fingerprint"), Index("canonicalUrl")])
data class ListingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val canonicalUrl: String,
    val sourceListingId: String?,
    val title: String,
    val description: String,
    val district: String?,
    val city: String = "کرج",
    val propertyType: String?,
    val areaM2: Int?,
    val bedrooms: Int?,
    val floor: Int?,
    val totalFloors: Int?,
    val buildYear: Int?,
    val depositToman: Long?,
    val rentMonthlyToman: Long?,
    val fullMortgageToman: Long?,
    val negotiable: Tri = Tri.UNKNOWN,
    val mortgageConversionTerms: String?,
    val collateralType: String?,
    val collateralAmountToman: Long?,
    val guaranteeNotes: String?,
    val parking: Tri = Tri.UNKNOWN,
    val elevator: Tri = Tri.UNKNOWN,
    val storage: Tri = Tri.UNKNOWN,
    val terrace: Tri = Tri.UNKNOWN,
    val heating: String?,
    val cooling: String?,
    val renovated: Tri = Tri.UNKNOWN,
    val imageUrl: String?,
    val imageHash: Long?,
    val fingerprint: String,
    val qualityScore: Double = 0.0,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastSeenAt: Long = System.currentTimeMillis(),
    val sourceCount: Int = 1,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val mergedInto: Long? = null,
    /** When the ad itself was posted (epoch ms), not when the app found it. Null = unknown. */
    val postedAt: Long? = null,
)

@Entity(tableName = "listing_sources", indices = [Index("listingId"), Index(value = ["url"], unique = true)])
data class ListingSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listingId: Long,
    val url: String,
    val domain: String,
    val providerId: String,
    val foundAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "price_history", indices = [Index("listingId")])
data class PriceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listingId: Long,
    val depositToman: Long?,
    val rentMonthlyToman: Long?,
    val fullMortgageToman: Long?,
    val observedAt: Long = System.currentTimeMillis(),
)

/** "Probable" duplicates the user can confirm or reject. */
@Entity(tableName = "duplicate_candidates", indices = [Index(value = ["listingA", "listingB"], unique = true)])
data class DuplicateCandidateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listingA: Long,
    val listingB: Long,
    val score: Double,
    val reasons: String,
    val decision: String = "PENDING",   // PENDING / MERGED / DISTINCT
)

@Entity(tableName = "benchmark_results")
data class BenchmarkResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runAt: Long,
    val providerId: String,
    val queries: Int,
    val uniqueDiscovery: Int,
    val persianRelevance: Double,
    val sourceDiversity: Int,
    val listingValidity: Double,
    val extractionAccuracy: Double,
    val duplicateRatio: Double,
    val costEfficiency: Double,
    val avgLatencyMs: Long,
    val overallScore: Double,
)
