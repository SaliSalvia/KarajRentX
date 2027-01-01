package ir.karajrent.x.data.repositories

import androidx.room.withTransaction
import ir.karajrent.x.data.database.AppDatabase
import ir.karajrent.x.data.entities.*
import ir.karajrent.x.discovery.DistrictDictionary
import ir.karajrent.x.intelligence.*

data class IngestResult(val listingId: Long?, val isNew: Boolean, val level: DuplicateLevel?)

/** Turns page text into a structured listing, resolves duplicates and stores everything in one transaction. */
class ListingIngestor(private val db: AppDatabase) {

    fun classify(url: String, title: String, text: String) = Companion.classify(url, title, text)
    fun build(url: String, canonical: String, title: String, text: String, imageUrl: String?, imageHash: Long?,
              dateHints: List<String?> = emptyList(), maxAgeDays: Int = 30, now: Long = System.currentTimeMillis()) =
        Companion.build(url, canonical, title, text, imageUrl, imageHash, dateHints, maxAgeDays, now)

    /**
     * Removes saved items that the stricter rules say are not rent ads in Karaj (news, guides, sale ads, shops, other cities).
     * Favourites are never touched; an item only rejected for a missing price is kept, since its full text is not stored.
     * Also fills postedAt for older rows from the text they were saved with.
     */
    suspend fun purgeInvalid(): Int {
        val dao = db.listings()
        val bad = ArrayList<Long>()
        for (l in dao.all()) {
            if (l.favorite) continue
            val v = classify(l.canonicalUrl, l.title, l.description)
            if (v.kind == ListingClassifier.Kind.INDEX || (v.kind == ListingClassifier.Kind.REJECT && v.reason != "no price")) bad += l.id
            else if (l.postedAt == null) PostedDateParser.fromText("${l.title}\n${l.description}", l.firstSeenAt)?.let { dao.setPostedAt(l.id, it) }
        }
        if (bad.isEmpty()) return 0
        db.withTransaction {
            bad.chunked(500).forEach { ids -> dao.deleteCandidates(ids); dao.deletePrices(ids); dao.deleteSources(ids); dao.deleteListings(ids) }
        }
        return bad.size
    }

    suspend fun save(candidate: ListingEntity, url: String, providerId: String): IngestResult = db.withTransaction {
        val dao = db.listings()
        val now = System.currentTimeMillis()
        // 1) Known source URL → refresh.
        dao.sourceByUrl(candidate.canonicalUrl)?.let { src ->
            val existing = dao.get(src.listingId) ?: return@withTransaction IngestResult(null, false, null)
            refresh(existing, candidate, now)
            return@withTransaction IngestResult(existing.id, false, DuplicateLevel.CERTAIN)
        }
        // 2) Compare with candidates.
        val pool = (dao.byFingerprint(candidate.fingerprint) +
            (candidate.areaM2?.let { dao.candidates(candidate.fingerprint, it - 3, it + 3) } ?: emptyList())).distinctBy { it.id }
        var best: Pair<ListingEntity, DuplicateVerdict>? = null
        for (c in pool) {
            val v = DuplicateResolver.compare(candidate, c)
            if (v.level != DuplicateLevel.DISTINCT && (best == null || v.score > best.second.score || v.level == DuplicateLevel.CERTAIN)) best = c to v
            if (v.level == DuplicateLevel.CERTAIN) break
        }
        if (best?.second?.level == DuplicateLevel.CERTAIN) {
            val target = best.first
            dao.insertSource(ListingSourceEntity(listingId = target.id, url = candidate.canonicalUrl, domain = PropertyFingerprint.domain(url), providerId = providerId))
            refresh(target, candidate, now)
            return@withTransaction IngestResult(target.id, false, DuplicateLevel.CERTAIN)
        }
        val id = dao.insert(candidate.copy(firstSeenAt = now, lastSeenAt = now))
        dao.insertSource(ListingSourceEntity(listingId = id, url = candidate.canonicalUrl, domain = PropertyFingerprint.domain(url), providerId = providerId))
        dao.insertPrice(PriceHistoryEntity(listingId = id, depositToman = candidate.depositToman, rentMonthlyToman = candidate.rentMonthlyToman, fullMortgageToman = candidate.fullMortgageToman))
        best?.takeIf { it.second.level == DuplicateLevel.PROBABLE }?.let { (other, v) ->
            dao.insertCandidate(DuplicateCandidateEntity(listingA = minOf(id, other.id), listingB = maxOf(id, other.id), score = v.score, reasons = v.reasons.joinToString("، ")))
        }
        IngestResult(id, true, best?.second?.level ?: DuplicateLevel.DISTINCT)
    }

    /** Merge newer info into the existing record, keep all sources, log price changes. */
    private suspend fun refresh(existing: ListingEntity, fresh: ListingEntity, now: Long) {
        val dao = db.listings()
        val priceChanged = (fresh.depositToman != null && fresh.depositToman != existing.depositToman) ||
            (fresh.rentMonthlyToman != null && fresh.rentMonthlyToman != existing.rentMonthlyToman) ||
            (fresh.fullMortgageToman != null && fresh.fullMortgageToman != existing.fullMortgageToman)
        fun <T> pick(a: T?, b: T?) = b ?: a
        fun tri(a: Tri, b: Tri) = if (b != Tri.UNKNOWN) b else a
        val merged = existing.copy(
            lastSeenAt = now, sourceCount = dao.sourceCount(existing.id),
            postedAt = listOfNotNull(existing.postedAt, fresh.postedAt).maxOrNull(),
            depositToman = pick(existing.depositToman, fresh.depositToman), rentMonthlyToman = pick(existing.rentMonthlyToman, fresh.rentMonthlyToman),
            fullMortgageToman = pick(existing.fullMortgageToman, fresh.fullMortgageToman), areaM2 = pick(existing.areaM2, fresh.areaM2),
            bedrooms = pick(existing.bedrooms, fresh.bedrooms), district = pick(existing.district, fresh.district), floor = pick(existing.floor, fresh.floor),
            buildYear = pick(existing.buildYear, fresh.buildYear), parking = tri(existing.parking, fresh.parking), elevator = tri(existing.elevator, fresh.elevator),
            storage = tri(existing.storage, fresh.storage), terrace = tri(existing.terrace, fresh.terrace), negotiable = tri(existing.negotiable, fresh.negotiable),
            imageUrl = existing.imageUrl ?: fresh.imageUrl, imageHash = existing.imageHash ?: fresh.imageHash,
            qualityScore = maxOf(existing.qualityScore, fresh.qualityScore),
        )
        dao.update(merged)
        if (priceChanged) dao.insertPrice(PriceHistoryEntity(listingId = existing.id, depositToman = fresh.depositToman, rentMonthlyToman = fresh.rentMonthlyToman, fullMortgageToman = fresh.fullMortgageToman))
    }

    /** User confirmed a probable duplicate: merge B into A, keeping every source link. */
    suspend fun mergeCandidate(candidateId: Long, merge: Boolean) = db.withTransaction {
        val dao = db.listings()
        val c = dao.candidate(candidateId) ?: return@withTransaction
        if (merge) {
            dao.moveSources(c.listingB, c.listingA)
            dao.get(c.listingB)?.let { dao.update(it.copy(mergedInto = c.listingA)) }
            dao.get(c.listingA)?.let { dao.update(it.copy(sourceCount = dao.sourceCount(it.id))) }
        }
        dao.decide(candidateId, if (merge) "MERGED" else "DISTINCT")
    }

    /** Pure parsing/validation (no database), so it can be unit-tested. */
    companion object {
        /** LISTING = one residential rent ad in Karaj; INDEX = a list page whose links are worth crawling; REJECT = drop. */
        fun classify(url: String, title: String, text: String): ListingClassifier.Verdict = ListingClassifier.classify(url, title, text)

        fun isRentalListing(url: String, title: String, text: String): Boolean = classify(url, title, text).kind == ListingClassifier.Kind.LISTING

        /**
         * Builds a listing only for a real, recent rent ad. [dateHints] are publish dates from the search engine / page metadata.
         * Ads with a known date older than [maxAgeDays] are refused; ads with no date are kept with postedAt = null.
         */
        fun build(url: String, canonical: String, title: String, text: String, imageUrl: String?, imageHash: Long?,
                  dateHints: List<String?> = emptyList(), maxAgeDays: Int = 30, now: Long = System.currentTimeMillis()): ListingEntity? {
            if (!isRentalListing(url, title, text)) return null
            val postedAt = PostedDateParser.resolve(dateHints, "$title\n$text", now)
            if (postedAt != null && now - postedAt > maxAgeDays * 86_400_000L) return null
            val terms = RentParser.parse("$title\n$text")
            val f = PropertyFeatureParser.parse("$title\n$text")
            val district = DistrictDictionary.detect("$title $text")
            val filled = listOf(terms.depositToman, terms.rentMonthlyToman ?: terms.fullMortgageToman, f.areaM2, f.bedrooms, district, f.floor, f.buildYear).count { it != null }
            val quality = (filled / 7.0) * 0.6 + (if ("کرج" in PersianNormalizer.normalize(text) || district != null) 0.2 else 0.0) +
                (if (imageUrl != null) 0.1 else 0.0) + (if (postedAt != null) 0.1 else 0.0)
            return ListingEntity(
                canonicalUrl = canonical, sourceListingId = PropertyFingerprint.sourceListingId(canonical),
                title = PersianNormalizer.normalize(title).take(200), description = PersianNormalizer.normalize(text).take(1500),
                district = district, propertyType = f.propertyType, areaM2 = f.areaM2, bedrooms = f.bedrooms, floor = f.floor, totalFloors = f.totalFloors,
                buildYear = f.buildYear, depositToman = terms.depositToman, rentMonthlyToman = terms.rentMonthlyToman, fullMortgageToman = terms.fullMortgageToman,
                negotiable = terms.negotiable, mortgageConversionTerms = terms.mortgageConversionTerms, collateralType = terms.collateralType,
                collateralAmountToman = terms.collateralAmountToman, guaranteeNotes = terms.guaranteeNotes,
                parking = f.parking, elevator = f.elevator, storage = f.storage, terrace = f.terrace, heating = f.heating, cooling = f.cooling, renovated = f.renovated,
                imageUrl = imageUrl, imageHash = imageHash,
                fingerprint = PropertyFingerprint.of(district, f.propertyType, f.areaM2, f.bedrooms, terms.depositToman, terms.rentMonthlyToman),
                qualityScore = quality.coerceIn(0.0, 1.0), postedAt = postedAt,
            )
        }
    }
}
