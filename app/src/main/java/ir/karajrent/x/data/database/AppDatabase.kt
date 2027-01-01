package ir.karajrent.x.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import ir.karajrent.x.data.entities.*
import ir.karajrent.x.data.migrations.Migrations

class Converters {
    @TypeConverter fun triToString(t: Tri): String = t.name
    @TypeConverter fun stringToTri(s: String): Tri = runCatching { Tri.valueOf(s) }.getOrDefault(Tri.UNKNOWN)
}

@Database(
    entities = [ProviderStateEntity::class, ProviderUsageEntity::class, ScanRunEntity::class, RawResultEntity::class,
        CrawlQueueEntity::class, SourceDomainEntity::class, ListingEntity::class, ListingSourceEntity::class,
        PriceHistoryEntity::class, DuplicateCandidateEntity::class, BenchmarkResultEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun providers(): ProviderDao
    abstract fun scans(): ScanDao
    abstract fun listings(): ListingDao
    abstract fun benchmarks(): BenchmarkDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "karajrentx.db")
                .addMigrations(*Migrations.ALL)
                // WAL + transactional writes: nothing is lost if the app is killed mid-scan.
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build().also { instance = it }
        }
    }
}
