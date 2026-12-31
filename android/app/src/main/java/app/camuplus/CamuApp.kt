package app.camuplus

import android.app.Application
import app.camuplus.data.Repository
import app.camuplus.sync.SyncWorker

class CamuApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(this)
        // Final build: Camu+ has moved to Campus+, so stop all background sync.
        SyncWorker.schedule(this, false)
    }
}
