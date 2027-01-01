package ir.karajrent.x.crawler

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class ParsedPage(val url: String, val canonical: String?, val title: String, val text: String, val imageUrl: String?, val doc: Document, val needsJavascript: Boolean,
                      /** Machine-readable publish dates found on the page (meta tags, JSON-LD, <time>), most trusted first. */
                      val publishedHints: List<String> = emptyList())

object JsoupCrawler {
    fun parse(page: FetchedPage): ParsedPage {
        val doc = Jsoup.parse(page.html, page.finalUrl)
        val hints = dateHints(doc)
        doc.select("script, style, noscript, svg, iframe, nav, footer").remove()
        val canonical = doc.selectFirst("link[rel=canonical]")?.absUrl("href")?.takeIf { it.isNotBlank() }
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() } ?: doc.title()
        val desc = doc.selectFirst("meta[name=description], meta[property=og:description]")?.attr("content").orEmpty()
        val main = doc.selectFirst("main, article, [class*=post], [class*=detail], [class*=listing], [class*=content]") ?: doc.body()
        val text = (desc + "\n" + (main?.text() ?: "")).take(20_000)
        val image = doc.selectFirst("meta[property=og:image]")?.absUrl("content")?.takeIf { it.isNotBlank() }
        // Very little text but a JS app root -> page renders client side.
        val needsJs = text.length < 300 && doc.select("#__next, #root, #app, [data-reactroot]").isNotEmpty()
        return ParsedPage(page.finalUrl, canonical, title, text, image, doc, needsJs, hints)
    }

    private val ldDate = Regex("\"(datePublished|dateCreated|uploadDate|validFrom|dateModified)\"\\s*:\\s*\"([^\"]{6,40})\"")

    fun dateHints(doc: Document): List<String> {
        val out = ArrayList<String>()
        listOf("meta[property=article:published_time]", "meta[name=article:published_time]", "meta[itemprop=datePublished]", "meta[name=date]",
            "meta[name=pubdate]", "meta[property=og:published_time]", "meta[name=publish-date]", "meta[property=article:modified_time]", "meta[property=og:updated_time]")
            .forEach { sel -> doc.select(sel).forEach { it.attr("content").takeIf { c -> c.isNotBlank() }?.let(out::add) } }
        doc.select("script[type=application/ld+json]").forEach { s ->
            ldDate.findAll(s.data()).sortedBy { if (it.groupValues[1] == "dateModified") 1 else 0 }.forEach { out += it.groupValues[2] }
        }
        doc.select("time[datetime]").take(3).forEach { it.attr("datetime").takeIf { c -> c.isNotBlank() }?.let(out::add) }
        return out.distinct()
    }
}
