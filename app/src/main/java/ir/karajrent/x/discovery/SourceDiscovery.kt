package ir.karajrent.x.discovery

import ir.karajrent.x.intelligence.ListingClassifier
import ir.karajrent.x.intelligence.PersianNormalizer
import ir.karajrent.x.intelligence.PropertyFingerprint
import org.jsoup.nodes.Document

/** Decides which discovered URLs look like listing pages and which links on a page deserve crawling. */
object SourceDiscovery {
    private val blockedDomains = setOf("youtube.com", "instagram.com", "facebook.com", "twitter.com", "x.com", "t.me", "aparat.com", "wikipedia.org", "google.com", "bing.com", "pinterest.com", "linkedin.com")
    private val listingPathHints = listOf("/v/", "/ad/", "/ads/", "/listing", "/property", "/estate", "/agahi", "/rent", "/ejare", "/rahn", "/melk", "/file", "/p/", "/detail")
    private val rentWords = listOf("اجاره", "رهن", "ودیعه", "پول پیش", "کرایه")

    fun isBlocked(url: String) = PropertyFingerprint.domain(url).let { d -> blockedDomains.any { d == it || d.endsWith(".$it") } }

    /**
     * A search hit is worth fetching only if it is not clearly news / a guide / a sale ad / another city / a shop.
     * A snippet is short, so missing price or missing "کرج" alone is not a reason to drop it.
     */
    fun looksLikeListing(url: String, title: String, snippet: String): Boolean {
        val t = PersianNormalizer.normalize("$title $snippet")
        if (!(rentWords.any { it in t } || listingPathHints.any { it in url.lowercase() })) return false
        val v = ListingClassifier.classify(url, title, snippet)
        return v.kind != ListingClassifier.Kind.REJECT || v.reason in weakReasons
    }
    private val weakReasons = setOf("no price", "no rent intent", "not karaj")

    fun priority(url: String, title: String, snippet: String): Int {
        var p = 0
        val t = PersianNormalizer.normalize("$title $snippet")
        if ("کرج" in t) p += 3
        if (DistrictDictionary.detect(t) != null) p += 2
        if (rentWords.any { it in t }) p += 3
        if (PropertyFingerprint.sourceListingId(url) != null) p += 2
        return p
    }

    /** Links on a listing-index page that point to individual ads or to next pages on the same site. */
    fun extractCandidateLinks(doc: Document, pageUrl: String, limit: Int = 40): List<String> {
        val host = PropertyFingerprint.domain(pageUrl)
        return doc.select("a[href]").asSequence()
            .map { it.absUrl("href") to it.text() }
            .filter { (u, _) -> u.startsWith("http") && PropertyFingerprint.domain(u) == host }
            .filter { (u, text) -> !Regex("""(?i)/(?:blog|mag|news|article|tag|category|buy|sale|forosh|kharid)(?:/|-|$)""").containsMatchIn(u) &&
                !Regex("""فروش|خرید|مقاله|اخبار|وبلاگ""").containsMatchIn(PersianNormalizer.normalize(text)) }
            .filter { (u, text) ->
                val lu = u.lowercase()
                listingPathHints.any { it in lu } || PropertyFingerprint.sourceListingId(u) != null ||
                    rentWords.any { it in text } || Regex("""[?&]page=\d|/page/\d""").containsMatchIn(lu)
            }
            .map { PropertyFingerprint.canonicalUrl(it.first) }
            .filter { it != PropertyFingerprint.canonicalUrl(pageUrl) }
            .distinct().take(limit).toList()
    }
}
