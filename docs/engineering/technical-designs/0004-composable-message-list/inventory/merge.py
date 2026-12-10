#!/usr/bin/env python3
"""Merge per-area shards into inventory.tsv and not-behaviour.tsv.

Usage: merge.py

Each extractor writes only its own shards, inventory/<area>.tsv and
not-behaviour/<area>.tsv, so parallel agents never write the same file. Rows are deduped on id: an identical
duplicate is dropped (safe to re-run after a partial write), a conflicting one
is an error. Prints the row count of the merged file as the receipt.
"""
import csv
import glob
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))

PREFIXES = {
    "rows": "ROW", "click": "CLICK", "selection": "SEL", "swipe": "SWIPE", "search": "SEARCH",
    "sort": "SORT", "refresh": "REFRESH", "operations": "OP", "menu": "MENU", "views": "VIEW",
    "chrome": "CHROME", "hotkeys": "KEY", "host": "HOST", "notifications": "NOTIF",
}


def main():
    header, rows, errors = None, {}, []
    for path in sorted(glob.glob(os.path.join(HERE, "inventory", "*.tsv"))):
        area = os.path.basename(path).removesuffix(".tsv")
        prefix = PREFIXES.get(area)
        if prefix is None:
            errors.append(f"{path}: unknown area {area!r}")
            continue
        with open(path, encoding="utf-8") as f:
            reader = csv.reader(f, delimiter="\t")
            shard_header = next(reader)
            if header is None:
                header = shard_header
            elif shard_header != header:
                errors.append(f"{path}: header differs from other shards")
                continue
            for row in reader:
                if len(row) != len(header):
                    errors.append(f"{path}: {row[0]} has {len(row)} columns, expected {len(header)}")
                    continue
                if not row[0].startswith(f"ML-{prefix}-"):
                    errors.append(f"{path}: {row[0]} doesn't use prefix ML-{prefix}-")
                if row[0] in rows and rows[row[0]] != row:
                    errors.append(f"{path}: conflicting duplicate id {row[0]}")
                rows[row[0]] = row

    if errors:
        print("\n".join(errors), file=sys.stderr)
        sys.exit(1)

    order = list(PREFIXES.values())
    def key(row_id):
        _, prefix, number = row_id.split("-")
        return order.index(prefix), int(number)

    out = os.path.join(HERE, "inventory.tsv")
    with open(out, "w", encoding="utf-8") as f:
        writer = csv.writer(f, delimiter="\t", lineterminator="\n", quoting=csv.QUOTE_NONE, escapechar="\\")
        writer.writerow(header)
        for row_id in sorted(rows, key=key):
            writer.writerow(rows[row_id])
    print(f"{len(rows)} rows -> {out}")

    excluded = {}
    for path in sorted(glob.glob(os.path.join(HERE, "not-behaviour", "*.tsv"))):
        with open(path, encoding="utf-8") as f:
            for row in csv.DictReader(f, delimiter="\t"):
                excluded[row["site_id"]] = row["reason"]
    out = os.path.join(HERE, "not-behaviour.tsv")
    with open(out, "w", encoding="utf-8") as f:
        f.write("site_id\treason\n")
        for site_id in sorted(excluded):
            f.write(f"{site_id}\t{excluded[site_id]}\n")
    print(f"{len(excluded)} not-behaviour sites -> {out}")


if __name__ == "__main__":
    main()
