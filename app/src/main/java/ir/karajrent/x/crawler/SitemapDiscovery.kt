package ir.karajrent.x.crawler

import org.jsoup.Jsoup
import org.jsoup.parser.Parser

/** Reads robots.txt and sitemap.xml of a newly discovered domain to find more rental pages. */
object SitemapDiscovery {
    data class Robots(val disallow: List<String>, val sitemaps: List<String>)

    suspend fun robots(domain: String): Robots {
        val page = HttpCrawler.fetch("https://$domain/robots.txt") ?: return Robots(emptyList(), emptyList())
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

    fun allowed(robots: Robots, path: String) = robots.disallow.none { path.startsWith(it) }

    suspend fun rentalUrls(robots: Robots, domain: String, limit: Int = 60): List<String> {
        val maps = robots.sitemaps.ifEmpty { listOf("https://$domain/sitemap.xml") }
        val out = LinkedHashSet<String>()
        for (m in maps.take(3)) {
            val page = HttpCrawler.fetch(m) ?: continue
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
