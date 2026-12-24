#!/usr/bin/env python3
"""RAM benchmark for the launcher, driven by key presses only, so it works on the release build (no test hooks).

Per run: Home key (lands on the Home tab) and settle -> R1 to Games and settle -> scroll --steps items right and back
with RAM sampled all the way -> A on the first game, let it run -> Back, Quit -> settle on the launcher again.
Snapshots are `dumpsys meminfo -s` (PSS, the process's real share of RAM, plus the App Summary rows); the scroll and
the game are also sampled every ~0.5 s from /proc/<pid>/status (RSS; PSS is not readable there on a release build).

    python3 tools/device-tests/mem_bench.py --serial <serial> --runs 3

Needs: the app set as the default launcher, the Games tab one R1 right of Home, and its first item a game that starts
on A. Quit writes the game's resume point and adds play time, as the menu's Quit does. Results: a CSV and a markdown
summary in --out (default .local/device-tests/mem-bench-<date>/).
"""
import argparse
import csv
import datetime
import os
import re
import statistics
import subprocess
import sys
import threading
import time

ROWS = ["Java Heap", "Native Heap", "Code", "Stack", "Graphics", "Private Other", "System"]


class Dev:
    def __init__(self, serial):
        self.serial = serial

    def sh(self, cmd, timeout=30):
        r = subprocess.run(["adb", "-s", self.serial, "shell", cmd], capture_output=True, text=True, timeout=timeout)
        return r.stdout.replace("\r", "")

    def key(self, name, pause=0.4):
        self.sh("input keyevent KEYCODE_" + name)
        time.sleep(pause)

    def pid(self, proc):
        out = self.sh("pidof " + proc).split()
        return out[0] if out else ""

    def wake(self):
        if "mWakefulness=Awake" not in self.sh("dumpsys power | grep mWakefulness="):
            self.key("WAKEUP", 1)
        if "isKeyguardShowing=true" in self.sh("dumpsys window | grep isKeyguardShowing"):
            self.sh("wm dismiss-keyguard")
            time.sleep(1.5)


def meminfo(dev, proc):
    """dumpsys meminfo -s for one process name: KB per App Summary row, plus pss and rss totals."""
    out = dev.sh("dumpsys meminfo -s " + proc)
    if "No process found" in out or "TOTAL PSS" not in out:
        return None
    d = {}
    for row in ROWS:
        m = re.search(r"^\s*%s:\s+(\d+)" % re.escape(row), out, re.M)
        d[row] = int(m.group(1)) if m else 0
    d["pss"] = int(re.search(r"TOTAL PSS:\s+(\d+)", out).group(1))
    m = re.search(r"TOTAL RSS:\s+(\d+)", out)
    d["rss"] = int(m.group(1)) if m else 0
    return d


def status(dev, pid):
    out = dev.sh("grep -E '^(VmRSS|VmHWM):' /proc/%s/status" % pid) if pid else ""
    return {k: int(v) for k, v in re.findall(r"(VmRSS|VmHWM):\s+(\d+)", out)}


class Sampler(threading.Thread):
    """Peak RSS of some processes, read every ~0.5 s until stop()."""

    def __init__(self, serial, procs):
        super().__init__(daemon=True)
        self.dev, self.procs, self.peak, self._halt = Dev(serial), procs, {p: 0 for p in procs}, threading.Event()

    def run(self):
        pids = {}
        while not self._halt.is_set():
            for p in self.procs:
                pids[p] = pids.get(p) or self.dev.pid(p)
                rss = status(self.dev, pids[p]).get("VmRSS", 0)
                if not rss:
                    pids[p] = ""
                self.peak[p] = max(self.peak[p], rss)
            self._halt.wait(0.5)

    def stop(self):
        self._halt.set()
        self.join()
        return self.peak


def one_run(dev, a, n, rows):
    main, game = a.pkg, a.pkg + ":game"
    dev.wake()

    def snap(phase, proc=main, peak=0):
        d = meminfo(dev, proc)
        pid = dev.pid(proc)
        if d is None:
            print("  run %d %-12s %s: no process" % (n, phase, proc), flush=True)
            return
        d.update(run=n, phase=phase, proc=proc, pid=pid, peak_rss=peak, hwm=status(dev, pid).get("VmHWM", 0))
        rows.append(d)
        print("  run %d %-12s %-24s pss %6.1f MB  rss %6.1f MB  gfx %5.1f  native %5.1f  java %5.1f%s"
              % (n, phase, proc, d["pss"] / 1024, d["rss"] / 1024, d["Graphics"] / 1024, d["Native Heap"] / 1024,
                 d["Java Heap"] / 1024, "  peak rss %.1f" % (peak / 1024) if peak else ""), flush=True)

    dev.key("HOME", a.settle)
    snap("home")
    dev.key("BUTTON_R1", a.settle)
    snap("games")

    s = Sampler(dev.serial, [main])
    s.start()
    for key in ("DPAD_RIGHT", "DPAD_LEFT"):
        for _ in range(a.steps):
            dev.key(key, a.step_pause)
    time.sleep(1)
    peak = s.stop()[main]
    time.sleep(a.settle)
    snap("scrolled", peak=peak)

    if a.skip_game:
        return True
    s = Sampler(dev.serial, [main, game])
    s.start()
    dev.key("BUTTON_A", a.game_seconds)
    peaks = s.stop()
    if not dev.pid(game):
        print("  run %d: FAIL the game did not start (%s not running)" % (n, game), flush=True)
        return False
    snap("in_game", game, peaks[game])
    snap("in_game", main, peaks[main])

    dev.key("BACK", 1.5)
    for _ in range(a.quit_steps):   # UP from Continue goes to the tabs, not round to Quit
        dev.key("DPAD_DOWN", 0.3)
    dev.key("BUTTON_A", 0)
    t0 = time.time()
    while dev.pid(game) and time.time() - t0 < 20:
        time.sleep(0.5)
    if dev.pid(game):
        print("  run %d: FAIL %s still running 20 s after Quit" % (n, game), flush=True)
        return False
    time.sleep(a.settle)
    snap("after_quit")
    return True


def summary(rows, a, pids):
    phases = []
    for r in rows:
        key = (r["phase"], r["proc"])
        if key not in phases:
            phases.append(key)
    mb = lambda v: "%.1f" % (v / 1024)
    lines = ["# RAM benchmark: %s (%s)" % (a.pkg, a.version), "",
             "%s, serial %s, %d runs, %d scroll steps, game %d s. Medians across runs, MB. PSS = the process's real "
             "share of RAM; peak RSS = highest /proc RSS sampled during the scroll or the game, which leaves out GPU memory, so it can sit below the RSS column." %
             (datetime.datetime.now().strftime("%Y-%m-%d %H:%M"), a.serial, a.runs, a.steps, a.game_seconds), "",
             "| Phase | Process | PSS | PSS min-max | RSS | Peak RSS (no GPU) | Graphics | Native | Java | Code |",
             "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
    for ph, proc in phases:
        rs = [r for r in rows if r["phase"] == ph and r["proc"] == proc]
        med = lambda k: statistics.median(r[k] for r in rs)
        pss = [r["pss"] for r in rs]
        lines.append("| %s | %s | **%s** | %s-%s | %s | %s | %s | %s | %s | %s |" % (
            ph, proc.replace(a.pkg, "main") if proc == a.pkg else proc.replace(a.pkg, ""), mb(med("pss")),
            mb(min(pss)), mb(max(pss)), mb(med("rss")), mb(max(r["peak_rss"] for r in rs)) if any(
                r["peak_rss"] for r in rs) else "", mb(med("Graphics")), mb(med("Native Heap")), mb(med("Java Heap")),
            mb(med("Code"))))
    quits = [r["pss"] for r in rows if r["phase"] == "after_quit"]
    lines.append("")
    if len(quits) > 1:
        lines.append("Launcher PSS after each Quit: %s MB (first to last %+.1f MB)." %
                     (", ".join(mb(q) for q in quits), (quits[-1] - quits[0]) / 1024))
    lines.append("Launcher pid %s." % ("unchanged" if len(set(pids)) == 1 else "CHANGED between runs: " + ", ".join(pids)))
    return "\n".join(lines) + "\n"


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--serial", required=True)
    p.add_argument("--pkg", default="com.nxredux.mobile")
    p.add_argument("--runs", type=int, default=3)
    p.add_argument("--steps", type=int, default=40, help="items scrolled right, then the same back left")
    p.add_argument("--step-pause", type=float, default=0.15)
    p.add_argument("--settle", type=float, default=4, help="seconds before each snapshot")
    p.add_argument("--game-seconds", type=float, default=20)
    p.add_argument("--quit-steps", type=int, default=5,
                   help="DOWN presses from Continue to Quit in the in-game menu (Save, Load, Reset, Options, Quit)")
    p.add_argument("--skip-game", action="store_true")
    p.add_argument("--out", default=".local/device-tests/mem-bench-" + datetime.date.today().isoformat())
    a = p.parse_args()

    dev = Dev(a.serial)
    if not dev.pid(a.pkg):
        dev.wake()
        dev.key("HOME", 3)
    if not dev.pid(a.pkg):
        sys.exit("%s is not running: is it the default launcher?" % a.pkg)
    m = re.search(r"versionName=(\S+)", dev.sh("dumpsys package %s | grep -m1 versionName" % a.pkg))
    a.version = m.group(1) if m else "?"

    rows, pids, ok = [], [], 0
    for n in range(1, a.runs + 1):
        print("run %d/%d" % (n, a.runs), flush=True)
        ok += one_run(dev, a, n, rows)
        pids.append(dev.pid(a.pkg))

    os.makedirs(a.out, exist_ok=True)
    stamp = datetime.datetime.now().strftime("%H%M%S")
    cols = ["run", "phase", "proc", "pid", "pss", "rss", "peak_rss", "hwm"] + ROWS
    with open(os.path.join(a.out, "mem-%s.csv" % stamp), "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=cols, extrasaction="ignore")
        w.writeheader()
        w.writerows(rows)
    text = summary(rows, a, pids) if rows else "no samples\n"
    with open(os.path.join(a.out, "mem-%s.md" % stamp), "w") as f:
        f.write(text)
    print("\n" + text + "\nwritten to %s/mem-%s.{csv,md}" % (a.out, stamp))
    sys.exit(0 if ok == a.runs else 1)


if __name__ == "__main__":
    main()
