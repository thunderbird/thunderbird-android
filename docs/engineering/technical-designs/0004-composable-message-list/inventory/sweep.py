#!/usr/bin/env python3
"""Enumerate behaviour sites in the legacy message list.

Usage: sweep.py <repo> > sites.tsv

Each site gets an area from areas.tsv (first matching file/enclosing-function rule).

Every site printed here must be covered by at least one inventory row, or be
listed in not-behaviour.tsv with a reason. The output is the definition of done.
"""
import csv
import os
import re
import subprocess
import sys

PKG = "legacy/ui/legacy/src/main/java/com/fsck/k9/ui/messagelist"
TEST_PKG = "legacy/ui/legacy/src/test/java/com/fsck/k9/ui/messagelist"
HOST = "legacy/ui/legacy/src/main/java/com/fsck/k9/activity/MessageHomeActivity.kt"
RES = "legacy/ui/legacy/src/main/res"
XML = [
    f"{RES}/menu/message_list_context_menu.xml",
    f"{RES}/menu/message_list_option_menu.xml",
    f"{RES}/layout/message_list_error.xml",
    f"{RES}/layout/message_list_fragment.xml",
    f"{RES}/layout/message_list_item.xml",
    f"{RES}/layout/message_list_item_footer.xml",
    f"{RES}/layout/swipe_left_action.xml",
    f"{RES}/layout/swipe_right_action.xml",
]

# Code that no shipping build runs: the new-state rewrite (flag enable_message_list_new_state) and the
# Compose message items (flag use_compose_for_message_list_items). Both flags default to false with no overrides.
EXCLUDE = {
    f"{PKG}/MessageListFragment.kt",
    f"{PKG}/MessageListFragmentFactory.kt",
    f"{PKG}/item/ComposableMessageViewHolder.kt",
    f"{PKG}/item/MessageItemContent.kt",
}

FUN = re.compile(r"\bfun\s+(?:[\w.<>, ]+\.)?(\w+)\s*\(")
JAVA_METHOD = re.compile(r"^\s*(?:public|private|protected)?\s*(?:static\s+)?(?:final\s+)?[\w<>\[\]]+\s+(\w+)\s*\([^;]*$")

# Catch-all: every function is a site, so logic no other rule matches can't be skipped silently.
FUN_DECL = re.compile(r"^\s*(?:@\w+\s+)*(?:(?:override|private|internal|protected|public|open|suspend|inline|operator)\s+)*fun\s")

RULES = [
    ("override", re.compile(r"\boverride\s+fun\s+(\w+)|@Override")),
    ("listener", re.compile(r"\.(set|add)On\w+Listener\b|\bregisterFor\w+\(|\.observe\(|\.collect\b|\bOnBackPressedCallback\b")),
    ("branch", re.compile(r"^\s*(?:is\s+)?(?:R\.id|SwipeAction|KeyEvent|SortType|FolderMode|MessageListItem|Account\w*|ItemTouchHelper|MotionEvent)\.?[\w.]*(?:\s*,\s*[\w.]+)*\s*->")),
    ("string", re.compile(r"\bR\.(string|plurals)\.\w+")),
    ("pref", re.compile(r"\b(K9\.\w+|generalSettings\w*|\w*[Ss]ettings\.(?:display|interaction|privacy|notification)\w*|messageListPreferences\w*|appearance\.\w+|account\.(?!uuid\b|id\b)\w+)")),
    ("timing", re.compile(r"\b(postDelayed|delay\(|SystemClock|debounce|_MS\b|DURATION|TIMEOUT|INTERVAL)\b")),
    ("dimen", re.compile(r"\bR\.dimen\.\w+")),
    ("fun", FUN_DECL),
]

HOST_RULES = [
    ("host-call", re.compile(r"\bmessageListFragment\??\.\w+")),
    ("host-key", re.compile(r"KeyEvent\.KEYCODE_\w+ ->|^\s*'\w'(?:\s*,\s*'\w')*\s*->")),
]


def tracked(repo, path):
    out = subprocess.run(["git", "-C", repo, "ls-files", path], capture_output=True, text=True, check=True)
    return [p for p in out.stdout.split() if p not in EXCLUDE]


def sweep(repo, path, rules):
    enclosing = "-"
    with open(f"{repo}/{path}", encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            m = FUN.search(line) or (path.endswith(".java") and JAVA_METHOD.match(line))
            if m:
                enclosing = m.group(1)
            stripped = line.strip()
            if stripped.startswith(("import ", "package ", "//", "*", "/*")):
                continue
            for category, rx in rules:
                if rx.search(line):
                    yield category, path, n, enclosing, stripped[:160]


def xml_sites(repo):
    for path in XML:
        with open(f"{repo}/{path}", encoding="utf-8") as f:
            for n, line in enumerate(f, 1):
                m = re.search(r'android:id="@\+id/(\w+)"', line)
                if m:
                    yield "xml", path, n, m.group(1), line.strip()[:160]


def bridge_members(repo):
    path = f"{PKG}/MessageListFragmentBridgeContract.kt"
    with open(f"{repo}/{path}", encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            m = re.match(r"\s*(?:fun|val|var)\s+(\w+)", line)
            if m:
                yield "bridge", path, n, m.group(1), line.strip()[:160]


def tests(repo):
    for path in tracked(repo, TEST_PKG):
        with open(f"{repo}/{path}", encoding="utf-8") as f:
            for n, line in enumerate(f, 1):
                m = re.match(r"\s*fun\s+`?([^`(]+)`?\s*\(", line)
                if m:
                    yield "legacy-test", path, n, m.group(1).strip(), line.strip()[:160]


def load_areas(path):
    with open(path, encoding="utf-8") as f:
        return [
            (re.compile(r["file"]), re.compile(r["enclosing"]), r["area"])
            for r in csv.DictReader(f, delimiter="\t")
        ]


def area_for(areas, path, enclosing):
    name = path.rsplit("/", 1)[-1]
    for file_rx, enclosing_rx, area in areas:
        if file_rx.fullmatch(name) and enclosing_rx.search(enclosing):
            return area
    return "unassigned"


def main():
    repo = sys.argv[1]
    areas = load_areas(os.path.join(os.path.dirname(os.path.abspath(__file__)), "areas.tsv"))
    rows = []
    for path in tracked(repo, PKG):
        if path.endswith("BridgeContract.kt"):
            continue
        rows += sweep(repo, path, RULES)
    rows += bridge_members(repo)
    rows += sweep(repo, HOST, HOST_RULES)
    rows += xml_sites(repo)
    rows += tests(repo)

    seen = set()
    print("site_id\tcategory\tarea\tfile\tline\tenclosing\tsnippet")
    for category, path, n, enclosing, snippet in rows:
        key = (path, n)  # one site per line; the first matching rule names its category
        if key in seen:
            continue
        seen.add(key)
        short = path.rsplit("/", 1)[-1].removesuffix(".kt").removesuffix(".java").removesuffix(".xml")
        area = area_for(areas, path, enclosing)
        print(f"{category}:{short}:{n}\t{category}\t{area}\t{path}\t{n}\t{enclosing}\t{snippet}")


if __name__ == "__main__":
    main()
