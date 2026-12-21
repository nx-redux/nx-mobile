"""Mac-side driver for the NX Redux mobile app (debug build) on an Android phone, over adb.

Stdlib only, in brick.py's style. The phone side is driven through the debug-only test hooks
(NxTestReceiver, actions com.nxredux.mobile.test.*); their results are JSON under files/nxtest/, read with run-as.

- Saves, states and per-game options live in the app's home folder on shared storage (HOME: NX_HOME, else the build's
  default), so the plain shell reads and writes them.
- The phone's serial comes from each script's option, else NX_PHONE_SERIAL, else ANDROID_SERIAL.
- GAME is sent with --allow-background-activity-starts (a receiver may not start an activity otherwise).
- The device stays PIN-locked: the hooks never unlock it, and nothing here changes a setting.

Test files are always named nxtest-*; cleanup_nxtest() removes them.
"""

import json
import os
import shlex
import subprocess
import tempfile
import time

from brick import AdbDevice, q, remove_nxtest_targets

# The debug build's application id (applicationIdSuffix ".dev", installed beside the release app); the receiver's
# class and actions keep the code's package.
PKG = "com.nxredux.mobile.dev"
NS = "com.nxredux.mobile"
RECEIVER = PKG + "/" + NS + ".test.NxTestReceiver"
TEST_ACTIVITY = PKG + "/" + NS + ".test.NxTestActivity"
GAME_STOP_ACTIVITY = PKG + "/" + NS + ".test.NxGameStopActivity"
ACTION = NS + ".test."
DATA = "/data/user/0/" + PKG
FILES = DATA + "/files"
RESULTS = FILES + "/nxtest"


def default_home(pkg=PKG):
    """The app's home folder when the user moved it nowhere: the Dev build keeps its own beside the release app's."""
    return "/sdcard/NXReduxDev" if pkg.endswith(".dev") else "/sdcard/NXRedux"


HOME = os.environ.get("NX_HOME") or default_home()
ROMS = HOME + "/Roms"
TEST_DIR = "/sdcard/nxtest-dir"
TERMINAL_SYNC = ("done", "failed", "timeout", "refused", "stopped")
DEFAULT_SERIAL = os.environ.get("NX_PHONE_SERIAL") or os.environ.get("ANDROID_SERIAL")


class FoldError(RuntimeError):
    pass


class Fold(AdbDevice):
    def __init__(self, serial, verbose=True, activity_hooks=False):
        self.serial = serial
        self.verbose = verbose
        # The hooks as activity starts: some devices (the AYANEO, Android 11) drop adb broadcasts to a force-stopped app.
        self.activity_hooks = activity_hooks
        self._n = 0

    # ---- plumbing -----------------------------------------------------

    def log(self, msg):
        if self.verbose:
            print("[fold] " + msg, flush=True)

    def _adb(self, args, timeout=60, check=True):
        cmd = ["adb", "-s", self.serial] + list(args)
        try:
            p = subprocess.run(cmd, capture_output=True, timeout=timeout)
        except subprocess.TimeoutExpired:
            raise FoldError("adb timed out: %s" % " ".join(shlex.quote(a) for a in args))
        if check and p.returncode != 0:
            raise FoldError("adb %s failed (%d): %s" % (args[0], p.returncode,
                                                        p.stderr.decode("utf-8", "replace").strip()))
        return p

    def require_present(self):
        if not self.present():
            raise FoldError("Fold %s is not on adb" % self.serial)

    def run_as(self, cmd, timeout=60):
        """A shell command as the app (cwd = its data dir), through a pushed script
        so paths with spaces or quotes need no second layer of quoting."""
        self._n += 1
        with tempfile.NamedTemporaryFile("w", suffix=".sh", delete=False, newline="\n") as f:
            f.write(cmd + "\n")
            local = f.name
        remote = "/data/local/tmp/nxtest-runas-%d.sh" % (self._n % 4)
        try:
            self._adb(["push", local, remote], timeout=30)
        finally:
            os.remove(local)
        self.sh("chmod 644 %s" % remote)
        return self.sh("run-as %s sh %s" % (PKG, remote), timeout=timeout)

    def push(self, local, remote):
        self._adb(["push", local, remote], timeout=900)

    def pull(self, remote, local):
        self._adb(["pull", remote, local], timeout=900)

    def push_home(self, local, rel, mtime=None):
        """Copy a Mac file to <home>/<rel>; optional mtime (epoch s)."""
        dest = HOME + "/" + rel
        self.sh("mkdir -p %s" % q(os.path.dirname(dest)))
        self.push(local, dest)
        if mtime is not None:
            self.sh("touch -d @%d %s" % (int(mtime), q(dest)))

    def pull_home(self, rel, local):
        """Copy <home>/<rel> to the Mac. Returns False when it is missing."""
        if not self.exists(HOME + "/" + rel):
            return False
        self.pull(HOME + "/" + rel, local)
        return True

    def mtime(self, path):
        out = self.sh("stat -c %%Y %s 2>/dev/null" % q(path)).strip()
        return int(out) if out.isdigit() else None

    @staticmethod
    def wait_for(fn, timeout, interval=1.0):
        end = time.time() + timeout
        while True:
            v = fn()
            if v or time.time() >= end:
                return v
            time.sleep(interval)

    # ---- hooks --------------------------------------------------------

    def broadcast(self, action, extras="", background_start=False):
        if self.activity_hooks:
            # GAME_STOP and GAME_FF act in the game process, through its own activity.
            if action in ("GAME_STOP", "GAME_FF"):
                target = GAME_STOP_ACTIVITY
                extras = ("--ez ff %s" % ("false" if "--ez on false" in extras else "true")) if action == "GAME_FF" else ""
            else:
                target = TEST_ACTIVITY
            out = self.sh("am start -n %s -a %s%s %s" % (target, ACTION, action, extras))
            if "Error" in out:
                raise FoldError("activity hook %s: %s" % (action, out.strip()))
            return out
        cmd = "am broadcast %s-n %s -a %s%s %s" % (
            "--allow-background-activity-starts " if background_start else "", RECEIVER, ACTION, action, extras)
        out = self.sh(cmd)
        if "Broadcast completed" not in out:
            raise FoldError("broadcast %s: %s" % (action, out.strip()))
        return out

    def read_json(self, name):
        out = self.sh("run-as %s cat files/nxtest/%s.json 2>/dev/null" % (PKG, name)).strip()
        if not out:
            return None
        try:
            return json.loads(out)
        except ValueError:
            return None

    def reset(self):
        self.broadcast("RESET")

    def rm_result(self, name):
        self.sh("run-as %s rm -f files/nxtest/%s.json" % (PKG, name))

    def game_running(self):
        """True while GameActivity is the resumed activity."""
        out = self.sh("dumpsys activity activities | grep -E 'ResumedActivity'")
        return "GameActivity" in out

    def sync_stop(self):
        self.broadcast("SYNC_STOP")

    def game(self, path, tag, slot=None, timeout=60):
        """GAME hook; waits for game.json state running (or refused, or stopped). Returns game.json."""
        for name in ("game", "battery", "resume"):
            self.rm_result(name)
        extras = "--es path %s --es tag %s" % (q(path), tag)
        if slot is not None:
            extras += " --ei slot %d" % int(slot)
        self.broadcast("GAME", extras, background_start=True)
        j = self.wait_for(lambda: (lambda g: g if g and g.get("state") in ("running", "refused", "stopped") else None)(
            self.read_json("game")), timeout)
        return j

    def game_stop(self, timeout=20):
        """GAME_STOP (quits like the menu's Quit); waits for game.json state stopped."""
        self.broadcast("GAME_STOP")
        j = self.wait_for(lambda: (lambda g: g if g and g.get("state") == "stopped" else None)(
            self.read_json("game")), timeout)
        time.sleep(1)
        return j

    def clear_crash_log(self):
        self.sh("logcat -b crash -c")

    def crash_log(self):
        return self.sh("logcat -b crash -d").strip()

    # ---- cleanup ------------------------------------------------------

    def cleanup_nxtest(self):
        """Remove every nxtest-* file and directory: the home (Roms incl. .media/.retroachievements, Saves incl. a core's
        per-game folders, .userdata/shared incl. .minui), /sdcard/nxtest-dir, result JSONs, /data/local/tmp.
        Returns paths removed (dirs end in /)."""
        removed = []
        find = "find %s -name 'nxtest-*' " % q(HOME)
        removed += remove_nxtest_targets(self.sh, self.sh(find + "-type f 2>/dev/null", timeout=300),
                                         self.sh(find + "-type d -prune 2>/dev/null", timeout=300))
        if self.exists(TEST_DIR):
            self.sh("rm -rf %s" % TEST_DIR)
            removed.append(TEST_DIR + "/")
        self.run_as("rm -f %s/*.json" % RESULTS)
        self.sh("rm -f /data/local/tmp/nxtest-*")
        return removed
