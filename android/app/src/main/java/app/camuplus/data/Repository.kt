package app.camuplus.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.temporal.TemporalAdjusters

sealed interface LoginResult {
    data object Ok : LoginResult
    data class Failed(val message: String) : LoginResult
}

private val ROLL_SHAPE = Regex("^\\d{2}WU\\d{7}$", RegexOption.IGNORE_CASE)

class Repository(val context: Context) {
    val api = CamuApi(context)
    private val parentApi = CamuApi(context, cookieStore = "parent_cookies")
    val secure = SecureStore(context)
    val settings = Settings(context)
    val wallpapers = WallpaperRepository(context)

    private val cacheFile = File(context.filesDir, "snapshot.json")
    private val profileFile = File(context.filesDir, "profile.json")
    private val mutex = Mutex()
    private val photoMutex = Mutex()

    private val _profile = MutableStateFlow(readProfile())
    val profile: StateFlow<Profile?> = _profile.asStateFlow()

    private val _profilePhoto = MutableStateFlow(initialPhotoState())
    val profilePhoto: StateFlow<ProfilePhotoState> = _profilePhoto.asStateFlow()

    private val _snapshot = MutableStateFlow(readSnapshot())
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    private val _parentEmail = MutableStateFlow(secure.parent.email())
    /** The linked parent's email, or null when no parent is linked. */
    val parentEmail: StateFlow<String?> = _parentEmail.asStateFlow()

    // ---------- Auth ----------

    suspend fun login(email: String, password: String): LoginResult {
        val resp = try { api.login(email.trim(), password) } catch (e: Exception) {
            return LoginResult.Failed("Couldn't reach Camu. Check your connection and try again.")
        }
        val d = resp.outputData()
        when (d["code"].str()) {
            "INVALID_CRED" -> return LoginResult.Failed(
                "Wrong email or password (${d["retry"].str() ?: "?"}/3). A third miss locks Camu for 15 minutes."
            )
            "ACC_LOCKED" -> return LoginResult.Failed(
                "Camu locked this account. Try again in ${d["unLockTime"].str() ?: "a few"} minutes."
            )
            "INCRT_CRD" -> return LoginResult.Failed("Wrong email or password.")
            "LGN_MTHD_NT_ALWD" -> return LoginResult.Failed(d["message"].str() ?: "Camu doesn't allow this sign-in method.")
            "MFA_REQUIRED", "MFA_SETUP_REQUIRED" ->
                return LoginResult.Failed("Your account needs an authenticator code, which Camu+ doesn't support yet.")
        }
        val ld = d["logindetails"]
        val pg = d["progressionData"].arr()?.firstOrNull()
        if (ld == null || pg == null) return LoginResult.Failed(d["message"].str() ?: "Camu didn't accept that sign-in.")

        val profile = Profile(
            loginId = ld["_id"].str().orEmpty(),
            firstName = pg["FNa"].str() ?: ld["Student"].arr()?.firstOrNull()["FNa"].str().orEmpty(),
            lastName = pg["LNa"].str().orEmpty(),
            email = ld["Email"].str() ?: email,
            inId = pg["InId"].str() ?: ld["InId"].str().orEmpty(),
            prId = pg["PrID"].str(), crId = pg["CrID"].str(), deptId = pg["DeptID"].str(),
            semId = pg["SemID"].str(), acYr = pg["AcYr"].str(),
            stuId = pg["StuID"].str().orEmpty(), progId = pg["_id"].str(),
            course = pg["CrName"].str(), courseCode = pg["CrCode"].str(), semester = pg["SemName"].str(),
            photoId = pg["PhotoImgID"].str(),
            tzOffset = pg["tzOfst"].num()?.toInt() ?: 330,
            stats = profileStats(pg),
            rollNo = rollNumber(pg),
        )
        secure.student.save(email.trim(), password)
        profileFile.writeText(CamuJson.encodeToString(Profile.serializer(), profile))
        _profile.value = profile
        _profilePhoto.value = if (profile.photoId.isNullOrBlank()) ProfilePhotoState.Unavailable
            else ProfilePhotoState.Idle
        loadProfilePhoto(profile)
        return LoginResult.Ok
    }

    fun signOut() {
        api.clearSession(); secure.student.clear()
        unlinkParent()
        _profile.value?.let { p ->
            p.photoPath?.let { File(it).delete() }
            p.photoId?.let { photoCacheFile(it).delete() }
        }
        profileFile.delete(); cacheFile.delete()
        _profile.value = null; _snapshot.value = Snapshot()
        _profilePhoto.value = ProfilePhotoState.Unavailable
    }

    /** Runs [block]; if Camu's session expired and we have saved credentials, signs in again once and retries. */
    private suspend fun <T> authed(block: suspend (Profile) -> T): T {
        val p = _profile.value ?: throw SessionExpired()
        return try { block(p) } catch (e: SessionExpired) {
            val (email, pwd) = secure.student.load() ?: throw e
            if (login(email, pwd) !is LoginResult.Ok) throw e
            block(_profile.value!!)
        }
    }

    // ---------- Parent ----------

    /**
     * Links a parent account so one tap can both apply and approve. Verifies the credentials are a
     * parent login on your own student, in a session kept apart from yours, then stores them encrypted.
     */
    suspend fun linkParent(email: String, password: String): LoginResult {
        val stu = _profile.value ?: return LoginResult.Failed("Sign in as a student first.")
        val resp = try { parentApi.login(email.trim(), password) } catch (e: Exception) {
            return LoginResult.Failed("Couldn't reach Camu. Check your connection and try again.")
        }
        val d = resp.outputData()
        when (d["code"].str()) {
            "INVALID_CRED", "INCRT_CRD" -> return LoginResult.Failed("Wrong parent email or password.")
            "ACC_LOCKED" -> return LoginResult.Failed("That parent account is locked. Try again later.")
            "MFA_REQUIRED", "MFA_SETUP_REQUIRED" ->
                return LoginResult.Failed("That parent account needs an authenticator code, which Camu+ can't do.")
        }
        val ld = d["logindetails"] ?: return LoginResult.Failed(d["message"].str() ?: "Camu didn't accept that sign-in.")
        if (ld["Type"].str() != "parent") {
            parentApi.clearSession()
            return LoginResult.Failed("Those are not parent login details. Use your parent's Camu account.")
        }
        val children = ld["Student"].arr().orEmpty().mapNotNull { it["StuID"].str() } +
            d["progressionData"].arr().orEmpty().mapNotNull { it["StuID"].str() }
        if (children.isNotEmpty() && stu.stuId !in children) {
            parentApi.clearSession()
            return LoginResult.Failed("This parent account isn't linked to your student record on Camu.")
        }
        secure.parent.save(email.trim(), password)
        _parentEmail.value = email.trim()
        return LoginResult.Ok
    }

    fun unlinkParent() {
        parentApi.clearSession(); secure.parent.clear()
        _parentEmail.value = null
    }

    /** Signs the parent in (fresh), returning their login id, or null if it can't. */
    private suspend fun parentLoginId(): String? {
        val (email, pwd) = secure.parent.load() ?: return null
        val d = runCatching { parentApi.login(email, pwd).outputData() }.getOrNull() ?: return null
        val ld = d["logindetails"]
        return if (ld["Type"].str() == "parent") ld["_id"].str() else null
    }

    /** Approves one gate pass as the parent. Returns true on success (or if already approved). */
    private suspend fun approveAsParent(passId: String, stuId: String, parentId: String): Boolean = runCatching {
        val d = parentApi.post("/api/gatepasses/change-gatepasses-status", buildJsonObject {
            put("id", passId); put("roll", "parent"); put("action", "Approve")
            put("PerId", stuId); put("loggedInId", parentId)
        }).outputData()
        val code = d["code"].str()
        if (code == "STATUS_UPDTD_SUCC") approvedHere[passId] = System.currentTimeMillis()
        code in setOf("STATUS_UPDTD_SUCC", "DUPLICATE_STATUS")
    }.getOrDefault(false)

    /** Gate passes Camu+ approved itself this session, with the time; carried into the cache by [withApprovalTimes]. */
    private val approvedHere = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun LeaveRecord.isApproved() = status == "Completed" || "Approved" in listOfNotNull(status, parentStatus)

    /**
     * Fills in approvedAt where Camu doesn't send one, best source first: the time Camu+ approved it,
     * the time already worked out on an earlier sync, the first sync that saw it go from pending to
     * approved, and finally Camu's last-change time.
     */
    private fun withApprovalTimes(fresh: List<LeaveRecord>, old: List<LeaveRecord>): List<LeaveRecord> {
        val before = old.associateBy { it.id }
        val now = System.currentTimeMillis()
        return fresh.map { l ->
            if (!l.isGatePass || !l.isApproved() || l.approvedAt != null) return@map l
            val prev = before[l.id]
            l.copy(
                approvedAt = approvedHere[l.id]
                    ?: prev?.approvedAt
                    ?: if (prev != null && !prev.isApproved()) now else l.updatedAt,
            )
        }
    }

    // ---------- Sync ----------

    suspend fun refresh(): Result<Snapshot> = mutex.withLock {
        runCatching {
            authed { p ->
                coroutineScope {
                    val att = async { fetchAttendance(p) }
                    // Timetable and leave trouble shouldn't fail the whole sync: keep the last saved copy instead.
                    val tt = async { keepOnFailure(_snapshot.value.classes) { fetchTimetable(p) } }
                    val oldLeaves = _snapshot.value.leaves
                    val lv = async { keepOnFailure(oldLeaves) { withApprovalTimes(fetchLeaves(p), oldLeaves) } }
                    val photo = async { loadProfilePhoto(p) }
                    Snapshot(att.await(), tt.await(), lv.await(), System.currentTimeMillis())
                        .also { photo.await() }
                }
            }.also { s ->
                _snapshot.value = s
                withContext(Dispatchers.IO) {
                    cacheFile.writeText(CamuJson.encodeToString(Snapshot.serializer(), s))
                    app.camuplus.widget.AttendanceWidget.updateAll(context)
                    app.camuplus.widget.TimetableWidget.updateAll(context)
                }
            }
        }
    }

    /** Runs [block]; on any failure except an expired session, returns [fallback] so one endpoint can't take sync down. */
    private suspend fun <T> keepOnFailure(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: SessionExpired) {
        throw e
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fallback
    }

    private suspend fun fetchAttendance(p: Profile): Attendance {
        val d = api.post("/api/Attendance/getDtaForStupage", api.progressionBody(p) {
            put("isFE", true); put("isForWeb", true); put("isFrAbLg", true)
        }).outputData()
        val subjects = d["subjectList"].arr().orEmpty().map { s ->
            SubjectAttendance(
                name = s["SubjNm"].str()?.trim().orEmpty(),
                code = s["SubjCd"].str().orEmpty(),
                id = s["SubjId"].str().orEmpty(),
                present = s["prsentCnt"].num()?.toInt() ?: 0,
                total = s["all"].num()?.toInt() ?: 0,
                absent = s["absentCnt"].num()?.toInt() ?: 0,
                leave = s["leaveCnt"].num()?.toInt() ?: 0,
                onDuty = s["onDutyCnt"].num()?.toInt() ?: 0,
            )
        }
        return Attendance(
            present = d["OvrAllPCnt"].num()?.toInt() ?: subjects.sumOf { it.present },
            total = d["OvrAllCnt"].num()?.toInt() ?: subjects.sumOf { it.total },
            subjects = subjects,
        )
    }

    /** Camu only answers one published week at a time (unpublished weeks return 500), so ask week by week. */
    private suspend fun fetchTimetable(p: Profile): List<ClassPeriod> = coroutineScope {
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weeks = listOf(monday, monday.plusWeeks(1)).map { m ->
            async { runCatching { fetchWeek(p, m) } }
        }.map { it.await() }
        weeks[0].getOrThrow() + weeks[1].getOrDefault(emptyList())
    }

    private suspend fun fetchWeek(p: Profile, monday: LocalDate): List<ClassPeriod> {
        val d = try {
            api.post("/api/Timetable/get", api.progressionBody(p) {
                put("start", monday.toString()); put("end", monday.plusDays(6).toString()); put("schdlTyp", "slctdSchdl")
            }).outputData()
        } catch (e: CamuError) {
            // Camu answers HTTP 500 "Timetable not finalised / No timetable found" for weeks it hasn't published yet.
            if (e.body?.contains("No timetable found", ignoreCase = true) == true ||
                e.body?.contains("not finalised", ignoreCase = true) == true) return emptyList()
            throw e
        }
        return d.arr().orEmpty().flatMap { it["Periods"].arr().orEmpty() }.mapNotNull { x ->
            val start = x["start"].str() ?: return@mapNotNull null
            val raw = x["SubNa"].str().orEmpty()
            ClassPeriod(
                date = start.take(10),
                start = x["FrTime"].str() ?: start.substring(11, 16),
                end = x["end"].str()?.substring(11, 16) ?: "",
                subject = raw.substringBefore(" (").trim().ifBlank { raw },
                code = Regex("""\(\s*([^)]+?)\s*\)""").find(raw)?.groupValues?.get(1),
                teacher = x["StaffNm"].str(),
                room = x["Location"].str()?.replace(Regex("\\s+"), " ")?.removePrefix("Classroom ")?.trim(),
            )
        }.distinctBy { "${it.date}${it.start}${it.subject}" }.sortedWith(compareBy({ it.date }, { it.start }))
    }

    /** `isFrmReact` makes Camu include gate passes alongside regular leave (as its newer interface does). */
    private suspend fun fetchLeaves(p: Profile): List<LeaveRecord> {
        val d = api.post("/api/Leave/getAllleave/", buildJsonObject { put("StuID", p.stuId); put("isFrmReact", true) }).outputData()
        return d.arr().orEmpty().map { l ->
            if (l["isGatepass"].bool() == true) {
                val fr = l["frdt"].str().orEmpty(); val to = l["todt"].str().orEmpty()
                LeaveRecord(
                    id = l["_id"].str().orEmpty(), refId = null,
                    type = l["passTyNme"].str() ?: "Gate pass",
                    reason = l["rson"].str()?.trim().orEmpty(),
                    from = fr.take(10), to = to.take(10),
                    status = gateStatus(l["status"].str()),
                    parentStatus = l["prntAp"].str()?.let(::gateStatus),
                    wardenStatus = l["stfAp"].str()?.let(::gateStatus),
                    periods = null, isGatePass = true,
                    passCode = l["passTyCode"].str(), passTypeId = l["passTy"].str(),
                    // Camu stores the campus wall-clock time marked as UTC, so read the digits as-is.
                    fromTime = fr.drop(11).take(5).ifBlank { null }, toTime = to.drop(11).take(5).ifBlank { null },
                    checkedOut = !l["logs"].arr().isNullOrEmpty(),
                    appliedAt = stampOf(l, "CrAt", "crAt", "createdAt", "crtdAt", "CrtdAt") ?: objectIdTime(l["_id"].str()),
                    approvedAt = stampOf(
                        l, "prntApAt", "wrdnApAt", "prntApDt", "prntApOn", "prntApTm", "prntApprvdAt", "stfApAt", "stfApDt", "stfApOn", "stfApTm",
                        "apprvdAt", "apprvdOn", "ApprvdAt", "ApprvdOn", "approvedAt", "approvedOn", "ApAt", "apDt",
                    ) ?: stampOf(l["prntApDtls"], "at", "dt", "date", "CrAt", "UpAt") ?: stampOf(l["stfApDtls"], "at", "dt", "date", "CrAt", "UpAt"),
                    updatedAt = stampOf(l, "MoAt", "UpAt", "upAt", "updatedAt", "UpdtAt", "updtdAt", "MdAt", "mdfdAt"),
                )
            } else LeaveRecord(
                id = l["_id"].str().orEmpty(),
                refId = l["refId"].str(),
                type = l["LvTy"].str() ?: "Leave",
                reason = l["Rson"].str()?.trim().orEmpty(),
                from = l["start"].str()?.take(10).orEmpty(),
                to = l["end"].str()?.take(10).orEmpty(),
                status = l["Stus"].str() ?: "Submitted",
                periods = l["aLvDtls"].arr()?.mapNotNull { it["aPeriodDtls"].str()?.takeIf(String::isNotBlank) }
                    ?.joinToString(", ")?.ifBlank { null },
            )
        }.sortedWith(compareByDescending<LeaveRecord> { it.from }.thenByDescending { it.fromTime })
    }

    /** First of [keys] that holds a timestamp (ISO string or epoch millis). Camu's field names here aren't documented. */
    private fun stampOf(l: kotlinx.serialization.json.JsonElement?, vararg keys: String): Long? = keys.firstNotNullOfOrNull { k ->
        val v = l[k].str() ?: return@firstNotNullOfOrNull null
        v.toLongOrNull() ?: runCatching { java.time.OffsetDateTime.parse(v).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { java.time.Instant.parse(v).toEpochMilli() }.getOrNull()
    }

    /** A Mongo ObjectId starts with its creation time in seconds, so it doubles as the applied time. */
    private fun objectIdTime(id: String?): Long? =
        id?.takeIf { it.length == 24 }?.take(8)?.toLongOrNull(16)?.times(1000)

    private fun gateStatus(code: String?) = when (code) {
        "SUB" -> "Submitted"; "APPRVD" -> "Approved"; "REJ" -> "Rejected"; "CNCL" -> "Cancelled"
        "EXP" -> "Expired"; "CMPT" -> "Completed"; else -> code ?: "Submitted"
    }

    /** The per-class present/absent log for one subject (lazy: fetched when a subject is expanded). */
    suspend fun fetchAttendanceLog(subjectId: String): Result<List<AttendanceClass>> = runCatching {
        authed { p ->
            val d = api.post("/api/getAttendanceByAttTypAndSubj", buildJsonObject {
                put("CmProgID", p.progId); put("isFE", true)
                put("AttenTy", kotlinx.serialization.json.JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive("PerAtt"))))
                put("SubID", subjectId)
            }).outputData()
            d.arr().orEmpty().mapNotNull { c ->
                val date = c["ForDate"].str()?.take(10) ?: return@mapNotNull null
                AttendanceClass(
                    date = date,
                    start = c["FrTime"].str().orEmpty(),
                    end = c["ToTime"].str().orEmpty(),
                    present = c["present"].bool() ?: false,
                )
            }.sortedByDescending { it.date + it.start }
        }
    }

    // ---------- Leave actions ----------

    /** Camu's own Cancel button on a gate pass (mycamu.co.in/v2): answers CNCL, or ALRDY_CHK once the gate has logged it. */
    suspend fun cancelGatePass(leave: LeaveRecord): Result<Unit> = runCatching {
        val code = authed { api.get("/api/gatepasses/cancelstatus/${leave.id}").outputData()["code"].str() }
        when (code) {
            "CNCL" -> refresh()
            "ALRDY_CHK" -> throw CamuError("You've already checked out or in on this pass, so Camu won't cancel it.")
            else -> throw CamuError("Camu didn't cancel it${code?.let { " ($it)" }.orEmpty()}.")
        }
    }

    suspend fun cancelLeave(leave: LeaveRecord): Result<Unit> = runCatching {
        authed { api.get("/api/Leave/changeStus/${leave.id}/${leave.refId}") }
        refresh()
    }

    /**
     * Sends one Week End Gate Pass per day in [plan] (each day 6 AM to 9 PM), exactly like ticking
     * "Apply gate pass" on Camu's leave form and leaving the regular leave fields empty.
     * Request shape mapped from mycamu.co.in/v2 — see CAMU_API_NOTES.md.
     */
    suspend fun applyWeekendGatePass(plan: List<GatePass.Day>, reason: String): Result<List<GatePass.DayResult>> = runCatching {
        val results = authed { p ->
            // Since 3 Dec 2026 Camu looks the type up by its code (WEEK_END_PASS) and answers PASSTY_NOT_FOUND
            // for the id it used to take, so send the code and fall back to the id only if the code is refused.
            val typeIds = listOfNotNull(GatePass.TYPE_CODE, weekendPassTypeId()).distinct()
            plan.map { day -> var outcome: GatePass.DayResult? = null; for (typeId in typeIds) {
                val body = buildJsonObject {
                    put("PerTy", "Student"); put("PerId", p.stuId); put("PerNm", "${p.firstName} ${p.lastName}".trim())
                    put("InId", p.inId); put("HstleReq", "true")
                    // The regular leave part of the form stays empty.
                    put("LvTy", ""); put("Rson", ""); put("PtAb", ""); put("Sson", ""); put("FrDt", ""); put("ToDt", "")
                    put("periods", kotlinx.serialization.json.JsonArray(emptyList()))
                    put("Attachments", kotlinx.serialization.json.JsonArray(emptyList()))
                    put("GateOutPass", true)
                    put("passTy", typeId)
                    put("passTyCode", GatePass.TYPE_CODE)
                    put("loggedInId", p.loginId)
                    put("frdt", GatePass.stamp(day.date, GatePass.earliestOut(day.date, day.out)))
                    put("todt", GatePass.stamp(day.date, day.back))
                    put("rson", reason)
                    put("atcmnt", kotlinx.serialization.json.JsonArray(emptyList()))
                    put("timezoneOffSet", p.tzOffset)
                }
                val (code, message) = try {
                    val d = api.post("/api/Leave/crtLv", body).outputData()
                    (d["code"].str() ?: if (d["_id"].str() != null) "ONLY_GATEPASS_CRTD" else null) to d["message"].str()
                } catch (e: CamuError) {
                    val j = e.body?.let { runCatching { CamuJson.parseToJsonElement(it) }.getOrNull() }
                    (j["error"]["errors"]["code"].str() ?: j["output"]["errors"]["code"].str()) to (
                        j["output"]["errors"]["message"].str() ?: j["error"]["errors"]["message"].str() ?: j["error"]["message"].str()
                            ?: j["message"].str() ?: e.body?.trim()?.take(160)?.takeIf { it.isNotBlank() }?.let { "${e.message}: $it" } ?: e.message
                        )
                }
                outcome = GatePass.DayResult(day.date, GatePass.outcome(code, message))
                if (code != "PASSTY_NOT_FOUND") break
            }; outcome!! }
        }
        refresh()

        // If a parent is linked and auto-approve is on, approve each pass that now exists for these days.
        val stu = _profile.value
        val parentId = if (secure.parent.has() && stu != null) parentLoginId() else null
        val approved = if (parentId != null && stu != null && settings.prefs.value.autoApprove) {
            results.map { r ->
                val wantsApproval = r.outcome is GatePass.Outcome.Sent || r.outcome is GatePass.Outcome.AlreadyHad
                if (!wantsApproval) return@map r
                val pass = _snapshot.value.leaves.firstOrNull {
                    it.isGatePass && it.passCode == GatePass.TYPE_CODE && it.from == r.date.toString() &&
                        it.status == "Submitted" && (it.parentStatus == null || it.parentStatus == "Submitted")
                } ?: return@map r
                r.copy(approved = approveAsParent(pass.id, stu.stuId, parentId))
            }
        } else results
        if (approved.any { it.approved }) refresh()
        approved
    }

    /**
     * Background auto-apply: when the user has turned it on, send any weekend gate passes that are
     * due (and approve them if a parent is linked). Called by the periodic sync worker.
     */
    suspend fun autoApplyIfDue() {
        if (!settings.prefs.value.autoApply || _profile.value == null) return
        val plan = GatePass.plan(_snapshot.value.leaves, settings.prefs.value.schedule).filter { it.state == GatePass.State.ToSend }
        if (plan.isEmpty() || java.time.LocalDateTime.now().isBefore(GatePass.opensAt(plan.first().date))) return
        applyWeekendGatePass(plan, settings.prefs.value.gatePassReason.ifBlank { GatePass.DEFAULT_REASON })
    }

    /** Camu's internal id for the Week End Gate Pass type: from its type list, else from your last weekend pass. */
    private suspend fun weekendPassTypeId(): String? {
        val fromList = runCatching {
            api.post("/api/gatepasses/fetch-gatepasses-types", buildJsonObject { }).outputData()["gTypes"].arr().orEmpty()
                .firstOrNull { (it["code"].str() ?: it["passTyCode"].str()) == GatePass.TYPE_CODE }
                ?.let { it["passCd"].str() ?: it["_id"].str() }
        }.getOrNull()
        return fromList ?: _snapshot.value.leaves.firstOrNull { it.passCode == GatePass.TYPE_CODE && it.passTypeId != null }?.passTypeId
    }

    // ---------- Cache ----------

    private fun initialPhotoState(): ProfilePhotoState {
        val p = _profile.value ?: return ProfilePhotoState.Unavailable
        val path = p.photoPath?.takeIf { File(it).isFile }
        return when {
            path != null -> ProfilePhotoState.Ready(path)
            p.photoId.isNullOrBlank() -> ProfilePhotoState.Unavailable
            else -> ProfilePhotoState.Idle
        }
    }

    /** Loads the authenticated profile attachment without making profile/sign-in success depend on it. */
    private suspend fun loadProfilePhoto(p: Profile) = photoMutex.withLock {
        if (p.photoId.isNullOrBlank()) {
            if (_profile.value?.loginId == p.loginId) _profilePhoto.value = ProfilePhotoState.Unavailable
            return@withLock
        }
        if (_profile.value?.let { it.loginId == p.loginId && it.photoId == p.photoId } != true) return@withLock

        val existingPath = p.photoPath?.takeIf { File(it).isFile && File(it).length() > 0L }
        if (existingPath != null) {
            _profilePhoto.value = ProfilePhotoState.Ready(existingPath)
            return@withLock
        }

        _profilePhoto.value = ProfilePhotoState.Loading
        try {
            val target = photoCacheFile(p.photoId)
            if (!target.isFile || target.length() == 0L) {
                val bytes = api.getBytes("/image_attachment/get/${Uri.encode(p.photoId)}")
                if (bytes.isEmpty()) throw CamuError("Camu returned an empty profile image")
                withContext(Dispatchers.IO) {
                    val temp = File(target.parentFile, "${target.name}.tmp")
                    temp.writeBytes(bytes)
                    if (!temp.renameTo(target)) {
                        target.writeBytes(bytes)
                        temp.delete()
                    }
                }
            }
            if (target.length() == 0L) throw CamuError("Camu returned an empty profile image")
            val path = target.absolutePath
            val updated = p.copy(photoPath = path)
            if (_profile.value?.let { it.loginId == p.loginId && it.photoId == p.photoId } == true) {
                profileFile.writeText(CamuJson.encodeToString(Profile.serializer(), updated))
                _profile.value = updated
                _profilePhoto.value = ProfilePhotoState.Ready(path)
            }
        } catch (e: CancellationException) {
            _profilePhoto.value = ProfilePhotoState.Idle
            throw e
        } catch (_: Exception) {
            _profilePhoto.value = ProfilePhotoState.Failed
        }
    }

    private fun photoCacheFile(photoId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(photoId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return File(context.filesDir, "profile-photo-$digest")
    }

    private fun readProfile(): Profile? = runCatching {
        CamuJson.decodeFromString(Profile.serializer(), profileFile.readText())
    }.getOrNull()

    /** The "About you" facts Camu's profile page shows. Family, address, phone, ID and income fields are left out on purpose. */
    /** The Woxsen roll number (e.g. 23WU0123456): Roll no. or Admission no., else any login field shaped like one. */
    private fun rollNumber(pg: JsonElement?): String? {
        fun shaped(v: JsonElement?): String? {
            val p = v as? JsonPrimitive ?: return null
            if (!p.isString) return null
            val t = p.content.trim()
            return if (ROLL_SHAPE.matches(t)) t.uppercase(Locale.ROOT) else null
        }
        return shaped(pg["AplnNum"]) ?: shaped(pg["AdmNum"])
            ?: pg.obj()?.values?.firstNotNullOfOrNull { shaped(it) }
    }

    private fun profileStats(pg: JsonElement?): List<ProfileStat> {
        val tz = pg["tzOfst"].num()?.toInt() ?: 330
        fun value(key: String): String? {
            val p = pg[key] as? JsonPrimitive ?: return null
            if (!p.isString) p.booleanOrNull?.let { return if (it) "Yes" else "No" }
            return p.str()?.trim()?.takeIf { it.isNotEmpty() }
        }
        fun date(key: String): String? = value(key)?.let { raw ->
            val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
            // Camu stores local midnight as UTC, so shift back to the campus offset before taking the day.
            runCatching {
                OffsetDateTime.parse(raw).withOffsetSameInstant(ZoneOffset.ofTotalSeconds(tz * 60)).format(fmt)
            }.recoverCatching { LocalDate.parse(raw.take(10)).format(fmt) }.getOrDefault(raw)
        }
        return listOfNotNull(
            value("AdmNum")?.let { ProfileStat("Admission no.", it) },
            value("AplnNum")?.let { ProfileStat("Roll no.", it) },
            value("PrName")?.let { ProfileStat("Programme", it) },
            value("CrName")?.let { ProfileStat("Course", it) },
            value("DepName")?.let { ProfileStat("Department", it) },
            value("SemName")?.let { ProfileStat("Semester", it) },
            value("AcYrNm")?.let { ProfileStat("Academic year", it) },
            date("AdmDt")?.let { ProfileStat("Admitted", it) },
            value("intakeNme")?.let { ProfileStat("Intake", it) },
            value("InName")?.let { ProfileStat("Institution", it) },
            value("stustatus")?.let { ProfileStat("Status", it) },
            value("Backlog")?.let { ProfileStat("Backlogs", it) },
            value("Gen")?.let { ProfileStat("Gender", it) },
            date("DOB")?.let { ProfileStat("Date of birth", it) },
            (value("BloGrp") ?: value("BloGp"))?.let { ProfileStat("Blood group", it) },
            value("Natnl")?.let { ProfileStat("Nationality", it) },
            value("HstleReq")?.let { ProfileStat("Hostel", it) },
        )
    }

    private fun readSnapshot(): Snapshot = runCatching {
        CamuJson.decodeFromString(Snapshot.serializer(), cacheFile.readText())
    }.getOrDefault(Snapshot())

    @Suppress("unused")
    private fun JsonElement?.debug() = toString().take(300)
}
