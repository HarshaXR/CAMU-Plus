#!/usr/bin/env python3
"""Log in to student.camu.in from the terminal and save the session cookie.

Your password is typed here (hidden) and sent only to student.camu.in.
It is never written to disk. What gets saved, in .camu_session/:
  cookies.txt  - the session cookie
  login.json   - Camu's login response (your profile and course ids)
"""
import getpass
import http.cookiejar
import json
import os
import sys
import urllib.request

BASE = "https://student.camu.in"
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(HERE), ".camu_session")
UA = ("Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")

os.makedirs(OUT, exist_ok=True)
jar = http.cookiejar.MozillaCookieJar(os.path.join(OUT, "cookies.txt"))
opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))


def post(path, body):
    req = urllib.request.Request(
        BASE + path,
        data=json.dumps(body).encode(),
        headers={
            "Content-Type": "application/json;charset=UTF-8",
            "Accept": "application/json, text/plain, */*",
            "Origin": BASE,
            "Referer": BASE + "/",
            "User-Agent": UA,
        },
        method="POST",
    )
    with opener.open(req, timeout=30) as r:
        return json.loads(r.read().decode() or "{}")


def data_of(resp):
    return ((resp or {}).get("output") or {}).get("data") or {}


def finish(d):
    jar.save(ignore_discard=True, ignore_expires=True)
    with open(os.path.join(OUT, "login.json"), "w") as f:
        json.dump(d, f, indent=2)
    ld = d.get("logindetails") or {}
    name = ld.get("Name") or ld.get("FNa") or ""
    print(f"\n✅ Logged in{(' as ' + name) if name else ''}. Session saved to .camu_session/")
    print("   You can close this tab and tell Claude you're done.")
    sys.exit(0)


def ask_code(prompt):
    return input(prompt).strip()


def totp_flow(code):
    if code == "MFA_SETUP_REQUIRED":
        print("\nCamu wants you to set up an authenticator app first.")
        print("Please do that once on student.camu.in in your normal browser, then run this again.")
        sys.exit(1)
    while True:
        c = ask_code("Authenticator code (6 digits, or a backup code): ")
        body = {"code": c} if c.isdigit() and len(c) == 6 else {"backupCode": c}
        d = data_of(post("/api/login/mfa/verify", body))
        if d.get("logindetails"):
            finish(d)
        print("  ✗", d.get("message") or d.get("code") or "That code didn't work, try again.")


def otp_flow(ld):
    email_ok, sms_ok = ld.get("prtMfaEmail"), ld.get("prtMfaSms")
    kind = "email" if email_ok and not sms_ok else "sms" if sms_ok and not email_ok else None
    if not kind:
        kind = "sms" if input("Send the code by (e)mail or (s)ms? [e]: ").strip().lower().startswith("s") else "email"
    r = data_of(post("/api/login/create-login-otp", {"type": kind}))
    print(f"Code sent by {kind}." if r.get("code") != "OTP_ALREADY_SENT" else "A code was already sent, use that one.")
    while True:
        d = data_of(post("/api/login/verify-otp", {"otp": ask_code("Enter the code: ")}))
        if d.get("logindetails"):
            finish(d)
        if d.get("code") in ("MFA_REQUIRED", "MFA_SETUP_REQUIRED"):
            totp_flow(d["code"])
        print("  ✗ That code didn't work, try again.")


def main():
    print("Camu login (your password is hidden while you type and never saved)\n")
    email = input("Camu email / username: ").strip()
    pwd = getpass.getpass("Password: ")
    resp = post("/login/validate", {"Email": email, "pwd": pwd, "dtype": "w"})
    pwd = None
    d = data_of(resp)
    code = d.get("code")

    if code == "INVALID_CRED":
        print(f"✗ Wrong password ({d.get('retry')}/3). 3 misses locks the account for 15 min.")
        sys.exit(1)
    if code == "ACC_LOCKED":
        print(f"✗ Account locked. Try again in {d.get('unLockTime', 'a few')} min.")
        sys.exit(1)
    if code in ("INCRT_CRD", "LGN_MTHD_NT_ALWD"):
        print("✗", d.get("message") or "Login failed. Check your email and password.")
        sys.exit(1)
    if code in ("MFA_REQUIRED", "MFA_SETUP_REQUIRED"):
        totp_flow(code)
    if d.get("message") and not d.get("logindetails"):
        print("✗", d["message"])
        sys.exit(1)

    ld = d.get("logindetails") or {}
    if ld.get("enblMfa") and ld.get("portalMfa") and ld.get("Type") in ("student", "parent"):
        otp_flow(ld)
    if ld:
        finish(d)

    print("✗ Unexpected response from Camu:")
    print(json.dumps(resp, indent=2)[:1500])
    sys.exit(1)


if __name__ == "__main__":
    import traceback
    import urllib.error
    try:
        main()
    except KeyboardInterrupt:
        print("\nCancelled.")
    except urllib.error.HTTPError as e:
        body = e.read().decode(errors="replace")[:2000]
        msg = f"HTTP {e.code} from {e.url}\n{body}"
        print("✗", msg)
        open(os.path.join(OUT, "last_error.txt"), "w").write(msg)
    except Exception:
        msg = traceback.format_exc()
        print("✗ Error:\n" + msg)
        open(os.path.join(OUT, "last_error.txt"), "w").write(msg)
