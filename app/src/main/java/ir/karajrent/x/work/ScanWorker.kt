package ir.karajrent.x.work

import android.content.Context
import androidx.work.*
import ir.karajrent.x.KarajRentApp
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Background scan. Progress is stored in Room, so a killed scan resumes from the persisted crawl queue. */
class ScanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as KarajRentApp).container.coordinator.scan(); Result.success()
    } catch (c: CancellationException) {
        throw c   // a cancelled worker must stay cancelled, not become a retry
    } catch (t: Throwable) {
        if (runAttemptCount < 2) Result.retry() else Result.failure()
    }

    companion object {
        private const val PERIODIC = "karajrentx-periodic-scan"
        private const val ONE_OFF = "karajrentx-scan-now"

        fun runNow(context: Context, wifiOnly: Boolean) {
            val req = OneTimeWorkRequestBuilder<ScanWorker>().setConstraints(constraints(wifiOnly)).build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONE_OFF, ExistingWorkPolicy.KEEP, req)
        }

        fun schedule(context: Context, hours: Int, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (hours <= 0) { wm.cancelUniqueWork(PERIODIC); return }
            val req = PeriodicWorkRequestBuilder<ScanWorker>(hours.toLong().coerceAtLeast(1), TimeUnit.HOURS).setConstraints(constraints(wifiOnly)).build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        private fun constraints(wifiOnly: Boolean) = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true).build()
    }
}
