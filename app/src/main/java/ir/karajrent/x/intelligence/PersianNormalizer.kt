package ir.karajrent.x.intelligence

object PersianNormalizer {
    private val digitMap: Map<Char, Char> = buildMap {
        "۰۱۲۳۴۵۶۷۸۹".forEachIndexed { i, c -> put(c, '0' + i) }
        "٠١٢٣٤٥٦٧٨٩".forEachIndexed { i, c -> put(c, '0' + i) }
    }

    /** Unify Arabic/Persian letters and digits, ZWNJ and whitespace so regexes work on any source. */
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(when (ch) {
                in digitMap -> digitMap.getValue(ch)
                'ي', 'ى' -> 'ی'
                'ك' -> 'ک'
                'ة' -> 'ه'
                'أ', 'إ', 'ٱ' -> 'ا'
                'ؤ' -> 'و'
                '٬', '،' -> ','
                '٫' -> '.'
                '\u200c', '\u200f', '\u200e', '\u00a0' -> ' '
                else -> ch
            })
        }
        return sb.toString()
            .replace(Regex("[\u064B-\u0652\u0670]"), "")  // harakat
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /** Lowercase, punctuation-free form for similarity and fingerprints. */
    fun canonicalText(input: String): String = normalize(input).lowercase()
        .replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun persianRatio(text: String): Double {
        val letters = text.count { it.isLetter() }
        if (letters == 0) return 0.0
        return text.count { it in '\u0600'..'\u06FF' }.toDouble() / letters
    }
}
