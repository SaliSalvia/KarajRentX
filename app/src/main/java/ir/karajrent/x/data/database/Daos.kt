package ir.karajrent.x.data.database

import androidx.room.*
import ir.karajrent.x.data.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderDao {
    @Query("SELECT * FROM providers") fun observeAll(): Flow<List<ProviderStateEntity>>
    @Query("SELECT * FROM providers") suspend fun all(): List<ProviderStateEntity>
    @Query("SELECT * FROM providers WHERE providerId = :id") suspend fun get(id: String): ProviderStateEntity?
    @Upsert suspend fun upsert(p: ProviderStateEntity)
    @Upsert suspend fun upsertAll(p: List<ProviderStateEntity>)
    @Query("DELETE FROM providers WHERE providerId = :id") suspend fun delete(id: String)

    @Query("SELECT * FROM provider_usage WHERE period = :period") fun observeUsage(period: String): Flow<List<ProviderUsageEntity>>
    @Query("SELECT * FROM provider_usage WHERE providerId = :id AND period = :period") suspend fun usage(id: String, period: String): ProviderUsageEntity?
    @Upsert suspend fun upsertUsage(u: ProviderUsageEntity)
}

@Dao
interface ScanDao {
    @Insert suspend fun insertRun(r: ScanRunEntity): Long
    @Update suspend fun updateRun(r: ScanRunEntity)
    @Query("SELECT * FROM scan_runs WHERE id = :id") suspend fun run(id: Long): ScanRunEntity?
    @Query("SELECT * FROM scan_runs ORDER BY startedAt DESC LIMIT 20") fun observeRuns(): Flow<List<ScanRunEntity>>
    @Query("SELECT * FROM scan_runs WHERE state = 'RUNNING' ORDER BY startedAt DESC LIMIT 1") suspend fun runningRun(): ScanRunEntity?
    @Query("UPDATE scan_runs SET state = 'INTERRUPTED' WHERE state = 'RUNNING'") suspend fun markInterrupted()

    @Insert suspend fun insertRaw(r: List<RawResultEntity>)
    @Query("SELECT COUNT(*) FROM raw_results") fun observeRawCount(): Flow<Int>
    @Query("SELECT DISTINCT query FROM raw_results WHERE scanId = :scanId AND providerId = :providerId") suspend fun doneQueries(scanId: Long, providerId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun enqueue(items: List<CrawlQueueEntity>): List<Long>
    @Query("SELECT * FROM crawl_queue WHERE state = 'PENDING' AND attempts < 3 ORDER BY priority DESC, id ASC LIMIT :limit") suspend fun nextPending(limit: Int): List<CrawlQueueEntity>
    @Query("UPDATE crawl_queue SET state = :state, attempts = attempts + 1, updatedAt = :now WHERE id = :id") suspend fun markQueue(id: Long, state: String, now: Long = System.currentTimeMillis())
    @Query("SELECT COUNT(*) FROM crawl_queue WHERE state = 'PENDING'") fun observePending(): Flow<Int>
    @Query("SELECT COUNT(*) FROM crawl_queue WHERE url = :url") suspend fun queued(url: String): Int

    @Query("SELECT * FROM source_domains WHERE domain = :d") suspend fun domain(d: String): SourceDomainEntity?
    @Upsert suspend fun upsertDomain(d: SourceDomainEntity)
    @Query("SELECT * FROM source_domains ORDER BY listingsFound DESC") fun observeDomains(): Flow<List<SourceDomainEntity>>
}

@Dao
interface ListingDao {
    @Query("""SELECT * FROM listings WHERE mergedInto IS NULL AND hidden = 0
        AND (:maxDeposit IS NULL OR depositToman IS NULL OR depositToman <= :maxDeposit)
        AND (:maxRent IS NULL OR rentMonthlyToman IS NULL OR rentMonthlyToman <= :maxRent)
        AND (:minArea IS NULL OR areaM2 IS NULL OR areaM2 >= :minArea)
        AND (:minBedrooms IS NULL OR bedrooms IS NULL OR bedrooms >= :minBedrooms)
        AND (:district IS NULL OR district = :district)
        AND (:fullMortgageOnly = 0 OR fullMortgageToman IS NOT NULL OR (rentMonthlyToman = 0))
        AND (:parkingOnly = 0 OR parking = 'YES')
        AND (:elevatorOnly = 0 OR elevator = 'YES')
        AND (:favoritesOnly = 0 OR favorite = 1)
        AND (:text = '' OR title LIKE '%' || :text || '%' OR description LIKE '%' || :text || '%')
        AND (postedAt >= :since OR (postedAt IS NULL AND :requireDate = 0))
        ORDER BY CASE WHEN :sort = 'NEW' THEN COALESCE(postedAt, firstSeenAt) END DESC,
                 CASE WHEN :sort = 'QUALITY' THEN qualityScore END DESC,
                 CASE WHEN :sort = 'CHEAP' THEN COALESCE(depositToman, fullMortgageToman, 9223372036854775807) END ASC
        LIMIT 500""")
    fun observeFiltered(maxDeposit: Long?, maxRent: Long?, minArea: Int?, minBedrooms: Int?, district: String?, fullMortgageOnly: Boolean,
                        parkingOnly: Boolean, elevatorOnly: Boolean, favoritesOnly: Boolean, text: String, sort: String,
                        since: Long, requireDate: Boolean): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE id = :id") fun observe(id: Long): Flow<ListingEntity?>
    @Query("SELECT * FROM listings WHERE id = :id") suspend fun get(id: Long): ListingEntity?
    @Query("SELECT * FROM listings WHERE canonicalUrl = :url LIMIT 1") suspend fun byCanonical(url: String): ListingEntity?
    @Query("SELECT * FROM listings WHERE mergedInto IS NULL AND (fingerprint = :fp OR (areaM2 BETWEEN :minArea AND :maxArea)) LIMIT 200")
    suspend fun candidates(fp: String, minArea: Int, maxArea: Int): List<ListingEntity>
    @Query("SELECT * FROM listings WHERE mergedInto IS NULL AND fingerprint = :fp LIMIT 200") suspend fun byFingerprint(fp: String): List<ListingEntity>
    @Insert suspend fun insert(l: ListingEntity): Long
    @Update suspend fun update(l: ListingEntity)
    @Query("SELECT COUNT(*) FROM listings WHERE mergedInto IS NULL") fun observeCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM listings WHERE mergedInto IS NULL AND firstSeenAt >= :since") fun observeNewSince(since: Long): Flow<Int>
    @Query("SELECT DISTINCT district FROM listings WHERE district IS NOT NULL ORDER BY district") fun observeDistricts(): Flow<List<String>>
    @Query("SELECT * FROM listings") suspend fun all(): List<ListingEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertSource(s: ListingSourceEntity): Long
    @Query("SELECT * FROM listing_sources WHERE listingId = :id ORDER BY foundAt") fun observeSources(id: Long): Flow<List<ListingSourceEntity>>
    @Query("SELECT * FROM listing_sources WHERE url = :url LIMIT 1") suspend fun sourceByUrl(url: String): ListingSourceEntity?
    @Query("UPDATE listing_sources SET listingId = :to WHERE listingId = :from") suspend fun moveSources(from: Long, to: Long)
    @Query("SELECT COUNT(*) FROM listing_sources WHERE listingId = :id") suspend fun sourceCount(id: Long): Int
    @Query("SELECT * FROM listing_sources") suspend fun allSources(): List<ListingSourceEntity>

    @Insert suspend fun insertPrice(p: PriceHistoryEntity)
    @Query("SELECT * FROM price_history WHERE listingId = :id ORDER BY observedAt") fun observePrices(id: Long): Flow<List<PriceHistoryEntity>>
    @Query("SELECT * FROM price_history") suspend fun allPrices(): List<PriceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCandidate(c: DuplicateCandidateEntity): Long
    @Query("SELECT * FROM duplicate_candidates WHERE decision = 'PENDING' ORDER BY score DESC") fun observePendingDuplicates(): Flow<List<DuplicateCandidateEntity>>
    @Query("UPDATE duplicate_candidates SET decision = :d WHERE id = :id") suspend fun decide(id: Long, d: String)
    @Query("SELECT * FROM duplicate_candidates WHERE id = :id") suspend fun candidate(id: Long): DuplicateCandidateEntity?

    // Clean-up of pages that the stricter classifier no longer accepts as ads.
    @Query("DELETE FROM listing_sources WHERE listingId IN (:ids)") suspend fun deleteSources(ids: List<Long>)
    @Query("DELETE FROM price_history WHERE listingId IN (:ids)") suspend fun deletePrices(ids: List<Long>)
    @Query("DELETE FROM duplicate_candidates WHERE listingA IN (:ids) OR listingB IN (:ids)") suspend fun deleteCandidates(ids: List<Long>)
    @Query("DELETE FROM listings WHERE id IN (:ids)") suspend fun deleteListings(ids: List<Long>)
    @Query("UPDATE listings SET postedAt = :postedAt WHERE id = :id") suspend fun setPostedAt(id: Long, postedAt: Long)
}

@Dao
interface BenchmarkDao {
    @Insert suspend fun insert(r: List<BenchmarkResultEntity>)
    @Query("SELECT * FROM benchmark_results ORDER BY runAt DESC, overallScore DESC LIMIT 100") fun observe(): Flow<List<BenchmarkResultEntity>>
    @Query("SELECT * FROM benchmark_results WHERE providerId = :id ORDER BY runAt DESC LIMIT 1") suspend fun latest(id: String): BenchmarkResultEntity?
}
