# SESIJOS.md – bendras telefono ir planšetės sesijų žurnalas

Naujausi įrašai viršuje. Formatas: `## DATA – įrenginys` ir trumpi punktai (kas pakeista, kas sužinota, kas liko).

## 2026-12-08 – planšetė

- Šaka `claude/android17` = origin (`d048b22`), planšetėje 1.0.952 (Android 17, targetSdk 37), `ACCESS_LOCAL_NETWORK` suteiktas.
- Suliejimas (PeerLink, UDP 47610) Android 17 veikia: 12-07 08:07–08:13 planšetė iš telefono (SM-S938B) gavo 344 epochas per 342 s (be pertraukų, vėlavimas p50 0,4 s); 951 be leidimo paketai nepraeidavo.
- Tas pats įrašas (`cache/peer_log.csv`, tikro taško nėra – tik tarpusavio palyginimas): telefono ir planšetės Vault vietų skirtumas p50 15,5 m, p90 30,3 m (medianos viena nuo kitos 15,7 m, beveik tiksliai šiaurės–pietų kryptimi); sklaida apie savo medianą – telefonas p50 3,7 / p90 11,2 m, planšetė p50 6,8 / p90 17,4 m; skelbiamas tikslumas abiejų ~12,6 m; telefonas 21 palyd.
- Dabar planšetėje `peer_recv` ir `peer_use` išjungti. „Žymeklis pagal kitą prietaisą“ vietą tiesiog pakeičia (ne sveria).
- Liko: suliejimo įrašas žinomame taške (kadastro kampas) – kuris prietaisas arčiau tiesos; tik tada spręsti, ar verta sverti pagal tikslumą. Įrašas kabinoje su NTRIP baze (iš 12-05) – vis dar nepadarytas.

## 2026-12-06 – planšetė (vakaras)

- Pastatų šešėlis (`BuildingShadow`, OSM pastatai) ir vienpusis atsparus svėrimas – tik bandymams, išjungta pagal nutylėjimą (varnelė nustatymuose, eilutė ataskaitoje).
- Zenito taisyklė: palydovai ≥ 70° signalo stiprumo slenksčiu netildomi, svoris nemažinamas.
- Suliejimas (bandymas): 950 – transliacija; 951 – priėmėjų paieška apklausa (VAULTQ / VAULTA) ir tiesioginis siuntimas, nes namų Wi-Fi maršrutizatorius transliacijų nepraleido; 952 – Android 17 vietinio tinklo leidimas.

## 2026-12-06 – planšetė

- Kampo testas (žinomas taškas iš kadastro, planšetė ant žemės prie pastato): Vault žymeklis ~2,6–3 m nuo kampo, lustas ~2 m į kitą pusę, RTK float ~7,6 m. NlosBias „tik teigiama“ variantai nepadėjo – paliktas griežtas.
- RTK float apsauga: > max(30 m, 6σ) nuo kodo padėties 3 epochas arba > 100 m iškart – float paleidžiamas iš naujo, 20 epochų neskelbiama. Replay: kampas p90 17,3 → 10,6 m, butas p90 24,6 → 3,9 m, zip5 šuoliai > 2 m 8 → 2.
- ZUPT (σ 1 cm/s) – šaka claude/zupt-test (925): ramiau, bet kabinoje D1 p90 2,0 → 9,6 m; į pagrindinę nekeltas.
- 923: judėjimas – tik ≥ 2 s pagreitis arba ≥ 2 žingsniai (prisilietimai prie ekrano žymeklį šokdindavo 2–6 m); DGNSS būsena „išjungtas“.
- Pastovūs atspindžiai (NlosBias): liekana > 20 m to paties ženklo ≥ 20 epochų, C/N0 < 20 → svoris ×0,1. Replay: 90 min. šuoliai 72 → 67, D1–D3 ir GSDC nepablogėjo, st909 p90 13,8 → 12,9 m. Variantas 12 m / 22 dB-Hz – blogesnis (st909 p50 3,9 → 6,3 m).
- 917–922: kalibravimo langai trumpesni, Šiaurinė žvaigždė per kamerą (0,25 s kadrai + 4 kadrų vidurkis), Oriono schemos, gulsčias kameros kadras telpa.
## 2026-12-05 – planšetė

- Šaka `claude/android17`: AGP 9.1.1 (įtrauktas Kotlin 2.2.10, be kotlin-android įskiepio), Gradle 9.3.1 (CI), compileSdk/targetSdk 37. Vault Android 17 pakeitimų (LAN leidimas, static final refleksija, MessageQueue) nenaudoja; orientacijos išimtis Android 17 įrenginiuose nebegalioja (telefonui neaktualu).
- Šaka `claude/android16` (bandymas): compileSdk/targetSdk 35 → 36 (AGP 8.5.2 ir Gradle 8.9 palikti – GitHub raktas be `workflow` teisės CI failo keisti negali; `android.suppressUnsupportedCompileSdk=36`); turinys atitraukiamas nuo sistemos juostų (edge-to-edge priverstinis), manifeste PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY (planšetėje išlieka orientacijos užraktas). Senoji linija – 910 šakoje `claude/screens-workflow-setup-9rqg9v`.
- Telefonas (S25 Ultra, Android 17, Qualcomm): L1+L5 yra, fazės (ADR) ir navigacinių žinučių nėra; NTRIP neveikė dėl taško RTX_RTCM32 (tokio nėra) → VRS_RTCM32; orbitos buvo 4 d. senumo (atsisiuntimas po klaidos kartojamas tik po 30 min.). Replay 5 min. bute: L5 pirmumas žymeklis nuo taško p50 1,0 m, be L5 2,6 m, du dažniai 3,5 m.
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
