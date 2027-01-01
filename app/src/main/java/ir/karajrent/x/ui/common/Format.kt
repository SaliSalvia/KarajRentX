package ir.karajrent.x.ui.common

import ir.karajrent.x.data.entities.Tri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Fa {
    private val digits = "۰۱۲۳۴۵۶۷۸۹"
    fun num(s: String) = s.map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
    fun num(n: Number) = num(n.toString())

    fun toman(v: Long?): String = when {
        v == null -> "نامشخص"
        v == 0L -> "صفر"
        v >= 1_000_000_000 -> num(trim(v / 1_000_000_000.0)) + " میلیارد"
        v >= 1_000_000 -> num(trim(v / 1_000_000.0)) + " میلیون"
        else -> num(String.format(Locale.US, "%,d", v)) + " تومان"
    }
    private fun trim(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.1f", d)

    fun tri(t: Tri) = when (t) { Tri.YES -> "دارد"; Tri.NO -> "ندارد"; Tri.UNKNOWN -> "نامشخص" }

    fun ago(ts: Long): String {
        val m = (System.currentTimeMillis() - ts) / 60_000
        return when { m < 1 -> "همین حالا"; m < 60 -> num(m) + " دقیقه پیش"; m < 1440 -> num(m / 60) + " ساعت پیش"; else -> num(m / 1440) + " روز پیش" }
    }
    fun time(ts: Long) = num(SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(ts)))
}
