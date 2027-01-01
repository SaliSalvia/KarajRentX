package ir.karajrent.x.intelligence

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Works out when an ad was posted, from (in order of trust): structured hints (provider date, page meta / JSON-LD),
 * then Persian relative phrases on the page ("۳ روز پیش در کرج"), then Solar Hijri dates ("۴ دی ۱۴۰۵", "1405/10/04").
 * Returns epoch millis, or null when nothing credible is found.
 */
object PostedDateParser {
    private val zone: ZoneId = ZoneId.of("Asia/Tehran")
    private const val DAY = 86_400_000L

    private val faMonths = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
    private val enMonths = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val words = mapOf("یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5, "شش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10, "a" to 1, "an" to 1, "one" to 1)

    /** Best date from all signals; hints are tried first, then the page text. */
    fun resolve(hints: List<String?>, text: String, now: Long = System.currentTimeMillis()): Long? {
        hints.filterNotNull().filter { it.isNotBlank() }.forEach { h -> parseHint(h, now)?.let { return it } }
        return fromText(text, now)
    }

    /** A single structured value: ISO, RFC, "Dec 20, 2026", "3 days ago", "۲ روز پیش", Jalali … */
    fun parseHint(raw: String, now: Long = System.currentTimeMillis()): Long? {
        val s = PersianNormalizer.normalize(raw).trim()
        if (s.isEmpty()) return null
        iso(s)?.let { return sane(it, now) }
        relative(s, now)?.let { return it }
        english(s)?.let { return sane(it, now) }
        jalali(s, now)?.let { return it }
        return null
    }

    fun fromText(raw: String, now: Long = System.currentTimeMillis()): Long? {
        val t = PersianNormalizer.normalize(raw).take(6000)
        relative(t, now)?.let { return it }
        return jalali(t, now)
    }

    private fun sane(ts: Long, now: Long): Long? = ts.takeIf { it in (now - 3 * 365 * DAY)..(now + DAY) }

    private fun iso(s: String): Long? {
        val m = Regex("""\b(20\d{2})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2}))?(?:\.\d+)?(Z|[+-]\d{2}:?\d{2})?)?""").find(s) ?: return null
        return runCatching {
            val full = m.value.replace(' ', 'T')
            when {
                m.groupValues[7].isNotEmpty() -> OffsetDateTime.parse(full.let { v -> if (Regex("""[+-]\d{4}$""").containsMatchIn(v)) v.dropLast(2) + ":" + v.takeLast(2) else v }).toInstant().toEpochMilli()
                m.groupValues[4].isNotEmpty() -> java.time.LocalDateTime.parse(if (m.groupValues[6].isEmpty()) "$full:00" else full).atZone(zone).toInstant().toEpochMilli()
                else -> LocalDate.parse(m.value.take(10)).atStartOfDay(zone).toInstant().toEpochMilli()
            }
        }.getOrNull() ?: runCatching { ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
    }

    private fun english(s: String): Long? {
        val l = s.lowercase(Locale.US)
        Regex("""\b(${enMonths.joinToString("|")})[a-z]*\.?\s+(\d{1,2}),?\s+(20\d{2})""").find(l)?.let {
            return date(it.groupValues[3].toInt(), enMonths.indexOf(it.groupValues[1]) + 1, it.groupValues[2].toInt())
        }
        Regex("""\b(\d{1,2})\s+(${enMonths.joinToString("|")})[a-z]*\.?,?\s+(20\d{2})""").find(l)?.let {
            return date(it.groupValues[3].toInt(), enMonths.indexOf(it.groupValues[2]) + 1, it.groupValues[1].toInt())
        }
        return null
    }

    /** "۳ روز پیش", "دقایقی پیش", "دیروز", "2 weeks ago", "هفته گذشته" … */
    private fun relative(t: String, now: Long): Long? {
        if (Regex("""لحظاتی\s*(?:پیش|قبل)|دقایقی\s*(?:پیش|قبل)|همین\s*الان|\bjust now\b""").containsMatchIn(t)) return now
        Regex("""ساعاتی\s*(?:پیش|قبل)""").find(t)?.let { return now - 3 * 3_600_000L }
        Regex("""(?<![\p{L}\d])(\d{1,3}|یک|دو|سه|چهار|پنج|شش|هفت|هشت|نه|ده)\s*(دقیقه|ساعت|روز|هفته|ماه|سال)\s*(?:پیش|قبل)""").find(t)?.let {
            val n = it.groupValues[1].let { v -> words[v] ?: v.toIntOrNull() } ?: return@let
            return now - n * unit(it.groupValues[2])
        }
        Regex("""(?i)\b(\d{1,3}|an?|one)\s*(minute|min|hour|hr|day|week|month|year)s?\s*ago\b""").find(t)?.let {
            val n = it.groupValues[1].lowercase().let { v -> words[v] ?: v.toIntOrNull() } ?: return@let
            return now - n * unit(it.groupValues[2].lowercase())
        }
        if (Regex("""(?:^|\s)(?:امروز|today)(?:\s|$|،|,)""").containsMatchIn(t) && Regex("""آگهی|منتشر|ثبت|بروز|به\s*روز""").containsMatchIn(t)) return now
        if (Regex("""(?:^|\s)پریروز""").containsMatchIn(t)) return now - 2 * DAY
        if (Regex("""(?:^|\s)(?:دیروز|yesterday)""").containsMatchIn(t)) return now - DAY
        if (Regex("""هفته\s*(?:پیش|گذشته|قبل)""").containsMatchIn(t)) return now - 7 * DAY
        if (Regex("""ماه\s*(?:پیش|گذشته|قبل)""").containsMatchIn(t)) return now - 30 * DAY
        return null
    }

    private fun unit(u: String): Long = when (u) {
        "دقیقه", "minute", "min" -> 60_000L
        "ساعت", "hour", "hr" -> 3_600_000L
        "روز", "day" -> DAY
        "هفته", "week" -> 7 * DAY
        "ماه", "month" -> 30 * DAY
        else -> 365 * DAY
    }

    /** Latest Solar Hijri date in the text that is not in the future (ads often mention a future move-in date). */
    private fun jalali(t: String, now: Long): Long? {
        val found = ArrayList<Long>()
        Regex("""\b(1[34]\d{2})[/\-.](\d{1,2})[/\-.](\d{1,2})\b""").findAll(t).forEach {
            jalaliToEpoch(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt())?.let(found::add)
        }
        Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](1[34]\d{2})\b""").findAll(t).forEach {
            jalaliToEpoch(it.groupValues[3].toInt(), it.groupValues[2].toInt(), it.groupValues[1].toInt())?.let(found::add)
        }
        Regex("""(\d{1,2})\s*(${faMonths.joinToString("|")})\s*(?:ماه\s*)?(1[34]\d{2})""").findAll(t).forEach {
            jalaliToEpoch(it.groupValues[3].toInt(), faMonths.indexOf(it.groupValues[2]) + 1, it.groupValues[1].toInt())?.let(found::add)
        }
        return found.filter { it in (now - 3 * 365 * DAY)..(now + DAY) }.maxOrNull()
    }

    private fun date(y: Int, m: Int, d: Int): Long? = runCatching { LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull()

    fun jalaliToEpoch(jy: Int, jm: Int, jd: Int): Long? {
        if (jm !in 1..12 || jd !in 1..31 || jy !in 1300..1500) return null
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        return date(gy, gm, gd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy2 = jy + 1595
        var days = -355668 + 365 * jy2 + (jy2 / 33) * 8 + ((jy2 % 33) + 3) / 4 + jd + if (jm < 7) (jm - 1) * 31 else (jm - 7) * 30 + 186
        var gy = 400 * (days / 146097); days %= 146097
        if (days > 36524) { days--; gy += 100 * (days / 36524); days %= 36524; if (days >= 365) days++ }
        gy += 4 * (days / 1461); days %= 1461
        if (days > 365) { gy += (days - 1) / 365; days = (days - 1) % 365 }
        var gd = days + 1
        val leap = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0
        val sal = intArrayOf(0, 31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > sal[gm]) { gd -= sal[gm]; gm++ }
        return Triple(gy, gm, gd)
    }

    fun ageDays(postedAt: Long, now: Long = System.currentTimeMillis()): Long = (now - postedAt) / DAY

}
