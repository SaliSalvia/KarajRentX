package ir.karajrent.x.crawler

import ir.karajrent.x.data.database.ScanDao
import ir.karajrent.x.data.entities.CrawlQueueEntity
import ir.karajrent.x.intelligence.PropertyFingerprint

/** Persistent, resumable crawl queue backed by Room: survives app kills. */
class CrawlQueue(private val dao: ScanDao) {
    suspend fun enqueue(urls: List<Triple<String, Int, String>>, discoveredBy: String, depth: Int, publishedHints: Map<String, String?> = emptyMap()): Int {
        val items = urls.map { (u, prio, seed) ->
            val c = PropertyFingerprint.canonicalUrl(u)
            CrawlQueueEntity(url = c, domain = PropertyFingerprint.domain(c), discoveredBy = discoveredBy, depth = depth, priority = prio, seedText = seed.take(1000),
                publishedHint = publishedHints[u])
        }
        return dao.enqueue(items).count { it != -1L }
    }
    suspend fun next(limit: Int) = dao.nextPending(limit)
    suspend fun done(id: Long) = dao.markQueue(id, "DONE")
    suspend fun failed(id: Long, final: Boolean) = dao.markQueue(id, if (final) "FAILED" else "PENDING")
    suspend fun skip(id: Long) = dao.markQueue(id, "SKIPPED")
}
