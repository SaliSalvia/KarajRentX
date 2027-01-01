package ir.karajrent.x.intelligence

/**
 * Parses Persian/Latin price expressions into Toman.
 * "۲۰۰ میلیون", "1.5 میلیارد", "۲۰۰م", "۲۰۰,۰۰۰,۰۰۰ تومان", "۲ میلیارد و ۵۰۰ میلیون", "دویست میلیون", "۵۰۰۰۰۰۰۰۰ ریال".
 */
object PersianNumberParser {
    private val words = mapOf(
        "صفر" to 0L, "یک" to 1L, "یه" to 1L, "دو" to 2L, "سه" to 3L, "چهار" to 4L, "پنج" to 5L, "شش" to 6L, "شیش" to 6L, "هفت" to 7L, "هشت" to 8L, "نه" to 9L,
        "ده" to 10L, "یازده" to 11L, "دوازده" to 12L, "سیزده" to 13L, "چهارده" to 14L, "پانزده" to 15L, "پونزده" to 15L, "شانزده" to 16L, "هفده" to 17L, "هجده" to 18L, "نوزده" to 19L,
        "بیست" to 20L, "سی" to 30L, "چهل" to 40L, "پنجاه" to 50L, "شصت" to 60L, "هفتاد" to 70L, "هشتاد" to 80L, "نود" to 90L,
        "صد" to 100L, "یکصد" to 100L, "دویست" to 200L, "سیصد" to 300L, "چهارصد" to 400L, "پانصد" to 500L, "ششصد" to 600L, "هفتصد" to 700L, "هشتصد" to 800L, "نهصد" to 900L,
    )
    private val scales = mapOf("هزار" to 1_000L, "میلیون" to 1_000_000L, "ملیون" to 1_000_000L, "م" to 1_000_000L, "میلیارد" to 1_000_000_000L, "ملیارد" to 1_000_000_000L)

    private val numberToken = """\d{1,3}(?:,\d{3})+(?:\.\d+)?|\d+(?:\.\d+)?"""
    private val wordToken = "(?<![\\p{L}])(?:" + words.keys.sortedByDescending { it.length }.joinToString("|") + ")(?![\\p{L}])"
    private val scaleToken = """میلیارد|ملیارد|میلیون|ملیون|هزار|م(?![\\p{L}])"""
    /** One amount = sequence of (number|words)+scale chunks joined by "و", optionally followed by a currency. */
    val amountRegex = Regex(
        """((?:(?:$numberToken|(?:(?:$wordToken)(?:\s*و\s*(?:$wordToken))*))\s*(?:$scaleToken)?(?:\s*و\s*)?)+)\s*(تومان|تومن|ت(?![\\p{L}])|ریال)?"""
    )

    data class Amount(val toman: Long, val start: Int, val end: Int, val explicitUnit: Boolean)

    /** A number directly followed by a measure word is a property feature or a date, never money:
     *  «اجاره آپارتمان ۸۵ متری» must not produce an 85M amount that hijacks the rent label. */
    private val measureWord = Regex("""^\s*(?:متری?|خوابه?|طبقه|ساله?|روز|هفته|ماه(?!\p{L})|دقیقه|ساعت|نفر)(?!\p{L})""")

    fun parseAll(text: String): List<Amount> {
        val t = PersianNormalizer.normalize(text)
        return amountRegex.findAll(t).mapNotNull { m ->
            val g1 = m.groups[1] ?: return@mapNotNull null
            if (measureWord.containsMatchIn(t.substring(g1.range.last + 1))) return@mapNotNull null
            val raw = g1.value.trim().removeSuffix("و").trim()
            if (raw.isEmpty()) return@mapNotNull null
            var value = parseExpression(raw) ?: return@mapNotNull null
            val currency = m.groupValues[2]
            val hasScale = Regex(scaleToken).containsMatchIn(raw)
            if (currency == "ریال") value /= 10
            if (value <= 0) return@mapNotNull null
            // Span = the numeric expression only. Both the overall match (whitespace before the
            // currency group) and group 1 itself (the \s* before an absent scale) may swallow a
            // trailing space, which would fake a zero gap to the next label and hijack the amount
            // ("ودیعه ۲۵۰ میلیون اجاره ۶۰" / "رهن ۱۵۰ اجاره ۷" -> values swapped).
            var end = g1.range.last + 1
            while (end > g1.range.first && t[end - 1].isWhitespace()) end--
            Amount(value, g1.range.first, end, hasScale || currency.isNotEmpty())
        }.toList()
    }

    /** "۲ میلیارد و ۵۰۰ میلیون" -> 2_500_000_000 */
    fun parseExpression(expr: String): Long? {
        val parts = expr.split(Regex("\\s+و\\s+|\\s+")).filter { it.isNotBlank() && it != "و" }
        var total = 0.0; var current = 0.0; var any = false
        for (p in parts) {
            val cleaned = p.replace(",", "")
            val num = cleaned.toDoubleOrNull() ?: words[p]?.toDouble()
            val scale = scales[p]
            when {
                num != null -> { current += num; any = true }
                scale != null -> { total += (if (current == 0.0) 1.0 else current) * scale; current = 0.0; any = true }
                else -> {
                    // attached form like "200م"
                    val m = Regex("""^(\d+(?:\.\d+)?)(م|میلیون|میلیارد)$""").find(cleaned) ?: return null
                    total += m.groupValues[1].toDouble() * (scales[m.groupValues[2]] ?: 1L); any = true
                }
            }
        }
        if (!any) return null
        return (total + current).toLong()
    }

    /**
     * Rental ads often write bare numbers ("ودیعه ۲۰۰ اجاره ۸") meaning millions.
     * Values under 10,000 without a unit are interpreted as millions of Toman.
     */
    fun interpretBare(a: Amount): Long = if (!a.explicitUnit && a.toman < 10_000) a.toman * 1_000_000 else a.toman

    fun parseInt(text: String): Int? = words[text]?.toInt() ?: PersianNormalizer.normalize(text).toIntOrNull()
}
