#!/usr/bin/env python3
"""Report which sweep sites are covered by inventory evidence ranges.

Usage: coverage.py sites.tsv inventory.tsv [not-behaviour.tsv] [--area AREA] [--uncovered FILE...]

With --area, only that area's sites count and every uncovered one is listed, so an
extractor can check its own shards: coverage.py sites.tsv inventory/swipe.tsv
not-behaviour/swipe.tsv --area swipe

A site is covered when an inventory row's evidence cites its file with a line
range containing it, or when not-behaviour.tsv lists its site_id. Only rows
of the site's own area count: rows may cite other areas' code as evidence, but
that doesn't cover those sites, because no row there describes them. Sites in the
out-of-scope area don't count. Pass the merged inventory.tsv (see merge.py).
"""
import csv
import re
import sys
from collections import Counter

EVIDENCE = re.compile(r"([\w.]+\.(?:kt|java|xml)):(\d+)(?:-(\d+))?")


def read(path):
    with open(path, encoding="utf-8") as f:
        return list(csv.DictReader(f, delimiter="\t"))


def main():
    args = sys.argv[1:]
    only = set()
    area = None
    if "--area" in args:
        i = args.index("--area")
        area = args[i + 1]
        del args[i:i + 2]
    if "--uncovered" in args:
        i = args.index("--uncovered")
        only = set(args[i + 1:])
        args = args[:i]
    sites, inventory = read(args[0]), read(args[1])
    excluded = {r["site_id"] for r in read(args[2])} if len(args) > 2 else set()

    ranges = []
    for row in inventory:
        for name, start, end in EVIDENCE.findall(row["evidence"]):
            ranges.append((name, int(start), int(end or start), row["area"]))

    sites = [s for s in sites if s.get("area") != "out-of-scope"]
    if area:
        sites = [s for s in sites if s.get("area") == area]
    total, covered = Counter(), Counter()
    area_total, area_covered = Counter(), Counter()
    uncovered = []
    for site in sites:
        name = site["file"].rsplit("/", 1)[-1]
        line = int(site["line"])
        total[name] += 1
        area_total[site.get("area", "-")] += 1
        hit = site["site_id"] in excluded or any(
            n == name and s <= line <= e and a == site.get("area") for n, s, e, a in ranges
        )
        if hit:
            covered[name] += 1
            area_covered[site.get("area", "-")] += 1
        else:
            uncovered.append(site)

    print(f"covered {sum(covered.values())}/{sum(total.values())} sites")
    print("by area:")
    for area in sorted(area_total):
        print(f"  {area_covered[area]:>4}/{area_total[area]:<4} {area}")
    print("by file:")
    for name in sorted(total):
        print(f"  {covered[name]:>4}/{total[name]:<4} {name}")
    for site in uncovered:
        if area or site["file"].rsplit("/", 1)[-1] in only:
            print("\t".join([site["site_id"], site["enclosing"], site["snippet"]]))


if __name__ == "__main__":
    main()
