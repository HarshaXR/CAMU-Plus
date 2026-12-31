package app.camuplus.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.camuplus.BuildConfig
import app.camuplus.data.AppUpdate
import app.camuplus.data.Donator
import app.camuplus.data.GatePass
import app.camuplus.data.LeaveRecord
import app.camuplus.data.LoginResult
import app.camuplus.data.OvalMenu
import app.camuplus.data.OvalSource
import app.camuplus.data.OvalStatus
import app.camuplus.data.Prefs
import app.camuplus.data.Repository
import app.camuplus.data.SessionExpired
import app.camuplus.data.UpdateChecker
import app.camuplus.data.UpdateDownload
import app.camuplus.data.UpdateInstaller
import app.camuplus.sync.SyncWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SyncState { Idle, Syncing, Failed, SignedOut }

/** One-off message for the glass toast. */
data class Notice(val text: String, val positive: Boolean = true, val id: Long = System.nanoTime())

class AppViewModel(val repo: Repository) : ViewModel() {
    val profile = repo.profile
    val snapshot = repo.snapshot
    val prefs: StateFlow<Prefs> = repo.settings.prefs
    val parentEmail = repo.parentEmail
    val wallpaperThemes = repo.wallpapers.themes

    private val _sync = MutableStateFlow(SyncState.Idle)
    val sync = _sync.asStateFlow()

    private val _update = MutableStateFlow<AppUpdate?>(null)
    val update = _update.asStateFlow()

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice = _notice.asStateFlow()

    private var refreshJob: Job? = null
    private var lastUpdateCheck = 0L
    // "Not now" hides a version only until the app is next launched, so nobody misses an update for good.
    private var dismissedVersion: String? = null

    fun onAppOpened() {
        if (profile.value != null) refresh()
        viewModelScope.launch { repo.wallpapers.refresh() }   // pull new wallpaper themes/images (cached, cheap)
        if (profile.value != null && System.currentTimeMillis() - lastDonatorCheck >= 10 * 60_000L) checkDonator()
        // Every launch checks (lastUpdateCheck starts at 0); returning to the app re-checks at most every 10 minutes.
        if (prefs.value.updateChecks && System.currentTimeMillis() - lastUpdateCheck > 10 * 60_000L) {
            lastUpdateCheck = System.currentTimeMillis()
            viewModelScope.launch { UpdateChecker.check()?.let { _update.value = it } }
        }
        refreshOval()
    }

    private val _oval = MutableStateFlow(OvalSource.load(repo.context))
    val oval: StateFlow<OvalMenu?> = _oval.asStateFlow()

    private val _ovalStatus = MutableStateFlow(OvalStatus.Idle)
    val ovalStatus: StateFlow<OvalStatus> = _ovalStatus.asStateFlow()

    fun refreshOval() {
        if (_ovalStatus.value == OvalStatus.Loading) return
        _ovalStatus.value = OvalStatus.Loading
        viewModelScope.launch {
            try {
                val menu = OvalSource.fetch()
                _oval.value = menu
                OvalSource.save(repo.context, menu)
                _ovalStatus.value = OvalStatus.Idle
            } catch (e: kotlinx.coroutines.CancellationException) {
                _ovalStatus.value = OvalStatus.Idle
                throw e
            } catch (e: Exception) {
                _ovalStatus.value = OvalStatus.Failed   // keep the cached menu
            }
        }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _sync.value = SyncState.Syncing
            val r = repo.refresh()
            if (r.isSuccess) _logs.value = emptyMap()   // reload per-subject logs after a sync
            _sync.value = when {
                r.isSuccess -> SyncState.Idle
                r.exceptionOrNull() is SessionExpired -> SyncState.SignedOut
                else -> SyncState.Failed
            }
            if (r.exceptionOrNull() is SessionExpired) {
                _notice.value = Notice("Camu signed you out. Sign in again to keep syncing.", positive = false)
            }
        }
    }

    // CAMU+ Pro: the server decides; the last answer is cached in prefs so donators keep it offline.
    private val _donator = MutableStateFlow(prefs.value.donator)
    private val _forceDonator = MutableStateFlow(false)
    val isDonator: StateFlow<Boolean> = combine(_donator, _forceDonator) { d, f -> d || (BuildConfig.DEBUG && f) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, prefs.value.donator)
    private val _isFirstDonator = MutableStateFlow(false)
    val isFirstDonator: StateFlow<Boolean> = _isFirstDonator.asStateFlow()
    // True only once the server has confirmed this session's student is a donator (never from cache or debug force).
    private val _donatorConfirmed = MutableStateFlow(false)
    val donatorConfirmed: StateFlow<Boolean> = _donatorConfirmed.asStateFlow()
    private var lastDonatorCheck = 0L

    /** Debug builds only: forces donator features on for this process (the PWA's dev `?donator=1`). */
    fun setForceDonator(on: Boolean) { _forceDonator.value = on }

    private fun setDonator(donator: Boolean, first: Boolean) {
        _donator.value = donator
        _isFirstDonator.value = first
        if (!donator) _donatorConfirmed.value = false
        if (prefs.value.donator != donator) repo.settings.update { it.copy(donator = donator) }
    }

    /** Asks the server whether the signed-in student is a donator. On failure the last known answer stays. */
    fun checkDonator() {
        val p = profile.value
        if (p == null) { setDonator(false, false); return }
        lastDonatorCheck = System.currentTimeMillis()
        viewModelScope.launch {
            val roll = p.rollNo ?: p.stats.firstOrNull { it.label == "Roll no." }?.value
            val answer = Donator.check(p.email, roll) ?: return@launch
            if (profile.value?.email != p.email) return@launch   // signed out or switched meanwhile
            setDonator(answer.donator, answer.firstDonator)
            _donatorConfirmed.value = answer.donator
        }
    }

    suspend fun login(email: String, password: String): String? {
        val r = repo.login(email, password)
        return when (r) {
            is LoginResult.Ok -> { refresh(); checkDonator(); null }
            is LoginResult.Failed -> r.message
        }
    }

    fun signOut() { repo.signOut(); _sync.value = SyncState.Idle; setDonator(false, false) }

    fun updatePrefs(t: (Prefs) -> Prefs) {
        val before = prefs.value
        repo.settings.update(t)
        val after = prefs.value
        if (before.backgroundSync != after.backgroundSync) SyncWorker.schedule(repo.context, after.backgroundSync)
    }

    // ---------- Parent ----------

    private val _parentBusy = MutableStateFlow(false)
    val parentBusy = _parentBusy.asStateFlow()

    suspend fun linkParent(email: String, password: String): String? {
        _parentBusy.value = true
        val r = repo.linkParent(email, password)
        _parentBusy.value = false
        return when (r) {
            is LoginResult.Ok -> { _notice.value = Notice("Parent account linked"); null }
            is LoginResult.Failed -> r.message
        }
    }

    fun unlinkParent() { repo.unlinkParent(); _notice.value = Notice("Parent account unlinked") }

    // ---------- Attendance log ----------

    private val _logs = MutableStateFlow<Map<String, List<app.camuplus.data.AttendanceClass>>>(emptyMap())
    val logs = _logs.asStateFlow()
    private val _logLoading = MutableStateFlow<Set<String>>(emptySet())
    val logLoading = _logLoading.asStateFlow()

    fun loadSubjectLog(subjectId: String) {
        if (subjectId.isBlank() || _logs.value.containsKey(subjectId) || subjectId in _logLoading.value) return
        viewModelScope.launch {
            _logLoading.value = _logLoading.value + subjectId
            repo.fetchAttendanceLog(subjectId).getOrNull()?.let { _logs.value = _logs.value + (subjectId to it) }
            _logLoading.value = _logLoading.value - subjectId
        }
    }

    fun cancelGatePass(l: LeaveRecord) = viewModelScope.launch {
        val r = repo.cancelGatePass(l)
        _notice.value = if (r.isSuccess) Notice("Gate pass cancelled")
        else Notice(r.exceptionOrNull()?.message ?: "Couldn't cancel that gate pass. Try again.", false)
    }

    fun cancelLeave(l: LeaveRecord) = viewModelScope.launch {
        val r = repo.cancelLeave(l)
        _notice.value = if (r.isSuccess) Notice("Leave cancelled") else Notice("Couldn't cancel that leave. Try again.", false)
    }

    /** Latest result per day from the last tap, so the card can show what happened to each day. */
    private val _gateResults = MutableStateFlow<Map<java.time.LocalDate, GatePass.Outcome>>(emptyMap())
    val gateResults = _gateResults.asStateFlow()

    private val _gateSending = MutableStateFlow(false)
    val gateSending = _gateSending.asStateFlow()

    /** Sends this week's pending passes, or only [only]'s when given. */
    fun applyGatePass(only: java.time.LocalDate? = null) = viewModelScope.launch {
        val days = GatePass.plan(snapshot.value.leaves, prefs.value.schedule)
            .filter { it.state == GatePass.State.ToSend && (only == null || it.date == only) }
        if (days.isEmpty()) { _notice.value = Notice("Leaves already applied for this week"); return@launch }
        _gateSending.value = true
        val r = repo.applyWeekendGatePass(days, prefs.value.gatePassReason.ifBlank { GatePass.DEFAULT_REASON })
        _gateSending.value = false
        val results = r.getOrNull()
        if (results == null) {
            _notice.value = Notice(r.exceptionOrNull()?.message ?: "Couldn't send the gate passes.", false)
            return@launch
        }
        _gateResults.value = results.associate { it.date to it.outcome }
        val fmt = java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.ENGLISH)
        val ok = results.filter { it.outcome !is GatePass.Outcome.Failed }
        val bad = results.filter { it.outcome is GatePass.Outcome.Failed }
        val okLabel = ok.joinToString(", ") { it.date.format(fmt) }
        val allApproved = ok.isNotEmpty() && ok.all { it.approved }
        _notice.value = when {
            bad.isEmpty() && allApproved -> Notice("Gate passes applied and approved for $okLabel")
            bad.isEmpty() -> Notice("Gate passes applied for $okLabel")
            ok.isEmpty() -> Notice("No gate passes went through. ${(bad.first().outcome as GatePass.Outcome.Failed).why}.", false)
            else -> Notice("Applied $okLabel. ${bad.joinToString(", ") { it.date.format(fmt) }} didn't go through.", false)
        }
    }

    fun consumeNotice() { _notice.value = null }

    fun setUpdate(u: AppUpdate) { _update.value = u }

    private val _download = MutableStateFlow<UpdateDownload>(UpdateDownload.Idle)
    val download = _download.asStateFlow()
    private var downloadJob: Job? = null

    /** Downloads the release APK in the background; the dialog shows progress and then offers Install. */
    fun downloadUpdate(u: AppUpdate) {
        if (downloadJob?.isActive == true) return
        _download.value = UpdateDownload.Downloading(null)
        downloadJob = viewModelScope.launch {
            _download.value = try {
                UpdateDownload.Ready(UpdateInstaller.download(repo.context, u.downloadUrl) { _download.value = UpdateDownload.Downloading(it) })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateDownload.Failed(e.message ?: "Download failed")
            }
        }
    }

    /** Returns false when Android first needs the "install unknown apps" permission (its settings page is opened). */
    fun installUpdate(): Boolean {
        val ready = _download.value as? UpdateDownload.Ready ?: return false
        if (!UpdateInstaller.canInstall(repo.context)) {
            UpdateInstaller.openInstallPermission(repo.context)
            return false
        }
        UpdateInstaller.install(repo.context, ready.file)
        return true
    }

    fun isUpdateDismissed(version: String): Boolean = dismissedVersion == version

    fun dismissUpdate(version: String) {
        dismissedVersion = version
    }
}
