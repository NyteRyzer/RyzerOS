#!/usr/bin/env python3
"""Runs Shelf Home in an emulator: pictures of everything, or the stress checks. Exits 1 if a check fails.

    python3 tools/shelf_shots.py pictures|stress RYZER.apk DEMO_DIR OUT_DIR [ANOTHER.apk]
"""
import json
import re
import subprocess
import sys
import time
from pathlib import Path

PART, APK, DEMO, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]), Path(sys.argv[4])
PKG = "com.ryzer.os"
KEY = {"up": 19, "down": 20, "left": 21, "right": 22, "a": 96, "b": 97, "x": 99, "y": 100, "l": 102, "r": 103, "start": 108, "select": 109}
LONG = "The Extraordinarily Long Adventure of the Clockwork Lighthouse Keeper (USA).gba"
TWO, ONE, SMALL, WIDE = "960x1440", "960x720", "640x480", "1280x720"
fails = []


def adb(*a, raw=False, check=False, timeout=120):
    r = subprocess.run(["adb", *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=timeout, check=check)
    return r.stdout if raw else r.stdout.decode(errors="replace")


def sh(cmd, **k):
    return adb("shell", cmd, **k)


def expect(ok, what):
    print("ok  " if ok else "MISS", what, flush=True)
    if not ok:
        fails.append(what)


def pid():
    return sh(f"pidof {PKG}").strip()


def log():
    return adb("logcat", "-d", "-v", "brief")


def config(**extra):
    base = json.loads((DEMO / "configs" / "home.json").read_text())
    f = DEMO / "configs" / "shelf-now.json"
    f.write_text(json.dumps({**base, "homeLayout": "shelf", "consoleStyle": "shelf", "shelfLight": "day", "quality3d": "high", **extra}))
    adb("push", str(f), "/sdcard/RyzerOS/config.json")


def start(steps="", **extra):
    sh(f"am force-stop {PKG}"); config(**extra)
    adb("logcat", "-c")
    sh(f"am start -n {PKG}/.MainActivity --es showcase 'clearsystem{',' + steps if steps else ''}'")
    wait_for("SHOWN 0", 25); wait_for("PICTURES ", 25)


def wait_for(text, seconds):
    end = time.time() + seconds
    while time.time() < end:
        if text in log():
            return True
        time.sleep(.5)
    return False


def front():
    sh(f"am start -n {PKG}/.MainActivity")


def keys(names, gap=.5):
    for k in names.split():
        sh(f"input keyevent {KEY[k]}"); time.sleep(gap)


def displays():
    return re.findall(r"^Display (\d+)", sh("dumpsys SurfaceFlinger --display-id"), re.M)


def shot(name):
    for i, d in enumerate(displays() or [""]):
        data = adb("exec-out", "screencap", "-p", *(["-d", d] if d else []), raw=True)
        at = data.find(b"\x89PNG")
        if at >= 0:
            (OUT / f"{name}{'' if i == 0 else '-screen' + str(i)}.png").write_bytes(data[at:])


def room_there(name, halves=2):
    """By day: whether each picture shows a lit room, not black and not one flat colour."""
    from PIL import Image, ImageStat
    p = OUT / f"{name}.png"
    if not p.exists():
        return False
    im = Image.open(p).convert("L"); w, h = im.size
    for k in range(halves):
        part = im.crop((0, int(h * (k + .2) / halves), int(w * (.45 if halves == 2 and k == 0 else 1)), int(h * (k + .9) / halves)))
        st = ImageStat.Stat(part)
        if st.mean[0] < 60 or st.stddev[0] < 8:
            print("   ", name, "part", k, "mean", round(st.mean[0]), "spread", round(st.stddev[0]))
            return False
    return True


def crash_file():
    t = sh("cat /sdcard/RyzerOS/crash.txt").strip()
    if not t or "No such file" in t:
        return ""
    expected = ("Launch attempt failed for", "Update check failed", "Update download failed")
    return "\n\n".join(e for e in t.split("\n\n") if e.strip() and not any(x in e for x in expected))


def no_errors(when):
    text = log(); (OUT / f"log-{re.sub('[^a-z0-9]+', '-', when)}.txt").write_text(text)
    bad = [l for l in text.splitlines() if ("AndroidRuntime" in l and "E/" in l) or "GL_ERROR" in l or "RyzerRoom" in l and "FAILED" in l
           or "Fatal signal" in l or "F/DEBUG" in l or f"ANR in {PKG}" in l]
    c = crash_file()
    if bad or c:
        print("\n".join(bad[:30]), "\n", c[:3000])
    expect(not bad and not c, f"no errors: {when}")


def setup():
    OUT.mkdir(parents=True, exist_ok=True)
    adb("wait-for-device"); adb("root"); time.sleep(3); adb("wait-for-device")
    sh("settings put global auto_time_zone 0"); sh("setprop persist.sys.timezone America/Chicago"); sh("service call alarm 3 s16 America/Chicago")
    adb("install", "-r", "-g", APK, check=True)
    for more in sys.argv[5:]:
        adb("install", "-r", more, check=True)
    sh("service call notification 1"); sh(f"appops set --uid {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh("settings put secure immersive_mode_confirmations confirmed"); sh("settings put global overlay_display_devices none")
    sh(f"cmd notification allow_listener {PKG}/{PKG}.RyzerNotificationService")
    sh("settings put system screen_off_timeout 1800000"); sh("svc power stayon true")
    # Nothing else may put a "isn't responding" window over the pictures
    sh("settings put global hide_error_dialogs 1")
    (DEMO / "ROMs" / "gba" / LONG).write_bytes(b"\0" * 1024)
    adb("push", str(DEMO / "ROMs"), "/sdcard/"); sh("mkdir -p /sdcard/RyzerOS /sdcard/EmptyRoms")
    adb("push", str(DEMO / "RyzerOS" / "state.json"), "/sdcard/RyzerOS/state.json")
    start(); time.sleep(8)      # the first start scans the library and writes its files


def pictures():
    def pic(name, steps="", press="", wait=3, **extra):
        start(steps, **extra); time.sleep(3 + wait); keys(press); time.sleep(2 if press else 0); shot(name)

    for light in ("day", "night"):
        for i, tab in enumerate(("continue", "systems", "collections", "android", "tools")):
            pic(f"{light}-{i}-{tab}", f"light:{light},tab:{i}", ["right", "right right", "down", "", "right"][i], shelfLight=light)
    pic("tablet", "tab:3", "right a start down a b left a")       # moves the phone's first app to the tablet, then opens the tablet
    pic("phone", "tab:3", "right a right down")
    pic("paused", "paused"); pic("kid", "tab:0", kidMode=True); pic("empty", romDirs=["/sdcard/EmptyRoms"])
    pic("menu", "settings", "down"); pic("search-long-title", "tab:1", shelfLight="night")
    pic("low", "tab:1", "right", quality3d="low")
    sh(f"wm size {ONE}"); pic("one-screen", "tab:1", "right right"); pic("one-screen-tablet", "tab:3", "a")
    sh(f"wm size {SMALL}"); pic("one-screen-640", "", "right"); pic("one-screen-640-tools", "tab:4")
    sh(f"wm size {WIDE}"); pic("wide", "tab:1", "down right", shelfLight="night")
    # A Thor: the menus on the 1240x1080 screen, the game on the big one
    sh("wm size 1240x1080"); sh("settings put global overlay_display_devices 1920x1080/320"); time.sleep(5)
    pic("thor", "tab:1", "right"); pic("thor-phone", "tab:3", "right a")
    sh("settings put global overlay_display_devices none"); sh("wm size reset"); time.sleep(2)
    for n, halves in (("day-0-continue", 2), ("day-1-systems", 2), ("one-screen", 1)):
        expect(room_there(n, halves), f"the room is in {n}")
    no_errors("pictures")


def stress():
    # Menus and other apps over the shelf
    start(); time.sleep(4); shot("before"); expect(room_there("before"), "the room is shown")
    me = pid()
    for _ in range(20):
        keys("select b", .35)
    time.sleep(2); shot("after-menus"); expect(pid() == me and room_there("after-menus"), "20 menus opened and closed")
    lost = 0
    for i in range(20):
        sh("am start -a android.settings.SETTINGS"); time.sleep(.8); front(); time.sleep(2); shot("return"); there = room_there("return")
        if not there:
            lost += 1; (OUT / "return.png").replace(OUT / f"lost-{i}.png")
    expect(pid() == me and lost == 0, f"left and came back 20 times ({lost} times without a picture after 2 s)")
    for _ in range(5):
        sh("settings put global overlay_display_devices 640x480/160"); time.sleep(2.5)
        sh("settings put global overlay_display_devices none"); time.sleep(2.5)
    time.sleep(2); shot("after-screens"); expect(pid() == me and room_there("after-screens"), "the second screen came and went 5 times")
    no_errors("menus, leaving, screens")

    # Random input
    for seed in (42, 7):
        start(); time.sleep(4); me = pid()
        out = sh(f"monkey -p {PKG} --pct-syskeys 0 --pct-appswitch 0 --throttle 40 -s {seed} -v 1000", timeout=240)
        expect("Monkey finished" in out and "CRASH" not in out and "NOT RESPONDING" not in out and pid() == me, f"1,000 random inputs, seed {seed}")
        no_errors(f"random input {seed}")

    # 5,000 games
    sh("mkdir -p /sdcard/Big/snes /sdcard/Big/gba /sdcard/Big/psx; for s in snes:sfc gba:gba psx:chd; do i=0; while [ $i -lt 1667 ]; do echo x > \"/sdcard/Big/${s%%:*}/Game Number $i (USA).${s##*:}\"; i=$((i+1)); done; done", timeout=240)
    adb("push", str(DEMO / "RyzerOS" / "state.json"), "/sdcard/RyzerOS/state.json")
    start(romDirs=["/sdcard/Big"]); found = wait_for("SHELVES 5001 games", 60); time.sleep(5)
    print("\n".join(l for l in log().splitlines() if "RyzerRoom" in l))
    expect(found, "5,001 games on the shelves")
    times = []      # the middle one of three: now and then the emulator is busy with something else
    for _ in range(3):
        sh(f"am force-stop {PKG}"); time.sleep(1); adb("logcat", "-c"); began = time.time(); front()
        ready = wait_for("SHELVES 5001 games", 30) and wait_for("SHOWN 0", 10); times.append(time.time() - began if ready else 99)
    print("starts:", [round(t, 1) for t in times]); wait_for("PICTURES ", 20)
    took = sorted(times)[1]; expect(took < 5, f"5,001 games: shelf there in {took:.1f} s")
    p = re.search(r"PICTURES (\d+) ms", log()); expect(p and int(p.group(1)) < 5000, f"every picture there after {p and p.group(1)} ms")
    m = re.search(r"SHELVES 5001 games (\d+) ms", log()); expect(m and int(m.group(1)) < 250, f"shelves built in {m and m.group(1)} ms")
    time.sleep(3); keys("r right right right down down up", .4); time.sleep(3); shot("5000-games")
    mem = re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PKG}")); mb = int(mem.group(1)) // 1024 if mem else 0
    expect(0 < mb < 350, f"memory {mb} MB"); no_errors("5,000 games")

    # No 3D on this device: Blades, and one message
    start("roomfail"); time.sleep(5); shot("3d-off"); me = pid()
    n = len(re.findall("RyzerRoom.*FAILED", log())); expect(bool(me) and n == 1, f"3D switched off by a fault once ({n})")
    keys("select b right"); expect(pid() == me, "Ryzer goes on without 3D")
    sh("rm -f /sdcard/RyzerOS/crash.txt")


if __name__ == "__main__":
    setup()
    {"pictures": pictures, "stress": stress}[PART]()
    print("FAILED:\n  " + "\n  ".join(fails) if fails else "All checks passed")
    sys.exit(1 if fails else 0)
