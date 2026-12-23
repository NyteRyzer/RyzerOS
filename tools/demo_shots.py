#!/usr/bin/env python3
"""Runs the 3D shelf demo in an emulator: pictures of both screens, leaving and coming back, losing the second screen, the result.

    python3 tools/demo_shots.py RyzerShelfDemo.apk OUT_DIR
"""
import re
import subprocess
import sys
import time
from pathlib import Path

APK, OUT = sys.argv[1], Path(sys.argv[2])
PKG = "com.ryzer.os.demo"
OUT.mkdir(parents=True, exist_ok=True)


def adb(*a, raw=False, check=False):
    r = subprocess.run(["adb", *a], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=90, check=check)
    return r.stdout if raw else r.stdout.decode(errors="replace")


def sh(cmd):
    return adb("shell", cmd)


def displays():
    return re.findall(r"^Display (\d+)", sh("dumpsys SurfaceFlinger --display-id"), re.M)


def shot(name):
    for i, d in enumerate(displays() or [""]):
        data = adb("exec-out", "screencap", "-p", *(["-d", d] if d else []), raw=True)
        at = data.find(b"\x89PNG")
        if at >= 0:
            (OUT / f"{name}-screen{i}.png").write_bytes(data[at:])


def half_is_black(name):
    """Whether the top or bottom half of a picture shows nothing (the see-through panel and status bar aside)."""
    from PIL import Image
    im = Image.open(OUT / f"{name}-screen0.png").convert("L"); w, h = im.size
    return any(im.crop((0, a, w, b)).getextrema()[1] < 12 for a, b in ((h // 10, h // 2 - 4), (h // 2 + 4, h * 9 // 10)))


def log():
    return adb("logcat", "-d", "-v", "brief")


def problems():
    bad = [l for l in log().splitlines() if ("AndroidRuntime" in l and "E/" in l) or "GL_ERROR" in l or "RyzerDemo" in l and "FAILED" in l]
    bad += [l for l in log().splitlines() if "Fatal signal" in l or "F/DEBUG" in l]
    bad += [l for l in log().splitlines() if f"ANR in {PKG}" in l]
    return bad


def start():
    sh(f"am start -W -n {PKG}/.DemoActivity")


def main():
    adb("install", "-r", APK, check=True)
    sh("settings put global overlay_display_devices none")
    adb("logcat", "-c")

    # One screen, then a second one arriving while it draws
    start(); time.sleep(8); shot("1-one-screen")
    sh("settings put global overlay_display_devices 640x480/160"); time.sleep(8); shot("2-two-screens")

    before = sh(f"pidof {PKG}").strip()

    # The second screen goes away and comes back
    for _ in range(3):
        sh("settings put global overlay_display_devices none"); time.sleep(1.5)
        sh("settings put global overlay_display_devices 640x480/160"); time.sleep(1.5)

    # Home and back, several times
    for _ in range(8):
        sh("input keyevent HOME"); time.sleep(.7); start(); time.sleep(.7)
    alive = bool(before) and sh(f"pidof {PKG}").strip() == before      # the same process: it never crashed and restarted


    # A full run from the beginning, with pictures on the way
    sh("input keyevent HOME"); time.sleep(1);
    start(); began = time.time()
    plan = [(5, "high-day-1"), (12, "high-day-2"), (21, "high-night-1"), (27, "high-night-2"), (37, "medium-day"), (52, "medium-night"), (67, "low-day"), (82, "low-night")]
    for at, name in plan:
        time.sleep(max(0, began + at - time.time())); shot("3-" + name)
    result = ""
    while time.time() - began < 150 and not result:
        m = re.search(r"RyzerDemo.*RESULT (.*)", log()); result = m.group(1) if m else ""
        time.sleep(2)
    time.sleep(1); shot("4-result")

    # A runs it again, and one tall screen shows both pictures
    def starts():
        return len(re.findall(r"RyzerDemo.*START", log()))
    n = starts(); sh("input keyevent 96"); time.sleep(5); shot("5-again")
    again = starts() > n
    sh("input keyevent HOME"); sh("settings put global overlay_display_devices none"); sh("wm size 320x480"); time.sleep(2)
    n = starts(); start(); time.sleep(8); shot("6-tall-screen")
    tall = starts() > n
    # Taller than the emulator's own 640x480 panel: kept to look at, not judged
    sh("input keyevent HOME"); sh("wm size 480x960"); time.sleep(2); start(); time.sleep(8); shot("7-oversize-high")
    time.sleep(58); shot("7-oversize-low")
    print("sizes:", sorted(set(re.findall(r"RyzerDemo.*(SIZE .*)", log()))))
    sh("wm size reset")

    black = [p.name for p in OUT.glob("*-screen0.png") if "result" not in p.name and "oversize" not in p.name and half_is_black(p.name[:-12])]
    text = log(); (OUT / "log.txt").write_text(text)
    bad = problems()
    print("RESULT", result or "none"); print("A runs it again:", again, " tall screen starts:", tall); print("alive after leaving and returning:", alive); print("half black:", black or "none"); print("\n".join(bad[:30]) or "no errors")
    if not result or not alive or bad or not again or not tall or black:
        sys.exit(1)


if __name__ == "__main__":
    main()
