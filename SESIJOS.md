# SESIJOS.md – bendras telefono ir planšetės sesijų žurnalas

Naujausi įrašai viršuje. Formatas: `## DATA – įrenginys` ir trumpi punktai (kas pakeista, kas sužinota, kas liko).

## 2026-12-05 – planšetė

- 1.0.903: būgnelio mygtukas „Šiaurė“ rodo `auto ● įj. / ○ išj.`; ilgas paspaudimas (vibracija) persijungia automatinę šiaurės pataisą (SignalHeading + SunCal), saugoma `sky_cal/auto_north`.
- 1.0.904: atšaukta šilimo taisyklė (LiveRtk). Replay 90 min.: šuoliai >2 m 68 (900) → 93 (901 šilimas); be KF 113; `kf.code=5` 78, bet maks. 42 m.
- Planšetė (SM-X926B, MT6989 + MT6686): `MNL_Config.xml` `L5Test=1`, bet L5 matavimų nėra (tik 1575/1561/~1602 MHz); antena `null`, barometro nėra; `RfPathLossDb=5.0`.
- Šiaurės poslinkis dreifavo (698° → 1479° → 1490° → 1397°); auto šiaurė išjungta, kabinos žemėlapis išvalytas, kalibruota ranka.
- 1.0.906: auto šiaurės jungiklis valdo tik signalų pataisą (SunCal visada išj. – 903 klaida), išjungtas blokuoja ir paleidimo pataisą (reanchor).
- 1.0.907: epochos be pertekliaus (hacc = 0) nenaudojamos (18:43 – 5 palydovai, 4,8 km šuolis); replay nepakito. Bandyta praleisti 2 pirmas epochas po paleidimo – blogiau (68 → 71 šuolis), atmesta.
- 1.0.907: kai auto šiaurė išjungta – po paleidimo kryptis nepatikima, kol nekalibruota orientyru (Saulė, Mėnulis, žvaigždės, ranka, siena); magnetometras + Saulės žurnalas ir GNSS kursas jos nebetvirtina. Kabinos žemėlapio trynimo langas – tamsus, trumpas.
- 1.0.908: PGD planas paleidus nebeįkeliamas du kartus vienu metu, senas vaizdas neišvalomas (recycle) – buvo „getWidth() on a recycle()'d bitmap“, galimas lūžimas. Dvi vietos užklausos (langas + paslauga) ir 41 min. pertrauka (nubraukta iš naujausių) – ne klaidos.
- 1.0.909: tikroji „recycle()'d bitmap“ priežastis – žvaigždžių fono log'e bmp.width/height po uploadTexture (ji vaizdą išvalo); matmenys dabar nuskaitomi prieš. 908 PGD pataisa palikta (apsauga nuo lūžimo).
- 1.0.910: epocha naudojama tik kai perteklius (palydovai − 3 − sistemų laikrodžiai) ≥ 2; 907 hacc=0 sąlyga nesuveikdavo (hacc ~0,004). 19:55 įjungus palydovus žymeklis 35 s buvo už 600 m – replay: 640 m → 35 m. Kabina ir GSDC nepakito; 90 min. bute šuoliai > 2 m 68 → 72.
- Planšetės lustas (MNL_Config.xml): `L1Only` config=1 – L5 išjungtas Samsung (be root nekeičiama); anksčiau klaidingai skaityta `L5Test` (jo config=0). Gamyklinė GLONASS IFB lentelė (k −7..6: −7,94 … −6,34 m), GGTO, B1C DCB 2,05 m.
- Replay: GloBias pakeitus gamykline IFB lentele (ir priešingu ženklu, ir be pataisos) – kabinoje blogiau (D2 paklaida p50 0,7 → 2,1–2,8 m), bute be skirtumo. Paliekamas dabartinis GloBias mokymasis (910).
- Liko: įrašas kabinoje su 904 ir NTRIP baze, palyginti su zip5.

## 2026-12-05 – telefonas

- Sukurtas šis žurnalas; `CLAUDE.md` papildytas sinchronizavimo taisykle.
- Telefono `/vendor/etc/gnss_antenna_info.conf` – gamintojo šablono reikšmės (PCO 1.2/3.4/5.6 mm, L1 ir L2), ne tikra kalibracija; L5 įrašo nėra. `gps.conf` visi `RF_LOSS_*` = 0. Planšetės (SM-X926B) antenos konfigūracija dar netikrinta.
- Telefone proot aplinkoje `getprop`/`dumpsys` neleidžiami; `adb devices` tuščias.

## 2026-12-04 – ankstesnės sesijos (iš git istorijos)

- `573f2c2` Vault: šilimo metu mažai palydovų turinčios epochos nevidurkinamos; sąžiningas tikslumas ne mažesnis už nuotolį nuo 30 s neišlygintų medianos.
- `c13c2aa` RTK: FIX neleidžiamas stiprių atspindžių aplinkoje; ultra orbitos atnaujinamos kas 6 val.
