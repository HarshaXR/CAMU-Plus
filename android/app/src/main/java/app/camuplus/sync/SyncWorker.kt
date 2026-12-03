package app.camuplus.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.camuplus.CamuApp
import app.camuplus.data.GatePass
import java.util.concurrent.TimeUnit

/** Refreshes Camu data every few hours so it's already fresh when the app opens. */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as CamuApp).repo
        if (repo.profile.value == null) return Result.success()
        if (!repo.refresh().isSuccess) return Result.retry()
        runCatching { repo.autoApplyIfDue() }   // opt-in; sends the weekend's passes once outing opens
        scheduleOpening(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAME = "camu-sync"
        private const val OPENING = "camu-outing-opens"

        /** One extra run right when outing opens (Thursday 10 AM), so auto-apply doesn't wait for the 3-hourly sync. */
        fun scheduleOpening(context: Context) {
            val delay = java.time.Duration.between(java.time.LocalDateTime.now(), GatePass.nextOpening()).toMillis().coerceAtLeast(0)
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInitialDelay(delay + 5_000, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(OPENING, ExistingWorkPolicy.REPLACE, req)
        }

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) { wm.cancelUniqueWork(NAME); wm.cancelUniqueWork(OPENING); return }
            scheduleOpening(context)
            val req = PeriodicWorkRequestBuilder<SyncWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
