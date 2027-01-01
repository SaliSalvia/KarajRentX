package ir.karajrent.x.intelligence

import java.net.URI

object PropertyFingerprint {
    private fun bucket(v: Long?, step: Long): String = v?.let { (it / step).toString() } ?: "?"

    /** Coarse key to find candidate duplicates fast. Two ads with the same key are only candidates, never auto-merged on this alone. */
    fun of(district: String?, type: String?, area: Int?, bedrooms: Int?, deposit: Long?, rent: Long?): String =
        listOf(district ?: "?", type ?: "?", area?.let { (it / 5).toString() } ?: "?", bedrooms?.toString() ?: "?",
            bucket(deposit, 10_000_000), bucket(rent, 1_000_000)).joinToString("|")

    private val trackingParams = setOf("utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "fbclid", "gclid", "ref", "source", "from")

    fun canonicalUrl(url: String): String = runCatching {
        val u = URI(url.trim())
        val host = (u.host ?: return url).lowercase().removePrefix("www.").removePrefix("m.")
        val path = (u.rawPath ?: "").trimEnd('/').ifEmpty { "/" }
        val query = u.rawQuery?.split("&")?.filter { it.substringBefore("=").lowercase() !in trackingParams }?.sorted()?.joinToString("&")
        "https://$host$path" + if (query.isNullOrEmpty()) "" else "?$query"
    }.getOrDefault(url)

    fun domain(url: String): String = runCatching { URI(url).host.lowercase().removePrefix("www.").removePrefix("m.") }.getOrDefault("")

    /** Stable ad identifier from known URL shapes (divar token, sheypoor id, numeric ids, …). */
    fun sourceListingId(url: String): String? {
        val d = domain(url)
        val path = runCatching { URI(url).path }.getOrNull() ?: return null
        Regex("""/v/(?:[^/]+/)?([A-Za-z0-9_-]{6,})$""").find(path)?.let { return "$d:${it.groupValues[1]}" }
        Regex("""(\d{5,})(?:\.html?)?$""").find(path)?.let { return "$d:${it.groupValues[1]}" }
        Regex("""/(?:ad|ads|listing|property|estate|agahi|p)/([A-Za-z0-9_-]{5,})""").find(path)?.let { return "$d:${it.groupValues[1]}" }
        return null
    }
}
