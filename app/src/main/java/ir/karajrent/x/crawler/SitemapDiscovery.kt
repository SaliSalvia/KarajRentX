package ir.karajrent.x.crawler

import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/** Reads robots.txt and sitemap.xml of a newly discovered domain to find more rental pages. */
object SitemapDiscovery {
    data class Robots(val disallow: List<String>, val sitemaps: List<String>)

    suspend fun robots(domain: String): Robots {
        val page = HttpCrawler.fetchText("https://$domain/robots.txt") ?: return Robots(emptyList(), emptyList())
        var applies = false
        val dis = mutableListOf<String>(); val maps = mutableListOf<String>()
        page.html.lines().map { it.trim() }.forEach { line ->
            val (k, v) = line.split(":", limit = 2).let { (it.getOrNull(0) ?: "").lowercase().trim() to (it.getOrNull(1) ?: "").trim() }
            when (k) {
                "user-agent" -> applies = v == "*" || v.contains("karajrent", true)
                "disallow" -> if (applies && v.isNotEmpty()) dis += v
                "sitemap" -> maps += v
            }
        }
        return Robots(dis, maps)
    }

    /**
     * Google robots.txt matching: `*` matches any sequence, a trailing `$` anchors the end,
     * otherwise the rule matches the beginning of the path (e.g. "/admin" also blocks "/administrator").
     */
    fun allowed(robots: Robots, path: String): Boolean = robots.disallow.none { matchesRule(it, path) }

    internal fun matchesRule(rule: String, path: String): Boolean {
        val anchored = rule.endsWith("$")
        val body = if (anchored) rule.dropLast(1) else rule
        if (body.isEmpty()) return false
        // Build the pattern ourselves (Regex.escape may quote the whole string): '*' -> ".*",
        // everything that is not a safe literal char is backslash-escaped.
        val sb = StringBuilder()
        for (c in body) when {
            c == '*' -> sb.append(".*")
            c.isLetterOrDigit() || c == '/' || c == '-' || c == '_' -> sb.append(c)
            else -> sb.append('\\').append(c)
        }
        val regex = if (anchored) Regex("^${sb}$") else Regex("^${sb}")
        return regex.containsMatchIn(path)
    }

    suspend fun rentalUrls(robots: Robots, domain: String, limit: Int = 60): List<String> {
        val maps = robots.sitemaps.ifEmpty { listOf("https://$domain/sitemap.xml") }
        val out = LinkedHashSet<String>()
        for (m in maps.take(3)) {
            val page = HttpCrawler.fetchText(m) ?: continue
            val doc = Jsoup.parse(page.html, "", Parser.xmlParser())
            doc.select("loc").map { it.text() }.forEach { loc ->
                val l = loc.lowercase()
                if (listOf("rent", "ejare", "ejareh", "rahn", "اجاره", "karaj", "کرج").any { it in l }) out += loc
            }
            if (out.size >= limit) break
        }
        return out.take(limit)
    }
}
