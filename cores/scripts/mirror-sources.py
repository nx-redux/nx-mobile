#!/usr/bin/env python3
"""Mirror every pinned emulator source into private GitHub repos, so a build never depends on an upstream staying up.

Sources: the cores and melonDS DS dependencies from `make print-sources`, the app's own git submodules, and every
submodule those reference at their pinned commits, recursively. Cores become <org>/nx-emu-<core>, everything else
<org>/nx-emu-dep-<owner>--<repo> (one repo per upstream URL, however many cores share it).

Each mirror carries upstream's branches and tags, plus a branch nx-pins/<sha> per pinned commit, so a pinned commit
survives upstream force-pushing or deleting it. Upstream deletions are never pruned.

Without --push it only fetches into the local cache and prints the plan; nothing is created on GitHub.

  scripts/mirror-sources.py                 # fetch + plan
  scripts/mirror-sources.py --push          # create missing repos (private, Actions off) and push
  scripts/mirror-sources.py --only dolphin  # one core and its submodules
"""
import argparse
import os
import posixpath
import re
import shutil
import subprocess
import sys
from urllib.parse import urlsplit, urlunsplit

CORES_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO_ROOT = os.path.dirname(CORES_DIR)
PIN_PREFIX = "refs/heads/nx-pins/"
# Refs per push: keeps each push well under GitHub's per-push ref limit on repos with thousands of tags.
PUSH_CHUNK = 300
# Pushing with gh's token keeps it independent of whatever GitHub login the keychain holds.
GH_CRED = ["-c", "credential.helper=", "-c", "credential.helper=!gh auth git-credential"]


def run(cmd, check=True):
    r = subprocess.run(cmd, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if check and r.returncode != 0:
        raise RuntimeError("%s failed:\n%s" % (" ".join(cmd), (r.stderr or "").strip()))
    return r


def git(gitdir, *args, check=True):
    return run(["git", "--git-dir", gitdir] + list(args), check=check)


def normalize(url):
    url = url.strip()
    m = re.match(r"^[\w.-]+@([\w.-]+):(.+)$", url)
    if m:
        url = "https://%s/%s" % (m.group(1), m.group(2))
    url = re.sub(r"^git://", "https://", url)
    url = url.rstrip("/")
    if url.endswith(".git"):
        url = url[:-4]
    return url


def resolve(parent_url, sub_url):
    if not (sub_url.startswith("./") or sub_url.startswith("../")):
        return normalize(sub_url)
    p = urlsplit(normalize(parent_url))
    path = posixpath.normpath(posixpath.join(p.path, sub_url))
    return urlunsplit((p.scheme, p.netloc, path, "", ""))


def repo_name(kind, name, url):
    if kind == "core":
        base = "nx-emu-" + name
    else:
        parts = [x for x in urlsplit(url).path.split("/") if x]
        base = "nx-emu-dep-" + "--".join(parts[-2:] if len(parts) >= 2 else parts)
    return re.sub(r"[^A-Za-z0-9._-]", "-", base)[:100]


def make_cmd():
    return shutil.which("gmake") or "make"


def pinned_sources():
    out = run([make_cmd(), "-s", "--no-print-directory", "-C", CORES_DIR, "print-sources"]).stdout
    for line in out.splitlines():
        kind, name, url, sha = line.split()
        yield kind, name, normalize(url), sha
    # The app's own submodules (libretrodroid's oboe, rcheevos, ...) at the commits nx-mobile's HEAD records.
    gm = os.path.join(REPO_ROOT, ".gitmodules")
    if os.path.exists(gm):
        for name, path, url in gitmodules(["git", "config", "-f", gm]):
            sha = submodule_sha(["git", "-C", REPO_ROOT, "ls-tree", "HEAD", "--", path])
            if sha:
                yield "dep", name, normalize(url), sha


def gitmodules(config_cmd):
    r = run(config_cmd + ["--get-regexp", r"^submodule\..*\.(path|url)$"], check=False)
    if r.returncode != 0:
        return []
    subs = {}
    for line in r.stdout.splitlines():
        key, _, value = line.partition(" ")
        name, _, field = key[len("submodule."):].rpartition(".")
        subs.setdefault(name, {})[field] = value
    return [(n, s["path"], s["url"]) for n, s in subs.items() if "path" in s and "url" in s]


def submodule_sha(ls_tree_cmd):
    out = run(ls_tree_cmd, check=False).stdout.split()
    # "160000 commit <sha> <path>"; anything else is a stale .gitmodules entry with no gitlink behind it.
    return out[2] if len(out) >= 3 and out[1] == "commit" else None


class Mirror:
    def __init__(self, name, url, cache):
        self.name, self.url = name, url
        self.gitdir = os.path.join(cache, name + ".git")
        self.pins = set()
        self.error = None

    def fetch(self):
        # Submodule URLs come from third-party .gitmodules files: only plain https remotes reach git.
        u = urlsplit(self.url)
        if u.scheme != "https" or not u.hostname or self.url.startswith("-"):
            raise RuntimeError("refusing non-https url %r" % self.url)
        if not os.path.isdir(self.gitdir):
            # reftable: file-based refs collide on macOS when upstream has refs differing only in case (Catch2).
            run(["git", "init", "-q", "--bare", "--ref-format=reftable", self.gitdir])
            git(self.gitdir, "remote", "add", "--", "origin", self.url)
            git(self.gitdir, "config", "remote.origin.fetch", "+refs/heads/*:refs/heads/*")
            git(self.gitdir, "config", "--add", "remote.origin.fetch", "+refs/tags/*:refs/tags/*")
        print("  fetch %s" % self.url, flush=True)
        r = git(self.gitdir, "fetch", "-q", "origin", check=False)
        if r.returncode != 0:
            # A dead upstream is the case this backup exists for: keep going with what the cache already holds.
            print("    upstream fetch failed, using the cached copy: %s" % r.stderr.strip()[:200], flush=True)
        head = run(["git", "ls-remote", "--symref", "--", self.url, "HEAD"], check=False).stdout
        m = re.search(r"^ref: refs/heads/(\S+)\s+HEAD", head, re.M)
        if m:
            git(self.gitdir, "symbolic-ref", "HEAD", "refs/heads/" + m.group(1))

    def pin(self, sha):
        self.pins.add(sha)
        if git(self.gitdir, "cat-file", "-e", sha + "^{commit}", check=False).returncode != 0:
            # Not on any branch or tag (a PR head, or since force-pushed away): GitHub still serves it by SHA.
            git(self.gitdir, "fetch", "-q", "origin", sha, check=False)
        if git(self.gitdir, "cat-file", "-e", sha + "^{commit}", check=False).returncode != 0:
            raise RuntimeError("pinned commit %s is not in %s" % (sha, self.url))
        git(self.gitdir, "update-ref", PIN_PREFIX + sha, sha)

    def submodules(self, sha):
        for _, path, url in gitmodules(["git", "--git-dir", self.gitdir, "config", "--blob", sha + ":.gitmodules"]):
            sub_sha = submodule_sha(["git", "--git-dir", self.gitdir, "ls-tree", sha, "--", path])
            if sub_sha:
                yield resolve(self.url, url), sub_sha

    def size_mb(self):
        out = git(self.gitdir, "count-objects", "-v", check=False).stdout
        kb = sum(int(v) for k, v in re.findall(r"^(size|size-pack): (\d+)$", out, re.M))
        return kb // 1024

    def push(self, org):
        full = "%s/%s" % (org, self.name)
        if run(["gh", "repo", "view", full, "--json", "name"], check=False).returncode != 0:
            print("  create %s (private)" % full, flush=True)
            run(["gh", "repo", "create", full, "--private", "--disable-issues", "--disable-wiki",
                 "--description", "Mirror of %s, kept as a build backup for nx-mobile" % self.url])
            # Upstream workflows would otherwise run on every pushed branch and spend the org's Actions minutes.
            run(["gh", "api", "-X", "PUT", "repos/%s/actions/permissions" % full, "-F", "enabled=false"])
        refs = git(self.gitdir, "for-each-ref", "--format=%(refname)", "refs/heads", "refs/tags").stdout.split()
        # Pins first, so the commits builds need land even if a later chunk hits a size limit.
        refs.sort(key=lambda r: (not r.startswith(PIN_PREFIX), r))
        remote = "https://github.com/%s.git" % full
        for i in range(0, len(refs), PUSH_CHUNK):
            chunk = ["+%s:%s" % (r, r) for r in refs[i:i + PUSH_CHUNK]]
            print("  push %s refs %d-%d of %d" % (full, i + 1, i + len(chunk), len(refs)), flush=True)
            # GitHub sometimes drops a large push with no error text; a retry sends only what is still missing.
            for _ in range(3):
                r = run(["git"] + GH_CRED + ["--git-dir", self.gitdir, "push", remote] + chunk, check=False)
                if r.returncode == 0:
                    break
            else:
                raise RuntimeError("push to %s failed: %s" % (full, r.stderr.strip()[-500:]))
        head = git(self.gitdir, "symbolic-ref", "--short", "HEAD", check=False).stdout.strip()
        if head and head in {r[len("refs/heads/"):] for r in refs}:
            run(["gh", "repo", "edit", full, "--default-branch", head], check=False)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--push", action="store_true", help="create missing repos on GitHub and push (default: plan only)")
    ap.add_argument("--org", default="nx-redux")
    ap.add_argument("--cache", default=os.path.expanduser("~/.cache/nx-emu-mirrors"),
                    help="bare mirrors kept between runs (default: %(default)s)")
    ap.add_argument("--only", nargs="+", metavar="NAME", help="only these cores/deps (by core or dep name) and their submodules")
    args = ap.parse_args()
    os.makedirs(args.cache, exist_ok=True)

    mirrors = {}  # normalized url (lowercase) -> Mirror
    names = {}
    queue = []
    for kind, name, url, sha in pinned_sources():
        if args.only and name not in args.only:
            continue
        queue.append((kind, name, url, sha))
    if not queue:
        sys.exit("nothing matches --only %s" % " ".join(args.only or []))

    done = set()
    while queue:
        kind, name, url, sha = queue.pop(0)
        key = url.lower()
        m = mirrors.get(key)
        if m is None:
            m = mirrors[key] = Mirror(repo_name(kind, name, url), url, args.cache)
            print(m.name, flush=True)
            if m.name in names:
                # Two upstreams mapping to one name would otherwise share a cache dir and a GitHub repo.
                m.error = "name %s also used by %s" % (m.name, names[m.name].url)
            else:
                names[m.name] = m
                try:
                    m.fetch()
                except RuntimeError as e:
                    m.error = str(e)
        if m.error or (key, sha) in done:
            continue
        done.add((key, sha))
        try:
            m.pin(sha)
            for sub_url, sub_sha in m.submodules(sha):
                queue.append(("dep", None, sub_url, sub_sha))
        except RuntimeError as e:
            m.error = str(e)

    if args.push:
        for m in mirrors.values():
            if m.error:
                continue
            print(m.name, flush=True)
            try:
                m.push(args.org)
            except RuntimeError as e:
                m.error = str(e)

    print("\n%-52s %6s %5s  %s" % ("repo", "MB", "pins", "upstream"))
    total = 0
    for m in sorted(mirrors.values(), key=lambda m: (m.name.startswith("nx-emu-dep-"), m.name.lower())):
        mb = m.size_mb() if os.path.isdir(m.gitdir) else 0
        total += mb
        print("%-52s %6d %5d  %s" % (m.name, mb, len(m.pins), m.url))
    failed = [m for m in mirrors.values() if m.error]
    print("\n%d repos, %d MB in %s%s" % (len(mirrors), total, args.cache,
                                          "" if args.push else " (plan only: nothing pushed; rerun with --push)"))
    for m in failed:
        print("FAILED %s (%s): %s" % (m.name, m.url, m.error))
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
