#!/usr/bin/env python3
"""NTRIP bazės pozicijos patikra: visos 1005/1006 (VRS) ir 1032 (fizinė stotis) reikšmės iš Vault gnss_rtcm.csv.

Naudojimas: python3 -I rtcm_base_pos.py gnss_rtcm.csv

Išvestyje – tik stoties ID, laiko intervalai (UTC), žinučių skaičius ir atstumas nuo pirmosios 1005 pozicijos;
jokių koordinačių.
"""
import csv
import math
import sys
from datetime import datetime, timezone


def bits(b, pos, n, signed=False):
    v = int.from_bytes(b, "big")
    x = (v >> (len(b) * 8 - pos - n)) & ((1 << n) - 1)
    if signed and x >> (n - 1):
        x -= 1 << n
    return x


def main():
    if len(sys.argv) < 2:
        print(__doc__); sys.exit(1)
    seg, order = {}, []
    with open(sys.argv[1], newline="") as f:
        for r in csv.DictReader(f):
            t = r["tipas"]
            if t not in ("1005", "1006", "1032"):
                continue
            try:
                b = bytes.fromhex(r["duomenys_hex"]); ms = int(r["laikas_ms"])
            except (ValueError, KeyError):
                continue
            if t == "1032":
                sid = "%d/%d" % (bits(b, 12, 12), bits(b, 24, 12)); o = (42, 80, 118)
            else:
                sid = str(bits(b, 12, 12)); o = (34, 74, 114)
            xyz = tuple(round(bits(b, p, 38, True) * 1e-4, 3) for p in o)
            k = (t, sid, xyz)
            if k not in seg:
                seg[k] = [ms, ms, 0]; order.append(k)
            seg[k][1] = ms; seg[k][2] += 1
    fmt = lambda ms: datetime.fromtimestamp(ms / 1000, timezone.utc).strftime("%m-%d %H:%M:%S")
    ref = next((k[2] for k in order if k[0] != "1032"), None)
    for k in order:
        s = seg[k]
        d = "%.2f m nuo pirmosios 1005" % math.dist(ref, k[2]) if k[0] != "1032" and ref else ""
        print(k[0], "stotis", k[1], fmt(s[0]), "–", fmt(s[1]), "n=%d" % s[2], d)


if __name__ == "__main__":
    main()
