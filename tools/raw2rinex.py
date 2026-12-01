#!/usr/bin/env python3
"""Vault gnss_raw.csv -> RINEX 3.04 stebėjimų failas (RTKLIB ir kitiems įrankiams).

Naudojimas: python3 raw2rinex.py gnss_raw.csv išvestis.obs [--fix gnss_fix.csv] [--from MS] [--to MS]

Pseudoatstumai skaičiuojami pagal Android GnssMeasurement taisykles (laiko skalė pagal sistemą),
fazė = ADR / bangos ilgis (tik kai ADR galioja), Doplerio poslinkis = -pseudoatstumo greitis / bangos ilgis.
Signalų kodai pagal stulpelį „kodas“ (Android codeType); senuose įrašuose be jo – numatytieji.
Tas pats palydovas su tuo pačiu RINEX kodu epochoje du kartus – paliekamas stipresnis.
"""
import csv
import math
import statistics
import sys
from collections import OrderedDict

C = 299792458.0
WEEK_NS = 604800 * 10**9
DAY_NS = 86400 * 10**9
LEAP_S = 18                                    # GPS - UTC (GLONASS laikui)
GPS_EPOCH_ORD = 722820                         # datetime.date(1980, 1, 6).toordinal()

ST_CODE_LOCK = 1
ST_TOW_DECODED = 8
ST_GLO_TOD_DECODED = 128
ST_TOW_KNOWN = 16384
ST_GLO_TOD_KNOWN = 32768
ADR_VALID, ADR_RESET, ADR_SLIP = 1, 2, 4


def band(sysname, sig):
    """(RINEX sistemos raidė, dažnio skaitmuo, numatytasis kodas) arba None."""
    t = {
        ("GPS", "L1"): ("G", "1", "C"), ("GPS", "L5"): ("G", "5", "Q"),
        ("QZS", "L1"): ("J", "1", "C"), ("QZS", "L5"): ("J", "5", "Q"),
        ("GAL", "E1"): ("E", "1", "C"), ("GAL", "E5a"): ("E", "5", "Q"), ("GAL", "E5b"): ("E", "7", "Q"),
        ("BDS", "B1I"): ("C", "2", "I"), ("BDS", "B1C"): ("C", "1", "P"), ("BDS", "B2a"): ("C", "5", "P"),
        ("GLO", "G1"): ("R", "1", "C"),
    }
    return t.get((sysname, sig))


def sat_id(s, svid):
    if s == "R":
        return "R%02d" % svid if 1 <= svid <= 24 else None     # dažnio kanalas vietoj vietos – praleidžiama
    if s == "J":
        return "J%02d" % (svid - 192) if 193 <= svid <= 202 else None
    return "%s%02d" % (s, svid) if 1 <= svid <= 99 else None


def pseudorange_m(s, t_rx_ns, svt_ns, state):
    if s in ("G", "E", "J"):
        if not state & (ST_TOW_DECODED | ST_TOW_KNOWN):
            return None
        t = t_rx_ns % WEEK_NS
        dt = t - svt_ns
    elif s == "C":
        if not state & (ST_TOW_DECODED | ST_TOW_KNOWN):
            return None
        t = (t_rx_ns - 14 * 10**9) % WEEK_NS
        dt = t - svt_ns
    elif s == "R":
        if not state & (ST_GLO_TOD_DECODED | ST_GLO_TOD_KNOWN):
            return None
        t = (t_rx_ns + (3 * 3600 - LEAP_S) * 10**9) % DAY_NS
        dt = t - svt_ns
        if dt > DAY_NS / 2: dt -= DAY_NS
        if dt < -DAY_NS / 2: dt += DAY_NS
        pr = dt * 1e-9 * C
        return pr if 1.5e7 < pr < 3.0e7 else None
    else:
        return None
    if dt > WEEK_NS / 2: dt -= WEEK_NS
    if dt < -WEEK_NS / 2: dt += WEEK_NS
    pr = dt * 1e-9 * C
    return pr if 1.5e7 < pr < 4.5e7 else None


def gps_to_cal(ns):
    """GPS laikas (ns nuo 1980-01-06) -> (metai, mėn, diena, val, min, sek float)."""
    import datetime
    days, rem = divmod(ns, DAY_NS)
    d = datetime.date.fromordinal(GPS_EPOCH_ORD + int(days))
    sec = rem / 1e9
    h = int(sec // 3600); m = int((sec - h * 3600) // 60); s = sec - h * 3600 - m * 60
    return d.year, d.month, d.day, h, m, s


def f14(v):
    return "%14.3f" % v if v is not None and abs(v) < 1e10 else " " * 14


def main():
    a = sys.argv[1:]
    if len(a) < 2:
        print(__doc__); sys.exit(1)
    src, dst = a[0], a[1]
    fix = a[a.index("--fix") + 1] if "--fix" in a else None
    t_from = int(a[a.index("--from") + 1]) if "--from" in a else None
    t_to = int(a[a.index("--to") + 1]) if "--to" in a else None

    epochs = OrderedDict()      # time_nanos -> {"t": GPS ns, "obs": {sat: {code: [pr, ph, lli, dop, snr]}}}
    types = {}                  # sistema -> nuoseklus kodų sąrašas (pvz. "1C")
    fb0 = None
    stats = {"eilučių": 0, "be_laiko": 0, "be_sistemos": 0, "dublikatų": 0}
    with open(src, newline="") as fh:
        for r in csv.DictReader(fh):
            stats["eilučių"] += 1
            try:
                ms = int(r["laikas_ms"])
                if t_from and ms < t_from or t_to and ms > t_to:
                    continue
                b = band(r["konstelacija"], r["signalas"])
                if not b:
                    stats["be_sistemos"] += 1; continue
                s, f, dcode = b
                sid = sat_id(s, int(r["svid"]))
                if not sid:
                    stats["be_sistemos"] += 1; continue
                tn = int(r["time_nanos"]); fb = int(r["full_bias_nanos"])
                bias = float(r["bias_nanos"] or 0); off = float(r["time_offset_ns"] or 0)
                state = int(r["state"]); svt = int(r["recv_sv_time_ns"])
            except (ValueError, KeyError):
                stats["be_laiko"] += 1; continue
            if fb0 is None: fb0 = fb
            t_rx = tn + off - (fb + bias)                      # imtuvo laikas pagal GPS skalę, ns
            pr = pseudorange_m(s, int(round(t_rx)), svt, state)
            if pr is None:
                stats["be_laiko"] += 1; continue
            code = (r.get("kodas") or "").strip() or dcode
            rc = f + code
            freq = float(r["dazniu_hz"] or 0) or {"1": 1575.42e6, "5": 1176.45e6, "2": 1561.098e6, "7": 1207.14e6}[f]
            lam = C / freq
            ph = None; lli = 0
            adr_st = int(r.get("adr_state") or 0)
            if adr_st & ADR_VALID and not adr_st & ADR_RESET:
                try:
                    ph = float(r["adr_m"]) / lam
                    if adr_st & ADR_SLIP: lli = 1
                except ValueError:
                    ph = None
            dop = None
            try:
                dop = -float(r["doplerio_mps"]) / lam
            except (ValueError, KeyError):
                pass
            snr = float(r["cn0_dbhz"] or 0)
            ep = epochs.setdefault(tn, {"t": tn - (fb + bias), "obs": {}})
            o = ep["obs"].setdefault(sid, {})
            if rc in o:
                stats["dublikatų"] += 1
                if o[rc][4] >= snr: continue
            o[rc] = [pr, ph, lli, dop, snr]
            lst = types.setdefault(s, [])
            if rc not in lst: lst.append(rc)

    if not epochs:
        print("Nėra tinkamų matavimų", stats); sys.exit(2)

    pos = (0.0, 0.0, 0.0)
    if fix:
        la, lo, h = [], [], []
        with open(fix, newline="") as fh:
            for r in csv.DictReader(fh):
                try:
                    la.append(float(r["platuma"])); lo.append(float(r["ilguma"])); h.append(float(r["aukstis_elips_m"]))
                except (ValueError, KeyError):
                    pass
        if la:
            pos = ecef(statistics.median(la), statistics.median(lo), statistics.median(h))

    first = gps_to_cal(int(next(iter(epochs.values()))["t"]))
    with open(dst, "w") as out:
        def hl(text, label):
            out.write("%-60s%-20s\n" % (text, label))
        hl("     3.04           OBSERVATION DATA    M (MIXED)", "RINEX VERSION / TYPE")
        hl("raw2rinex.py        Vault", "PGM / RUN BY / DATE")
        hl("VAULT", "MARKER NAME")
        hl("Vault               Vault", "OBSERVER / AGENCY")
        hl("0                   Samsung SM-X926B    MT6686", "REC # / TYPE / VERS")
        hl("0                   SM-X926B INTERNAL", "ANT # / TYPE")
        hl("%14.4f%14.4f%14.4f" % pos, "APPROX POSITION XYZ")
        hl("%14.4f%14.4f%14.4f" % (0, 0, 0), "ANTENNA: DELTA H/E/N")
        for s in sorted(types):
            obs = []
            for rc in types[s]:
                obs += ["C" + rc, "L" + rc, "D" + rc, "S" + rc]
            line = "%s  %3d" % (s, len(obs))
            chunks = [obs[i:i + 13] for i in range(0, len(obs), 13)]
            for i, ch in enumerate(chunks):
                txt = (line if i == 0 else "      ") + "".join(" %3s" % x for x in ch)
                hl(txt, "SYS / # / OBS TYPES")
        y, mo, d, h, mi, se = first
        hl("%6d%6d%6d%6d%6d%13.7f     GPS" % (y, mo, d, h, mi, se), "TIME OF FIRST OBS")
        if "R" in types:
            hl("  0", "GLONASS SLOT / FRQ #")
            hl(" C1C    0.000 C1P    0.000 C2C    0.000 C2P    0.000", "GLONASS COD/PHS/BIS")
        hl("", "END OF HEADER")
        n_ep = 0
        for ep in epochs.values():
            if not ep["obs"]:
                continue
            y, mo, d, h, mi, se = gps_to_cal(int(ep["t"]))
            out.write("> %4d %02d %02d %02d %02d%11.7f  0%3d\n" % (y, mo, d, h, mi, se, len(ep["obs"])))
            for sid in sorted(ep["obs"]):
                s = sid[0]; o = ep["obs"][sid]; line = sid
                for rc in types[s]:
                    v = o.get(rc)
                    if v is None:
                        line += " " * 64
                        continue
                    pr, ph, lli, dop, snr = v
                    line += f14(pr) + "  "
                    line += (f14(ph) + ("%1d" % lli if lli else " ") + " ") if ph is not None else " " * 16
                    line += f14(dop) + "  " if dop is not None else " " * 16
                    line += f14(snr) + "  "
                out.write(line.rstrip() + "\n")
            n_ep += 1
    print("RINEX:", dst, "| epochų", n_ep, "| sistemos", {k: v for k, v in sorted(types.items())}, "|", stats)


def ecef(lat, lon, h):
    a = 6378137.0; e2 = 6.69437999014e-3
    la, lo = math.radians(lat), math.radians(lon)
    n = a / math.sqrt(1 - e2 * math.sin(la) ** 2)
    return ((n + h) * math.cos(la) * math.cos(lo), (n + h) * math.cos(la) * math.sin(lo), (n * (1 - e2) + h) * math.sin(la))


if __name__ == "__main__":
    main()
