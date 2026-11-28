# Camu (student.camu.in): how it works under the hood

These notes come from reading Camu's public JavaScript (`app/combined.min.js`,
`app/login/public_loginctrl.js`), web build `v=593`, read on 2026-11-28.
The request bodies are taken from that code. The response shapes have **not** been
checked against a real logged-in account yet (see "Not verified yet").

## The site
- It's an AngularJS 1.x single-page app. Every page is a template under `app/student/...`.
- It blocks browser developer tools (`disable-devtool.min.js`), so automated browsers
  get a "Developer tools are not allowed" screen. A native app talking to the
  API directly isn't affected by this.
- All API calls are `POST` with JSON (a few are `GET`). Responses look like this:
  `{ output: { data: ..., errors: [{ msg }] } }`.
- The session lives in a **cookie** set at login. No auth header is used. A `401`
  means the session expired. To check a session: `GET /api/sessionvalidate`.
  To log out: `POST /api/logout`.

## Login
`POST https://student.camu.in/login/validate`
```json
{ "Email": "<email>", "pwd": "<password>", "dtype": "w" }
```
Possible results in `output.data`:
| Result | Meaning |
|---|---|
| `code: INVALID_CRED` (+ `retry`) | Wrong password. 3 failures locks the account for 15 min |
| `code: ACC_LOCKED` (+ `unLockTime`) | The account is locked |
| `code: INCRT_CRD` / `LGN_MTHD_NT_ALWD` | Wrong credentials / this login method is disabled |
| `code: MFA_REQUIRED` / `MFA_SETUP_REQUIRED` | An authenticator-app (TOTP) code is needed |
| `logindetails.enblMfa && portalMfa` | An email or SMS OTP step is needed |
| `logindetails` + `progressionData` | Success |

Other ways to log in: passwordless OTP (`/api/login/create-login-otp` → `/api/login/verify-otp`),
Google ID token (`t` + `authSrc` on the same `/login/validate`), Microsoft (MSAL), and Keycloak.
**We still need to find out which of these Woxsen uses.**

## IDs every data call needs
After login the app keeps `LoginDetails` (`_id` = `LginId`, `InId`) and
`progressionData[0]`, which holds:
`InId, PrID, CrID, DeptID, SemID, AcYr, SecID, StuID, CrsPlan, _id (CmProgID)`.
Almost every call sends some of these.

## Useful endpoints (all under `/api`)
| Feature | Endpoint | Body (main fields) |
|---|---|---|
| Attendance | `/Attendance/getDtaForStupage` | progression ids + `isForWeb:true, isFrAbLg:true` |
| Timetable (week) | `/getStudentTimetable` | `InId, StuID` |
| Timetable (range) | `/Timetable/get` | `PrID, CrID, AcYr, DeptID, SemID, SecID, start, end, schdlTyp` |
| Exam schedule | `/ExamSchdl/getExamSchdl` | progression ids + `getRange`, `LginId`, `isFromWeb:true` |
| Exam results | `/ExamResult/getResultsPerExam` | `SchdlId, AcYr, StuID, InId` |
| Final / semester result | `/ExamResult/get-final-result-by-student` | `studId, InId, lastReslt, semId, planID` |
| Transcript | `/transcript/fetchDetails` | `InId, StuID, CrsPlan` |
| Announcements | `/Announcement/getbyDayerangeandInId` | `InIds[], date, LginId` |
| Holidays / events | `/HolidayDefinition/getUpcomingEvents` | progression ids + `HlTyp: Holiday/Event`, `getRange` |
| Assignments | `/Assignment/getAssignment` | progression ids |
| Fees / bills | `/billingSchedule/getByStudID` | `LginId, StudID, InId, isFrmWeb:true` |
| Payment history | `/billingPayment/getPaymentsByStudID/` | — |
| Profile | `/getStudentDetailById/` | — |
| Course content | `/TeachContent/getTeachContent` | — |
| Leave | `/Leave/getAllleave/`, `/Leave/crtLv` | — |
| Notices | `/notice-board/load-circulr-info` | — |
| ID card | `/get-stu-id-card` | — |
| Files / images | `GET /camu_attachment/get/<id>` | — |

The full list has about 260 endpoints, all in the `UrlService` factory in `combined.min.js`.

## Plan for the app
Have a hidden WebView or HTTP client log in to `/login/validate`, keep the cookie, call the
JSON endpoints above, and draw a new native UI. Plain HTTP calls are more reliable and faster.
Keeping a hidden WebView is a fallback if the API pushes back.

## Not verified yet
- The real response JSON for each endpoint. This needs a logged-in session: you log in
  in the app or a script, and we capture the responses. I never see or type your password.
- Which login method Woxsen uses (password, OTP, Microsoft, or MFA).
- Whether the API checks headers such as `Origin` or `Referer`, or a device fingerprint.

## Verified with a real login (2026-11-28)
Logging in with email and password via `/login/validate` works. Woxsen didn't ask for a TOTP or OTP code.
A plain HTTP client with the cookie works, and the API doesn't push back.

| Endpoint | Status | What comes back |
|---|---|---|
| Attendance | ✅ | `OvrAllPrcntg`, `OvrAllPCnt/OvrAllCnt`, `subjectList[]` (`SubjNm, SubjCd, prsentCnt, absentCnt, all, prsPercnt`) |
| Timetable (range) | ✅ | `[0].Periods[]` (`start, end, FrTime, SubNa, StaffNm, Location`) + `Holiday[]`. Note that `SecID` only appears here |
| Timetable (week) `/getStudentTimetable` | ⏱ times out | Use the range version instead |
| Final result | ✅ | `aFinalData[]` (one entry per semester: `semNm, SemID, ExMnth`). Details come from a second call with `vwStus:"vw"` |
| Fees | ✅ | `billSchdls[]` |
| Notices | ✅ | list of (`name, ctgryNm, CrAtNm, vldTil, attchId, attchNm`). The attachment is at `/camu_attachment/get/<attchId>` |
| Leave | ✅ | list |
| Exam schedule, announcements, holidays, feed | ✅ | currently empty for this account |
| Assignments, transcript | 403 | Not allowed for this account, or the body needs more fields |

The login response holds a lot of sensitive personal data (national ID, family details).
The app should keep only the IDs and display fields it needs.

## Leave: apply and cancel (from the code and your 29 real leaves)
**Apply:** `POST /api/Leave/crtLv`
```json
{ "PerTy": "Student", "PerId": "<StuID>", "PerNm": "<FNa> <LNa>", "InId": "<InId>",
  "LvTy": "Leave",            // or "On Duty", "Medical Leave"
  "Rson": "Visiting home",
  "FrDt": "2026-12-01", "ToDt": "2026-12-02",   // yyyy-mm-dd
  "PtAb": "2026-12-02", "Sson": "AM",           // optional: half day (AM/PM) on the PtAb date
  "periods": ["<PeriodId>"],                     // optional: only some periods
  "Attachments": [] }
```
Possible replies: success, `DAY_IS_HOLIDAY`, `SUSPEND_STUDENT`, `LEAVE_CANNOT_BE_APPLIED_ATTENDANCE_PRESENT`.
To get the periods for a date: `/api/Timetable/get` with `getUniqPrds:true`. The answer is in `[0].Periods[]._id`.
**List:** `POST /api/Leave/getAllleave/` with `{StuID}`. Each leave has `Stus` = Submitted / Approved / Cancelled.
**Cancel:** `GET /api/Leave/changeStus/<_id>/<refId>`

## Gate pass (mapped 2026-11-28 from Camu's newer interface, www.mycamu.co.in/v2)
The form lives in the newer React interface (also what the MyCamu Lite app shows), not the old portal.
It uses the same backend. A gate pass is the leave-create request with the leave fields left empty.

**Apply:** `POST /api/Leave/crtLv`. Camu+ sends one request per day:
```json
{ "PerTy": "Student", "PerId": "<StuID>", "PerNm": "<FNa> <LNa>", "InId": "<InId>", "HstleReq": "true",
  "LvTy": "", "Rson": "", "PtAb": "", "Sson": "", "FrDt": "", "ToDt": "", "periods": [], "Attachments": [],
  "GateOutPass": true,
  "passTy": "<gate pass type id>",            // WEEK_END_PASS = 67495470e9277a2c034e1f31 for Woxsen
  "loggedInId": "<logindetails._id>",
  "frdt": "2026-12-03T06:00:00Z",            // campus wall-clock time written with a Z
  "todt": "2026-12-03T21:00:00Z",
  "rson": "Outing", "atcmnt": [], "timezoneOffSet": 330 }
```
Replies (`output.data.code`): `ONLY_GATEPASS_CRTD` (success), `DUP_GATEPASS_EXISTS`, `WRONG_TIME_RANGE`,
`NOT_WITHIN_TIME`, `DAY_IS_HOLIDAY`, `STUD_HLD_IN_CLR`, `LV_NEEDED`, `LEAVE_MISSING_ON_WORKING_DAY`.
`CONFIG_DAYS_CROSSED` comes back as an HTTP error body (`error.errors.code`).

**Types:** `POST /api/gatepasses/fetch-gatepasses-types` returns `gTypes[]` (`passCd`, `frTm`/`toTm`, `iSDPss` same-day, `isManDoc`).
It returned an empty list from student.camu.in, so Camu+ falls back to the `passTy` of your latest weekend pass.
**List:** `POST /api/Leave/getAllleave/` with `{StuID, isFrmReact: true}`. Gate passes have `isGatepass: true`, `passTyCode`,
`passTy`, `frdt`, `todt`, `rson`, and `status` = SUB / APPRVD / REJ / CNCL / EXP / CMPT.
**Your history:** 48 weekend passes, almost all single-day, applied Thursday to Sunday, with the reason "Outing".

## Parent login + gate pass approval (mapped 2026-11-28 from mycamu.co.in/v2)
Camu gate passes need parent approval (`prntAp`) and then warden/staff approval (`stfAp`).
A parent logs in (same `/login/validate`, their own email+password → `logindetails.Type` = "parent",
and `progressionData`/`Student[]` link to the child). The parent then approves:

**Approve / reject:** `POST /api/gatepasses/change-gatepasses-status`
```json
{ "id": "<gate pass _id>", "roll": "parent", "action": "Approve",   // or "Reject"
  "PerId": "<student StuID>", "loggedInId": "<parent logindetails._id>" }
```
Reply `output.data.code`: `STATUS_UPDTD_SUCC` (ok), `DUPLICATE_STATUS` (already set),
`TYPENOT_FOUND`, `DAYSCHOLAR_STUDENT` (day scholars can't be approved).
Only parent approval is the parent's to give; warden/staff approval (`stfAp`) stays with staff.
The parent session must be kept apart from the student session (separate cookie store),
or logging in as the parent knocks the student out.

## Per-class attendance log (for expandable subjects)
`POST /api/getAttendanceByAttTypAndSubj`  body `{ CmProgID, isFE: true, AttenTy: ["PerAtt"], SubID: "<subject SubjId>" }`
→ `output.data` is a list of `{ ForDate, FrTime, ToTime, present: true|false }`, one per held class.
The subject counts come from `/Attendance/getDtaForStupage` (`prsentCnt`, `absentCnt`, `leaveCnt`, `onDutyCnt`, `all`, `SubjId`).
