#!/usr/bin/env python3
"""Report which sweep sites are covered by inventory evidence ranges.

Usage: coverage.py sites.tsv inventory.tsv [not-behaviour.tsv] [--uncovered FILE...]

A site is covered when an inventory row's evidence cites its file with a line
range containing it, or when not-behaviour.tsv lists its site_id.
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
    if "--uncovered" in args:
        i = args.index("--uncovered")
        only = set(args[i + 1:])
        args = args[:i]
    sites, inventory = read(args[0]), read(args[1])
    excluded = {r["site_id"] for r in read(args[2])} if len(args) > 2 else set()

    ranges = []
    for row in inventory:
        for name, start, end in EVIDENCE.findall(row["evidence"]):
            ranges.append((name, int(start), int(end or start), row["id"]))

    total, covered = Counter(), Counter()
    uncovered = []
    for site in sites:
        name = site["file"].rsplit("/", 1)[-1]
        line = int(site["line"])
        total[name] += 1
        hit = site["site_id"] in excluded or any(
            n == name and s <= line <= e for n, s, e, _ in ranges
        )
        if hit:
            covered[name] += 1
        else:
            uncovered.append(site)

    print(f"covered {sum(covered.values())}/{sum(total.values())} sites")
    for name in sorted(total):
        print(f"  {covered[name]:>4}/{total[name]:<4} {name}")
    for site in uncovered:
        if site["file"].rsplit("/", 1)[-1] in only:
            print("\t".join([site["site_id"], site["enclosing"], site["snippet"]]))


if __name__ == "__main__":
    main()
