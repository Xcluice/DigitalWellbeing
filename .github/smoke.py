"""Drives the release APK on an emulator: add a goal, lock an app, finish the goal, open the app."""
import os, re, subprocess, time, xml.etree.ElementTree as ET

PKG = "com.xcluice.digitalwellbeing"
os.makedirs("shots", exist_ok=True)

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, text=True).stdout

def sh(cmd):
    return adb("shell", cmd)

def shot(name):
    with open(f"shots/{name}.png", "wb") as f:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f)

def nodes():
    sh("uiautomator dump /sdcard/u.xml")
    x = adb("exec-out", "cat", "/sdcard/u.xml")
    return list(ET.fromstring(x).iter("node")) if x.startswith("<") else []

def find(text, tries=10, scroll=False):
    for _ in range(tries):
        # exact matches first, so a button wins over a sentence that mentions it
        for n in sorted(nodes(), key=lambda n: n.get("text", "").lower() != text.lower()):
            if text.lower() in n.get("text", "").lower():
                a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
                return (a + c) // 2, (b + d) // 2, n.get("text")
        if scroll:
            sh("input swipe 500 1500 500 900 300")
        time.sleep(1)
    shot("failed")
    print([n.get("text") for n in nodes() if n.get("text")])
    raise SystemExit(f"not on screen: {text}")

def tap(text, **kw):
    x, y, _ = find(text, **kw)
    sh(f"input tap {x} {y}")
    time.sleep(1.5)

adb("install", "app/build/outputs/apk/release/app-release.apk")
sh(f"appops set {PKG} GET_USAGE_STATS allow")
sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
sh(f"settings put secure enabled_accessibility_services {PKG}/{PKG}.TimerService")
sh("settings put secure accessibility_enabled 1")
adb("logcat", "-c")
sh(f"am start -n {PKG}/.StudyActivity")
time.sleep(5)
find("day streak")
shot("1-home")

tap("New goal")
sh("input text Maths")
tap("Add")
find("Maths")

tap("Reward apps")
tap("Clock", tries=25, scroll=True)
tap("Save")
# uiautomator pauses accessibility services while it reads the screen, so the lock is checked with dumpsys.
def open_clock():
    sh("input keyevent HOME")
    time.sleep(8)
    sh("monkey -p com.android.deskclock -c android.intent.category.LAUNCHER 1")
    time.sleep(6)

def locked():
    return "ACCESSIBILITY_OVERLAY" in sh("dumpsys window windows")

open_clock()
shot("2-locked")
if not locked():
    print("DIAG focus:", sh("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'"))
    print("DIAG a11y:", sh("dumpsys accessibility | grep -iE 'bound|enabled|crashed|binding|digitalwellbeing'"))
    print("DIAG windows:", sh("dumpsys window windows | grep -E 'Window #|ty='"))
    print("DIAG log:", adb("logcat", "-d", "-s", "AndroidRuntime:E", "ActivityTaskManager:I")[-5000:])
    sh(f"am start -n {PKG}/.StudyActivity")
    time.sleep(2)
    print("DIAG home:", [n.get("text") for n in nodes() if n.get("text")])
    raise SystemExit("reward app was not locked")
sh("input keyevent BACK")
time.sleep(2)
sh(f"am start -n {PKG}/.StudyActivity")

time.sleep(200)  # 3 claimable minutes, which earns 1
tap("Maths")
shot("3-time")
tap("Done")
find("Done in")
time.sleep(2)
shot("4-earned")

open_clock()
shot("5-unlocked")
if locked():
    raise SystemExit("still locked after earning time")

sh(f"am start -n {PKG}/.StudyActivity")
time.sleep(2)
tap("Screen time")
find("Settings")
shot("6-screen-time")
tap("Settings")
find("YouTube Shorts")
shot("7-settings")

log = adb("logcat", "-d", "-b", "crash")
if PKG in log:
    print(log)
    raise SystemExit("the app crashed")
print("SMOKE TEST PASSED")
