package ir.karajrent.x.crawler

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class ParsedPage(val url: String, val canonical: String?, val title: String, val text: String, val imageUrl: String?, val doc: Document, val needsJavascript: Boolean)

object JsoupCrawler {
    fun parse(page: FetchedPage): ParsedPage {
        val doc = Jsoup.parse(page.html, page.finalUrl)
        doc.select("script, style, noscript, svg, iframe, nav, footer").remove()
        val canonical = doc.selectFirst("link[rel=canonical]")?.absUrl("href")?.takeIf { it.isNotBlank() }
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() } ?: doc.title()
        val desc = doc.selectFirst("meta[name=description], meta[property=og:description]")?.attr("content").orEmpty()
        val main = doc.selectFirst("main, article, [class*=post], [class*=detail], [class*=listing], [class*=content]") ?: doc.body()
        val text = (desc + "\n" + (main?.text() ?: "")).take(20_000)
        val image = doc.selectFirst("meta[property=og:image]")?.absUrl("content")?.takeIf { it.isNotBlank() }
        // Very little text but a JS app root -> page renders client side.
        val needsJs = text.length < 300 && doc.select("#__next, #root, #app, [data-reactroot]").isNotEmpty()
        return ParsedPage(page.finalUrl, canonical, title, text, image, doc, needsJs)
    }
}
