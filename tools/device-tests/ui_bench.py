#!/usr/bin/env python3
"""Menu smoothness benchmark: frame times and RAM while stepping through a main menu tab in each of its layouts.

Driven by key presses only, so it works on the perf and release builds (no test hooks). For every layout named in
--layouts it steps --steps items forward and back --reps times as fast as presses can be injected ("burst"), then,
with --pad, holds the real pad's D-pad each way ("hold", the app's own 90 ms repeat), reading `dumpsys gfxinfo` after
each: janky frames, frame time percentiles, and from the last 120 frames where a slow frame's time went (compose,
record, render). Then a few tab switches, and RAM after each phase.

    python3 tools/device-tests/ui_bench.py --serial <serial> --label before \\
        --layouts "Carousel,Carousel vertical left,Carousel vertical right,Grid,List,Minimal"
    python3 tools/device-tests/ui_bench.py --compare before.csv after.csv

Needs: the app in front on its Home tab, the tab to measure --tab R1 presses to the right of it and showing the FIRST
layout of --layouts; each next layout is one SELECT + Right further (the app's layout shortcut), and the run steps back
to the first one at the end. No A is ever pressed. A layout steps across when its name starts with Carousel or Backdrop
and has no "vertical" in it, else down; append :h or :v to a name to say otherwise.
Results: <label>-<time>.csv and .md in --out (default .local/device-tests/ui-bench-<date>/).
"""
import argparse
import csv
import datetime
import os
import re
import statistics
import sys
import time

from mem_bench import Dev, meminfo

KEYS = {"h": ("DPAD_RIGHT", "DPAD_LEFT"), "v": ("DPAD_DOWN", "DPAD_UP")}
HAT = {"h": 16, "v": 17}
COLS = ["label", "phase", "pattern", "frames", "janky", "janky_pct", "p50", "p90", "p95", "p99", "slow_ui", "slow_draw",
        "missed_vsync", "tail_frames", "tail_slow", "compose_ms", "record_ms", "render_ms", "slow_compose_ms",
        "slow_record_ms", "slow_render_ms", "pss_mb", "java_mb", "native_mb", "graphics_mb"]
SLOW_MS = 25


def axis_of(name):
    m = re.search(r":([hv])$", name)
    if m:
        return name[:-2], m.group(1)
    across = re.match(r"(carousel|backdrop)", name, re.I) and "vertical" not in name.lower()
    return name, "h" if across else "v"


def burst(dev, key, n):
    dev.sh("input keyevent " + " ".join(["KEYCODE_" + key] * n), timeout=120)


def find_pad(dev):
    """The first input device with a hat: the handheld's own controller."""
    node = None
    for line in dev.sh("getevent -pl").splitlines():
        m = re.match(r"add device \d+: (\S+)", line)
        if m:
            node = m.group(1)
        elif "ABS_HAT0X" in line and node:
            return node
    return None


def hold(dev, pad, axis, value, seconds):
    code = HAT[axis]
    dev.sh("sendevent %s 3 %d %d; sendevent %s 0 0 0; sleep %s; sendevent %s 3 %d 0; sendevent %s 0 0 0"
           % (pad, code, value, pad, seconds, pad, code, pad), timeout=seconds + 30)


def gfx(dev, pkg):
    """The process's frame summary since the last reset, plus where time went in the last frames it still lists."""
    out = dev.sh("dumpsys gfxinfo %s framestats" % pkg, timeout=60)

    def num(pattern):
        m = re.search(pattern, out)
        return float(m.group(1)) if m else 0

    d = {
        "frames": int(num(r"Total frames rendered: (\d+)")), "janky": int(num(r"Janky frames: (\d+)")),
        "p50": num(r"50th percentile: (\d+)ms"), "p90": num(r"90th percentile: (\d+)ms"),
        "p95": num(r"95th percentile: (\d+)ms"), "p99": num(r"99th percentile: (\d+)ms"),
        "slow_ui": int(num(r"Number Slow UI thread: (\d+)")), "slow_draw": int(num(r"Number Slow issue draw commands: (\d+)")),
        "missed_vsync": int(num(r"Number Missed Vsync: (\d+)")),
    }
    d["janky_pct"] = round(100.0 * d["janky"] / d["frames"], 2) if d["frames"] else 0
    header, tail = None, []
    for line in out.splitlines():
        line = line.strip().rstrip(",")
        if line.startswith("Flags,"):
            header = line.split(",")
        elif header and re.match(r"^\d+,", line):
            v = dict(zip(header, line.split(",")))
            try:
                if int(v["Flags"]) != 0:
                    continue
                vsync, done = int(v["IntendedVsync"]), int(v["FrameCompleted"])
                if not vsync or not done:
                    continue
                tail.append(((done - vsync) / 1e6,
                             (int(v["PerformTraversalsStart"]) - int(v["AnimationStart"])) / 1e6,
                             (int(v["SyncQueued"]) - int(v["DrawStart"])) / 1e6,
                             (done - int(v["IssueDrawCommandsStart"])) / 1e6))
            except (KeyError, ValueError):
                continue
    slow = [t for t in tail if t[0] > SLOW_MS]

    def avg(rows, i):
        return round(statistics.mean(r[i] for r in rows), 1) if rows else 0

    d.update(tail_frames=len(tail), tail_slow=len(slow), compose_ms=avg(tail, 1), record_ms=avg(tail, 2),
             render_ms=avg(tail, 3), slow_compose_ms=avg(slow, 1), slow_record_ms=avg(slow, 2), slow_render_ms=avg(slow, 3))
    return d


def mem(dev, pkg):
    m = meminfo(dev, pkg) or {}
    return {"pss_mb": round(m.get("pss", 0) / 1024, 1), "java_mb": round(m.get("Java Heap", 0) / 1024, 1),
            "native_mb": round(m.get("Native Heap", 0) / 1024, 1), "graphics_mb": round(m.get("Graphics", 0) / 1024, 1)}


def measure(dev, a, rows, phase, pattern, act):
    dev.sh("dumpsys gfxinfo %s reset" % a.pkg)
    act()
    time.sleep(1.5)
    d = gfx(dev, a.pkg)
    d.update(mem(dev, a.pkg), label=a.label, phase=phase, pattern=pattern)
    rows.append(d)
    print("  %-26s %-6s frames %4d  janky %5.2f%%  p50 %3d  p90 %3d  p99 %3d ms  slow ui %3d  draw %3d  pss %6.1f MB"
          % (phase, pattern, d["frames"], d["janky_pct"], d["p50"], d["p90"], d["p99"], d["slow_ui"], d["slow_draw"],
             d["pss_mb"]), flush=True)


def tour(dev, a, pad, layouts, rows, stepped):
    for _ in range(a.tab):
        dev.key("BUTTON_R1", 1.2)
        stepped["tabs"] += 1
    time.sleep(2)
    for i, (name, axis) in enumerate(layouts):
        if i:
            dev.sh("input keycombination KEYCODE_BUTTON_SELECT KEYCODE_DPAD_RIGHT")
            stepped["layouts"] += 1
            time.sleep(3)
        fwd, back = KEYS[axis]

        def bursts():
            for _ in range(a.reps):
                burst(dev, fwd, a.steps)
                time.sleep(1)
                burst(dev, back, a.steps)
                time.sleep(1)

        def holds():
            hold(dev, pad, axis, 1, a.hold_seconds)
            time.sleep(1)
            hold(dev, pad, axis, -1, a.hold_seconds + 1)

        measure(dev, a, rows, name, "burst", bursts)
        if pad:
            measure(dev, a, rows, name, "hold", holds)
    for _ in range(stepped["layouts"]):
        dev.sh("input keycombination KEYCODE_BUTTON_SELECT KEYCODE_DPAD_LEFT")
        time.sleep(2)
    stepped["layouts"] = 0

    def tabs():
        for key in ("BUTTON_R1", "BUTTON_L1") * a.reps:
            for _ in range(a.tab_switches):
                dev.key(key, 0.7)

    if a.tab_switches:
        measure(dev, a, rows, "tab switches", "press", tabs)


def run(a):
    dev = Dev(a.serial)
    dev.wake()
    if not dev.pid(a.pkg):
        sys.exit("%s is not running: open it on its Home tab first" % a.pkg)
    pad = find_pad(dev) if a.pad else None
    if a.pad and not pad:
        sys.exit("--pad: no input device with a hat found")
    layouts = [axis_of(n.strip()) for n in a.layouts.split(",") if n.strip()]
    rows = []
    stepped = {"tabs": 0, "layouts": 0}
    try:
        tour(dev, a, pad, layouts, rows, stepped)
    finally:
        # Also after an interrupt or a lost adb link mid-run: the pad let go, the layout and the tab as they were.
        if pad:
            for code in HAT.values():
                dev.sh("sendevent %s 3 %d 0; sendevent %s 0 0 0" % (pad, code, pad))
        for _ in range(stepped["layouts"]):
            dev.sh("input keycombination KEYCODE_BUTTON_SELECT KEYCODE_DPAD_LEFT")
            time.sleep(2)
        for _ in range(stepped["tabs"]):
            dev.key("BUTTON_L1", 1.2)

    os.makedirs(a.out, exist_ok=True)
    base = os.path.join(a.out, "%s-%s" % (re.sub(r"[^\w.-]+", "_", a.label), datetime.datetime.now().strftime("%H%M%S")))
    with open(base + ".csv", "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=COLS, extrasaction="ignore")
        w.writeheader()
        w.writerows(rows)
    apk = dev.sh("md5sum $(pm path %s | head -1 | sed 's/package://')" % a.pkg).split()
    text = "\n".join([
        "# Menu smoothness: %s" % a.label, "",
        "%s, serial %s, %s (apk md5 %s), %d steps x %d reps each way%s. Frame times in ms; slow = over %d ms, with "
        "where those frames' time went (from the last 120 frames listed)."
        % (datetime.datetime.now().strftime("%Y-%m-%d %H:%M"), a.serial, a.pkg, apk[0] if apk else "?", a.steps, a.reps,
           ", pad held %d s each way" % a.hold_seconds if pad else "", SLOW_MS), "",
        "| Layout | Pattern | Frames | Janky | p50 | p90 | p99 | Slow UI | Slow draw | Slow frames: compose / record / render | PSS MB | Graphics MB |",
        "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |",
    ] + ["| %s | %s | %d | %.2f%% | %d | %d | %d | %d | %d | %d of %d: %.1f / %.1f / %.1f | %.1f | %.1f |"
         % (r["phase"], r["pattern"], r["frames"], r["janky_pct"], r["p50"], r["p90"], r["p99"], r["slow_ui"],
            r["slow_draw"], r["tail_slow"], r["tail_frames"], r["slow_compose_ms"], r["slow_record_ms"],
            r["slow_render_ms"], r["pss_mb"], r["graphics_mb"]) for r in rows]) + "\n"
    with open(base + ".md", "w") as f:
        f.write(text)
    print("\n" + text + "\nwritten to %s.{csv,md}" % base)


def compare(before, after):
    def load(path):
        with open(path, newline="") as f:
            return {(r["phase"], r["pattern"]): r for r in csv.DictReader(f)}

    b, a = load(before), load(after)
    print("| Layout | Pattern | Janky | p50 | p90 | p99 | Slow UI | Slow draw | PSS MB |")
    print("| --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for key in b:
        if key not in a:
            continue

        def pair(col, unit=""):
            x, y = float(b[key][col]), float(a[key][col])
            return "%g%s → %g%s" % (x, unit, y, unit)

        print("| %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
            key[0], key[1], pair("janky_pct", "%"), pair("p50"), pair("p90"), pair("p99"), pair("slow_ui"),
            pair("slow_draw"), pair("pss_mb")))


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--compare", nargs=2, metavar=("BEFORE.csv", "AFTER.csv"))
    p.add_argument("--serial")
    p.add_argument("--pkg", default="com.nxredux.mobile.dev")
    p.add_argument("--label", default="run")
    p.add_argument("--layouts", default="", help="the tab's layouts in SELECT + Right order, the one showing first")
    p.add_argument("--tab", type=int, default=1, help="R1 presses from Home to the tab")
    p.add_argument("--steps", type=int, default=40)
    p.add_argument("--reps", type=int, default=3)
    p.add_argument("--pad", action="store_true", help="also hold the device's own D-pad (sendevent on its hat)")
    p.add_argument("--hold-seconds", type=int, default=6)
    p.add_argument("--tab-switches", type=int, default=3, help="R1 presses, then as many L1, per rep; 0 to skip")
    p.add_argument("--out", default=".local/device-tests/ui-bench-" + datetime.date.today().isoformat())
    a = p.parse_args()
    if a.compare:
        return compare(*a.compare)
    if not a.serial or not a.layouts:
        p.error("--serial and --layouts are needed")
    run(a)


if __name__ == "__main__":
    main()
