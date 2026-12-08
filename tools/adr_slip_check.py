#!/usr/bin/env python3
"""ADR šuolių patikra: lusto vėliavos (CYCLE_SLIP / RESET) prieš mūsų Doplerio integralo detektorių.

Naudojimas: python3 -I adr_slip_check.py gnss_raw.csv [--thr 1.0] [--dt-max 1.5]

Lusto pusė: epocha su ADR_STATE_CYCLE_SLIP (bit 2) arba ADR_STATE_RESET (bit 1) tame pačiame palydove.
Mūsų pusė (kaip Rtk.kt, dopplerSlips): ΔADR tarp gretimų galiojančių matavimų lyginamas su
vidutiniu pseudoatstumo greičiu · Δt; |liekana| > thr (m) – fazės šuolis.
Tik ADR_VALID (bit 0) matavimai; be Δt ≤ dt-max. Nieko neįrašo į repozitoriją – tik stdout.
"""
import argparse
import csv
from collections import defaultdict

ADR_VALID, ADR_RESET, ADR_SLIP = 1, 2, 4


def load(path):
    tracks = defaultdict(list)
    with open(path, newline="") as f:
        for r in csv.DictReader(f):
            try:
                t = int(r["laikas_ms"]) / 1000.0
                st = int(r["adr_state"])
                adr = float(r["adr_m"])
                prr = float(r["doplerio_mps"])
            except (KeyError, ValueError):
                continue
            key = (r["konstelacija"], r["svid"], r["signalas"], r.get("kodas", ""), r.get("dazniu_hz", ""))
            tracks[key].append((t, st, adr, prr))
    for k in tracks:
        tracks[k].sort()
    return tracks


def analyse(tracks, thr, dt_max):
    chip_flags = []          # (t, key) epochos, kai lustas pažymėjo šuolį
    det_flags = []           # (t, key, liekana)
    pairs = 0
    for key, rows in tracks.items():
        for i in range(1, len(rows)):
            t0, s0, a0, p0 = rows[i - 1]
            t1, s1, a1, p1 = rows[i]
            dt = t1 - t0
            if dt <= 0 or dt > dt_max:
                continue
            if (s1 & (ADR_SLIP | ADR_RESET)) and (s1 & ADR_VALID):
                chip_flags.append((t1, key))
            if not ((s0 & ADR_VALID) and (s1 & ADR_VALID)) or a0 == 0 or a1 == 0:
                continue
            pairs += 1
            resid = (a1 - a0) - 0.5 * (p0 + p1) * dt
            if abs(resid) > thr:
                det_flags.append((t1, key, resid))
    return chip_flags, det_flags, pairs


def match(chip, det, win=1.5):
    """Sutaptis: tas pats palydovas, ±win s."""
    by_key = defaultdict(list)
    for t, k, r in det:
        by_key[k].append(t)
    matched_det = set()
    both = 0
    for t, k in chip:
        hit = False
        for td in by_key.get(k, []):
            if abs(td - t) <= win:
                hit = True
                matched_det.add((td, k))
        both += hit
    return both, len(chip) - both, len(det) - len(matched_det)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("raw")
    ap.add_argument("--thr", type=float, default=1.0)
    ap.add_argument("--dt-max", type=float, default=1.5)
    a = ap.parse_args()
    tracks = load(a.raw)
    chip, det, pairs = analyse(tracks, a.thr, a.dt_max)
    both, missed, false = match(chip, det)
    print(f"palydovų kanalų: {len(tracks)}, porų su galiojančia faze: {pairs}")
    print(f"lusto šuoliai (CYCLE_SLIP/RESET): {len(chip)}")
    print(f"mūsų detektorius (|liekana| > {a.thr} m): {len(det)}")
    print(f"sutapo (±1,5 s): {both}")
    print(f"praleido mūsų detektorius (lustas pažymėjo): {missed}")
    print(f"klaidingi suveikimai (mūsų be lusto, ±1,5 s): {false}")


if __name__ == "__main__":
    main()
