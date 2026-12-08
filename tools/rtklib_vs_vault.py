#!/usr/bin/env python3
"""Vault RTK (gnss_rtk_live.csv) palyginimas su RTKLIB rnx2rtkp išvestimi (.pos).

Naudojimas: python3 -I rtklib_vs_vault.py gnss_rtk_live.csv rtk.pos

Lyginama pagal GPS sekundę (TOW, tas pats sekundės žingsnis). Išvestyje – tik agreguoti skaičiai,
jokių koordinačių: nei stdout, nei failuose. Mūsų FIX = fix==1; RTKLIB FIX = Q==1 (.pos 6 stulpelis).
"""
import argparse
import csv
import math
import statistics as st
from collections import Counter

GPS_EPOCH_UNIX = 315964800
LEAP = 18


def tow_of_unix_ms(ms):
    gps = ms / 1000.0 - GPS_EPOCH_UNIX + LEAP
    return gps % 604800.0


def load_vault(path):
    out = {}
    with open(path, newline="") as f:
        for r in csv.DictReader(f):
            try:
                ms = int(r["laikas_ms"])
                lat = float(r["platuma"])
                lon = float(r["ilguma"])
                h = float(r["aukstis_m"])
                fix = int(r["fix"])
            except (KeyError, ValueError):
                continue
            tow = round(tow_of_unix_ms(ms))
            out.setdefault(tow, (lat, lon, h, fix))
    return out


def load_rtklib(path):
    out = {}
    with open(path) as f:
        for line in f:
            if line.startswith("%") or not line.strip():
                continue
            p = line.split()
            tow = round(float(p[1]))
            out.setdefault(tow, (float(p[2]), float(p[3]), float(p[4]), int(p[5])))
    return out


def dist_en(lat1, lon1, lat2, lon2):
    """Horizontalus atstumas (m) ir aukščio skirtumas pagal vietinį plokštumos apytikslį."""
    R = 6378137.0
    phi = math.radians((lat1 + lat2) / 2)
    dn = math.radians(lat2 - lat1) * R
    de = math.radians(lon2 - lon1) * R * math.cos(phi)
    return math.hypot(dn, de)


def pct(v, p):
    if not v:
        return float("nan")
    s = sorted(v)
    return s[min(len(s) - 1, int(p * len(s)))]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("vault_csv")
    ap.add_argument("rtklib_pos")
    a = ap.parse_args()
    v = load_vault(a.vault_csv)
    r = load_rtklib(a.rtklib_pos)
    common = sorted(set(v) & set(r))
    vf = Counter(v[t][3] for t in v)
    rq = Counter(r[t][3] for t in r)
    print(f"Vault epochų: {len(v)}  (fix==1: {vf.get(1, 0)})")
    print(f"RTKLIB epochų: {len(r)}  (Q: {dict(rq)})")
    print(f"bendrų epochų (TOW): {len(common)}")

    both_fix, dh, dv = [], [], []
    v_only = r_only = both_nofix = 0
    for t in common:
        lv, lr = v[t], r[t]
        vfix = lv[3] == 1
        rfix = lr[3] == 1
        if vfix and rfix:
            d = dist_en(lv[0], lv[1], lr[0], lr[1])
            dh.append(d)
            dv.append(abs(lv[2] - lr[2]))
            both_fix.append(t)
        elif vfix:
            v_only += 1
        elif rfix:
            r_only += 1
        else:
            both_nofix += 1

    print(f"abiejuose FIX: {len(both_fix)}")
    if dh:
        print(f"  horizontalus skirtumas (m): p50 {pct(dh, .5):.3f}, p90 {pct(dh, .9):.3f}, max {max(dh):.3f}")
        print(f"  aukščio skirtumas (m):      p50 {pct(dv, .5):.3f}, p90 {pct(dv, .9):.3f}, max {max(dv):.3f}")
        print(f"  dalis su H < 0,05 m: {sum(1 for x in dh if x < 0.05) / len(dh):.3f}, H < 0,10 m: {sum(1 for x in dh if x < 0.10) / len(dh):.3f}")
    print(f"tik Vault FIX: {v_only}")
    print(f"tik RTKLIB FIX: {r_only}")
    print(f"nei vieno FIX: {both_nofix}")


if __name__ == "__main__":
    main()
