#!/usr/bin/env python3
"""Runs Shelf Home in an emulator: pictures of everything, the stress checks, starting games, or the menu in games. Exits 1 if a check fails.

    python3 tools/shelf_shots.py pictures|stress|play|menu RYZER.apk DEMO_DIR OUT_DIR [ANOTHER.apk]
"""
import json
import re
import subprocess
import sys
import time
from pathlib import Path

PART, APK, DEMO, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]), Path(sys.argv[4])
PKG = "com.ryzer.os"
KEY = {"up": 19, "down": 20, "left": 21, "right": 22, "a": 96, "b": 97, "x": 99, "y": 100, "l": 102, "r": 103, "l2": 104, "start": 108, "select": 109}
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
    f.write_text(json.dumps({**base, "homeLayout": "shelf", "consoleStyle": "shelf", "shelfLight": "day", "quality3d": "high", "launchAnim": True, **extra}))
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
    top = re.search(r"mCurrentFocus=.*", sh("dumpsys window"))
    if PKG not in (top.group(0) if top else ""):
        print("    on top in", name + ":", top.group(0) if top else "?", flush=True)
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
    sh("settings put global hide_error_dialogs 1")   # the emulator's own launcher sometimes hangs; Ryzer's hangs are found in the log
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

    sh("dumpsys battery unplug; dumpsys battery set level 78")
    for light in ("day", "night"):
        for i, tab in enumerate(("continue", "systems", "collections", "android", "tools")):
            pic(f"{light}-{i}-{tab}", f"light:{light},tab:{i}", ["right", "right right", "down", "", "right"][i], shelfLight=light)
    pic("tablet", "tab:3", "right a start down a b left a")       # moves the phone's first app to the tablet, then opens the tablet
    pic("phone", "tab:3", "right a right down")
    pic("paused", "paused"); pic("kid", "tab:0", kidMode=True); pic("empty", romDirs=["/sdcard/EmptyRoms"])
    pic("menu", "settings", "down"); pic("offer", "offer"); pic("study", "room:2,tab:1", "right right", shelfLight="night"); pic("beach", "room:4,tab:1", "right"); pic("my-shelf", "room:3,tab:1,myshelf"); pic("search-long-title", "tab:1", shelfLight="night")
    for light, room in (("day", 0), ("night", 0), ("day", 1), ("day", 4), ("night", 5)):
        pic(f"menu-{light}-{room}", f"room:{room},settings", "down", shelfLight=light)
    pic("menu-tools", "room:1,tools"); pic("menu-search", "search:mario"); pic("menu-stats", "stats", shelfLight="night"); pic("menu-info", "info:snes"); pic("menu-options", "tab:1", "start")
    pic("menu-theme", "settings", "down", roomMenus=False); pic("plain", "tab:1", shelfConsoles=False, shelfLabels=False, shelfMarks=False)
    pic("stickers", "marks,tab:1", "right"); pic("jump-list", "tab:1", "l2 right down")
    start("tab:1"); time.sleep(4); shot("jump-before"); keys("l2 right right down a"); time.sleep(3); shot("jump-after"); a, b = (OUT / f"jump-{x}.png" for x in ("before", "after"))
    from PIL import Image, ImageChops, ImageStat
    moved = sum(ImageStat.Stat(ImageChops.difference(Image.open(a).convert("RGB"), Image.open(b).convert("RGB"))).mean); expect(moved > 5 and room_there("jump-after"), f"L2, then A: on another shelf ({moved:.0f})")
    pic("low", "tab:1", "right", quality3d="low")
    sh(f"wm size {ONE}"); pic("one-screen", "tab:1", "right right"); pic("one-screen-tablet", "tab:3", "a"); pic("one-screen-jump-list", "tab:1", "l2"); pic("one-screen-menu", "settings", "down"); pic("one-screen-my-shelf", "room:4,tab:1,myshelf")
    sh("dumpsys battery set level 18"); pic("one-screen-battery-low", "tab:1"); sh("wm size reset"); pic("battery-low", "tab:0")
    sh("dumpsys battery reset"); pic("battery-charging", "tab:0")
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
    sh("am start -a android.settings.SETTINGS"); time.sleep(6); front(); time.sleep(2)      # its first start is slow: not part of the check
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
    print("starts:", [round(t, 1) for t in times])
    # Counted in frames, not seconds: this emulator draws about three a second, a handheld 30 to 60
    end = time.time() + 25; full = []
    while time.time() < end and not full:
        full = [int(f) for made, f in re.findall(r"PICTURES \d+ ms \((\d+) made in \d+ ms, (\d+) frames", log()) if int(made) > 50]; time.sleep(.5)
    print("\n".join(l for l in log().splitlines() if "RyzerRoom" in l))
    took = sorted(times)[1]; expect(took < 5, f"5,001 games: shelf there in {took:.1f} s")
    expect(full and full[0] <= 60, f"every picture on the full shelves after {full[0] if full else 'no'} frames")
    m = re.search(r"SHELVES 5001 games (\d+) ms", log()); expect(m and int(m.group(1)) < 250, f"shelves built in {m and m.group(1)} ms")
    time.sleep(3); keys("r right right right down down up", .4); time.sleep(3); shot("5000-games")
    mem = re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PKG}")); mb = int(mem.group(1)) // 1024 if mem else 0
    expect(0 < mb < 350, f"memory {mb} MB"); no_errors("5,000 games")

    # No 3D on this device: Blades, and one message
    start("roomfail"); time.sleep(5); shot("3d-off"); me = pid()
    n = len(re.findall("RyzerRoom.*FAILED", log())); expect(bool(me) and n == 1, f"3D switched off by a fault once ({n})")
    keys("select b right"); expect(pid() == me, "Ryzer goes on without 3D")
    sh("rm -f /sdcard/RyzerOS/crash.txt")


def step(steps, wait=2):
    """Goes somewhere else in the Ryzer that is running."""
    sh(f"am start -n {PKG}/.MainActivity --es showcase 'home,{steps}'"); time.sleep(2.5 + wait)      # Ryzer opens it after 2.5 s


def said(what):
    return len(re.findall(rf"RyzerRoom.*PLAY {what}", log()))


def when(what):
    """The clock at the last time Ryzer said it, in seconds."""
    t = re.findall(rf"(\d+):(\d+):(\d+\.\d+).*RyzerRoom.*PLAY {what}", adb("logcat", "-d", "-v", "time"))
    return sum(float(x) * k for x, k in zip(t[-1], (3600, 60, 1))) if t else None


def on_top(pkg):
    return any(pkg in l for l in sh("dumpsys activity activities").splitlines() if "ResumedActivity" in l)


def play():
    # Every system needs a game
    systems = json.loads(Path("android/app/src/main/assets/systems.json").read_text())["systems"]
    for s in systems:
        if not any((DEMO / "ROMs" / f).is_dir() for f in s["folders"]):
            d = DEMO / "ROMs" / s["folders"][0]; d.mkdir(parents=True)
            (d / f"Moon Garden (World){s['extensions'][0]}").write_bytes(b"\0" * 1024)
    adb("push", str(DEMO / "ROMs"), "/sdcard/")
    start(); time.sleep(8); start(); time.sleep(3)
    for s in systems:
        step(f"play:{s['id']}:1.4", 1.5); shot(f"play-{s['id']}")
    for s in ("snes", "nds", "ps2", "arcade"):
        for t in ("0.35", "0.7", "1.0", "1.75"):
            step(f"play:{s}:{t}", 1.5); shot(f"play-{s}-{t.replace('.', '')}")
    step("back:snes"); shot("back"); step("tab:4"); shot("desk")
    start("light:night,play:snes:1.4", shelfLight="night"); time.sleep(3); shot("play-night"); step("back:gba"); shot("back-night"); step("tab:4"); shot("desk-night")
    sh(f"wm size {SMALL}"); start("play:snes:0.7"); time.sleep(3); shot("one-screen-play-07")
    for t in ("1.0", "1.4", "1.75"):
        step(f"play:snes:{t}"); shot(f"one-screen-play-{t.replace('.', '')}")
    step("back:snes"); shot("one-screen-back"); sh("wm size reset")
    sh("wm size 1240x1080"); sh("settings put global overlay_display_devices 1920x1080/320"); time.sleep(5)
    start("play:snes:1.0"); time.sleep(3); shot("thor-play-10"); step("play:snes:1.4"); shot("thor-play-14"); step("back:snes"); shot("thor-back")
    sh("settings put global overlay_display_devices none"); sh("wm size reset"); time.sleep(2)
    expect(room_there("play-snes"), "the console is shown"); no_errors("scenes")

    def state(emulator):
        st = json.loads((DEMO / "RyzerOS" / "state.json").read_text()); st["gameEmu"] = {k: emulator for k in st["recent"]}
        f = DEMO / "state-now.json"; f.write_text(json.dumps(st)); sh(f"am force-stop {PKG}"); adb("push", str(f), "/sdcard/RyzerOS/state.json")

    state("pkg:com.ryzer.os.demo"); start(); time.sleep(3); keys("right"); adb("logcat", "-c")
    sh(f"input keyevent {KEY['a']}"); time.sleep(5)
    a, b = when("begin"), when("start"); expect(a and b and 1.9 <= b - a <= 2.6 and said("start") == 1, f"the game starts {b - a if a and b else None} s after A")
    front(); time.sleep(3)
    import random
    random.seed(4); good = 0
    for i in range(10):
        keys("left left left right"); adb("logcat", "-c"); wait = round(random.random() * 2, 2); k = random.choice(["a", "x", "y", "start", "up", "l"])
        sh(f"input keyevent {KEY['a']}; sleep {wait}; input keyevent {KEY[k]}"); time.sleep(3); n = said("start"); there = on_top("com.ryzer.os.demo")
        front(); time.sleep(2); shot("return"); back = room_there("return")
        if n == 1 and there and back:
            good += 1
        else:
            print("   start", i, k, wait, "starts", n, "emulator in front", there, "Home back", back); (OUT / "return.png").replace(OUT / f"start-{i}.png")
    expect(good == 10, f"{good} of 10 starts with a button pressed on the way")
    keys("left left left right"); adb("logcat", "-c"); sh(f"input keyevent {KEY['a']}; sleep 0.5; input keyevent 3"); time.sleep(6)
    expect(said("left") == 1 and said("start") == 0, f"leaving on the way: no game later ({said('left')}, {said('start')})")
    front(); time.sleep(3); keys("left left left right"); adb("logcat", "-c"); sh(f"input keyevent {KEY['a']}; sleep 0.3; input keyevent {KEY['b']}"); time.sleep(4); shot("after-b")
    expect(said("back") == 1 and said("start") == 0 and room_there("after-b"), "B goes back to the shelf")
    sh("settings put global overlay_display_devices 640x480/160"); time.sleep(4); keys("left left left right"); adb("logcat", "-c")
    sh(f"input keyevent {KEY['a']}; sleep 0.3; settings put global overlay_display_devices none"); time.sleep(4)
    expect(said("start") == 1, f"the second screen goes away on the way: {said('start')} start"); no_errors("starting games")
    state("pkg:does.not.exist"); start(); time.sleep(3); keys("right"); adb("logcat", "-c"); sh(f"input keyevent {KEY['a']}"); time.sleep(6); shot("refused")
    from PIL import Image, ImageStat
    lively = ImageStat.Stat(Image.open(OUT / "refused.png").convert("L")).stddev[0]
    expect(said("refused") == 1 and lively > 8, f"a refused start says why (spread {lively:.0f})"); me = pid(); keys("b b"); time.sleep(2); shot("after-refused")
    expect(bool(me) and pid() == me and room_there("after-refused"), "and Home is back"); no_errors("refused")
    sh("rm -f /sdcard/RyzerOS/crash.txt")


PAD = {"select": 314, "start": 315, "a": 304, "b": 305, "up": 544, "down": 545, "l1": 310}


def pad(*steps):
    """A real gamepad for Android (typed keys skip the button filter): "select+", "start-", or a pause in ms."""
    dev = [{"id": 1, "command": "register", "name": "Test Pad", "vid": 0x18d1, "pid": 0x2c42, "bus": "usb",
            "configuration": [{"type": 100, "data": [1]}, {"type": 101, "data": list(PAD.values())}]}, {"id": 1, "command": "delay", "duration": 1500}]
    for s in steps:
        dev.append({"id": 1, "command": "delay", "duration": s} if isinstance(s, int) else
                   {"id": 1, "command": "inject", "events": [1, PAD[s[:-1]], int(s[-1] == "+"), 0, 0, 0]})
    dev.append({"id": 1, "command": "delay", "duration": 700})
    f = DEMO / "pad.json"; f.write_text("\n".join(json.dumps(d) for d in dev)); adb("push", str(f), "/data/local/tmp/pad.json")
    out = sh("uinput /data/local/tmp/pad.json").strip()
    if out:
        print("    uinput:", out[:300])


HOLD = ("select+", "start+", 1100, "start-", "select-", 500)


def heard(what):
    return len(re.findall(rf"StandIn.*: {what}", log()))


def in_front():
    m = re.search(r"mCurrentFocus=\S+ \S+ ([^ }]+)", sh("dumpsys window")); return m.group(1) if m else "?"


def service_on():
    return any("MenuButtonService" in l or "Ryzer menu button" in l for l in sh("dumpsys accessibility").splitlines() if "Bound services" in l)


def menu():
    """The menu over a stand-in game that writes down what happens to it."""
    sh(f"cmd package set-home-activity {PKG}/.MainActivity")
    emus = json.loads(Path("android/app/src/main/assets/emulators.json").read_text())
    for e in ("ppsspp", "retroarch"):
        emus["emulators"][e]["components"] = ["com.ryzer.os.demo/com.ryzer.os.demo.StandInActivity"]
    f = DEMO / "emulators.json"; f.write_text(json.dumps(emus)); adb("push", str(f), "/sdcard/RyzerOS/emulators.json")

    def play_with(emulator):
        st = json.loads((DEMO / "RyzerOS" / "state.json").read_text()); st["gameEmu"] = {k: emulator for k in st["recent"]}
        f = DEMO / "state-now.json"; f.write_text(json.dumps(st)); sh("am force-stop com.ryzer.os.demo"); sh(f"am force-stop {PKG}"); adb("push", str(f), "/sdcard/RyzerOS/state.json")
        start(launchScene="off", notifBanners=False)
        # Stopping an app also switches its service off
        for tries in range(1, 7):
            sh("settings put secure accessibility_enabled 0"); sh("settings delete secure enabled_accessibility_services"); time.sleep(.5)
            sh(f"settings put secure enabled_accessibility_services {PKG}/{PKG}.MenuButtonService"); sh("settings put secure accessibility_enabled 1"); time.sleep(2.5)
            if service_on():
                break
        expect(service_on(), f"the menu button service runs (switched on {tries} times)")
        time.sleep(1); keys("right"); adb("logcat", "-c"); sh(f"input keyevent {KEY['a']}"); time.sleep(4)
        ok = "StandIn" in in_front(); expect(ok, f"{emulator}: the game is in front"); return ok

    def opened(why):
        there = "GameMenuActivity" in in_front(); expect(there, f"{why}: the menu is over the game"); return there

    play_with("ppsspp"); time.sleep(4)
    pad("select+", 200, "select-", 200, "start+", 200, "start-", 200, "l1+", 100, "select+", "start+", 900, "start-", "select-", "l1-")
    expect("StandIn" in in_front(), "single presses and other combinations are left alone")
    expect(all(heard(f"KEY {w} {k}") >= 2 for w in ("down", "up") for k in (108, 109)), "every button reaches the game")
    adb("logcat", "-c"); pad(*HOLD); opened("SELECT + START"); shot("menu-over"); expect(heard("PAUSED") == 1, "the game is paused")
    adb("logcat", "-c"); keys("b"); time.sleep(1); expect("StandIn" in in_front() and heard("RESUMED") == 1 and heard("OPENED") == 0, "B goes on with the same game")
    m = re.search(r"RESUMED at (\d+)", log()); expect(m and int(m.group(1)) > 0, f"where it was (frame {m and m.group(1)})")
    # resume, ryzer, switch, options, shot, volume, brightness, quit
    adb("logcat", "-c"); pad(*HOLD); keys("down down down a"); time.sleep(2); expect(heard("OWN MENU true") == 1, "Emulator options opens the emulator's own menu")
    n = lambda: len([x for x in sh("find /sdcard/Pictures/Screenshots /sdcard/DCIM/Screenshots -name '*.png' 2>/dev/null").split("\n") if x.strip()])
    before = n(); pad(*HOLD); keys("down down down down a"); time.sleep(5); expect(n() == before + 1, f"Screenshot: {n() - before} new"); shot("after-screenshot")
    pad(*HOLD); keys("down a"); time.sleep(3); shot("menu-to-ryzer"); expect("MainActivity" in in_front() and room_there("menu-to-ryzer"), "Back to Ryzer")
    front(); time.sleep(1); adb("logcat", "-c"); keys("a"); time.sleep(3); expect("StandIn" in in_front() and heard("OPENED") == 0, "A on the paused game goes on with it")
    # Home
    adb("logcat", "-c"); sh("input keyevent 3"); time.sleep(3); shot("menu-home"); expect("MainActivity" in in_front() and heard("PAUSED") == 1 and "MENU after" in log(), "Home opens the menu in Ryzer")
    keys("a"); time.sleep(3); expect("StandIn" in in_front() and heard("RESUMED") == 1 and heard("OPENED") == 0, "Home, then A: back in the game, so the menu was there")
    adb("logcat", "-c"); sh("input keyevent 3"); time.sleep(3); sh("input keyevent 3"); time.sleep(2); shot("menu-home-twice"); expect(room_there("menu-home-twice") and log().count("MENU after") == 1, "Home twice is the shelf")
    keys("a"); time.sleep(3); expect("StandIn" in in_front(), "the paused game again")
    # Ryzer thrown out of memory while a game runs
    was = pid(); sh(f"kill -9 {was}"); time.sleep(1.5); expect(pid() != was, "Ryzer was cleared from memory")
    adb("logcat", "-c"); sh("input keyevent 3"); time.sleep(6); shot("menu-home-anew"); expect("MENU after" in log(), "Home opens the menu then too")
    keys("a"); time.sleep(3); expect("StandIn" in in_front() and heard("OPENED") == 0, "and the game goes on")
    # Switch, then quit
    adb("logcat", "-c"); pad(*HOLD); keys("down down a"); time.sleep(.5); shot("menu-switch"); keys("a"); time.sleep(5); expect("StandIn" in in_front() and heard("OPENED") == 1, "Switch game starts the other game")
    pad(*HOLD); keys("up a"); time.sleep(.5); shot("menu-quit"); expect("GameMenuActivity" in in_front(), "Quit asks first"); keys("a"); time.sleep(3.5); shot("after-quit")
    expect("MainActivity" in in_front() and room_there("after-quit"), "Quit ends on the shelf"); no_errors("menu")
    pad(*HOLD); expect("MainActivity" in in_front(), "without a game the buttons do nothing")

    # RetroArch's commands
    play_with("retroarch"); time.sleep(3); pad(*HOLD); time.sleep(1); opened("RetroArch"); shot("menu-retroarch")
    keys("down down down a"); time.sleep(1.5); expect(heard("COMMAND SAVE_STATE") == 1 and "StandIn" in in_front(), "Save state")
    adb("logcat", "-c"); pad(*HOLD); time.sleep(1); keys("up a a"); time.sleep(4); shot("after-retroarch-quit")
    expect(heard("COMMAND QUIT") == 2 and heard("CLOSED") == 1 and "MainActivity" in in_front(), f"RetroArch closes itself ({heard('COMMAND QUIT')}, {heard('CLOSED')})")

    # Two screens: the button on the panel
    sh("settings put global overlay_display_devices 640x480/160"); time.sleep(5); play_with("ppsspp"); shot("menu-panel")
    ids = [int(x) for x in re.findall(r"mDisplayId=(\d+)", sh("dumpsys display"))]; second = max(ids or [0]); adb("logcat", "-c")
    sh(f"input -d {second} tap 576 445"); time.sleep(2); opened(f"Menu on the panel (screen {second})"); shot("menu-two-screens")
    keys("b"); time.sleep(3); expect("StandIn" in in_front() and heard("RESUMED") >= 1 and heard("CLOSED") == 0, "closing it leaves the panel and the game")
    pad(*HOLD); keys("up a a"); time.sleep(5); shot("two-screens-after-quit"); expect("MainActivity" in in_front(), "Quit with two screens")
    sh("settings put global overlay_display_devices none"); no_errors("menu two screens")

    # On a wide handheld, for the README
    sh(f"wm size {WIDE}"); time.sleep(2); play_with("retroarch"); time.sleep(3); pad(*HOLD); time.sleep(1); opened("One wide screen"); shot("menu-wide")
    keys("b"); sh("wm size reset"); no_errors("menu wide")
    sh("rm -f /sdcard/RyzerOS/crash.txt")


if __name__ == "__main__":
    setup()
    {"pictures": pictures, "stress": stress, "play": play, "menu": menu}[PART]()
    print("FAILED:\n  " + "\n  ".join(fails) if fails else "All checks passed")
    sys.exit(1 if fails else 0)
