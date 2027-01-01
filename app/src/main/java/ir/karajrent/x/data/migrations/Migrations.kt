package ir.karajrent.x.data.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Explicit migrations only: user data is never wiped by a destructive fallback. */
object Migrations {
    /** v2: ad publish date, engine-reported date on queued URLs, and removal of the six retired providers. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE listings ADD COLUMN postedAt INTEGER")
            db.execSQL("ALTER TABLE crawl_queue ADD COLUMN publishedHint TEXT")
            val removed = "('exa','jina','brave','brightdata','langsearch','serphouse')"
            db.execSQL("DELETE FROM providers WHERE providerId IN $removed")
            db.execSQL("DELETE FROM provider_usage WHERE providerId IN $removed")
            db.execSQL("DELETE FROM benchmark_results WHERE providerId IN $removed")
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}
