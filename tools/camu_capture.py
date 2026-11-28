#!/usr/bin/env python3
"""Use the saved Camu session to fetch sample data from each endpoint.
Saves raw responses to .camu_session/samples/<name>.json and prints a short status line for each."""
import datetime as dt
import http.cookiejar
import json
import os
import sys
import urllib.request

BASE = "https://student.camu.in"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
S = os.path.join(ROOT, ".camu_session")
OUT = os.path.join(S, "samples")
os.makedirs(OUT, exist_ok=True)

jar = http.cookiejar.MozillaCookieJar(os.path.join(S, "cookies.txt"))
jar.load(ignore_discard=True, ignore_expires=True)
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
login = json.load(open(os.path.join(S, "login.json")))
ld, pg = login["logindetails"], login["progressionData"][0]

H = {"Content-Type": "application/json;charset=UTF-8", "Accept": "application/json, text/plain, */*",
     "Origin": BASE, "Referer": BASE + "/", "User-Agent": "Mozilla/5.0 (Linux; Android 15) Chrome/131.0 Mobile"}


def call(path, body=None, method="POST"):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, headers=H, method=method)
    try:
        with opener.open(req, timeout=40) as r:
            raw = r.read().decode(errors="replace")
            return r.status, raw
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode(errors="replace")
    except Exception as e:
        return 0, f"ERROR {type(e).__name__}: {e}"


prog = {k: pg.get(k) for k in ("InId", "PrID", "CrID", "DeptID", "SemID", "AcYr", "SecID", "StuID")}
prog["CmProgID"] = pg.get("_id")
today = dt.date.today()
monday = today - dt.timedelta(days=today.weekday())

jobs = {
    "sessionvalidate": ("/api/sessionvalidate", None, "GET"),
    "attendance": ("/api/Attendance/getDtaForStupage", {**prog, "isFE": True, "isForWeb": True, "isFrAbLg": True}),
    "timetable_week": ("/api/getStudentTimetable", {"InId": pg["InId"], "StuID": pg["StuID"]}),
    "timetable_range": ("/api/Timetable/get", {**prog, "start": monday.isoformat(),
                        "end": (monday + dt.timedelta(days=6)).isoformat(), "schdlTyp": "slctdSchdl"}),
    "exam_schedule": ("/api/ExamSchdl/getExamSchdl", {**prog, "getRange": "all", "isFE": True,
                      "LginId": ld["_id"], "isFromWeb": True}),
    "announcements": ("/api/Announcement/getbyDayerangeandInId", {"InIds": [pg["InId"]],
                      "date": dt.datetime.utcnow().isoformat() + "Z", "LginId": ld["_id"]}),
    "holidays": ("/api/HolidayDefinition/getUpcomingEvents", {**prog, "HlTyp": "Holiday", "getRange": "all"}),
    "events": ("/api/HolidayDefinition/getUpcomingEvents", {**prog, "HlTyp": "Event", "getRange": "all"}),
    "assignments": ("/api/Assignment/getAssignment", {**prog}),
    "bills": ("/api/billingSchedule/getByStudID", {"LginId": ld["_id"], "StudID": pg["StuID"],
              "InId": pg["InId"], "isFrmWeb": True}),
    "final_result": ("/api/ExamResult/get-final-result-by-student", {"studId": pg["StuID"], "InId": pg["InId"],
                     "lastReslt": True, "planID": pg.get("CrsPlan")}),
    "transcript": ("/api/transcript/fetchDetails", {"InId": pg["InId"], "StuID": pg["StuID"], "CrsPlan": pg.get("CrsPlan")}),
    "notices": ("/api/notice-board/load-circulr-info", {"InId": pg["InId"], "LginId": ld["_id"], "StuID": pg["StuID"]}),
    "feed": ("/api/Notification/getFeed", {**prog, "LginId": ld["_id"]}),
    "leaves": ("/api/Leave/getAllleave/", {**prog}),
}

only = set(sys.argv[1:])
for name, job in jobs.items():
    if only and name not in only:
        continue
    path, body = job[0], job[1]
    method = job[2] if len(job) > 2 else "POST"
    status, raw = call(path, body, method)
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        f.write(raw)
    try:
        j = json.loads(raw)
        out = (j.get("output") or {}) if isinstance(j, dict) else {}
        d = out.get("data")
        err = out.get("errors")
        kind = f"list[{len(d)}]" if isinstance(d, list) else (f"dict{list(d.keys())[:8]}" if isinstance(d, dict) else repr(d)[:60])
        print(f"{status} {name:16} data={kind} {'errors=' + json.dumps(err)[:120] if err else ''}")
    except Exception:
        print(f"{status} {name:16} non-JSON ({len(raw)} bytes): {raw[:100]!r}")
