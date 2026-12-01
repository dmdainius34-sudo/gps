#!/usr/bin/env python3
"""Vault gnss_rtcm.csv (žinučių turinys hex) -> RTCM3 dvejetainis srautas su kadrais ir CRC (RTKLIB convbin -r rtcm3).

Naudojimas: python3 rtcm2bin.py gnss_rtcm.csv base.rtcm3
"""
import csv
import sys


def crc24q(b):
    crc = 0
    for x in b:
        crc ^= x << 16
        for _ in range(8):
            crc <<= 1
            if crc & 0x1000000:
                crc ^= 0x1864CFB
    return crc & 0xFFFFFF


def main():
    if len(sys.argv) < 3:
        print(__doc__); sys.exit(1)
    n = 0
    with open(sys.argv[1], newline="") as f, open(sys.argv[2], "wb") as o:
        for r in csv.DictReader(f):
            try:
                p = bytes.fromhex(r["duomenys_hex"])
            except (ValueError, KeyError):
                continue
            h = bytes([0xD3, (len(p) >> 8) & 3, len(p) & 0xFF]) + p
            o.write(h + crc24q(h).to_bytes(3, "big")); n += 1
    print("RTCM3 kadrų:", n)


if __name__ == "__main__":
    main()
