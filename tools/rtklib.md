# Vault palyginimas su RTKLIB

RTKLIB (rtklibexplorer) sukompiliuotas proot aplinkoje: `~/tools/bin/rnx2rtkp`, `~/tools/bin/convbin`
(`make LDLIBS=-lm` – be gfortran).

```
# duomenys iš planšetės į tuščią katalogą
for f in gnss_raw.csv gnss_fix.csv gnss_vault.csv gnss_rtk_live.csv gnss_rtcm.csv; do adb exec-out run-as lt.example.gnss cat cache/$f > $f; done
adb exec-out run-as lt.example.gnss cat files/brdc/BRDC00WRD_S_<METAI><DOY>0000_01D_MN.rnx > brdc.rnx
adb exec-out run-as lt.example.gnss cat files/sp3_aiub/COD0OPSULT.SP3 > cod.sp3

python3 -I raw2rinex.py gnss_raw.csv vault.obs --fix gnss_fix.csv     # telefonas -> RINEX 3.04
python3 -I rtcm2bin.py gnss_rtcm.csv base.rtcm3                        # NTRIP bazė -> RTCM3
convbin -r rtcm3 -tr <YYYY/MM/DD HH:MM:SS> -v 3.04 -od -os -o base.obs base.rtcm3

rnx2rtkp -k rtklib/spp.conf -o spp.pos vault.obs brdc.rnx
rnx2rtkp -k rtklib/sp3.conf -o sp3.pos vault.obs brdc.rnx cod.sp3
rnx2rtkp -k rtklib/rtk.conf -o rtk.pos vault.obs base.obs brdc.rnx
python3 -I rtklib_cmp.py
```

Pastabos: RTKLIB SPP – ITRF/WGS84, Vault ir RTK – ETRS89 (skirtumas Lietuvoje ~0,8 m).
Patalpoje sklaida 10–20 m – tikslumui vertinti reikia statinio įrašo lauke žinomame taške.
