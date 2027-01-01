package ir.karajrent.x.intelligence

import ir.karajrent.x.data.entities.ListingEntity
import kotlin.math.abs

enum class DuplicateLevel { CERTAIN, PROBABLE, DISTINCT }

data class DuplicateVerdict(val level: DuplicateLevel, val score: Double, val reasons: List<String>)

/**
 * Keeps "same ad" separate from "similar unit". Two flats in one building with the same size and price
 * are only PROBABLE; automatic merge needs a URL/ID match, or strong text or image evidence on top of matching attributes.
 */
object DuplicateResolver {
    fun shingles(text: String, k: Int = 3): Set<String> {
        val t = PersianNormalizer.canonicalText(text).replace(" ", "")
        if (t.length < k) return setOf(t)
        return (0..t.length - k).map { t.substring(it, it + k) }.toSet()
    }

    fun jaccard(a: Set<String>, b: Set<String>): Double = if (a.isEmpty() || b.isEmpty()) 0.0 else a.intersect(b).size.toDouble() / a.union(b).size

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun compare(a: ListingEntity, b: ListingEntity): DuplicateVerdict {
        val reasons = mutableListOf<String>()
        if (a.canonicalUrl == b.canonicalUrl) return DuplicateVerdict(DuplicateLevel.CERTAIN, 1.0, listOf("آدرس یکسان"))
        if (a.sourceListingId != null && a.sourceListingId == b.sourceListingId) return DuplicateVerdict(DuplicateLevel.CERTAIN, 1.0, listOf("شناسه آگهی یکسان"))

        fun <T> same(x: T?, y: T?): Boolean? = if (x == null || y == null) null else x == y
        val checks = listOf(
            "متراژ" to (if (a.areaM2 != null && b.areaM2 != null) abs(a.areaM2 - b.areaM2) <= 2 else null),
            "خواب" to same(a.bedrooms, b.bedrooms),
            "ودیعه" to same(a.depositToman, b.depositToman),
            "اجاره" to same(a.rentMonthlyToman, b.rentMonthlyToman),
            "رهن کامل" to same(a.fullMortgageToman, b.fullMortgageToman),
            "محله" to same(a.district, b.district),
            "طبقه" to same(a.floor, b.floor),
            "سال ساخت" to same(a.buildYear, b.buildYear),
        )
        val known = checks.filter { it.second != null }
        if (known.any { it.second == false && it.first in setOf("متراژ", "خواب", "محله", "طبقه") }) {
            return DuplicateVerdict(DuplicateLevel.DISTINCT, 0.0, listOf("ویژگی متفاوت"))
        }
        val attrMatches = known.count { it.second == true }
        val attrScore = if (known.isEmpty()) 0.0 else attrMatches.toDouble() / known.size
        known.filter { it.second == true }.forEach { reasons += "${it.first} یکسان" }

        val textSim = jaccard(shingles(a.title + " " + a.description), shingles(b.title + " " + b.description))
        if (textSim > 0.5) reasons += "متن مشابه ${(textSim * 100).toInt()}٪"
        val imageMatch = a.imageHash != null && b.imageHash != null && hamming(a.imageHash, b.imageHash) <= 6
        if (imageMatch) reasons += "تصویر مشابه"

        val strongAttrs = attrMatches >= 3 && attrScore >= 0.8
        val score = 0.45 * attrScore + 0.35 * textSim + if (imageMatch) 0.2 else 0.0
        val level = when {
            strongAttrs && (textSim >= 0.85 || imageMatch) -> DuplicateLevel.CERTAIN
            strongAttrs || (attrScore >= 0.6 && textSim >= 0.5) || imageMatch -> DuplicateLevel.PROBABLE
            else -> DuplicateLevel.DISTINCT
        }
        return DuplicateVerdict(level, score, reasons)
    }
}
