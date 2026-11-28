package app.camuplus.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.camuplus.CamuApp
import java.util.concurrent.TimeUnit

/** Refreshes Camu data every few hours so it's already fresh when the app opens. */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as CamuApp).repo
        if (repo.profile.value == null) return Result.success()
        if (!repo.refresh().isSuccess) return Result.retry()
        runCatching { repo.autoApplyIfDue() }   // opt-in; sends the weekend's passes once outing opens
        return Result.success()
    }

    companion object {
        private const val NAME = "camu-sync"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) { wm.cancelUniqueWork(NAME); return }
            val req = PeriodicWorkRequestBuilder<SyncWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
