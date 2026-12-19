#!/usr/bin/env python3
"""Checks chunks/manifest.tsv against inventory/inventory.tsv and prints rows per chunk."""
import csv
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
INVENTORY = HERE.parent / "inventory" / "inventory.tsv"


def read_tsv(path):
    with open(path, newline="") as f:
        return list(csv.DictReader(f, delimiter="\t", quoting=csv.QUOTE_NONE, quotechar=None))


def main():
    errors = []
    manifest = read_tsv(HERE / "manifest.tsv")
    order = {}
    for n, chunk in enumerate(manifest, start=1):
        cid = chunk["id"]
        if cid != f"chunk-{n:02d}":
            errors.append(f"{cid}: expected chunk-{n:02d} at position {n}")
        order[cid] = n
        if not (HERE / chunk["brief"]).is_file():
            errors.append(f"{cid}: brief {chunk['brief']} missing")
        deps = [] if chunk["depends_on"] == "-" else chunk["depends_on"].split(",")
        for dep in deps:
            if order.get(dep, n) >= n:
                errors.append(f"{cid}: depends on {dep}, which is not an earlier chunk")

    rows = read_tsv(INVENTORY)
    per_chunk = defaultdict(list)
    for row in rows:
        chunk = row["chunk"]
        if row["triage"] in ("retired", "skip"):
            if chunk != "-":
                errors.append(f"{row['id']}: {row['triage']} but assigned to {chunk}")
        elif chunk not in order:
            errors.append(f"{row['id']}: chunk {chunk or '(empty)'} not in manifest")
        else:
            per_chunk[chunk].append(row)

    for chunk in manifest:
        assigned = per_chunk[chunk["id"]]
        triage = Counter(r["triage"] for r in assigned)
        e2e = sum(1 for r in assigned if r["test_layer"].startswith("e2e"))
        summary = ", ".join(f"{n} {t}" for t, n in sorted(triage.items()))
        print(f"{chunk['id']}  {len(assigned):3d} rows  {e2e:3d} e2e  {chunk['kind']:<11}  {summary}")

    live = sum(len(v) for v in per_chunk.values())
    print(f"assigned {live} live rows to {len(manifest)} chunks")
    for error in errors:
        print(f"ERROR: {error}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
