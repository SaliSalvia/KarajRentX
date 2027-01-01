package ir.karajrent.x.intelligence

import ir.karajrent.x.data.entities.Tri

data class PropertyFeatures(
    val propertyType: String? = null,
    val areaM2: Int? = null,
    val bedrooms: Int? = null,
    val floor: Int? = null,
    val totalFloors: Int? = null,
    val buildYear: Int? = null,
    val parking: Tri = Tri.UNKNOWN,
    val elevator: Tri = Tri.UNKNOWN,
    val storage: Tri = Tri.UNKNOWN,
    val terrace: Tri = Tri.UNKNOWN,
    val heating: String? = null,
    val cooling: String? = null,
    val renovated: Tri = Tri.UNKNOWN,
)

object PropertyFeatureParser {
    /** Current Solar Hijri year (approximate, for "X سال ساخت" → build year). */
    fun currentShamsiYear(): Int {
        val c = java.util.Calendar.getInstance()
        val y = c.get(java.util.Calendar.YEAR); val dayOfYear = c.get(java.util.Calendar.DAY_OF_YEAR)
        return if (dayOfYear >= 80) y - 621 else y - 622
    }

    private val ordinal = mapOf("همکف" to 0, "اول" to 1, "دوم" to 2, "سوم" to 3, "چهارم" to 4, "پنجم" to 5, "ششم" to 6, "هفتم" to 7, "هشتم" to 8, "نهم" to 9, "دهم" to 10, "زیرزمین" to -1)
    private val small = mapOf("یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5, "تک" to 1)

    private fun tri(text: String, yes: Regex, no: Regex): Tri = when {
        no.containsMatchIn(text) -> Tri.NO
        yes.containsMatchIn(text) -> Tri.YES
        else -> Tri.UNKNOWN
    }

    fun parse(raw: String): PropertyFeatures {
        val t = PersianNormalizer.normalize(raw)
        val type = when {
            Regex("""ویلایی|ویلا\b|حیاط\s*دار""").containsMatchIn(t) -> "ویلایی"
            Regex("""سوئیت|سوییت""").containsMatchIn(t) -> "سوئیت"
            Regex("""کلنگی""").containsMatchIn(t) -> "کلنگی"
            Regex("""آپارتمان|واحد|برج""").containsMatchIn(t) -> "آپارتمان"
            Regex("""خانه|منزل""").containsMatchIn(t) -> "خانه"
            Regex("""مغازه|تجاری|دفتر|اداری""").containsMatchIn(t) -> "تجاری/اداری"
            else -> null
        }
        val area = Regex("""(\d{2,4})\s*(?:متر|متری|مترمربع|m2|m²|متر\s*مربع)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""متراژ\s*[:：]?\s*(\d{2,4})""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val bedrooms = when {
            Regex("""بدون\s*(?:اتاق\s*)?خواب|استودیو""").containsMatchIn(t) -> 0
            else -> Regex("""(\d|یک|دو|سه|چهار|پنج|تک)\s*(?:اتاق\s*)?خوابه?""").find(t)?.groupValues?.get(1)?.let { small[it] ?: it.toIntOrNull() }
                ?: Regex("""(?:اتاق|خواب)\s*[:：]?\s*(\d)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        }
        val floor = Regex("""طبقه\s*(\d{1,2}|همکف|اول|دوم|سوم|چهارم|پنجم|ششم|هفتم|هشتم|نهم|دهم|زیرزمین)""").find(t)?.groupValues?.get(1)?.let { ordinal[it] ?: it.toIntOrNull() }
            ?: if (Regex("""همکف""").containsMatchIn(t)) 0 else null
        val totalFloors = Regex("""(\d{1,2})\s*طبقه(?!\s*(?:\d|اول|دوم|سوم|همکف))""").find(t)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""از\s*(\d{1,2})\s*طبقه""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val now = currentShamsiYear()
        val year = Regex("""(?:سال\s*ساخت|ساخت\s*سال|ساخت)\s*[:：]?\s*(1[34]\d{2}|\d{2})\b""").find(t)?.groupValues?.get(1)?.toIntOrNull()?.let { if (it < 100) 1300 + it else it }
            ?: Regex("""(\d{1,2})\s*سال\s*(?:ساخت|سن\s*بنا)""").find(t)?.groupValues?.get(1)?.toIntOrNull()?.let { now - it }
            ?: Regex("""سن\s*بنا\s*[:：]?\s*(\d{1,2})""").find(t)?.groupValues?.get(1)?.toIntOrNull()?.let { now - it }
            ?: if (Regex("""نوساز|کلید\s*نخورده|صفر\s*کیلومتر""").containsMatchIn(t)) now else null

        val heating = listOf("گرمایش از کف", "پکیج", "شوفاژ", "موتورخانه", "بخاری", "فن کویل", "داکت اسپلیت")
            .filter { t.contains(it) }.joinToString("، ").ifEmpty { null }
        val cooling = listOf("داکت اسپلیت", "اسپلیت", "کولر گازی", "کولر آبی", "چیلر", "فن کویل")
            .filter { t.contains(it) }.distinct().joinToString("، ").ifEmpty { null }

        return PropertyFeatures(
            propertyType = type, areaM2 = area?.takeIf { it in 15..5000 }, bedrooms = bedrooms?.takeIf { it in 0..10 },
            floor = floor, totalFloors = totalFloors?.takeIf { it in 1..60 }, buildYear = year?.takeIf { it in 1300..now + 1 },
            parking = tri(t, Regex("""پارکینگ"""), Regex("""(?:بدون|فاقد)\s*پارکینگ|پارکینگ\s*(?:ندارد|نداره|ندارد)""")),
            elevator = tri(t, Regex("""آسانسور"""), Regex("""(?:بدون|فاقد)\s*آسانسور|آسانسور\s*(?:ندارد|نداره)""")),
            storage = tri(t, Regex("""انباری"""), Regex("""(?:بدون|فاقد)\s*انباری|انباری\s*(?:ندارد|نداره)""")),
            terrace = tri(t, Regex("""تراس|بالکن|روف\s*گاردن"""), Regex("""(?:بدون|فاقد)\s*(?:تراس|بالکن)|(?:تراس|بالکن)\s*(?:ندارد|نداره)""")),
            heating = heating, cooling = cooling,
            renovated = tri(t, Regex("""بازسازی\s*(?:شده|کامل)|نوسازی\s*شده|تازه\s*ساز|نوساز"""), Regex("""نیاز\s*به\s*بازسازی|بازسازی\s*نشده""")),
        )
    }
}
