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

/** Separates deposit, monthly rent, full mortgage, convertibility and collateral, keeping unknowns unknown. */
object RentParser {
    private val fullMortgage = Regex("""رهن\s*(?:کامل|کلی|کل|فقط)|فقط\s*رهن|رهن\s*بدون\s*اجاره""")
    private val deposit = Regex("""ودیعه|پول\s*پیش|پیش\s*پرداخت|(?<!اجاره\s)رهن(?!\s*(?:کامل|کلی|کل|فقط))|ودیع""")
    private val rent = Regex("""اجاره(?:\s*بها)?(?:\s*ماهانه|\s*ماهیانه)?|کرایه|ماهانه|ماهیانه|اجاره\s*ماهیانه""")
    private val convertible = Regex("""قابل\s*(?:تبدیل|جابجایی|جابه\s*جایی)|تبدیل\s*(?:می\s*شود|میشه|دارد|هست)|تبدیل\s*رهن""")
    private val negotiableWord = Regex("""توافقی|قابل\s*مذاکره|شرایطی""")
    private val notConvertible = Regex("""غیر\s*قابل\s*تبدیل|تبدیل\s*(?:نمی\s*شود|نمیشه|ندارد)""")
    private val collateral = Regex("""(سفته|چک\s*(?:ضمانت)?|وثیقه|ضامن|ضمانت\s*نامه|سند\s*(?:ملکی)?)""")

    fun parse(rawText: String): RentTerms {
        val text = PersianNormalizer.normalize(rawText)
        val amounts = PersianNumberParser.parseAll(text)
        // Amount written right before a label ("۳۰۰ میلیون رهن") belongs to that label and is not available to the previous label.
        val labelStarts = (fullMortgage.findAll(text) + deposit.findAll(text) + rent.findAll(text)).map { it.range.first }.toList()
        val claimedBefore = amounts.filter { a -> labelStarts.any { it - a.end in 0..3 } }.toSet()
        fun amountAfter(labelEnd: Int, window: Int = 45): PersianNumberParser.Amount? =
            amounts.firstOrNull { it.start >= labelEnd && it.start - labelEnd <= window && it !in claimedBefore }
        fun amountBefore(labelStart: Int): PersianNumberParser.Amount? = amounts.lastOrNull { labelStart - it.end in 0..3 }
        fun forLabel(m: MatchResult) = amountBefore(m.range.first) ?: amountAfter(m.range.last + 1)

        var full: Long? = null; var dep: Long? = null; var rentM: Long? = null
        fullMortgage.findAll(text).forEach { m -> if (full == null) forLabel(m)?.let { full = PersianNumberParser.interpretBare(it) } }
        deposit.findAll(text).forEach { m -> if (dep == null) forLabel(m)?.let { a -> val v = PersianNumberParser.interpretBare(a); if (v != full) dep = v } }
        rent.findAll(text).forEach { m -> if (rentM == null) forLabel(m)?.let { rentM = PersianNumberParser.interpretBare(it) } }

        if (Regex("""اجاره\s*(?:ندارد|صفر)|بدون\s*اجاره""").containsMatchIn(text)) rentM = 0L
        if (full == null && dep != null && rentM == 0L) full = dep

        // Sanity: monthly rent above deposit with explicit "رهن" is likely swapped.
        if (dep != null && rentM != null && rentM!! > dep!! && dep!! < 50_000_000) { val t = dep; dep = rentM; rentM = t }

        val negotiable = when {
            notConvertible.containsMatchIn(text) -> Tri.NO
            convertible.containsMatchIn(text) || negotiableWord.containsMatchIn(text) -> Tri.YES
            else -> Tri.UNKNOWN
        }
        val convTerms = convertible.find(text)?.let { sentenceAround(text, it.range.first) }
        val coll = collateral.find(text)
        val collAmount = coll?.let { c -> amountAfter(c.range.last + 1, 30)?.let { PersianNumberParser.interpretBare(it) } }
        return RentTerms(dep, rentM, full, negotiable, convTerms, coll?.groupValues?.get(1), collAmount, coll?.let { sentenceAround(text, it.range.first) })
    }

    private fun sentenceAround(text: String, idx: Int): String {
        val start = text.lastIndexOfAny(charArrayOf('.', '\n', '!', '؟'), idx).let { if (it < 0) 0 else it + 1 }
        val end = text.indexOfAny(charArrayOf('.', '\n', '!', '؟'), idx).let { if (it < 0) text.length else it }
        return text.substring(start, end).trim().take(160)
    }
}
