#!/usr/bin/env python3
"""Post-chunk gate: python3 gate.py <sandbox> <base-sha> <chunk>. Exits non-zero on any failure."""
import fnmatch
import re
import subprocess
import sys
from pathlib import Path

KIT = Path(__file__).resolve().parent.parent
SUBJECT = re.compile(r"^(fixup! )*(feat|fix|refactor|style|test|chore|docs|build|perf)(\([\w./-]+\))?!?: \S")
FORBIDDEN = ["docs/engineering/**"]
APP_MODULES = ("app-composition/", "app-common/", "app-thunderbird/", "app-k9mail/")
INTERNAL_DEP = re.compile(r"projects\.[\w.]+\.(internal|impl)\w*\b", re.IGNORECASE)
LEGACY_DEP = re.compile(r"projects\.legacy\.")
LIVEDATA = re.compile(r"^import androidx\.lifecycle\.(\w*LiveData|asLiveData)\b")
INJECTION = re.compile(r"\bby (inject|viewModel|activityViewModel|sharedViewModel)\b|\bkoin(ViewModel|Inject)\b|\bget<")
TYPED_DEFINITION = re.compile(r"\b(single|factory|viewModel|scoped)<[\w.]+>\s*\{")
ASSERTION = re.compile(r"\b(assertThat|assertFailure|assertFailsWith|assert\w*)\b")
TRIVIAL_EDIT = re.compile(r"^\s*(import |package |$)")


def git(sandbox, *args):
    return subprocess.run(["git", "-C", sandbox, *args], check=True, capture_output=True, text=True).stdout


def match(path, patterns):
    return any(fnmatch.fnmatchcase(path, p) or fnmatch.fnmatchcase(path, p.replace("**/", "")) for p in patterns)


def added_lines(diff):
    return [l[1:] for l in diff.splitlines() if l.startswith("+") and not l.startswith("+++")]


def removed_lines(diff):
    return [l[1:] for l in diff.splitlines() if l.startswith("-") and not l.startswith("---")]


def main():
    sandbox, base, chunk = sys.argv[1:4]
    allow_file = KIT / "allow" / f"{chunk}.txt"
    entries = [l.strip() for l in allow_file.read_text().splitlines() if l.strip() and not l.startswith("#")]
    edit_only = [e[len("edit:"):].strip() for e in entries if e.startswith("edit:")]
    allow = [e[len("edit:"):].strip() if e.startswith("edit:") else e for e in entries]
    failures, notes = [], []

    status = git(sandbox, "status", "--porcelain")
    if status.strip():
        failures.append(f"uncommitted changes:\n{status}")

    commits = git(sandbox, "log", "--format=%h %s", f"{base}..HEAD").splitlines()
    if not commits:
        failures.append("no commits since base")
    for c in commits:
        if not SUBJECT.match(c.split(" ", 1)[1]):
            failures.append(f"commit subject not Conventional Commits: {c}")

    changes = git(sandbox, "diff", "--name-status", "-M", f"{base}..HEAD").splitlines()
    paths = set()
    for line in changes:
        parts = line.split("\t")
        paths.update(parts[1:])
    for p in sorted(paths):
        if match(p, FORBIDDEN):
            failures.append(f"forbidden path: {p}")
        elif not match(p, allow):
            failures.append(f"path outside allow/{chunk}.txt: {p}")

    for p in sorted(x for x in paths if x.endswith("build.gradle.kts")):
        diff = git(sandbox, "diff", f"{base}..HEAD", "--", p)
        for l in added_lines(diff):
            if INTERNAL_DEP.search(l) and not p.startswith(APP_MODULES):
                failures.append(f"new :internal/:impl dependency outside app modules: {p}: {l.strip()}")
            if LEGACY_DEP.search(l) and not p.startswith(("legacy/", *APP_MODULES)):
                failures.append(f"new legacy dependency from a non-legacy module: {p}: {l.strip()}")

    added_legacy = [l for l in changes if l.startswith("A\t") and l.split("\t")[1].startswith("legacy/")]
    for l in added_legacy:
        notes.append(f"new file in legacy (reviewer: CL-008): {l.split(chr(9))[1]}")

    for p in sorted(paths):
        if not (Path(sandbox) / p).exists():
            continue
        diff = git(sandbox, "diff", "-M", f"{base}..HEAD", "--", p)
        added, removed = added_lines(diff), removed_lines(diff)
        if match(p, edit_only):
            logic = [l for l in added if not TRIVIAL_EDIT.match(l)]
            if logic:
                notes.append(f"edit-only file has {len(logic)} added non-import lines (reviewer: CL-008): {p}")
        if p.endswith((".kt", ".java")):
            for l in added:
                if LIVEDATA.match(l.strip()):
                    failures.append(f"LiveData added: {p}: {l.strip()}")
            sites = [l for l in added if INJECTION.search(l)]
            if sites:
                notes.append(f"{len(sites)} new injection sites, each must be resolved by a DI test (reviewer: CL-014): {p}")
            if TYPED_DEFINITION.search("\n".join(added)):
                notes.append(f"interface-typed Koin definition, verify() won't check it (reviewer: CL-014): {p}")
        if "/test/" in p or "Test/" in p:
            lost = len([l for l in removed if ASSERTION.search(l)]) - len([l for l in added if ASSERTION.search(l)])
            if lost > 0:
                notes.append(f"{lost} fewer assertion lines, check none was weakened (reviewer): {p}")

    diff = git(sandbox, "diff", f"{base}..HEAD")
    todos = len(re.findall(r"^\+.*TODO\(chunk-\d\d\)", diff, re.M))
    bugs = len(re.findall(r"^\+.*BUG\(port\)", diff, re.M))
    notes.append(f"markers added: TODO(chunk-NN)={todos} BUG(port)={bugs}")
    notes.append(f"commits={len(commits)} files={len(paths)}")

    for n in notes:
        print(f"note: {n}")
    for f in failures:
        print(f"FAIL: {f}")
    print("GATE: " + ("FAIL" if failures else "PASS"))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
