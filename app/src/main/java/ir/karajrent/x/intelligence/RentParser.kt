package ir.karajrent.x.intelligence

import ir.karajrent.x.data.entities.Tri

data class RentTerms(
    val depositToman: Long? = null,
    val rentMonthlyToman: Long? = null,
    val fullMortgageToman: Long? = null,
    val negotiable: Tri = Tri.UNKNOWN,
    val mortgageConversionTerms: String? = null,
    val collateralType: String? = null,
    val collateralAmountToman: Long? = null,
    val guaranteeNotes: String? = null,
)

/**
 * Separates deposit, monthly rent, full mortgage, convertibility and collateral, keeping unknowns unknown.
 *
 * Amount association uses the "nearest label" rule: an amount belongs to the label closest to it
 * (a small gap after a label wins over a small gap before the next label), so both common ad styles
 * parse directly:
 *   "ودیعه ۲۰۰ میلیون، اجاره ۸ میلیون"  -> deposit=200M, rent=8M   (amount after label)
 *   "۳۰۰ میلیون رهن و ۵ میلیون اجاره"    -> deposit=300M, rent=5M   (amount before label)
 * and numbers that belong to neither (e.g. "۸۵ متری") are never hijacked by a nearby money label.
 */
object RentParser {
    private val fullMortgage = Regex("""رهن\s*(?:کامل|کلی|کل|فقط)|فقط\s*رهن|رهن\s*بدون\s*اجاره""")
    private val deposit = Regex("""ودیعه|پول\s*پیش|پیش\s*پرداخت|(?<!اجاره\s)رهن(?!\s*(?:کامل|کلی|کل|فقط))|ودیع""")
    private val rent = Regex("""اجاره(?:\s*بها)?(?:\s*ماهانه|\s*ماهیانه)?|کرایه|ماهانه|ماهیانه|اجاره\s*ماهیانه""")
    private val convertible = Regex("""قابل\s*(?:تبدیل|جابجایی|جابه\s*جایی)|تبدیل\s*(?:می\s*شود|میشه|دارد|هست)|تبدیل\s*رهن""")
    private val negotiableWord = Regex("""توافقی|قابل\s*مذاکره|شرایطی""")
    private val notConvertible = Regex("""غیر\s*قابل\s*تبدیل|تبدیل\s*(?:نمی\s*شود|نمیشه|ندارد)""")
    private val collateral = Regex("""(سفته|چک\s*(?:ضمانت)?|وثیقه|ضامن|ضمانت\s*نامه|سند\s*(?:ملکی)?)""")

    private const val AFTER_WINDOW = 45   // "ودیعه ۲۰۰ میلیون" — the amount may sit up to 45 chars after the label
    private const val BEFORE_WINDOW = 3   // "۳۰۰ میلیون رهن" — the amount sits immediately before the label

    private enum class Kind { FULL, DEPOSIT, RENT }
    private data class LabelHit(val kind: Kind, val start: Int, val end: Int)

    fun parse(rawText: String): RentTerms {
        val text = PersianNormalizer.normalize(rawText)
        val amounts = PersianNumberParser.parseAll(text)

        val labels = buildList {
            fullMortgage.findAll(text).forEach { add(LabelHit(Kind.FULL, it.range.first, it.range.last + 1)) }
            deposit.findAll(text).forEach { add(LabelHit(Kind.DEPOSIT, it.range.first, it.range.last + 1)) }
            rent.findAll(text).forEach { add(LabelHit(Kind.RENT, it.range.first, it.range.last + 1)) }
        }.sortedBy { it.start }

        // For each amount find its nearest label; then each label keeps its closest amount.
        val labelValue = arrayOfNulls<PersianNumberParser.Amount?>(labels.size)
        amounts.forEach { a ->
            var best = -1
            var bestDist = Int.MAX_VALUE
            var bestAfter = false
            labels.forEachIndexed { li, l ->
                val dAfter = a.start - l.end          // amount sits after this label
                val dBefore = l.start - a.end         // amount sits before this label
                val dist: Int
                val after: Boolean
                when {
                    dAfter in 0..AFTER_WINDOW && dBefore in 0..BEFORE_WINDOW -> {
                        // between two labels; prefer the one it follows ("ودیعه ۲۰۰ اجاره" -> ودیعه)
                        after = dAfter <= dBefore; dist = if (after) dAfter else dBefore
                    }
                    dAfter in 0..AFTER_WINDOW -> { after = true; dist = dAfter }
                    dBefore in 0..BEFORE_WINDOW -> { after = false; dist = dBefore }
                    else -> return@forEachIndexed
                }
                if (dist < bestDist || (dist == bestDist && after && !bestAfter)) {
                    best = li; bestDist = dist; bestAfter = after
                }
            }
            if (best >= 0) {
                val prev = labelValue[best]
                val da = dist(a, labels[best])
                val dp = if (prev == null) Int.MAX_VALUE else dist(prev, labels[best])
                // An equal-distance tie goes to the amount with an explicit unit: a bare year
                // («۱۴۰۵» right before «رهن») must never displace «رهن ۱۰ میلیون».
                if (da < dp || (da == dp && a.explicitUnit && !(prev?.explicitUnit ?: false))) labelValue[best] = a
            }
        }

        // First match wins per label, but across labels of the same kind an amount with an explicit
        // unit upgrades over a bare number, so a title like «اجاره آپارتمان ۸۵ متری … اجاره ماهانه ۸ میلیون»
        // keeps 8M as the rent even if the earlier generic «اجاره» label had picked up a bare number.
        var full: Long? = null; var dep: Long? = null; var rentM: Long? = null
        var fullA: PersianNumberParser.Amount? = null; var depA: PersianNumberParser.Amount? = null; var rentA: PersianNumberParser.Amount? = null
        labels.forEachIndexed { li, l ->
            val a = labelValue[li] ?: return@forEachIndexed
            val v = PersianNumberParser.interpretBare(a)
            when (l.kind) {
                Kind.FULL -> if (fullA == null || (!fullA!!.explicitUnit && a.explicitUnit)) { fullA = a; full = v }
                Kind.DEPOSIT -> if ((depA == null || (!depA!!.explicitUnit && a.explicitUnit)) && v != full) { depA = a; dep = v }
                Kind.RENT -> if (rentA == null || (!rentA!!.explicitUnit && a.explicitUnit)) { rentA = a; rentM = v }
            }
        }

        if (Regex("""اجاره\s*(?:ندارد|صفر)|بدون\s*اجاره""").containsMatchIn(text)) rentM = 0L
        if (full == null && dep != null && rentM == 0L) full = dep

        // Sanity net: with correct association this almost never fires; a monthly rent above the
        // deposit is still far more likely to be a mis-typed ad than a real offer.
        if (dep != null && rentM != null && rentM!! > dep!! && dep!! < 50_000_000) { val t = dep; dep = rentM; rentM = t }

        val negotiable = when {
            notConvertible.containsMatchIn(text) -> Tri.NO
            convertible.containsMatchIn(text) || negotiableWord.containsMatchIn(text) -> Tri.YES
            else -> Tri.UNKNOWN
        }
        val convTerms = convertible.find(text)?.let { sentenceAround(text, it.range.first) }
        val coll = collateral.find(text)
        val collAmount = coll?.let { c ->
            amounts.firstOrNull { it.start >= c.range.last && it.start - c.range.last <= 30 && !isMoneyOf(it, labels) }
                ?.let { PersianNumberParser.interpretBare(it) }
        }
        return RentTerms(dep, rentM, full, negotiable, convTerms, coll?.groupValues?.get(1), collAmount, coll?.let { sentenceAround(text, it.range.first) })
    }

    private fun dist(a: PersianNumberParser.Amount, l: LabelHit): Int =
        minOf(
            if (a.start >= l.end) a.start - l.end else Int.MAX_VALUE,
            if (l.start >= a.end) l.start - a.end else Int.MAX_VALUE,
        )

    private fun isMoneyOf(a: PersianNumberParser.Amount, labels: List<LabelHit>): Boolean =
        labels.any { l -> (a.start - l.end in 0..AFTER_WINDOW) || (l.start - a.end in 0..BEFORE_WINDOW) }

    private fun sentenceAround(text: String, idx: Int): String {
        val start = text.lastIndexOfAny(charArrayOf('.', '\n', '!', '؟'), idx).let { if (it < 0) 0 else it + 1 }
        val end = text.indexOfAny(charArrayOf('.', '\n', '!', '؟'), idx).let { if (it < 0) text.length else it }
        return text.substring(start, end).trim().take(160)
    }
}
