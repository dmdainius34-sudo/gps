## 2026-12-18 – planšetė
- P1 – ne santvaros sekcija, o galo uždarymas (vartotojas; CTT-181 dalių sąraše „Jib point section“ 0,90 m, 70 kg): santvaros galas (`JTIP`) pašalintas – paskutinė sekcija baigiasi ties kablys + 1,3 / 1,5 m, už jos P1 (aikštelė, turėklas, skridinys). jib0: CTT-331 44,65 → 43,35, CTT-181 38,2 → 36,7 (strėlė tempiama mažiau: CTT-181 ×0,98–0,99, CTT-331 ×0,95).
- Strėlės galas P1 – paskutinės sekcijos spalvos (vartotojas: CTT-181 40 m gale buvo trumpa balta dalis, tikrovėje jos nėra): generatoriuose 4 galo variantai (30/31 balti, 32/33 mėlyni; aukštas / žemas), `Xf.tipKind` pagal tipSwitch ir paskutinės sekcijos numerio lyginumą (`baseNames.size − 1 + nO`).
- CTT-331 pagal lankstinuko brėžinį (išmatuota 600 dpi): 5 sekcija žemėja pirmus ~5 m 2,54→2,18, 6 lygi 2,18, 7 žemėja visu ilgiu 2,18→1,85 (todėl nuožulni atrodo tik 45 m strėlė), 8–13 lygios 1,85; visų strėlių galas nukirstas stačiai, trikampėlis už jo – skridinys (vartotojas). `TAPER` generatoriuje, Model tipSwitch 1, tipEnd NaN.
- CTT-181 strėlės galas P1 – nukirstas stačiai paskutinės sekcijos aukščiu (lankstinuko brėžinys), be nuolydžio; `tipEnd` NaN – vidinis galo skridinys po lygia juosta.
- Galo uždarymas perkeltas UŽ paskutinio strėlės trikampio (vartotojo nuotrauka): aikštelė su rifliuota plokšte (CTT-331 / LH 290 0,6 m, CTT-181 0,45 m), raudonas rėmas, U turėklas (stovai išoriniuose kampuose, du skersiniai, šonai iki strėlės galo), grandinėlė angoje dešinėje.
- Visų kranų strėlės gale – raudonas uždarymo rėmas (vartotojo nuotrauka): apatinė sija-buferis, atramos ratams ant apatinių juostų, du stovai, du skersiniai, grandinėlė – karutis neišvažiuoja. CTT-181 pagal lankstinuko brėžinį: 25 sekcija žemėja tolygiai 2,20→1,83, 6 – 1,80→1,30 visu ilgiu (`TAPER`); galo variantas po 6 sekcijos – žemas (`tipSwitch` 3 → 2).
- Strėlių sekcijos pakaitomis mėlyna / balta (CTT-331: 14 mėlyna, 15 balta, 4 mėlyna …; CTT-181: 22 mėlyna, 23 balta …; galas P1 baltas) – matosi sandūros ir numeriai (vartotojas). Juodi kaiščiai: CTT-331 pridėtas ir paskutinės sekcijos ↔ P1 sandūroje; CTT-181 jų nebuvo – pridėti visose sandūrose (ausys + stačias kaištis viršutinėje juostoje, kaip CTT-331).
- „Projektai“ 📏 matavimas ant krano modelio (vartotojas: sekcijos, karučio plotis / ilgis, skridiniai): du bakstelėjimai – A ir B prisikabina prie artimiausio matomo detalės kampo (`Crane3D.pick`: priekinis trikampis po pirštu + jo viršūnė ≤ 28 dp), rodo atstumą mm tikslumu, dalis išilgai strėlės / skersai / aukštis, detalių pavadinimus (sekcijos numeris – `Model.optNames/baseNames/baseEnds`) ir modelio matmenį, kai strėlė pritaikyta prie siekio (kj). Taškai – modelio viršūnės (`VRef`), juda su karučiu / kabliu. Viršūnių perskaičiavimas – bendra `Crane3D.Xf` (piešimui ir matavimui). Karutis ir kablys dabar standūs (ne suspaudžiami su strėle ×kj). Crane3D.kt sinchronizuotas su Vault (įdiegta tik „Projektai“).
- CTT-181 karutis: ratai ±0,5 → ±0,625 m (tarp ratų 1,25 m – lankstinuko brėžinys, mastelis pagal 5,20 m sekcijas; rėmas lieka 1,36 m). CTT-331 brėžinyje tarp ratų ≈ 1,85 m (modelyje 1,8 – palikta).
- CTT-331 pataisa (vartotojas: „331 rodo 1,30 m, 181 – 1,5 m nuo strėlės galo“; CTT-181 lankstinuke strėlė 66,5 m = 65 + 1,5): strėlės galas = kablys + 1,3 m (`tipOff` 1,3), P1 modelyje 1,3 m (`JTIP`, `tipLen`; jib0 45,61 → 44,65) – karučio centras prie ribotuvo ties galo pradžia kaip CTT-181; karutis 2,0 m (±1,0), tarpas iki galo ~0,35 m. Ankstesnis R + 3,56 m (P1 2,26 už 1,3 m) – klaida, strėlė atrodė ilgesnė už CTT-181.
- CTT-331 pagal lankstinuką CTT 331-16 HD23 (8 strėlės 40…75 m): 40 m = 14+15+4+5+6+P1, kiekviena +5 m – sekcija 7…13 → `jibBase` vėl 40; „1,3 m“ – nuo kablio (karučio centro prie ribotuvo) iki PASKUTINĖS SEKCIJOS galo, už jos strėlės galas P1 (2,26 m) → `tipOff` 3,56. Karutis grąžintas 2,44 m (±1,22) – prie ribotuvo jo priekis 0,08 m nuo sekcijos galo, į P1 nebevažiuoja.

## 2026-12-18 – planšetė
- CTT-331: karutis atsitrenkdavo į strėlės galą (rėmas ±1,22 m, iki galo 1,30) – karučio rėmas sutrumpintas iki ±1,0 m (kojos / skersiniai ±0,94), tarpas ~0,3 m.

## 2026-12-18 – planšetė
- CTT-331: nuo karučio centro (prie ribotuvo) iki strėlės galo 1,30 m (vartotojas); kiti kranai – 1,5 m.

## 2026-12-18 – planšetė
- Visi kranai: strėlės galas = Lstr + 1,5 m (Terex brėžinys: kablys ties ribotuvu 65 m, strėlės galas 66,5 m) – CTT-181 buvo 3,0, CTT-331 0,61, LH 290 0.

## 2026-12-18 – planšetė
- CTT-331: strėlė buvo suspausta ~9 % (bazė laikyta 40 m konfigūracija, galas Lstr+1,5): modelio bazinė strėlė (14+15+4+5+6+galas) = 45,61 m nuo ašies → jibBase 45, tipOff 0,61, tipSwitch 1. 45 m kranas – be tempimo, galas 45,6 m, karutis iki 45 m.

## 2026-12-18 – planšetė
- Kranų valdymo juosta (Vault ir Projektai): telpa telefone – mygtukų dydis pagal ekrano plotį (28–40 dp), tekstas dp (nedidėja nuo sistemos šrifto mastelio).

## 2026-12-18 – planšetė
- Projektai pradžios ekranas (telefone): plano miniatiūra – visas planas pagal proporcijas (≤ 170 dp, ne CENTER_CROP 200 dp); 3 viršaus mygtukai lygiais pločiais, 13 sp (telpa „Eksportuoti ZIP“).

## 2026-12-18 – planšetė
- CTT-331: abu masyvūs žiedai susiaurinti iki ~sekcijos pločio (apatinis 2,97→2,5 m, siaurėja iki 2,3; viršutinis flanšas 2,97→2,5; guolis / būgnas / apatinis flanšas proporcingai).

## 2026-12-18 – planšetė
- Kranai (Vault ir Projektai): numatytas bokšto plotis = tikras sekcijos plotis (CTT-331 TS 212 2,44 m vietoj brėžinio 1,76; CTT-181 TS21 2,10 vietoj 1,90) – stiebas nebesiauresnis už sekciją virš žiedų.

## 2026-12-18 – planšetė
- Projektai: N ir planšetės krypties rodyklės nesimatė, kai kryželis supakuotas (piešimas buvo kryželio šakoje) – dabar piešiama visada.

## 2026-12-18 – planšetė
- Kranai (Vault ir Projektai): detalus modelis beveik visada; grubus LOD tik kai < 1,5 px/m (anksčiau strėlė < 1400 px) – santvara nebesikeičia priartinant (cherry-pick b326e9e).

## 2026-12-18 – planšetė
- Projektai: šiaurės žurnale – ilgai palaikius įrašą jį ištrinti, „Ištrinti viską“ (su patvirtinimu; nustatymai nekeičiami).

## 2026-12-18 – planšetė
- Projektai: plano šiaurė pagal brėžinio N rodyklę – atskiras mygtukas „N↑“ poroje su 🧭 (palaikius kompasą); iš 🧭 lango pašalinta.

## 2026-12-18 – planšetė
- Projektai: mygtukas „1:N“ – mastelio liniuotės paveiksliukas (baltos / juodos dalys su brūkšneliais) be užrašų; tas pats ženklas ⛶ kampe.

## 2026-12-18 – planšetė
- Projektai: porinis mygtukas atsiranda toje pačioje vietoje (eilės raktai 1:N=1, ⟷=67, 📂=199).

## 2026-12-18 – planšetė
- Projektai: plano lange paslėpta apatinė naršymo (gestų) juosta – per visą ekraną (braukus nuo krašto atsiranda trumpam).

## 2026-12-18 – planšetė
- Projektai: porinių mygtukų kampe – maža porinio mygtuko ikonėlė (foreground Drawable).

## 2026-12-18 – planšetė
- Projektai: apatinės juostos mygtukų poros – ilgai palaikius (su vibracija) ⛶ ↔ 1:N, ◯ ↔ ⟷, 🏗 ↔ 📂; būsena įsimenama (prefs bar_pairs).

## 2026-12-18 – planšetė
- Vault ir Projektai: 📍 mygtukas pašalintas – pririšimas krano kortelėje „Daugiau… → Pririšti koordinatėmis“ (Vault įrašo iškarpinę / geltoną tašką / dabartinę vietą; antras kranas – šiaurė). Pranešimai su 📍 pakeisti.

## 2026-12-18 – planšetė
- Projektai: krano „Daugiau…“ – „Pririšti koordinatėmis (įvesti / įklijuoti)…“ (iškarpinė įrašoma pati); jei planas jau pririštas – pasirinkti „tik pastumti“ arba „antras taškas su kranu X“ (šiaurė, mastelio patikra), įrašas žurnale.

## 2026-12-18 – planšetė
- Projektai: `PhotoPlan.pinned` (tikra vieta tik po 📍; šiaurė pagal rodyklę jos nežymi) – „Daugiau…“ nepririštam planui rodo „Koordinačių nėra – planas nepririštas“ vietoj tariamų koordinačių.

## 2026-12-18 – planšetė
- Vault ir Projektai: krano „Daugiau…“ – vietoj „Perkelti ties kryželiu“ rodomos krano (bokšto centro) koordinatės, bakstelėjus nukopijuojamos.

## 2026-12-18 – planšetė
- Projektai: šiaurės žurnalas (`NorthLog`, files/siaure_zurnalas.txt): plano N (2 taškai / brėžinio rodyklė / pastūmimas) ir krypties kalibravimai (palei / statmenai / kampas–kampas, pataisa); mygtukas „Žurnalas“ 🧭 juostoje ir lange „Plano šiaurė nežinoma“.

## 2026-12-18 – planšetė
- Projektai: plano šiaurė be dviejų kranų – 📍 antras taškas gali būti bet kuris taškas ties kryželiu su koordinatėmis; 🧭 kai N nežinoma – „Pagal brėžinio šiaurės rodyklę“ (uodega → smaigalys, `rotateAround` apie pririštą kraną ar plano centrą).

## 2026-12-18 – planšetė
- Projektai 🧭: „Kampas–kampas“ – du bakstelėjimai prie pastato kampų (Shi–Tomasi prisegimas `snapCorner`), linija tarp jų (pvz. įstrižai per pastatą), rodyklės palei ją; telefonas nutaikomas iš vieno kampo į kitą.

## 2026-12-18 – planšetė
- Projektai: mygtukas „3D“ pasvirus vaizdui virsta „2D“ (rodo, ką padarys).

## 2026-12-18 – planšetė
- Projektai 🧭: bakstelėjus pastato KAMPĄ ar sankryžą (kur viena sėkla nepavyksta) – `cornerLine`: sėklos 3 žiedais aplink tašką, renkama arčiausiai einanti ilgiausia siena (offline testas ant plano: kampe randa abi sienas 0,3° / 89,8°); „Palei sieną“ / „Statmenai“ duoda ir kitą kampo sieną.

## 2026-12-18 – planšetė
- Projektai: kranas sukasi su planšetės kryptimi pagal VARNELĘ, be GNSS vietos (vartotojas: GPS rodo toli): `Crane3D.followMode` + `C.follow` (JSON „fol“; Vault nenaudoja), vienu metu vienas kranas; GNSS / vietos leidimas / „Aš prie šio bokšto“ pašalinti.

## 2026-12-18 – planšetė
- Projektai: kranas sukasi su planšetės kryptimi (varnelė „Sukasi su planšete, kai ji prie šio bokšto“): nauja `OwnPos` (Android GNSS + vietos leidimas; ranka – mygtukas kranų kortelėje „Aš prie šio bokšto (bandymui)“), `headProvider` / `craneCtx` = `Heading.trueHeading()`, `LiveRtk.ownPos()` null kol kryptis nekalibruota (kad kranas nešoktų į šiaurę). Kortelėje – priežastis, kodėl nesisuka. Plane – „mano vieta“ žymeklis su kryptimi.

## 2026-12-18 – planšetė
- Projektai: 🧭 vėl rodomas VISADA (Vault „Tinklelis“ slepiamas tik todėl, kad 3D gaublyje būna aukštai; plokščiame plane to nėra). Be pririšimo dviem kranais ar pasvirus vaizdui paaiškina, ko trūksta.

## 2026-12-18 – planšetė
- Projektai: 🧭 (krypties kalibravimas pagal sieną) rodomas tik priartinus planą + planas pririštas 2 kranais (kaip Vault „Tinklelis“ ženklelis, atsirandantis tik priartinus).

## 2026-12-18 – planšetė
- Projektai 🧭 PERDARYTA kaip Vault (supratau neteisingai: reikia telefono krypties N kalibravimo pagal plano sieną, ne plano N per „Šiaurė“): nauja `Heading.kt` (giroskopas, kryptis = santykinė + pataisa); siena plane (PgdEdge, 800×800 langas, radiusai 40→6 px – prie sankryžų didesni nepavyksta; offline testas ant plano bitmap) → geltona linija → „Palei sieną“/„Statmenai“ → oranžinė rodyklė → „Kalibruoti“. Sienos tikras azimutas = `PhotoPlan.rot` + kampas plane, todėl reikia planą pririšti 2 kranais. Kryptis piešiama žydra rodykle prie N. Rankinis dviejų taškų būdas ir „Šiaurė“ / OSM integracija pašalinti.

## 2026-12-18 – planšetė
- Šiaurė (atidaryta iš Projektai): tuščias žemėlapis – dabar pirmą kartą nustačius vietą automatiškai siunčiami OSM pastatai aplink, ir parodoma instrukcija (kalibruoti pagal ESAMO pastato sieną).

## 2026-12-18 – planšetė
- Projektai 🧭 kaip Vault: pažymėta siena (geltona linija), apačioje „Palei sieną“ / „Statmenai“ / ✕ + užrašas, oranžinės rodyklės (palei ar statmenai sienai) – bakstelėjus pusę, kryptis imama iš „Šiaurė“.

## 2026-12-18 – planšetė
- Projektai 🧭: kryptis (į kurią pusę žiūri telefonas) parenkama bakstelint vieną iš dviejų RODYKLIŲ plane (kaip „Šiaurėje“), ne tekstiniu sąrašu su kampais. 🧭 dar kartą – atšaukti.

## 2026-12-18 – planšetė
- Projektai 🧭: automatinė sienos paieška tankiame brėžinyje nepavyko (ir 28 dp spindulys per didelis plano px) – spindulys ≤ 40 plano px; jei siena neranda, du bakstelėjimai ant tos pačios sienos (rankinė kryptis).

## 2026-12-18 – planšetė
- Projektai 🧭: dialoge „Į kurią pusę žiūri telefonas?“ nesimatė pasirinkimų (setMessage + setItems) – paaiškinimas perkeltas į pavadinimą; sienos paieškos spindulys 60→28 dp (užkibdavo už kitų linijų).

## 2026-12-18 – planšetė
- Projektai: avarija atidarant projektą (IllegalStateException: registerForActivityResult po STARTED – `northLauncher` buvo `openPhotoPlan` viduje) – perkeltas į klasės lygį.

## 2026-12-18 – planšetė
- Projektai 🧭: siena pasirenkama pirštu (ne kryželiu); tikra kryptis gaunama iš „Šiaurė“ (nauja intent veiksena PICK_HEADING + mygtukas „Siųsti kryptį į Projektai“, kalibruota giroskopu). Kompaso kodas Projektai pašalintas.

## 2026-12-18 – planšetė
- Projektai 🧭: šiaurė kaip „Šiaurė“ programoje – telefonas prigludęs prie sienos: kryželis ant sienos plane → ＋ → pasirenkama, į kurį sienos galą žiūri telefonas → kompasas (rotation vector + deklinacija) → plano N. OSM variantas pašalintas (be INTERNET).
- Projektai ikona: geltona (adaptyvi): lapas, kranas ilga strėle, mėlynas tušinukas su parašu (res/mipmap-anydpi-v26/ic_projektai.xml + drawable/ic_projektai_fg.xml).

## 2026-12-18 – planšetė
- Projektai: 🧭 „Šiaurė pagal sieną“ – kryželis ant plano sienos (PgdEdge) → ＋, tada ant tos pačios sienos žydro OSM kontūro (Overpass, Buildings/Geo iš „Šiaurė“) → ＋; pasirenkamas plano viršaus azimutas (±180°), planas sukamas apie pririštą kraną (`PhotoPlan.rotateAround`). Reikia INTERNET.

## 2026-12-18 – planšetė
- 3D: kertantys artimą ribą trikampiai apkerpami (nebeišmetami) – kamerą judinant dalys nebedingsta; raudona pagal trikampio centrą + spindulį (nedingsta keičiantis LOD); aukšto LOD riba 900→1400.
- Projektai: valdymo kortelė nuleista (58 dp nuo apačios), „Import zip“, pradžios ekrane – didelė aktyvaus projekto kortelė su plano miniatiūra „Tęsti“, supakuotas kryželis – dešinėje žemiau.

## 2026-12-18 – planšetė
- Susidūrimai: raudonai dažoma tik detalė ≤ 2,2 m nuo susidūrimo taško (anksčiau – visa strėlė / bokštas / kabina). Susidūrimo taškai skaičiuojami `findHits` (artimiausi atkarpų taškai).

## 2026-12-17 – planšetė
- Vault: krano kortelėje mygtukas „Kalibruoti“ – nurodoma tikra strėlės kryptis (pagal numatytą – planšetės kompaso), įrašomas poslinkis krano `off`.

## 2026-12-17 – planšetė
- Bakstelėjimas į bet kurią krano dalį (bokštas, kabina, strėlė, uodega, atsvarai, karutis, kablys su kroviniu) atidaro valdymą; paspaudimo tolerancija 28→40 dp (Vault ir Projektai).

## 2026-12-17 – planšetė
- Vault: šiaurės raidė „N“ (ne „Š“); PDF/nuotraukos planui rodoma tik pririšus dviem kranais (kaip Projektai).

## 2026-12-17 – planšetė
- Valdymo juosta: viduje „Karutis N m“ (nuo bokšto centro) ir „Krovinys N m“ dviem trumpomis eilutėmis (ilgas užrašas nesitilpo).

## 2026-12-17 – planšetė
- Valdymo juostoje ir redagavimo skydelyje: „karutis nuo bokšto centro N m“ (nuvažiuoti metrai strėle nuo bokšto ašies, sveikais).

## 2026-12-17 – planšetė
- Krano posūkis dar 2× greitesnis (12→24 °/s); karučio nuvažiuoti metrai rodomi sveikais (be dešimtainių) valdymo juostoje ir redagavimo skydelyje.

## 2026-12-17 – planšetė
- Kranų valdymas 2× greitesnis: posūkis 6→12 °/s, karutis 2→4 m/s, kablys 3→6 m/s (Vault ir Projektai).

## 2026-12-17 – planšetė
- Projektai: šiaurės raidė „N“ (ne „Š“).

## 2026-12-17 – planšetė
- Projektai: šiaurės rodyklė rodoma tik kai planas pririštas dviem kranais (kitaip šiaurė nežinoma).

## 2026-12-17 – planšetė
- Projektai: pašalinta mastelio liniuotė su užrašu (m / plano taškas cm); apatinė mygtukų juosta užima visą ekrano plotį (＋ ir ✓ pakelti virš jos).

## 2026-12-17 – planšetė
- Kranistas sėdi kabinos kėdėje visuose trijuose kranuose (CTT-331, CTT-181, Liebherr 290): oranžinė liemenė su atspindinčiomis juostomis, geltonas šalmas.

## 2026-12-17 – planšetė
- Liebherr 290 HC: atsvarai kaip CTT-331 – aukštos siauros betono plokštės kaba nuo tako žemyn (8 vnt., su išpjova ir kaiščiais).

## 2026-12-17 – planšetė
- Liebherr 290 HC: betono atsvarai perkelti po kontrastrėle (kaba žemyn, ne ant viršaus), pridėtos kabyklos.

## 2026-12-17 – planšetė
- Liebherr 290 HC: kabina, atraminis rėmas, reduktoriai ir grindų rėmas perkelti 0,5 m ant žiedo ašies (buvo pastumti į šoną nuo žiedo).

## 2026-12-17 – planšetė
- Liebherr 290 HC: bokšto viršaus atrama buvo kvadratinė piramidė po apvaliu žiedu (kampai kyšojo) – dabar apvali nupjauta atrama, žiedas ir guolis 28 kampų.

# SESIJOS.md – bendras telefono ir planšetės sesijų žurnalas

Naujausi įrašai viršuje. Formatas: `## 2026-12-17 – planšetė (karučio lynas viduje strėlės; 3D valdymas – žemė seka pirštą)
- Crane3D.project: viršutinio (būgno lyno) skridinio vieta – Model laukai `tsY`, `tsZ`, `tsX1`, `tsX2` (CTT-331: y 6,7, lynai x −0,05, ta pati vieta kaip modelyje) – lynas nuo galo vidinio skridinio eina strėlės viduje po viršutine juosta į viršutinį skridinį ir iš jo žemyn į būgną (anksčiau – į seną vietą y 3,2, per vamzdžius).
- PlanView (app ir projektai): pasvirusiame (3D) vaizde stūmimas, didinimas ir sukimas skaičiuojami žemės plokštumoje (`unp` – atvirkštinė projekcija): žemės taškas po pirštu lieka po pirštu (anksčiau poslinkis buvo plokščio vaizdo pikseliais ir atsilikdavo / „reversavo“).

## 2026-12-17 – planšetė (CTT-331: karučio lyno skridinio tvirtinimas pagal nuotraukas)
- Pagal vartotojo nuotraukas: skridinys kabo po viršutine juosta (kvadratinis vamzdis): ant juostos viršaus tamsi plokštė su 4 varžtais (~20 × 20 cm), per ją du U formos kabliai (plokščios juostos abiejuose juostos šonuose, ~14 cm vienas nuo kito), po juosta – jungiamoji plokštė ir du skruostai, tarp jų ant ašies skridinys (skersmuo ~30 cm, storis ~7 cm, tamsus, su ašies kakliuku), lynai eina pro jo šonus.
- flat_top_gen.py: funkcija top_sheave(y, zc, kind, hc) – ta pati forma būgno lyno skridiniui (y = gervė + 0,9) ir vidiniam galo skridiniui; baltos plokštelės ir šoniniai skridiniai pašalinti.

## 2026-12-17 – planšetė (CTT-331 kabina: pašalintas mažas šoninis langelis)
- flat_top_gen.py: kabinos šoninėje sienoje (X0, gale) pašalintas mažas viršutinis langelis (0,1…0,5 × fh−0,5…fh−0,1); dideli langai ir durys nepakeisti.

## 2026-12-17 – planšetė (CTT-331: būgno lyno skridinys viršuje viduje strėlės, be plokštelių)
- flat_top_gen.py: šoninės plokštelės su skridiniais pašalintos; būgno lyno skridinys – viršuje strėlės viduje po viršutine juosta (y = gervė + 0,9; ant dviejų plonų kabyklų, be baltos plokštelės); galo vidinis skridinys grąžintas į ankstesnę vietą (po viršutine juosta).

## 2026-12-17 – planšetė (CTT-331: variklis vėl stačias, pilno aukščio)
- flat_top_gen.py: variklis stačias (nekirptas, aukštis kaip pradžioje, viršus JZ+1,36), siauras (r 0,12) ir arti vidurio x 0,20 (rėmo pusplotis viršuje 0,355); būgnas −0,58…0,02 (kairėn iki rėmo), plokštė ±0,77 (iki korpuso abiejose pusėse). Guli variklis atšauktas.

## 2026-12-17 – planšetė (CTT-331: gervė išplėsta iki strėlės korpuso – kur vartotojas pažymėjo)
- flat_top_gen.py: skardos plokštė x ±0,77 (iki apatinių juostų vidinio krašto 0,755), būgnas −0,58…0,10, stovai −0,64 / 0,13, reduktorius 0,15…0,27, variklis dabar GULI būgno ašyje (x 0,27…0,64, r 0,11; viršus JZ+0,52 → trikampio pusplotis 0,66) – pasiekia rėmo korpusą abiejose pusėse, nekyšo.

## 2026-12-17 – planšetė (CTT-331: karučio gervė perkelta į kryžiuko vietą – trikampė sekcijos 14 dalis)
- flat_top_gen.py: gervė gy = 5,8 m (bokšto posūkio sekcijos 14 trikampė dalis 5,1…7,18, vidurys – vartotojo kryžiukas / apvestas langas); siauresnė: būgnas x −0,46…0,16, variklis x 0,29 (r 0,12, aukštis ≤ JZ+1,2 – pusplotis ten ≥ 0,41), plokštė −0,60…0,50. Visa gervė trikampio viduje, šonai nekyšo. Model CTT-331: tdY 5,8 (būgno sukimosi ašis), tdZ 4,81 – abiejose kopijose.

## 2026-12-17 – planšetė (CTT-331: kaiščiai sekcijų sandūrose, skridiniai ant rėmo šono, gervė vidun)
- flat_top_gen.py: kiekvienoje strėlės sekcijų sandūroje (nuo bokšto ašies: 7,18 / 17,39 / 22,77 / 33,06 / 43,35 m) – ausys ir masyvus apvalus kaištis (r 7,5 cm, ilgis 40 cm) tik viršutinėje juostoje (paguldytos ausys, stačias kaištis, −90°; apatinių nėra).
- Karučio lyno skridiniai (prie galvos y 3,2 ir gale ye−1,0) perkelti iš po viršutine juosta į strėlės rėmo ŠONĄ (+x, išorėje) ant plonos skardos plokštės.
- Karučio gervė vėl VIDUJE rėmo (vartotojas: šonai nekyšo): visi elementai |x| ≤ 0,74 (apatinės juostos vidinis kraštas 0,755); variklis siauresnis (r 0,12, x 0,60), būgnas −0,58…0,38, plona skardos plokštė, stovai. tdZ 4,81 lieka.

## 2026-12-17 – planšetė (balti kranų segmentai tikrai balti)
- CraneGl: ambient 0,90 + 0,10·dangus, difuzinė 0,18; balti segmentai (visi kanalai ≥ 0,84) papildomai 50 % link baltos – nebesiūdytų pilkai (vartotojas: tikrovėje kranas baltas). CPU kelias: 0,90 + 0,10. Abiejose kopijose.

## 2026-12-17 – planšetė (ryškesni kranai: mažiau tamsių šešėlių modelyje)
- Šešėlių ant žemės nėra (SHADOWS = false); pilkumą darė modelio pačio apšvietimas (tamsesnės nuo šviesos nukreiptos plokštumos, balti segmentai atrodė pilki). CraneGl: ambient 0,56 → 0,80 (+0,22·dangus), difuzinė 0,42 → 0,30; CPU kelias (Crane3D.project): 0,55 + 0,45 → 0,80 + 0,20. Abiejose kopijose.

## 2026-12-17 – planšetė (programėlė „Prijungti“ – vienas paspaudimas sujungia įrenginius)
- Naujas modulis `:prijungti` (lt.example.prijungti): piktograma ant ekrano; paspaudus per Termux RUN_COMMAND paleidžia Termux namų kataloge `~/prijungti.sh` ir parodo rezultatą. Planšetėje `~/prijungti.sh` = `proot-distro login debian -- /root/tools/adball.sh`; `~/.termux/termux.properties`: allow-external-apps=true (reikia Termux perkrauti / vieną kartą leisti „Run commands in Termux“ programėlei).
- CI artifact: prijungti-debug.

## 2026-12-16 – planšetė (Projektai: telefono maketas, be užrašų ir iššokančių paaiškinimų)
- projektai: apatiniai mygtukai – vienoje slenkamoje juostoje (48 dp), be užrašų po jais; viršutinis informacijos užrašas paslėptas; visi Toast paaiškinimai išjungti (Stubs.kt `Toast` pakaitalas rodo tik klaidas), pašalintas „Nukopijuota“. Vault (app) nekeistas.

## 2026-12-16 – planšetė (CTT-331 gervė už strėlės šono be susidūrimų; valdymas ir per krano viršų; be koordinačių)
- flat_top_gen.py: karučio gervė perdaryta – būgnas ilgesnis (DX 0,68), variklis už strėlės šono (x ≈ 1,18), ašis žemai (z JZ+0,40; sekcijos 14 įstrižainė ten ≥ 0,63, apatinė juosta ≤ 0,1 – tarpas laisvas), po būgnu plona skardos plokštė (2,5 cm) ir plonos skardos stovai. Naujas Model laukas `tdZ` (būgno ašies z; CTT-331 4,81) – būgno sukimosi ašis ir lyno taškas Crane3D.
- PlanView: PDF / nuotraukos plane kryželis be koordinačių teksto (tik PGD planui); bakstelėjus krano viršų (galvą, strėlę, uodegą) atsidaro valdymo juosta kaip bokštą (anksčiau tik bokštas; ilgas palaikymas – kortelė – jau veikė). Abiejose kopijose.

## 2026-12-16 – planšetė (CTT-331 karučio būgnas, 3D labiau paguldytas, krano kortelė ir laikant viršų)
- flat_top_gen.py: karučio gervės būgnas pailgintas DX = 0,35 m (stovai, plokštė, vijos, reduktorius, variklis, gnybtų dėžutė, kabelis perstumti): variklis ties plokštės galu (ten, kur vartotojo kryžiukas). crane_ft.bin perkurtas (app ir projektai).
- PlanView: 3D mygtukas pasvirimas 58° → 74°, gestu iki 82° (buvo 70°). Crane3D.project: nauji `Scr.ht` – krano viršaus atkarpos (galva, strėlė, uodega); ilgai palaikius galvą / strėlę / uodegą atsiranda krano kortelė (kaip bokštą). Bakstelėjimas (valdymo juosta) – kaip buvo, tik bokštas. Abiejose kopijose (app ir projektai).
- Projektų režime koordinatės nereikalingos: kryželio skaičiai – tariamos plano centro koordinatės (pririšimui 📍 / perkėlimui į Vault žemėlapį); mastelis ir kranų dydžiai nuo jų nepriklauso.

## 2026-12-16 – planšetė (atskira programa „Projektai“, modulis projektai; pakeičia „Kranų planą“)
- Vartotojas: reikia viso Vault NLO „Projektai“ funkcionalumo kaip atskiros programos (ne tik viduje) – modulis `craneplan` ištrintas.
- `:projektai` (lt.example.projektai): kopijos iš `app`: PlanView (+PlanMeView), PhotoPlan, Crane3D, CraneGl, CraneEditPanel, CraneControlBar, ObjectStore; be GNSS (Stubs.kt: PosFilter, LiveRtk.ownPos() = null) ir be PGD. MainActivity – pagrindinis ekranas (projektų sąrašas, + Naujas projektas, ZIP importas/eksportas) ir iš Vault MainActivity perkelta `openPhotoPlan` (ištiesinimas ⛶, mastelis ◯/⟷/1:N, kranai 🏗, suderinimas 🎯, vieta 📍, 3D iš šono), krano redagavimas / valdymas. Projektų ZIP formatas tas pats kaip Vault (perkelti abiem kryptimis). „Atidaryti naudojant“ PDF / paveikslas / ZIP.
- Taisyti reikia abiejose vietose (app ir projektai), kol bendra biblioteka neišskirta.

## 2026-12-16 – planšetė (nauja programėlė „Kranų planas“, modulis craneplan)
- Atskira programa `lt.example.craneplan` (be Vault objektų): atidaro PDF (PdfRenderer, puslapio pasirinkimas, mastelis 1:N) arba nuotrauką (EXIF pasukimas, iki 4096 px), mastelis – 1:N arba du taškai + žinomas atstumas; kranai statomi bakstelėjus, tempiami, strėlė sukama apskritimu gale ar slankikliu, modeliai CTT-331 / CTT-181 / LH 290 HC / Bėginis, strėlės ir uodegos ilgis, kabinos pusė, kopija, trynimas; siekio ir uodegos apskritimai (raudoni, jei strėlių apskritimai kertasi); eksportas PNG / PDF; projektas išsaugomas (plan.png + project.json). Atidaro ir per „Atidaryti naudojant“ (PDF / paveikslas).
- Kranų vaizdas iš viršaus: tie patys `crane_*.bin` tinklai (kopijos `craneplan/src/main/assets`, atnaujinti kartu su `app/.../assets` po generatorių paleidimo) ir ta pati tempimo logika (kj, kt) kaip Vault `Crane3D`, tik ortografinė projekcija CPU (`Topdown.build`, apatinės dalys piešiamos pirmiau). Matmenys – `Models.kt` (kopija iš Crane3D.MODELS).
- CI: `craneplan-debug` artifact; vienetų testas `TopdownTest` (galų ilgiai).

## 2026-12-16 – planšetė (LH 290 HC: kabina ir atraminė konstrukcija pagal nuotrauką)
- Perdaryta pagal vartotojo nuotrauką: išsiplečianti bokšto viršaus atrama (SUP 1,9), juodas guolis, plokščias aštuonkampis žiedas, atraminis rėmas su kampiniais stulpais ir trikampėmis kniedėmis, du vertikalūs posūkio varikliai, balta kabina (2,0 × 1,3 × 1,9 m) su dideliu šoniniu langu virš rėmo (grindys 0,6), virš kabinos – jungčių sija su šarnyrų ritinėliais; bokšto galvos grotelės prasideda ties z 2,6. Seni „po kabina“ X skyriai pašalinti. jib0 55,59; mastTop 1,9; cab0 0,6.

## 2026-12-16 – planšetė (naujas modelis: Liebherr 290 HC)
- Pagal vartotojo PDF (Liebherr 290 HC lankstinukas 1983): tools/crane_models/liebherr290_gen.py → assets/crane_290.bin; Crane3D.MODELS[3] „LH 290 HC“ (MODEL_ORDER 0,2,3,1): geltona grotelinė strėlė 1,63 × 1,87 (sekcijos 12,02 / 10,36 / 5,36 + galas 2,21), bokšto galva 8,8 m su pakabomis, kontrastrėlė 22,7 m su kėlimo gerve ir betono atsvarais, bokštas 2,3 m, kabina su kėdė, karutis, kablys; kabina – bokšto galvos viduje po strėle (grindys 1,2 m virš sukimosi lygio), bokšto galvos rėmas pratęstas žemyn iki žiedo (z −0,45, ~3,75 m po strėle pagal brėžinį; du apatiniai skyriai su X įstrižainėmis), po juo plonas sukimosi žiedas ir flanšas (SUP = 1,2 m; mastTop 1,2) (guolis + kūginė atrama). Strėlė tempiama tolygiai (31,7…70 m), be papildomų sekcijų. Bėginio važiuoklės (bogies) nėra.

## 2026-12-16 – planšetė (CTT 181: tempikliai baigiasi ties blokais)
- Priežastis: modelio tail0 buvo 14,4, o numatytas uodegos ilgis 15,4 → uodegos sijos (rūšis 1) išsitempdavo ×1,075, o atsvarų plokštės (rūšis 4) – ne, todėl tempikliai baigdavosi 0,84 m (dvi plokštės) už blokų. tail0 = 15,4 (Crane3D MODELS[2]); numatytame ilgyje joks tempimas.

## 2026-12-16 – planšetė (CTT 181: A detalė ruda tik iki skersinės sijos)
- Ruda tik A detalė (nuo jungties iki skersinės sijos); toliau tempiklių sijos iki uodegos šoninių sijų – baltos.

## 2026-12-16 – planšetė (CTT 181: A detalė ruda, prasideda ties jungtimi)
- A detalė (tempikliai + skersinė sija) – rudos spalvos (RUST); viršūnė prasideda tiksliai ties jungtimi galvos galo viršuje (be pratęsimo virš galvos, lanko pradžia 0,25 m), kojos baigiasi ties dviem uodegos šoninėmis sijomis.

## 2026-12-16 – planšetė (CTT 181: tempikliai „gulinti A“ su skersine sija)
- Tempikliai plane sudaro gulintį A: viršuje (galvos viršuje) juostos beveik susijungia (x=±0,15), prie uodegos išsiskiria iki šoninių sijų (±TW); tarp jų horizontali skersinė sija (1,3 m už lenkimo). Lenkimas išlaikytas.

## 2026-12-16 – planšetė (CTT 181: tempiklių glotnus lenkimas)
- Pašalinti skersinis balkis ir trumpi tiesūs ruožai galvos viršuje (pažymėti X); kiekvienas tempiklis dabar – vienas strypas, kuris nuo galvos viršaus lygio glotniai (Bezjė lankas, 0,6 m) perlenkiamas ir nusileidžia 21° iki uodegos šoninės sijos.

## 2026-12-16 – planšetė (CTT 181: kojelės perstumtos, storesni blokai rėme)
- Dvi uodegos kojelės perstumtos 2,4 m link galvos (YP+3,2); pašalintos dvi juodos siūlės blokuose; blokai rėme storesni (0,54 m, žingsnis 0,56 m).

## 2026-12-16 – planšetė (CTT 181: tempikliai su perlenkimu)
- Tempikliai perdaryti pagal nuotrauką: vienas baltas strypas kiekvienoje pusėje (buvo du), nuo galvos viršaus beveik horizontalus ruožas iki sąlinkio taško už galvos galo (YK = S14Y0-0,9), ten perlenkiamas ir nusileidžia ~20° iki uodegos šoninės sijos ties atsvarų blokais; stovas pašalintas.

## 2026-12-16 – planšetė (CTT 181: uodega prailginta iki 15,4 m nuo ašies)
- Uodega buvo per trumpa (galinio rėmo išorė -13,3 m): TE = -TAIL+0,2, rėmo išorė dabar -15,4 m nuo ašies (pagal vartotojo pateiktus uodegos matmenis); atsvarų plokštės, tempiklių stovas (YP), takas, turėklai, konsolės, kojelės perstumti su TE. Gemini pateikti matmenys (9,7 m uodega ir kt.) nenaudoti.

## 2026-12-16 – planšetė (CTT 181: uodegos tempikliai pagal nuotraukas, kojelės)
- Tempikliai: viršuje skersinis balkis (galvos viršuje), į jo galus iš šonų tvirtinasi dvi baltos juostos kiekvienoje pusėje (viršutinė ir žemesnė); apačioje baigiasi prie uodegos tako ties atsvarų plokščių galvos pusės riba (YP = -TAIL+4,3) ant stovo – iki blokų.
- Iš apačios uodegos – dvi kojelės (po vieną po šonine sija, 1,2 m, ties YP+0,8).

## 2026-12-16 – planšetė (CTT 181: išimta viena atsvarų plokštė)
- Uodegoje išimta pirmoji didelė atsvarų plokštė (prie mažų blokų rėmo); lieka 0,4 m kiaurymė su kraštų sijomis. Plokščių liko 4.

## 2026-12-16 – planšetė (CTT 181: blokų rėmas uodegos gale išorėje; šviesesni kranai)
- Mažų blokų rėmas dabar kabo uodegos išorėje, prie jos galo (uodega baigiasi ties atsvarų plokštėmis, TE = -TAIL+2.3); pašalinta galinė aikštelė, turėklai ir konsolės už galo; tempikliai baigiasi ties galu.
- Kranų apšvietimas (GL): ambientas 0,56+0,22·dangus, difuzinė 0,42 nepriklausomai nuo Saulės (žiemą ryte Saulė po horizontu → kranai atrodė pilki / tamsūs).

## 2026-12-16 – planšetė (CTT 181: siaura uodega be išorinių takų)
- CTT 181 uodega nebepraplatėja prie atsvarų: pašalinti šoniniai tilteliai ir turėklų išlinkimas (WO=TW); lieka tik vidinė ėjimo aikštelė tarp šoninių sijų, uodega siaura per visą ilgį.

## 2026-12-16 – planšetė (CTT 181: atsvarų krepšys raudonas su blokais)
- Uodegos galo atsvarų krepšys (CTT 181) perdažytas raudonai (pagal nuotrauką), viduje – 4 gulsčios betono plokštės viena ant kitos (viršuje tuščias rėmas), dalinai matosi pro X sutvirtinimus; Cranbalt ženklas ant durų liko.

## 2026-12-16 – planšetė (kranisto kėdė kabinose)
- Abiejų modelių (CTT 331 ir 181) kabinose – kranisto kėdė (sėdynė, atlošas, galvos atrama, porankiai), abipus pultai su svirtimis ir mygtukais, pedalai; matosi pro permatomą stiklą. Generatoriai: funkcija `chair` ctt181_gen.py ir flat_top_gen.py.

## 2026-12-16 – planšetė (kabinų stiklas juodas ir permatomas)
- Abiejų modelių (CTT 331 ir 181) kabinų stiklas – juodas (0,04/0,05/0,07), piešiamas atskiru praėjimu po nepermatomų dalių (alfa 0,55, be gylio rašymo), todėl matosi kabinos vidus; atspindys (blizgesys) liko.

## 2026-12-15 – planšetė (CTT 181: pintinė pagal artimas nuotraukas)
- Pintinė perdaryta: galvanizuota, mažesnė (0,7 × 0,6 m), grindys 0,8 m žemiau žiedo viršaus, dvi nuožulnios atramos į žiedą ir horizontalūs laikikliai su įstrižainėmis, turėklai (viršus 1,1 m, vidurys 0,55 m) iš trijų pusių; įstrižai gale priešingoje pusėje nei kabina.

## 2026-12-15 – planšetė (CTT 181: maža pintinė prie viršutinio žiedo)
- Prie viršutinio (sukamo) žiedo – maža pintinė vienam darbininkui (0,9 × 0,9 m, turėklai), sukasi kartu; gale, priešingoje pusėje nei kabina (įstrižai), ant dviejų laikiklių.

## 2026-12-15 – planšetė (CTT 181: siauresnis viršutinis žiedas)
- Viršutinis (sukamas) žiedas siauresnis (spindulys 1,08 m; buvo 1,25), kad iš vidaus kyštų du varikliai ir pro angą lipti kranistui; varikliai prasideda žiedo viduje.

## 2026-12-15 – planšetė (CTT 181: apatinis žiedas su kvadratiniu pagrindu)
- Apatinis žiedas turi kvadratinį pagrindą (plokštė 2,4 × 2,4 m), nes tvirtinasi ant kvadratinio bokšto; virš jo – apvalus žiedas.

## 2026-12-15 – planšetė (CTT 181: apvalūs žiedai, siauresnė kabinos bokšto sekcija, be aikštelių žiede)
- Abu žiedai (nesisukantis apatinis ir sukamas viršutinis) – apvalūs (cilindrai / nupjautas kūgis su apvalia anga), ne kvadratiniai.
- Cab Tower Section siauresnė: 1,7 × 1,7 m (buvo 2,0 × 2,5); kabina artėja prie ašies.
- Aikštelių žiede nebėra: pašalintas krepšys ant žiedo ir grindys sekcijos viduje (varikliai viduje, vartotojas); bokšto viršaus aikštelė su liuku lieka.

## 2026-12-15 – planšetė (CTT 181: stiklo viršus – apvali arka)
- Stiklo pleišto viršus (riba su kreminiu snapeliu) nebe tiesi horizontali – apvali arka (iki 0,22 m virš pagrindo, viršūnė ~40 % ilgio) pagal vartotojo žymę.

## 2026-12-15 – planšetė (CTT 181: tempikliai prasideda nuo šaknies sekcijos galinio viršutinės juostos galo)
- Du tempikliai į atsvarų krepšį dabar prasideda nuo sekcijos 22 galinio viršutinės juostos galo (vartotojo žymė), ne nuo 2,7 m prieš tai.

## 2026-12-15 – planšetė (CTT 181: storesnis galinis stogelis, baltas bokštas)
- Galinis stogelis – storas „plastmasinis“ korpusas (storis 0,14 m, apačia ir šonai, nuožulnus galinis kraštas) ir dar trumpesnis (išsikiša 0,2 m).
- CTT 181 bokšto sekcijos (TS21) – baltos (MAST spalva generatoriuje).

## 2026-12-15 – planšetė (CTT 181: plokštesnis kabinos stogas, trumpesnis galinis stogelis)
- Galinis stogelis išsikiša 0,3 m (buvo 0,6), nuolydis švelnus (~17°, buvo ~40°); viršūnė pastumta į priekį (YB+1,0); stogo išlinkimas sumažintas
  (priekinis galiukas CT−0,6, stiklo viršus CT−0,7); stoglangiai: mažas gale, didelis priekinėje dalyje.

## 2026-12-15 – planšetė (CTT 181: raudona sekcija centruota ties bokštu – pagal vartotojo atkarpą tikro krano nuotraukoje)
- Vartotojas ranka pažymėjo raudonos strėlės šaknies sekcijos galus tikro CTT 181 (Flickr) nuotraukoje: išmatuota ~±6 m nuo bokšto ašies (sekcija 22 =
  11,9 m, centruota). Modelyje buvo 8,7 m už ašies ir 3,2 m prieš ją → dabar 6,1 m už ir 5,8 m prieš (S14Y0 −6,1), uodega atitinkamai ilgesnė.
- Kėlimo skridinių blokas po sekcijos priekiu (nuotraukoje lynai kabo ~4,2 m prieš ašį): Model.pulShift 1,8 m (CTT-331 – 0).
- Strėlės galas už nominalaus siekio: Model.tipOff 3,0 m (CTT-181; specifikacija: 66,5 + 1,5 m prie 65 m), jib0 38,2.
- Pastaba: nuotraukoje kabina iškyla ~1,5 m už bokšto sekcijos priekio (modelyje ~0,65 m) – laukiama vartotojo sprendimo.

## 2026-12-15 – planšetė (CTT 181: strėlė be V pastiprinimo)
- Vartotojas: CTT 181 strėlė sudaryta tik iš trikampio pjūvio. Šaknies sekcija 22 nebe „stačiakampė su susiejančiomis viršutinėmis juostomis“ (CTT 331 sekcija 14):
  dabar – paprastas trikampis pjūvis visu ilgiu (viena viršutinė juosta, dvi apatinės), skridinių laikikliai ir tempikliai kabinami prie vienos viršutinės juostos.

## 2026-12-15 – planšetė (CTT 181: kabina – stogelis virš durų, įleistos durys, aštrus dantis)
- Kabinos geometrija nebe „iš akies“: vartotojo raudoni apvedimai ištraukti skaitmeniškai (skirtumas su pradine nuotrauka), iš jų išmatuoti santykiai
  (įstrižainės viršus ~9 % nuo galinio krašto, priekio atsitraukimas ~0,5 m, stogelio nuolydis ~40°, priekio kontūras beveik vertikalus).
- Galas: stogas nuožulniai leidžiasi virš durų (stogelis išsikiša 0,6 m už galinės sienos), durys ĮLEISTOS 20 cm į kabiną (nišoje su šonais ir lubomis).
- Dantis: 0,40 m žemiau grindų, smailus (kreminė juosta ir stiklas baigiasi smaigaliu, apačia pasvira), priekio kontūras – juostomis (ne išgaubtas daugiakampis).

## 2026-12-15 – planšetė (CTT 181: kabina pastumta į priekį, „dantis“)
- Kabina pastumta 0,5 m į priekį nuo galinės aikštelės (YB −0,2, YF 1,8); aikštelė gale gilesnė (0,95 m) su turėklais gale ir išorėje; konsolės pritaikytos.
- Priekinis smakras leidžiasi 0,25 m žemiau grindų („dantis“, kaip tikro krano nuotraukoje): stiklas ir kreminė juosta baigiasi apačioje, apačia pasvira.

## 2026-12-15 – planšetė (CTT 181: kabina pagal vartotojo apvedimą ant tikro krano)
- Pagal vartotojo apvestą nuotrauką kabinos stogas lenktas: kyla iki viršūnės arti galo ir išgaubtu lanku leidžiasi į priekį iki plono galiuko virš
  stiklo (kreminė juosta virš stiklo – storesnė gale, plona priekyje); stiklas po galiuku, apačioje „smakras“; įstrižas užrašas TEREX | COMEDIL.
- Šone (kur buvo durys) aikštelės ir elektros dėžės nebėra; durys tik gale.

## 2026-12-15 – planšetė (CTT 181: kabina pagal vartotojo apibrėžtą geometriją)
- Vartotojas ranka apibraukė CAD atvaizdo kabinos geometriją; kabina perdaryta: prizmė su plokščiu stogu (apvadas, du tamsūs stoglangiai – didelis
  priekyje, mažas gale), priekis vertikalus, apačioje didelio spindulio „smakras“ (apačia trumpesnė už viršų), šone po kreminiu „snapeliu“ –
  stiklo pleištas su arka viršuje, smailėjantis į smakro tašką; kreminis šonas su raudonu Terex ženklu ir įstrižu užrašu TEREX (skaitosi
  iš išorės), priekis – tamsus stiklas. Durys TIK gale (šone durų nėra – vartotojas), išorinė aikštelė su turėklais lieka.

## 2026-12-15 – planšetė (CTT 181: kabina „nuskenuota“ pagal nuotraukas)
- Kabina perdaryta pagal Terex kabinos nuotraukas (sandėlyje + atvaizdas): baltas kevalas, stogas gale plokščias, priekyje – didelis lenktas
  stogo snapelis (iškyša virš stiklo, įgaubta apačia), po juo išgaubtas priekinis stiklas (kupolas) ir stiklo pleištas šonuose,
  įstrižas užrašas TEREX šone (lygiagretus pleištui), durys su langu šone gale + išorinė aikštelė su turėklais, stoglangis, galvanizuoti
  ilgiai ir laiptelis apačioje, elektros dėžė šone priekyje. Užpakalinė siena – plokščia su langeliu.

## 2026-12-15 – planšetė (CTT 181: gervės už kabinos, 2 posūkio varikliai)
- Karučio gervė perkelta už kabiną, šalia kėlimo gervės (bendra aikštelė su turėklais); jos variklis horizontalus, nukreiptas į priekį (į strėlę).
  Crane3D.Model.tdY – karučio būgno ašies y (CTT-331 – 2,2; CTT-181 – −3,2); kėlimo gervė −5,2.
- Žiede elektros skydinės nėra; 2 sukimo varikliai (ne 4); elektros spinta – aikštelėje prie gervių.

## 2026-12-15 – planšetė (CTT 181: užapvalinta kabina)
- Kabina pagal nuotraukas (Terex Comedil / LOGA): nebe dėžė – pjūvių (apvalintas stačiakampis) loftas išilgai: stogas gale plokščias, toliau
  lanku leidžiasi į priekį, lenktas stiklinis „burbulas“ per viršų ir kampus, užapvalinti kampai plane, šoninis langas, turkio ženklas,
  stoglangis; užpakalinė siena su durimis lieka plokščia.

## 2026-12-15 – planšetė (CTT 181: sudėtas atskiras modelis)
- Vartotojo Terex CTT 181/B-8 TS21 specifikacija (PDF) + 5 nuotraukos: kranas CTT-181 nebe CTT-331 kopija. Naujas `tools/crane_models/ctt181_gen.py`
  → `crane_181.bin`; matmenys iš Terex dalių sąrašo (`TEREX_CTT181.md`): bokštas TS21 2,1 m, žiedai 0,6 + 0,7, Cab Tower Section 3 m, kabina
  2,0 × 1,3 × 2,5 (kairėje), strėlė 1,11 m pločio (sekcijos 22, 23, 24, 25 + galas; papildomos 5…10 iki 65 m), uodega 15,4 m su dviem tempikliais,
  atsvarų krepšys su 5 betono plokštėmis, kėlimo gervė prie bokšto (ne gale), karutis 1,35 × 1,6 × 0,9.
- Crane3D.Model: nauji parametrai jibBase (35), tipSwitch / tipHi / tipLo / tipLen / tipEnd (galo variantai), drumTail (gervė nejuda su uodega).

## 2026-12-15 – planšetė (pašalintas ▣ „Bokšto kampai“)
- Vartotojas: ▣ (bokštas pagal du įstrižus kampus) nereikalingas – jį pakeitė 🎯 suderinimas vilkimu. Mygtukas ir jo režimas (4) pašalinti,
  likę apatiniai mygtukai pastumti į kairę; žinutėse ▣ pakeistas į 🎯.

## 2026-12-15 – planšetė (kranų suderinimas ant PDF vilkimu – „Projektuose“)
- Vartotojas: kranus reikia pastatyti ir suderinti su PDF **pačiame „Projektų“ režime** (gaublyje jie atsiduria jau sukalibruoti ir
  tampa objekto informacija) – ankstesnė 🧭 idėja (derinimas ant gaublio) pašalinta (PlanFitBar, PhotoPlan.shift / rotateAbout).
- Naujas mygtukas 🎯 „Suderinti kranus“ (projekto peržiūra): kranai pusiau permatomi, ant kiekvieno – vilkimo taškai:
  geltonas (bokšto centras) – kranas juda; mėlynas (strėlės galas) – strėlė sukasi (c.az); žalias (bokšto kvadrato kampas) –
  bokšto kvadratas sukasi (c.trot = kampas − 45°). Geltonas kvadratas rodo bokšto plotį ir pasukimą – turi sutapti su brėžiniu.
  ＋ – naujas kranas ties kryželiu; kiti lietimai – stumdo / didina planą (iš viršaus; įjungus – lapas grąžinamas iš viršaus).
- Veikia ir kelių kranų planams; rezultatas išsaugomas (Crane3D.save) ir tas pats kranų sąrašas rodomas gaublyje.

## 2026-12-15 – planšetė (kranai tame pačiame kadre kaip planas)
- Judinant žemėlapį / projekto lapą kranų pagrindas „bėgo“ nuo plano: CraneTexView (TextureView) rodo kadrą vienu kadru vėliau nei
  drobė, o kompensavimas (poslinkis) nepadėjo. CraneTexView pašalintas.
- Naujas CraneBitmapRenderer: GL piešia į ImageReader paviršių (HardwareBuffer), rezultatas – Bitmap.wrapHardwareBuffer, kuris
  piešiamas drobėje (PlanOverlayView gaublyje, PlanView projekto lape) tame pačiame onDraw kaip planas – jokio vėlavimo, be
  kopijavimo į procesorių. Tas pats Gl – tas pats bitmap (stovint nieko nepiešiama). Reikia API 29+ (kitaip – drobės būdas projekto lape).
- Mano žymeklis lieka atskirame sluoksnyje virš visko.

## 2026-12-15 – planšetė (projekto lapas – 3D mygtukas)
- Projekto plano peržiūroje (NLO → projektai) naujas mygtukas „3D“ (apačioje, po „PDF mastelis“): lapas sklandžiai (0,7 s)
  „nuverčiamas“ į pasvirusią padėtį ≈ 58° su kranais ir žymekliu; paspaudus dar kartą – grįžta iš viršaus.

## 2026-12-15 – planšetė (be šešėlių; kranai stabilesni judinant žemėlapį)
- Šešėlis ant žemės išjungtas (Crane3D.SHADOWS = false); apšvietimas pagal Saulę lieka.
- Judinant žemėlapį / projektą kranai „klibėjo“: CraneTexView rodo kadrą vienu kadru vėliau nei drobės planas. Dabar vaizdas
  pastumiamas per paskutinį pirmo krano pagrindo poslinkį ekrane (Gl.ref, ×0,9, ≤ 90 px); sustojus – poslinkis 0.

## 2026-12-15 – planšetė (krano šešėlis ant žemės beveik nematomas)
- Dieną šešėlis vos matėsi: GL maišymas SRC_ALPHA / ONE_MINUS_SRC_ALPHA dauginamas ir alfa kanale (0,32² ≈ 0,10), o TextureView
  laukia premultiplied alfa. Dabar glBlendFuncSeparate – alfa kanalas ONE (šešėlis 0,36 – tikras permatomumas).

## 2026-12-15 – planšetė (projekto plano peržiūra: žymeklis ant žemės, virš kranų)
- NLO → projektai (PlanView): GPS žymeklis buvo plokščias, o kranų GL sluoksnis jį dengė. Dabar tikslumo ratas, taškas ir krypties
  rodyklė (planšetės kryptis) guli ant plano plokštumos (metrais per geo, pasvirus – perspektyvoje), piešiami atskirame
  PlanMeView sluoksnyje virš CraneTexView – kaip gaublyje.

## 2026-12-15 – planšetė (GPS žymeklis virš kranų)
- Priartinus kamerą prie kabinos žymeklį uždengdavo krano strėlė (kranų GL sluoksnis virš plano sluoksnio). Žymeklis ir kampamatis
  dabar piešiami atskirame PlanOverlayView(meLayer = true) sluoksnyje virš CraneTexView.

## 2026-12-15 – planšetė (GPS žymeklis guli ant žemės)
- Pasvirus žemėlapiui / projektui žymeklis buvo plokščias ekrane: dabar tikslumo ratas, taškas ir krypties rodyklė skaičiuojami
  metrais žemės (aukščio agl) plokštumoje ir projektuojami kaip planas – perspektyvoje elipsė, rodyklė guli ant žemės.

## 2026-12-15 – planšetė (GL kranai gaublyje – mažyčiai, „prasmegę“)
- Gaublyje arti žemės kranai buvo mažyčiai ir tarsi prasmegę: kirpimo koordinatės GPU buvo gaublio vienetais (1 m ≈ 4·10⁻⁸,
  w ~ 10⁻⁵) – GPU tokius mažus w sutraukia. Dabar kirpimo ir akies koordinatės perduodamos metrais (×1/gScale), near / far – taip pat.
- Pasvirus vaizdui kamera akies sistemoje nėra (0,0,0) (pasvirimas – apie tašką priekyje): tikroji kameros vieta apskaičiuojama iš
  projekcijos (kirpimo x = y = w = 0) ir perduodama šešėliavimui (uCam) – sienelių pusė ir blizgesys teisingi.
- Gylio buferis 24 bitų (jei įrenginys turi), kitaip 16; šešėlis įskaičiuojamas į far (ne toliau ×4).

## 2026-12-14 – planšetė (kėlimo lyno galo tvirtinimas)
- Kėlimo lyno galo tvirtinimas strėlės gale kabojo ore – pridėtas laikiklis, jungiantis jį su galiniu skersiniu ir atrama (vartotojas).

## 2026-12-14 – planšetė (karučio ratai be antbriaunio)
- Ratai be antbriaunio, užmauti ant juodos ašies: ašis eina kiaurai ratą ir išlenda iš vidinės pusės (vartotojas).

## 2026-12-14 – planšetė (karučio ratai ant strėlės juostų)
- Karutis rieda ant 4 baltų ratų (r 0,15 m) rėmo viršutiniuose taškuose – iš viršaus ant strėlės apatinių juostų (vartotojas).
  Ratą laiko išorinė stati mėlyna plokštė šalia juostos, žemyn iki karučio šoninės sijos; vietoj senų tamsių ratų po juosta.

## 2026-12-14 – planšetė (GL kranai: trikampiai prie artimos ribos praleidžiami)
- Juostos liko: drobė tyliai praleisdavo trikampius su viršūne arčiau artimos ribos (clipW ≤ 0), GL juos piešė (w ≈ 0 → per ekraną, ir near tapdavo mažytis). Dabar GL kelyje – tas pats atmetimas.

## 2026-12-14 – planšetė (GL kranai be „juostų“)
- Vartotojas: kranai matomi, bet sugadinti (išsprogusios juostos) – GPU float tikslumo nepakako kameros matricai (dideli nariai, atimtis). Dabar kirpimo x, y, w skaičiuojami Crane3D dvigubu tikslumu (glProj), GPU tik z = −A·w + B, apšvietimas ir šešėlis.

## 2026-12-14 – planšetė (kranai virš PGD plano)
- Gaublio GL kranus uždengdavo PGD planas (PlanOverlayView piešia jį drobėje virš GL). Dabar kranai – CraneTexView sluoksnyje virš PlanOverlayView (skyHolder), piešiami kai persipiešia perdanga; projekcija – Crane3D.glCam (kameros kopija tam pačiam kadrui) + CraneGlDraw.withDepth.

## 2026-12-14 – planšetė (gaublyje kranai nesimatė)
- camProj = P · tiltM (pasvirimas), o withDepth keitė tik p[10]/p[14] – gylis išeidavo už ribų, kranai nukerpami. Dabar z eilutė perskaičiuojama iš w eilutės.

## 2026-12-14 – planšetė (OpenGL kranai ir plano peržiūroje)
- Vartotojo ekrano kopija buvo plano peržiūra (dar drobėje). `CraneGl.kt`: CraneGlDraw (bendras šešėliuoklis, šešėlis, apšvietimas) ir CraneTexView – permatomas TextureView virš PlanView (mygtukai virš jo, lietimai pereina į planą); PlanView projekcija pikseliais → GL kirpimo erdvė.

## 2026-12-14 – planšetė (kranai per OpenGL: gylio buferis, Saulės šviesa, šešėlis)
- Gaublyje kranai nebepiešiami drobėje (dailininko rikiavimas): Crane3D.project(glOut = true) grąžina trikampius akies koordinatėmis su normalėmis (`Crane3D.gl`), GlobeRenderer.drawCraneGL piešia juos su gylio buferiu (savos near/far ribos – tikslus 16 bitų gylis).
- Apšvietimas: tikra Saulės kryptis (SunCal.sunAzEl, kas 5 s), dangaus šviesa iš viršaus, blizgesys (stiklas stiprus, betonas silpnas); Saulei virš horizonto – permatomas krano šešėlis ant žemės (persidengę šešėliai netamsėja).
- Plano peržiūra (PlanView) – kaip anksčiau drobėje.

## 2026-12-14 – planšetė (apvali skylė žieduose, karučio būgnas sukasi)
- Abu masyvūs žiedai, guolis ir flanšai – su apvalia skyle per vidurį (r 0,45), pro ją kopėčios nuo aikštelės su liuku į galvą (`holed`, `tube`).
- Karučio būgnas – nauja rūšis 10: Crane3D suka jį apie ašį (y 2,2, z ropeTop + 1,0) pagal karučio poslinkį (r 0,2); ant būgno tamsios išilginės juostos.

## 2026-12-14 – planšetė (aikštelė su liuku bokšto viršuje)
- Bokšto viduje, krepšių grindų lygyje – aikštelė su liuko anga; kopėčios iš apačios pro liuką iki apatinio žiedo.

## 2026-12-14 – planšetė (skylė išimto atsvaro vietoje)
- Uodegos tako galas prie atsvarų – rūšis 4 (juda su atsvarais), kad trumpesnei uodegai (CTT-181) grotelės neužeitų ant išimto bloko vietos; ten – atvira skylė su kraštais.

## 2026-12-14 – planšetė (elektros skydinė)
- Galvos apačioje elektros skydinė – plati, siaura, stačia (0,9 × 0,25 × 1,35 m), prie rėmo šono; vartotojas patvirtino pavadinimą CTT-331.

## 2026-12-14 – planšetė (atsvarai kaip tikrovėje)
- Arčiausiai bokšto C1 plokštės nėra (tarpas), viena E1 – ruda (vartotojo žymės ekrano kopijoje).

## 2026-12-14 – planšetė (be TSK 212)
- Vartotojas: jo CTT 331 sumontuotas be TSK 212 – apatinis masyvus žiedas tiesiai ant bokšto sekcijos; Ho – iki antrojo (sukamo) žiedo apačios. TSK 212 ir aikštelė su liuku pašalinti, krepšiai kabo bokšto viršuje; SUP / mastTop 0,85.

## 2026-12-14 – planšetė (nauja krano galva: TSK 212, du masyvūs žiedai, Cab Tower Section, LX kabina)
- Vartotojo brėžiniai / nuotraukos: nesisuka – TSK 212 (2,03 m, apačioje aikštelė su liuku, viršuje du pakabinti krepšiai) ir apatinis masyvus kvadratinis žiedas (plati juosta, siaurėja į viršų); Ho – iki sukimo guolio.
- Sukasi: viršutinis masyvus žiedas (flanšai + būgnas, 0,8 m), 4 pavaros viduje, elektros dėžė, krepšys priešingai kabinai; Cab Tower Section 3,61 m (aikštelė kabinos grindų lygyje); LX kabina 1,63 × 1,09 × 2,11, stogas iki strėlės apačios.
- Generatorius: SUP 2,88, MW 2,44, JZ = 0,8 + 3,61 = 4,41; Crane3D modeliai: cab0 2,25, ropeTop 3,96, jibZ 5,51, tailZ 4,16, apexH 6,73, mastW 2,44, mastTop 2,88, drumZ 5,51.

## 2026-12-14 – planšetė (Arcomet matmenų lentelė)
- Iš PDF (pdftotext -layout) ištraukta „Dimensions and Weights“ lentelė → `tools/crane_models/ARCOMET_CTT331.md`.
- Atsvarai pagal ją: E1 1,22 × 4,42 m (4,2 t), C1 1,22 × 2,64 m (2,5 t), kabo nuo viršaus; 45 m strėlei 2 × C1 + 4 × E1.
- Atskira sąranka (scratchpad final.py) su tiksliais matmenimis: TSK 212, sukimo mazgas, Cab Tower Section 3,61 m, LX kabina 1,63 × 1,09 × 2,11.

## 2026-12-14 – planšetė (atsvarai – C1 / E1 plokštės)
- Uodegos atsvarai – atskiros plokštės pagal Arcomet brėžinius: 2 × C1 (stora) + 4 × E1 (plona), viršuje kėlimo išpjova, šonuose kaiščiai.
- Atskirai (scratchpad, dar ne programoje) sudėliota nauja apačia: TSK 212 su aikštele ir liuku apačioje (kopėčios), sukimo žiedas su 4 pavaromis, galvos rėmas, kabina, sekcija 14, uodega.

## 2026-12-14 – planšetė (krano valdymo pultas pagrindiniame lange)
- Vartotojas (telefonas): krano kortelė uždengia visą ekraną. Kryžiukai iškelti į `CraneControlBar` – mažas pultas apačioje per vidurį (karutis / posūkis, krovinys / bėgiai, ▶ 360°, ✕, krovinio ir karučio rodmenys); atsiranda bakstelėjus krano bokštą (žemėlapyje ir plano peržiūroje). Ilgai palaikius – kaip anksčiau matmenų kortelė (be kryžiukų).

## 2026-12-14 – planšetė (Vault atpažįsta savo ZIP)
- Vartotojas: telefone gautą ZIP turi atpažinti Vault. „Atidaryti su Vault“ (VIEW) ir „Bendrinti → Vault“ (SEND, application/zip): failas, prasidedantis „PK“, importuojamas kaip objektų ZIP (pridedami), po to atsidaro „Projektai“; kitaip – kaip .pgd.

## 2026-12-14 – planšetė (objektų ZIP – dalinimosi langas)
- Vartotojas: eksportas atidarydavo aplanko pasirinkimą; reikia dalinimosi (Quick Share), kaip NLO duomenų ZIP. Dabar ZIP – cacheDir/Vault_objektai_*.zip, ACTION_SEND per FileProvider („Siųsti objektus (n)“).

## 2026-12-14 – planšetė (objektų perkėlimas ZIP)
- Vartotojas: perkelti objektus ir projektus iš planšetės į telefoną. NLO „Objektai“ / „Projektai“ – mygtukas „Perkelti (ZIP)“: „Eksportuoti visus į ZIP“ (CreateDocument – išsaugoti / į Drive; objects/<id>/meta.json, plan.png) ir „Importuoti iš ZIP“ (pridedami prie esamų, id kolizija – naujas id). Tuščiame projektų sąraše – „Importuoti iš ZIP“. `ObjectStore.exportZip/importZip`.

## 2026-12-14 – planšetė (montažiniai krepšiai 1 m žemiau)
- Vartotojas: montažo krepšiai kabo ~1 m žemiau, prikabinti prie bokšto viršaus. PF = −SUP − 1,1 (turėklų viršus – stiebo viršaus lygyje, pakabos – prie stiebo viršaus).

## 2026-12-14 – planšetė (karučio gervė – vėl didesnė, dailesnis variklis)
- Vartotojas: buvo geriau – tikrovėje variklis išlenda iš konstrukcijų. Grąžintas didesnis būgnas (0,93 m, r 0,2, ašis JZ + 0,55) ir variklis (x 0,5); variklis dailesnis: flanšas, aušinimo briaunos (6 juostos), ventiliatoriaus gaubtas, gnybtų dėžutė su kabeliu.

## 2026-12-14 – planšetė (karučio gervė mažesnė – telpa strėlėje)
- Vartotojas: variklis skverbėsi per konstrukcijas. Būgnas sutrumpintas ir siauresnis (0,5 m, r 0,15, ašis JZ + 0,45), reduktorius ir stačias variklis (0,43 m, r 0,12) arčiau vidurio (x 0,25), ribotuvas kitame gale; lynų prisijungimai pritaikyti.

## 2026-12-14 – planšetė (karučio gervės variklis stačias)
- Vartotojas: karučio būgno variklis – stačias. Būgno gale reduktorius, ant jo stačias cilindrinis variklis (~0,75 m).

## 2026-12-14 – planšetė (lynai keičiasi vietomis tik karutyje)
- Vartotojas: lynai kryžiavosi ne karutyje. Po strėle lynai ir skridiniai / tvirtinimas – arti vidurio plokštumos (x ±0,06), kad vaizde lynai keistųsi vietomis tik karutyje: iki karučio kėlimo lynas žemiau (nuo didelio skridinio apačios, didesnis įlinkis), už karučio – aukščiau (tvirtinimas aukščiau už galo skridinio apačią, vienodas įlinkis).

## 2026-12-14 – planšetė (lynai atspindimi su kabinos puse)
- Vartotojas: kėlimo lyno tvirtinimas ir galo skridinys – ne ties lynais. Priežastis: programos lynai nebuvo atspindimi `cabR` veidrodžiu (tinklas – buvo), tad kabinai esant dešinėje lynai buvo kitoje pusėje. Dabar lynų x × mx.

## 2026-12-14 – planšetė (karučio lynas per tris skridinius)
- Vartotojo nuotrauka: strėlės gale du karučio skridiniai – išorinis ir vidinis (po viršutine juosta, ~1 m nuo galo); lynas iš išorinio kyla į vidinį, nuo jo strėlės viduje po viršutine juosta į trečią skridinį prie galvos (y 3,2, JZ + 1,95), iš jo žemyn į karučio gervę.

## 2026-12-14 – planšetė (skridinių tvarka; lynai persikryžiuoja karutyje)
- Vartotojas: prie bokšto pirmiau mažas karučio skridinys (y 1,6), už jo kėlimo (y 2,6). Lynai persikryžiuoja per karučio skridinius: iki karučio kėlimo x +0,2, karučio −0,2; už karučio – karučio lynas x +0,2 į galo skridinį (perkeltas į +0,2), kėlimo −0,2 į tvirtinimą (perkeltas į −0,2).

## 2026-12-14 – planšetė (karučio gervė pagal nuotraukas)
- Vartotojo nuotraukos: karučio gervė – ilgas būgnas skersai su lyno vijomis (10 segmentų, r 0,2), vienoje pusėje ašies tęsinyje cilindrinis variklis (tamsiai žalsvas), kitoje – mažas ribotuvas (smėlio spalvos) su kabeliu; po jais balta plokštė ir stovai.

## 2026-12-14 – planšetė (lynai nesikerta; mažas juodas tvirtinimas)
- Vartotojas: kėlimo lyno tvirtinimas – mažas, juodas, žemiau (strėlės viduje prie apatinių juostų, iš išorės nesimato); lynai strėlės viduryje kryžiavosi. Dabar kėlimo lynas visur x +0,2 (didelis skridinys taip pat), karučio – x −0,2; galo atkarpoje kėlimo lyno įlinkis = karučio (1,2 %), tvirtinimas aukščiau už galo skridinio apačią – lynai nesikerta.

## 2026-12-14 – planšetė (plano kryželis į šoną; lynai strėlės gale)
- Plano peržiūroje (PlanView) kryželis su koordinatėmis – ilgai palaikius prie jo supakuojamas į šoną (mažas ženklas kairėje, paspaudus – grąžinamas; `plan_view.cross_hidden`); kai yra kalibravimo žymių – rodomas visada.
- Karučio lynas strėlės gale gula į skridinį (skridinys x −0,2): ateina iš apačios, apsuka priekį, grįžta iš viršaus strėlės viduje į gervę. Kėlimo lyno galas – pritvirtintas strėlės gale iš vidaus (mėlynas tvirtinimas), nuo karučio – iki jo.

## 2026-12-14 – planšetė (du skridiniai po strėle prie bokšto)
- Vartotojo nuotrauka: po strėle prie bokšto – didelis kėlimo skridinys (r 0,45; y 1,6, JZ − 0,5) ir mažas karučio (r 0,22; y 2,4, JZ − 0,3), su laikikliais. Kėlimo lynas – nuo galvos viršaus žemyn palei galvą į didelį skridinį, iš jo apačios – iki karučio; karučio lynas – nuo gervės žemyn į mažą skridinį, iš jo – iki karučio.

## 2026-12-14 – planšetė (karučio aptarnavimo aikštelė)
- Vartotojo nuotrauka: karutis turi aukštą aikštelę darbuotojui kabinos pusėje (strėlė į rytus – pietuose): tinklinės grindys 0,8 × 1,6 m karučio rėmo lygyje už šoninės sijos, narvas su stovais iki ~2,1 m ir 4 skersinių lygiais, kojos; rūšis 5 (juda su karučiu, atspindima kartu su kabina).

## 2026-12-14 – planšetė (karučio lynas per gervę virš kabinos ir galo skridinį)
- Vartotojas: karučio lynas – nuo karučio gervės strėlėje virš kabinos, po strėle pro karutį iki galo skridinio, apsuka jį ir grįžta strėlės viduje į gervę. Tinkle – karučio gervė (būgnas, flanšai, stovai, variklis) y 2,2, JZ + 0,55; programa – karučio lyno kilpa, kėlimo lynas pro karutį iki galo.

## 2026-12-14 – planšetė (lynai pro karutį; karutis pagal nuotrauką)
- Vartotojo nuotrauka: lynai eina pro karučio skridinius. Dabar kiekvienas lynas – dvi atkarpos su įlinkiu (galva → karutis → strėlės galas), ties karučiu – jo skridinių aukštyje. Karutis: ratų vežimėliai ant apatinių juostų, rėmas (šoninės sijos ±1,08, skersiniai), statramsčiai, kojos kampuose, skridinių blokas viduryje (2,44 × 2,16 m).

## 2026-12-14 – planšetė (lynai per visą strėlę, nejuda su karučiu)
- Vartotojas: lynai neturi judėti su karučiu, gale jų nelikdavo. Dabar lynai – nuo galvos iki galo skridinio per visą strėlę, karutis važinėja kiaurai; įlinkis: kėlimo 2,5 % ilgio, du karučio – 1,2 ir 1,4 %.

## 2026-12-14 – planšetė (lynai po strėle su įlinkiu)
- Vartotojas: po strėle – karučio lynas (plonesnis, įtemptas, šiek tiek pralinkęs) ir kėlimo lynas (kabo labiau). `Crane3D.project` – lynai kas kadrą pagal karučio vietą: kėlimo nuo galvos (y 1,4) iki karučio, įlinkis 2 % ilgio; karučio – nuo karučio priekio iki strėlės galo skridinio ir nuo galo iki galvos, įlinkis 0,4 %; kiekvienas – kryžminės juostelės (matomos iš viršaus ir šono). Tinkle kėlimo lynas nuo skridinio S2 baigiasi strėlės apačioje.

## 2026-12-14 – planšetė (strėlės galas be laiptelio; karučio lyno skridinys)
- Vartotojas (75 m): galas buvo aukštesnis už sekciją 13 (laiptelis). Dabar du galo variantai: 30 – po 6/7 (2,18 m), 31 – po 8…13 (1,85 m); programa rodo pagal sekcijų skaičių. Gale išorėje – karučio lyno skridinys su laikikliais. Sekcijos 8…13 realiai žemesnės (1,85 m pagal Arcomet sąrašą) – tai ne ištempimas.

## 2026-12-14 – planšetė (8 strėlės ilgiai iš sekcijų)
- Vartotojas: strėlių yra aštuonios (Arcomet: 40, 45 … 75 m). Tinkle – visos sekcijos: 14, 15, 4, 5, 6 (rūšis 1), 7…13 (rūšys 21…27), galas – rūšis 30 (40 m vietoje). Programa pagal siekį rodo n = round((Lstr − 40) / 5) papildomų sekcijų, galą pastumia už paskutinės, likusį skirtumą išlygina ištempimu (`kjOf` – iki jib0 + sekcijų ilgių). `Model.jib0` 45,61 (40 m konfigūracijos galas), `jibOpt` – sekcijų 7…13 ilgiai.

## 2026-12-14 – planšetė (strėlės galo atsarga)
- Vartotojas: karutis kraštinėje padėtyje siekė strėlės galą be atsargos. `JIB_TIP` 1,0 → 1,5 m: konstrukcija iki Lstr + 1,5, karutis (±0,8) – lieka ~0,7 m.

## 2026-12-14 – planšetė (uodegos ilgis – iki galinių turėklų)
- Vartotojas matavo žingsniais nuo bokšto iki spintų išorinės pusės / aptvėrimo. Programoje „Uodega nuo ašies“ – nuo bokšto centro; po galo praplatinimo galiniai turėklai buvo 1,0 m už įvesto ilgio. `cwOut` −17 → −18: dabar įvestas ilgis = nuo centro iki galinių turėklų; kortelėje paaiškinimas.

## 2026-12-14 – planšetė (uodegos galas praplatintas spintoms)
- Vartotojas: gale trūko vietos mėlynoms elektros spintoms. Galinė aikštelė pailginta 0,85 m už uodegos galo (−TAIL − 1,0), su konsolėmis ir turėklais; spintos – už būgno (−TAIL − 0,9 … −0,3).

## 2026-12-14 – planšetė (didesnis pakeltas būgnas, lynas be lūžio)
- Vartotojas: lyno stačias lūžis negalimas. Būgnas didesnis (r 0,6 m, flanšai 0,72) ir pakeltas ant stovų (ašis DK + 1,2): lynas tiesiai nuo būgno viršaus iki skridinio, virš atsvarų. Variklis – gulintis stačiakampis išilgai (1,2 × 0,4 × 0,4 m) su jungtimi. `Model.drumZ` 4,05, sukimas hd / 0,6.

## 2026-12-14 – planšetė (lynas iki būgno; atsvarai be sluoksnių; variklis – pilkas stačiakampis)
- Vartotojas: lynas neatėjo iki būgno (dingdavo atsvaruose) – dabar nuo būgno viršaus pirma kyla virš atsvarų (DK + 1,7), tada į skridinį. Atsvarų plokštės persidengdavo sluoksniais – blokas dabar vienas kūnas, plokštės – paviršiaus langeliai (aukštis 4 dalimis). Variklis – pilkas gulintis stačiakampis.

## 2026-12-14 – planšetė (durų apvadas sienoje; gervės variklis kitame gale, ribotuvas)
- Vartotojas: durų apvadas prasmegdavo (atskiros dėžutės ant sienos) – dabar apvadas ir rankena – sienos langeliai (`wall()` stačiakampiai su spalva). Prie būgno tamsi dėžė pašalinta; variklis + reduktorius – kitame būgno gale (−x), būgnas pastumtas +0,3 m, iki turėklų ~0,4 m praėjimas aptarnauti; +x gale – geltona kėlimo ribotuvo dėžutė su kabeliu į spintą.

## 2026-12-14 – planšetė (kabinos galas: durys, dėžutė su laidais, be kondicionieriaus)
- Vartotojo žymės: elektros dėžutė kabinos gale – mažesnė (0,3 × 0,5 m), iš jos du laidai į bokšto galvą; kondicionierius ant tako pašalintas; durys – tamsus apvadas ir rankena.

## 2026-12-14 – planšetė (atsvarai – tilteliais apkabinti)
- Vartotojo nuotrauka: atsvarų blokas – takų viduje; prie atsvarų takas praplatėja (turėklai įstrižai į ±1,35 m), šoniniai tilteliai apeina bloką iš abiejų pusių, galinė aikštelė (gervė, spintos) ±1,35 m pločio. Atsvarai ±0,6 m (tarp šoninių sijų); vidurinis takas baigiasi prieš atsvarus.

## 2026-12-14 – planšetė (kėlimo blokas pagal krovumo schemą su skridiniais)
- Vartotojo schema (16 t, 4 šakos): viršutinis blokas su vienu skridiniu, po juo apatinis – du skridiniai greta išilgai strėlės, nuožulnūs apatiniai kampai, kotas ir J formos kablys; grandinė pašalinta. `Model.loadBot0` −8,01.

## 2026-12-14 – planšetė (kėlimo blokas – vientisas korpusas, grandinė)
- Vartotojas: brėžinio „rėminis“ variantas ne toks (neįdiegtas); pagal nuotrauką – vientisas siaurėjantis korpusas su apvalėjančiu viršumi, trikampiai lankai, suklys, kablys ir 6 m grandinė su geltonu kabliu gale. `Model.loadBot0` −14,01 (grandinės galas – krovinio apačia).

## 2026-12-14 – planšetė (kėlimo blokas pagal Combination Load Block)
- Vartotojo nuotrauka + dalių sąrašas (0,61 × 1,19 × 2,01 m): blokas išilgai strėlės – dvi šoninės plokštės (siaurėja žemyn), tarp jų du skridiniai, 4 lyno šakos vienoje eilėje išilgai strėlės, ašys, apačioje trikampiai apsauginiai lankai, suklys ir kablys (rūdžių spalvos). `Model.loadBot0` −8,01.

## 2026-12-14 – planšetė (lynas suvyniotas ant būgno)
- Vartotojas: lynas ant būgno vyniojamas negerai (buvo išilginiai strypai). Būgnas dabar – 24 gretimos vijos (pakaitomis tamsesnės / šviesesnės, be persidengimo), sukasi su kabliu; flanšai su varžtais.

## 2026-12-14 – planšetė (kėlimo lynas per skridinius viršuje)
- Vartotojas: lynas prasmegdavo į būgną ir atsvarus; turi būti pakabintas ant skridinių viršuje, vidinėje konstrukcijoje. Dabar: nuo būgno viršaus įstrižai aukštyn virš atsvarų į skridinį sekcijos 14 gale (APX − 0,35, su laikikliais nuo viršutinių juostų), per sekcijos vidų į skridinį ties galva, toliau strėlės viduje iki karučio viršaus.

## 2026-12-14 – planšetė (kėlimo lynas nuo būgno iki kablio; būgnas sukasi)
- Vartotojas: nuo būgno turi eiti lynas iki kablio; keliant / leidžiant krovinį būgnas sukasi. Nauji tinklo rūšys: 9 – būgnas (su tamsiomis vijų juostomis ir varžtais) sukasi apie ašį (`Model.drumY/drumZ` = −15,98 / 3,55) kampu kablio poslinkis / 0,45 m, juda su uodegos galu; 8 – lynas nuo būgno viršaus iki galvos (būgno galas – su atsvarais); 7 – lynas nuo galvos iki karučio (karučio galas juda su karučiu); toliau – esami lynai iki kablio (rūšis 3).

## 2026-12-14 – planšetė (uodegos sija žemesnio profilio)
- Vartotojas: „pasiaurinti“ – sijos aukštį (profilį), ne plotį. TGH 0,55 → 0,3 m (viršus lieka JZ − 0,1). `Model.tailZ` 2,7.

## 2026-12-14 – planšetė (uodega siauresnė ir truputį žemiau sekcijos 14)
- Vartotojas: uodegos sijos siauresnės už sekciją 14 ir kabo truputį žemiau jos apačios. TW 0,7, sijų viršus JZ − 0,1, aukštis 0,55; takas ant sijų (DK = JZ − 0,1). `Model.tailZ` 2,58.

## 2026-12-14 – planšetė (grotelės be persidengiančių sluoksnių)
- Vartotojas: grotelių sluoksniai išlenda vienas per kitą (dailininko algoritmas). `grate()` dabar – viena plokštuma iš nepersidengiančių skersinių juostelių (šviesus strypelis 3 cm / tamsi akutė 8 cm). Trikampių 7 658 / 3 822.

## 2026-12-14 – planšetė (tinklinės grotelės; be galinio rėmo įstrižainės)
- Vartotojas: sekcijos 14 galinio (uodegos pusės) rėmo įstrižainė nereikalinga – pro jį eina takas; tako sijos kyšojo per grindis (dabar 0,1 m žemiau); takai – tinklinės (prapjautos-ištemptos skardos) grotelės: `grate()` – tamsus pagrindas 1 m dalimis + tankus šviesus tinklelis (0,11 × 0,14 m); tolimame modelyje – plokštė. Taip pat montažinėse aikštelėse ir tako prie kabinos. Trikampių 12 186 / 3 822.

## 2026-12-14 – planšetė (uodegos sijos – sekcijos 14 apatinių juostų tęsinys)
- Vartotojo nuotrauka iš apačios: balta uodegos sija tęsia raudoną sekcijos 14 apatinę juostą (ta pati linija ir aukštis), atsvarų blokas kabo po jos galu. TW = JW, TZ = JZ − 0,45, TGH 0,55. `Model.tailZ` 2,78.

## 2026-12-14 – planšetė (uodegos šoninės sijos – vientisos)
- Vartotojas: uodegos dugno rėmas atrodė dvigubas (šoninės santvaros su dviem juostomis) – realiai viengubas. Šoninės sijos dabar vientisos (0,18 × 0,71 m), be santvarų.

## 2026-12-14 – planšetė (be lentų; atsvaro plokštė – rūdžių spalvos)
- Vartotojas: lentos ant uodegos turėklų ir žalia lenta gale – pašalintos; atsvarų bloko vidurinė plokštė – metalinė, surūdijusi (ruda), ne mėlyna.

## 2026-12-14 – planšetė (uodega pagal nuotraukas iš vidaus)
- Vartotojo nuotraukos (apsnigta, iš vidaus): takas eina per sekcijos 14 vidurį (grotelės, turėklai abiejose pusėse viduje, spinta), toliau uodegos viduryje tarp baltų šoninių sijų; gale – betoninių plokščių atsvarų blokas viduryje (viršus ~1,1 m virš tako, viena plokštė raudona), už jo kėlimo gervė (būgnas skersai, reduktorius ir variklis į šoną) ir raudonos spintos (rezistorių su žaliuzėmis, valdymo) galiniame kampe.
- Modelis: tako lygis DK = JZ; sekcijos 14 viduje takas ±0,6 m su turėklais ±0,65; uodegoje takas tarp sijų (TW 1,05), turėklai ant šonų iki galo; tempikliai – už turėklų; atsvarai 5 plokštės 1,4 × 0,4 m (vidurinė – mėlyna, Terex raudona), gervė ir spintos (mėlynos) gale (rūšis 4).

## 2026-12-14 – planšetė (uodega tvirtinama sekcijos 14 gale)
- Vartotojo žymė: uodegos (atsvarų strėlės) sijos prasideda sekcijos 14 kvadratinės pusės gale (S14Y0 ≈ −4,8 m), ne prie galvos; šoniniai takai su turėklais palei sekciją 14 lieka.

## 2026-12-14 – planšetė (uodega pakelta – šalia sekcijos 14)
- Vartotojas: uodega per žemai. Nuotraukoje balta uodegos sija – šalia raudonos sekcijos 14 apatinės juostos. TZ = JZ − 0,3, TW 1,12 (už sekcijos 14 juostų); takai abiejose pusėse (nuo ±0,95 m), po sekcija 14 – be viršutinių skersinių ir grindų, už jos – visu pločiu; turėklai ±1,45. `Model.tailZ` 3,0.

## 2026-12-14 – planšetė (turėklai tempiklių viduje; 2 pakabinamos aikštelės; be kabinos galinio lango)
- Vartotojas (nuotrauka iš uodegos): uodegos turėklai – vidinėje tempiklių pusėje (TRL 1,3 m; tempikliai iki ±1,75 m tako krašte); lentos perkeltos ant turėklų.
- Kabinos išorinio šono galinis viršutinis langas pašalintas (tokio nėra).
- Montažinės aikštelės: dvi, priešingose bokšto pusėse (x−, x+), pakabintos – be atramų iš apačios, su pakabomis prie stiebo viršaus; turėklai iš trijų pusių.

## 2026-12-14 – planšetė (uodegos takas – ne sekcijos 14 viduje)
- Vartotojas: uodegos aptarnavimo aikštelė ir turėklai atsidūrė sekcijos 14 viduje. Uodega (Counterjib C5 12,0 × 2,11 × 0,71 m) nuleista: viršus (takas) – sekcijos 14 apačios lygyje (TZ = JZ − 0,71, TW 0,95); turėklai ±1,55 m – šalia dėžės. `Model.tailZ` 2,6.

## 2026-12-14 – planšetė (sekcija 14 per galvą; + sekcija 15)
- Vartotojo nuotrauka (mėlyna linija – kaip montuojama): galva – stačiakampis rėmas, stovai tiesiai iki viršutinių juostų; sekcija 14 guli ant galvos: kvadratinė pusė virš uodegos (nuo y = −4,78 iki galvos priekio +1,2), viršutinės juostos susieina tuoj už galvos (strėlės pusėje), toliau trikampis. Senoji uodegos trikampė santvara pašalinta, tempikliai – nuo sekcijos 14 galo.
- 45 m: 14 + 15 + 4 + 5 + 6 + 7 + galas (išorinė dalis 40 m – 4 5 6 T, 45 m – + 7; vidinė – 14 + 15). `Model.jib0` 50,89. Ištaisyta: sekcija 14 buvo be JZ poslinkio.

## 2026-12-14 – planšetė (sekcija Nr. 14: kvadratas prie galvos → trikampis)
- Vartotojo brėžinys (ranka pažymėta): sekcija 14 prie galvos – stačiakampis pjūvis (4 juostos), per vidurį viršutinės juostos susieina į vieną (trikampis viršaus plokštumoje), toliau trikampis iki sekcijos 4. `sec14()` generatoriuje; kvadratinėje dalyje – kryžminės įstrižainės ir vidurinis išilginis.

## 2026-12-14 – planšetė (strėlė iš Arcomet CTT 331-16 dalių: 45 m = 14 + 4 + 5 + 6 + 7 + galas)
- Vartotojo PDF „PJ_Arcomet_CTT331_16-17496“ (dalių sąrašas, coliai → m): Jib Section No. 14 – 11,96 × 1,93 × 2,49 m (7,7 t); 15 – 10,21 × 1,88 × 2,51; 4 – 5,38 × 2,54; 5 – 10,29 × 2,54; 6 – 10,29 × 2,18; 7 – 5,28 × 2,18; 8–13 – ~5,1–5,26 × 1,85; Jib Tip – 2,26 × 2,18 × 1,47. Surinkimai: 40 m = 4 5 6 T, 45 m = + 7, … 75 m = + 8…13 (kiekviena +5 m). Counterjib C5 – 12,0 × 2,11 × 0,71 m; atsvarai E1 1,22 × 2,72 × 4,42 m (4,2 t), C1 – 2,64 m aukščio; kėlimo blokas 0,61 × 1,19 × 2,01; karutis 2,44 × 2,16 × 1,17.
- Modelis: 45 m strėlė – sekcijos 14 (mėlyna), 4, 5, 6, 7 (baltos) + galas; viršutinė juosta pagal sekcijos aukštį (2,32 → 2,37 → 2,01 m, perėjimas pirmame skyde), apatinės lygios; sandūrų rėmai storesni; skydai ~2,6 m. Galvos viršus = sekcijos 14 viršus (APX 5,27). `Model`: jib0 46,66, jibZ 4,05, apexH 5,27.

## 2026-12-14 – planšetė (be kupros: horizontali santvara per galvą)
- Vartotojas (BC cranes nuotrauka, ekrano kopija): modelis darė „kuprą“ – realiai viršutinė juosta horizontali per visą galvą, virš kabinos – horizontalus rėmas. APX = JZ + JH (strėlės šaknis ir uodegos santvara – tame pačiame aukštyje, uodegos santvara horizontali, toliau tempikliai). `Model.apexH` 4,65.

## 2026-12-14 – planšetė (CTT 331 strėlė pagal Terex duomenų lapą; kabinos vidurinis rėmas)
- Vartotojas: „susipainiojom“ su strėle – ištirti CTT 331 strėlės formą. Terex CTT 331-16 HD23 duomenų lapas (Lewis Tower Cranes PDF; tekstas – savas šriftas, tad ištrauktos įdėtos nuotraukos be įrankių): oficiali krano nuotrauka – trikampis pjūvis (2 apatinės juostos, 1 viršutinė), **stovai kiekviename mazge, šonų įstrižainės visos viena kryptimi (N)**, ne V; sekcija ~1,87 × 1,86 m (paieškos santrauka), mazgai ~2,5 m. Raudona šaknis kyla į galvos viršūnę; uodegos raudona santvara nuo viršūnės krenta žemyn, toliau raudonas tempiklis iki uodegos galo.
- Modelis: JW 0,85, JH 1,70, mazgai 2,5 / 5 m, šonų įstrižainės T(k) → apačia(k+1); uodegos santvara krenta iki tako + 0,8 m; tempikliai mėlyni (Terex raudona). `Model`: jibZ 3,8, apexH 5,55.
- Kabina (vartotojo nuotrauka iš vidaus – planšetė ant skersinio): horizontalus rėmas per stiklų vidurį (~1,0 m nuo grindų, 16 cm) – priekyje ir abiejuose šonuose.

## 2026-12-14 – planšetė (kranai nebedingsta priartinus; kabina pagal nuotraukas)
- Vartotojas: priartinus krano dalys „išnyksta paeiliui“. Priežastis: kranų projekcija naudojo GL artimąją ribą (near = 30 % kameros aukščio virš žemės) – prie 40 m krano viršaus kamera priartėja daug labiau nei prie žemės, tad kabina / strėlė patekdavo už ribos; trikampis su bent viena viršūne už ribos būdavo išmetamas visas; be to, kai bokšto pagrindas atsidurdavo už kameros ar toli už ekrano – slėptas visas kranas.
- Dabar: kranams atskira riba 0,3 m (`craneNear`, `eyeToScreen(..., near)`), `Crane3D.project(clipW)` – trikampiai apkerpami ties riba (Sutherland–Hodgman, 1→2 trikampiai); kranas slepiamas tik kai visi 6 kraštiniai taškai (pagrindas, viršūnė, strėlės ir uodegos galai ore ir ant žemės) už to paties ekrano krašto; pagrindas nematomas – detalus modelis. PlanView – tas pats apkirpimas.
- Kabina pagal Terex / Comedil nuotraukas: priekis su dviem stiklais ir rėmo skersiniu, nuožulnus viršutinis priekio kampas – stoglangis su grotelėmis, grindų langas, didelis išorinis šoninis + viršutinis galinis, vidinis šoninis, durys su langu gale, elektros spinta, kondicionierius ant tako. Sienos – nepersidengiantys langeliai (anksčiau stiklai ant ištisinės sienos dailininko algoritme persidengdavo).

## 2026-12-14 – planšetė (CTT-331; strėlė su stovais; uodega ir atsvarai kaip tikri)
- Vartotojas: kranas – CTT 331, ne „CTT-332“ (brėžinio klaida) – modelio pavadinimas pakeistas (indeksas tas pats, išsaugoti kranai nesikeičia).
- Strėlė: kiekviename mazge rėmas (apatinis skersinis + du stovai iki viršutinės juostos), šonų įstrižainės pakaitomis (V), apačios – zigzagu; šaknies sekcija (iki 7,2 m) – viršutinė juosta kyla į galvos viršūnę (+5,6 m nuo Ho); galo atrama.
- Uodega pagal nuotraukas (Comedil / Terex CTT): dvi baltos šoninės santvaros (0,8 m, stovai + įstrižainės), skersiniai, grotelių takas 3,2 m su turėklais abiejose pusėse, lenta ant turėklų; nuo galvos viršūnės – mėlyna viršutinė santvara iki −7,1 m ir du tempikliai iki uodegos galo. Galas (rūšis 4 – kartu su atsvarais): aikštelė su turėklais, kėlimo gervė (būgnas, variklis), elektros spinta, žalia lenta; atsvarai – 6 betono plokštės (2,3 × 3,6 m, paketas 2,2 m), kabo nuo tako žemyn, pakabos sijos.
- `Model`: tailZ 3,35, apexH 5,6. Trikampių 7 992 / 4 316 (tolimas – stiebas 4,5 m segmentais, atsvarai vienu bloku).

## 2026-12-14 – planšetė (Terex CTT 331-16 modelis pagal nuotraukas; Ho – iki sukimosi pradžios)
- Vartotojas (nuotraukos, mėlyna linija): krano aukštis projekte (Ho) – nuo pagrindo (0, kur kranas stovi) iki sukimosi pradžios (atraminio žiedo); kas virš – darbinė, besisukanti dalis. Dabar `slew = c.h` (buvo `c.h − cab0`); kortelėje „Krano aukštis Ho“ + „kabinos grindys ≈ Ho + 0,7 m“. Numatyta CTT-332 39,45, CTT-181 32,9 (brėžinio Ho), Bėginis 14,5. Planšetės kranų aukščiai (39,1 / 21,1 / 32,9) jau buvo Ho – nekeista.
- `flat_top_gen.py` perdarytas: stiebas HD23 2,28 m (juodas, 1,8 m segmentai, pagrindo atramos) iki Ho − 0,9; nesisukanti viršaus dalis (nauja rūšis 6, z metrais nuo Ho): jungė, piramidinis atraminio žiedo pagrindas, guolio apačia; **montažinės aikštelės** aplink stiebo viršų (grotelių grindys, atramos, turėklai 1,1 m) – nesisuka. Sukasi: guolio viršus, žiedas, platforma, žema „Flat Top“ galva, kabina (grindys +0,7, langai, konsolė, takas prie durų su turėklais), strėlė (apatinės juostos +2,95, aukštis 1,75), uodega su santvara, takais abiejose pusėse ir turėklais, gervė, spinta, atsvarai. 6 036 / 3 408 trik. `Model.mastTop` = 0,9.
- Peržiūra kompiuteryje (scratchpad ft/prev.py – perspektyva, dailininko algoritmas) – atitinka Terex vaizdą.

## 2026-12-14 – planšetė (kabina dešinėje – numatyta)
- Vartotojas: strėlė į E – kabina dešinėje bokšto pusėje (pietuose). Numatyta `cabR = true` visiems kranams (ir senai išsaugotiems be `cab_r`); varnelę nuėmus – kairėje.

## 2026-12-14 – planšetė (kabina kitoje strėlės pusėje)
- Krano kortelėje „Kabina dešinėje (žiūrint išilgai strėlės)“ – kiekvienam kranui atskirai (CTT-332, CTT-181); besisukanti dalis atspindima per strėlės ašį, saugoma `cab_r`.

## 2026-12-14 – planšetė (žymeklis kabinoje, platesni žemėlapiai 3D)
- Žinomas aukštis žymekliui perduodamas per PgdOverlay.meAgl (atnaujinamas kas fiksą; renderis sharePanel nemato).
- Žemėlapio plytelės plačiau: po smulkiu lygiu z−2 (r 2) ir z−4 (r 2) nepermatomiems sluoksniams – pavertus į 3D tolumoje nebėra juodų lopų; atminties talpa 90 → 150 plytelių.
- Žymeklis ir tikslumo ratas piešiami įvesto „žinomo aukščio virš žemės“ lygyje (kabina ~41 m); nuo jo balta linija iki žemės ir taškelis žemėje (kai aukštis ≥ 2 m).

## 2026-12-14 – planšetė (etalono paklaidos tik nuo dabartinio etalono)
- Žurnalas prie pastato (06:55): ataskaita rodė „Horizontali paklaida 2500 m“ – sukaupta nuo senos žinomos vietos (namai), nors dabar neįvesta. Pakeitus / išvalius žinomą vietą ar aukštį suvestinė nunulinama; eilutės rodomos tik kai etalonas įvestas.
- Pats matavimas: lustas šokinėjo tarp dviejų vietų ~10 m (R–V), Vault sekė; RTK float 16 m į šalį (atspindžiai 12 m > 10 m – FIX neleidžiamas); rytinė pusė (30–120°) užstota pastato.

## 2026-12-13 – planšetė (ašigaliai be skylių)
- Gaublio plytelių kraštinės eilės (y = 0 ir y = 2^z−1) ištempiamos iki ±90° – ašigaliuose nebėra skylės (Web Mercator baigiasi ±85,05°).

## 2026-12-13 – planšetė (🔍 smeigtukas)
- Pasirinkus paieškos rezultatą – raudonas smeigtukas su pavadinimu toje vietoje (SearchPin, piešia PlanOverlayView, matomas iki ~100 km); 🔍 lange „Pašalinti 📍“.

## 2026-12-13 – planšetė (paieška: gatvė → g.)
- 🔍 užklausoje „gatvė/prospektas/alėja/plentas/skersgatvis“ keičiami į OSM santrumpas (g./pr./al./pl./skg.) – „čiobiškio gatvė 36“ nieko nerasdavo; neradus su namo numeriu – ieškoma be jo (pranešama). Namo Nr. 36 nei OSM, nei Esri neturi – rodoma gatvė.

## 2026-12-13 – planšetė (NTRIP banga su 🛰)
- NTRIP pataisų banga ir užrašas nerodomi, kai palydovai (🛰) išjungti; po paskutinės pataisų žinutės rodoma 4 s (buvo 10 s).

## 2026-12-13 – planšetė (🔍 vietos paieška)
- Kairėje 🔍: pavadinimas / adresas → OpenStreetMap Nominatim (format=jsonv2, limit 10, lt/en), keli rezultatai – sąrašas, vienas – iškart; nuskrendama (renderer.flyToLL, pakilimas pagal kampinį atstumą nuo vaizdo centro). Paskutinė užklausa įsimenama.

## 2026-12-13 – planšetė (Sentinel-2 pašalintas)
- Sentinel-2 pasirinkimas pašalintas iš 🗺 (GlobeTiles.enabled = false, talpykla tiles/s2_2016 ištrinama paleidžiant); gaublio plytelės – tik Esri. Autorystės eilutė – tik iš tikrai rodomų šaltinių.

## 2026-12-13 – planšetė (📁 išsaugoti žemėlapiai)
- 🗺 apačioje „📁 Išsaugoti žemėlapiai (veikia be interneto)“: kiekvieno šaltinio talpyklos dydis ir plytelių skaičius (skaičiuojama fone), bakstelėjus – išvalyti (su patvirtinimu).

## 2026-12-13 – planšetė (gaublio plytelės be mirgėjimo)
- Hibride stambesni lygiai (fonas z−3 ir naujas tarpinis z−1) – nuotrauka be užrašų (GlobeTiles.Key.plain), užrašai tik tiksliame lygyje; lygis su histereze (nešokinėja ties riba); GL plytelių iki 300.

## 2026-12-13 – planšetė (Esri iki viso pasaulio vaizdo)
- Esri (ir hibridas) gaublyje rodomas visais aukščiais: tolimame vaizde (z ≤ 5) – stambiausias lygis r=4 aplink žiūros tašką, plytelės pakeltos virš rutulio (1,5 × stygos įlinkis) ir užpakalinės pusės trikampiai atmetami (GL_CULL_FACE; gylio testas netiko – prakišdavo kalnų reljefas). Esri lygis +1 (ryškiau, užrašai neišdidinti), smulkus lygis r=4, GL plytelių iki 240. Sentinel-2 – kaip anksčiau, iki ~400 km.

## 2026-12-13 – planšetė (Esri hibridas)
- 🗺 „Esri hibridas – sienos, vietovių ir gatvių pavadinimai“: arti (< 10 km) – permatomi Reference/World_Transportation ir World_Boundaries_and_Places sluoksniai virš Esri; gaublyje (iki ~400 km) jie sujungiami su nuotrauka atsisiunčiant (files/tiles/esri_hyb).
- Permatomiems sluoksniams (Esri hibridas, teritorijų planavimas) stambesnis z−2 lygis nebepiešiamas – užrašai buvo dvigubi ir išdidinti.

## 2026-12-13 – planšetė (Esri visam gaubliui)
- Įjungus 🗺 „Esri palydovinis“, gaublio plytelės (iki ~400 km aukščio, z3–14) imamos iš Esri World Imagery vietoj Sentinel-2 (files/tiles/esri); žemiau 10 km – kaip anksčiau plokščias Esri sluoksnis iki z19.

## 2026-12-13 – planšetė (◎ įjungia palydovus)
- ◎: jei 🛰 išjungti – įjungiami; jei Vault vietos dar nėra – „Laukiama vietos…“, kas 1 s tikrinama (iki 3 min) ir nuskrendama, kai vieta atsiranda (buvo pilkas tuščias vaizdas).

## 2026-12-13 – planšetė (👁 slepiamas žemėlapyje)
- Žemėlapio lygyje (< 10 km) slepiamas ir 🌍/👁 (laisvos gaublio apžvalgos) mygtukas.

## 2026-12-13 – planšetė (Esri be „Map data not yet available“)
- Esri plytelės su ?blankTile=false – kur smulkaus lygio nėra, serveris grąžina 404, o rodomas stambesnis lygis (buvo pilkos „Map data not yet available“). Talpykla files/esri_img2.

## 2026-12-13 – planšetė (Esri World Imagery)
- 🗺: „Esri palydovinis / aerofoto (visas pasaulis)“ – World_Imagery MapServer/tile/z/y/x iki z19, kaupiama files/esri_img; piešiama apačioje (po OSM, ORT10LT, Vilniaus ortofoto). Atsarginis, kol geoportal.lt grąžina 522.

## 2026-12-13 – planšetė (🗺 kortelė visada matoma)
- DraggableCard atidarant grąžinama visa į ekraną (padalytame ekrane buvo beveik už krašto).
- Patikrinta planšetėje: OSM rodomas; ORT10LT – geoportal.lt ir iš planšetės grąžina HTTP 522 (serveris nepasiekiamas), sluoksnis paliktas.

## 2026-12-13 – planšetė (ORT10LT visa Lietuva)
- 🗺: „ORT10LT ortofoto – visa Lietuva (NŽT)“ – geoportal.lt nzt_ort10lt_recent_wm_public MapServer/tile/z/y/x (Web Mercator), kaupiama files/ort10lt; klaida rodoma prie žymimojo langelio.
- Iš CI/serverio geoportal.lt grąžina 522 (tikėtina – užsienio IP blokuojami); tikrinama planšetėje.

## 2026-12-13 – planšetė (OpenStreetMap žemėlapis)
- 🗺 „Žemėlapiai“: naujas „OpenStreetMap – keliai, gatvės, namai (visas pasaulis)“ (tile.openstreetmap.org, z12–19, giliau tempiama; kaupiama files/osm_tiles; © OSM bendraautoriai).
- Piešiama po Vilniaus ortofoto ir teritorijų planavimu; rodoma žemėlapio lygyje (< 10 km).

## DATA – įrenginys` ir trumpi punktai (kas pakeista, kas sužinota, kas liko).


## 2026-12-12 – planšetė (NLO: „Efemeridės (gr. ἐφημερίς)“ viršuje)

- „Žinutės gyvai“ → „Efemeridės (gr. ἐφημερίς)“, perkelta į NLO antraštės eilutę (tarp „Ką siųsti AI?“ ir ✕); tuščia eilutė (recRow) pašalinta.

## 2026-12-12 – planšetė („Objektai“ – žemėlapyje, „Projektai“ – kūrimas)

- Vartotojas: „Objektai“ – jau pririšti (po kalibravimo) statybos objektai, atidaromi žemėlapyje; „Plano nuotrauka“ → „Projektai“. `ObjectStore.Obj.anchored` (iš meta photoplan anchored). „Objektai“: tik pririšti; pasirinkus – plano nuotrauka žemėlapyje, NLO suskleidžiamas, nuskrendama (`travelToPlan`). „Projektai“: visi (nepririšti pažymėti), pasirinkus – plano peržiūra; „+ Naujas projektas“ (pavadinimas, tada failas); ilgai – pervadinti / ištrinti.

## 2026-12-12 – planšetė (NLO „Objektai“ – objektai pagal pavadinimus)

- `ObjectStore`: files/objects/<id>/plan.png + meta.json (pavadinimas, photoplan prefs, kranų sąrašas); aktyvus objektas (prefs objects `active`); prieš perjungiant / kuriant – dabartinis įrašomas; peržiūros uždarymas ir įkėlimas – irgi įrašo. Pirmą kartą esama plano nuotrauka tampa objektu (failo vardas).
- NLO „Plano peržiūra“ → „Objektai“: sąrašas (● aktyvus), pasirinkus – atidaromas (pririštas – rodomas žemėlapyje ir nuskrendama), ilgai – pervadinti / ištrinti, „+ Naujas objektas“. „Plano nuotrauka“: be objekto – pirma pavadinimas, tada failas. Peržiūroje 📂 – „Naujas objektas“. Naujas objektas – be kranų; ankstesnio nuotrauka žemėlapyje paslepiama.

## 2026-12-12 – planšetė (NLO: be „Naudoti žinomą vietą“, 2D ir 🛠)

- „Naudoti žinomą vietą (±) programos padėtyje“ – varnelė pašalinta, `KnownPos.use` visada false (žinomos koordinatės lieka etalonu paklaidoms / ataskaitai; krano režimo kelias per Crane.sppActive nepaliestas).
- „2D“ ir 🛠 mygtukai pašalinti su funkcijomis: `openPlanView` (plokščia PGD peržiūra), `showPgdCal` ir `pickCalCoords` (PGD kalibravimas taškais – jau išsaugotas kalibravimas lieka, PgdCal taikomas įkeliant). Kranų meniu – per 🏗 plano nuotraukos peržiūroje; „Plano peržiūra“ (3D) lieka.

## 2026-12-12 – planšetė (įrašas tik paspaudus; trukmė sekundėmis)

- Paleidus programą įrašas nebepradedamas (`recordEnded = true` iš pradžių; palydovų varnelės nebeįjungia įrašo). „Pradėti įrašą“ – naujas įrašas; laukas šalia (s, keičiamas, išsaugomas raw_secs, numatyta 300) įrašant rodo likusias sekundes; išsekus – įrašas baigiamas ir kuriamas ZIP; „Baigti įrašą“ – tas pats anksčiau. Varnelė „Rinkti GNSS matavimus…“ pašalinta (CSV į ZIP visada).

## 2026-12-12 – planšetė (įrašas: „Pradėti / Baigti įrašą“, be dalinimosi mygtuko)

- Vartotojo kopija: tiksėjo NLO laukas „300 s“ – dalinimosi mygtuko atgalinis skaičiavimas (ne pranešimas). Dalinimosi mygtukas pašalintas; „Tęsti įrašą“ → „Pradėti įrašą“; sekundžių laukas – tik rodymas, kiek trunka įrašas (`recTick`), „Baigti“ – sustoja. ZIP CSV įtraukia tik pažymėjus „Rinkti GNSS matavimus…“.

## 2026-12-12 – planšetė (po „Baigti įrašą“ laikmatis nebetiksi)

- Vartotojas: sukūrus ZIP įrašo sekundės toliau tiksi. NavRecordService po ACTION_END (stopForeground) dar gaudavo matavimų ir `notifyCount()` vėl paskelbdavo pranešimą su chronometru – nebe priekinio plano, todėl likdavo. Dabar `ending` – pranešimas nebeatnaujinamas, onDestroy – `cancel(NOTIF_ID)`.

## 2026-12-12 – planšetė („Pasirinkti SP3 aplanką“ pašalintas)

- Planšetėje SAF aplankas niekada nepasirinktas (prefs sp3_source nėra), SP3 – files/sp3_aiub/COD0OPSULT.SP3 (atsisiųstas automatiškai). NLO mygtukas pašalintas, eksportui nebesiūlomas aplanko parinkiklis; paieška Download ir programos aplanke lieka.

## 2026-12-12 – planšetė (NLO sutvarkytas: „Baigti įrašą“ su ZIP eiga, be tamsaus PGD, žemėlapiai – tik 🗺)

- Iš NLO pašalinta: permatomumo šliaužiklis (NLO nepermatomas), Sentinel-2 / ortofoto / teritorijų planavimo jungikliai ir „Planas žemėlapyje“ (liko 🗺 meniu), „Kryptis (šiaurės tikslumas)“ mygtukas (jo tekstas – ataskaitoje „=== KRYPTIS (ŠIAURĖS TIKSLUMAS) ===“).
- „PGD planas tamsus“ – kodas pašalintas visai (PgdOverlay.dark, darkFilter, tamsūs dažai PlanOverlayView / PlanView, GL sąlyga).
- 🗺: žemėlapiai – žymimieji (keli vienu metu): Sentinel-2, Vilniaus ortofoto, teritorijų planavimas; sluoksniai; statybos planas – vienas (PGD / nuotrauka / nerodyti).
- „Baigti įrašą“ – permatomumo šliaužiklio vietoje (per visą plotį). Paspaudus įrašant: įrašas baigiamas ir iškart kuriamas ZIP su CSV (`zipNow`, kaip dalinimasis su „raw“); mygtukas pildosi žalia juosta pagal įrašomą failą („ZIP 45 % – gnss_raw.csv“; `SessionZip.create` progress). „Tęsti įrašą“ – be ZIP.

## 2026-12-12 – planšetė (mygtukai pagal vaizdą: gaublys / žemėlapis)

- Žemėlapio lygis = laisvas gaublys ir centro aukštis < 10 km (`mapLevel()`, tikrinama kas 0,4 s). Jame paslepiami gaublio mygtukai: 🚀, ▶ su greičiu (×1), 📍 (tariama vieta / „teleportas“), ⊖ (horizonto pririšimas); rodomi žemėlapio: 🗺 ir ⌖ (kai kampamatis paslėptas). V (palydovų informacija) ir 🛸 NLO – visada.

## 2026-12-12 – planšetė (🗺 „Žemėlapiai“ – visi žemėlapiai ir sluoksniai vienoje vietoje)

- Kairėje kolonoje (po 🛸 / ⌖) ženkliukas 🗺: pagrindas (vienas) – Sentinel-2 / Vilniaus ortofoto + Sentinel-2 / be palydovinio vaizdo; sluoksniai – teritorijų planavimas, pastatų kontūrai (OSM, naujas jungiklis `OsmBuildings.outlines`, prefs sky_cal `osm_outline`), kranų 3D modeliai, koordinačių tinklelis; statybos planas – AlpineQuest PGD / plano nuotrauka / nerodyti. Perjungiami tie patys NLO jungikliai (nustatymai vieni).

## 2026-12-12 – planšetė (NLO „Planas žemėlapyje“: PGD / nuotrauka / nerodyti)

- Vartotojas: kartu rodoma ir sena AlpineQuest PGD – kaip ją išjungti. Planšetės prefs: src = photo (vienas sluoksnis). Pridėtas aiškus pasirinkimas NLO (po „PGD failas“): „AlpineQuest PGD brėžinys“ / „Plano nuotrauka (pririšta 📍)“ / „Nerodyti“ (`PgdOverlay.setHidden`, prefs pgd `hidden`, atkuriama paleidus; naujai įkeltas PGD – rodomas).

## 2026-12-12 – planšetė (pririšta plano nuotrauka – žemėlapyje)

- Vartotojas: po 📍 persikėlė tik kranai, be brėžinio. Dabar pririšus nuotrauka įkeliama į PGD sluoksnį (`PgdOverlay.loadPhoto`: kampai – `PhotoPlan.cornersLL()`, GL tekstūrai ≤ 2048 px, 2D peržiūrai – pilnas vaizdas); `isPhoto`, prefs pgd `src` = photo / pgd (paleidus atkuriama). Keičiant mastelį / pririšimą kampai atnaujinami, ištiesinus – vaizdas. PGD failas diske lieka: NLO „Plano nuotrauka“ ilgai – perjungti PGD ↔ nuotrauka.
- Pastaba: vienu metu žemėlapyje – vienas planas (PGD arba nuotrauka).

## 2026-12-12 – planšetė (📍 plano nuotraukos pririšimas prie 1–2 kranų koordinačių)

- `PhotoPlan.rot` (plano viršaus azimutas) – uv ↔ lat/lon su pasukimu; `anchorOne` (kranas plane ↔ tikros koordinatės – tik poslinkis), `anchorTwo` (du kranai – pasukimas + poslinkis, grąžina tikro / plano atstumų santykį); ant plano esantys kranai lieka plano vietose, jų strėlių ir bokštų kryptys sukamos kartu su planu.
- Mygtukas 📍 „Vieta (koordinatės)“: kranas → koordinatės (ranka „lat, lon“, dabartinė Vault vieta, paskutinis geltonas taškas) → antras kranas (nebūtina). Su dviem – pasukimas, atstumų palyginimas ir mastelio skirtumas %, „Pataisyti mastelį pagal tikrą atstumą“. Būsenos eilutėje – „pririšta prie N kr.“ arba „koordinatės tariamos (📍)“.

## 2026-12-12 – planšetė (strėlės kryptis po sukimo kryžiuku išlieka)

- Vartotojas: pasukus strėlę kryžiuku ir paspaudus „Gerai“ – kryptis neišlieka. `apply()` uždarant įrašydavo c.az iš lauko „Strėlės kryptis“, kuris sukant nebuvo atnaujinamas. Dabar sukant laukas atnaujinamas kartu.

## 2026-12-12 – planšetė (susidūrimai: poros vietinė sistema)

- Vartotojo kopija: strėlės raudonos be avarijos. Planšetės prefs: kranai 2 ir 3 plano nuotraukoje (tariama vieta lat −20,7 – įkėlimo metu gaublio kryželis), kranas 1 – Vilniuje. `findHits` visų kranų E/N skaičiavo pagal pirmojo krano platumą (cos 54,7° vietoj cos 20,7°) – 59,6 m tarp 2 ir 3 virto 36,8 m, strėlės „kirtosi“ (tikras mažiausias tarpas ~16 m).
- Dabar kiekviena pora – savo vietinėje sistemoje (vidutinė poros platuma); toliau nei ~1 km – nelyginama. Plano nuotraukos tariama vieta – pirmiausia Vault vieta, tik tada kryželis.

## 2026-12-12 – planšetė (mėlynos strėlės sekcijos; susidūrimai tik susilietus)

- Vartotojas: strėlės „savaime raudonos“ (oranžinės modelio sekcijos) – painiojasi su avarija; kranai nesusitrenkė, o strėlės paraudo. Flat Top generatoriuje ORANGE → mėlyna (0,16; 0,40; 0,85), crane_ft.bin perkurtas.
- Susidūrimų spinduliai pagal tikrus matmenis (buvo 1,7 m strėlei / uodegai): strėlė 0,85, uodega 0,95, viršūnė 0,9, lynas 0,05, kablys 0,5 m; nauja 7-oji atkarpa – atsvarai (kabo 2,7 m žemyn uodegos gale, r 1,1, žymima kaip uodega). `PART` – atkarpos → dalies bitas.

## 2026-12-12 – planšetė (▣ pločio tolerancija pagal plano raišką)

- Vartotojas: „Bokšto kampai“ rašo 37 cm neatitinka. Nuotraukoje 1 taškas ~ 10 cm, bokšto kvadratas ~20 taškų – ±2 taškai kampui = ±0,3 m. Riba dabar max(10 cm, 3 × m/px); pranešime aiškiau: vieta ir pasukimas jau pritaikyti, plotį palikti įrašytą, jei brėžinyje sužymėtas.

## 2026-12-12 – planšetė (plano nuotraukos mygtukai su užrašais)

- Vartotojas: du panašūs „kampų“ ženkliukai (⛶ ir ▣) – neaišku, kuris kas. Po kiekvienu apatiniu mygtuku – užrašas; tvarka pagal darbo eigą: Ištiesinti planą, Mastelis (apskritimas), Mastelis (atstumas), Bokšto kampai, Kranai, Kitas planas, PDF mastelis.

## 2026-12-12 – planšetė (▣ bokštas pagal du įstrižus kampus; ⛶ apsauga ir atšaukimas)

- Vartotojas bokšto kampų kalibracijai panaudojo ⛶ – nuotrauka ištiesinta / apkirpta iki bokšto kvadrato, mastelis išsitrynė, kranas milžiniškas. Originalas buvo perrašytas.
- ▣ (A dalis, plano nuotraukoje): du įstrižai priešingi bokšto kampai → artimiausias kranas (≤ 20 m; nėra – pasiūloma pastatyti naują) į įstrižainės vidurį, `C.trot` = (įstrižainės azimutas − 45°) mod 90 (plano viršus – šiaurė), plotis = įstrižainė / √2; skiriasi > 10 cm nuo krano pločio – klausiama, kurį naudoti. `trot` suka stiebą (ir bėginio važiuoklę kartu su bėgių kryptimi), išsaugomas.
- ⛶: jei pažymėtas plotas < 30 % nuotraukos – klausiama patvirtinimo; prieš ištiesinant saugoma photoplan_prev.png (+ dydis, mastelis); ⛶ ilgai – atšaukti.

## 2026-12-12 – planšetė (apskritimo mastelis: mažiausi kvadratai, peržiūra, ✓)

- Vartotojo kopija: po ◯ mastelis 9,9 → 1,8 cm/px, kranas „apskritimo centre“ atsidūrė toli už plano – 3 taškai buvo arti (mažas lankas), apskritimas per juos labai jautrus.
- Dabar ◯: taškų galima žymėti kiek nori, apskritimas – mažiausių kvadratų (Kasa, `PhotoPlan.circleLs`), su lanko aprėptimi; geltonas punktyrinis apskritimas piešiamas ant plano (`PlanView.circle`) po kiekvieno taško; < 90° – įspėjimas; patvirtinama ✓ (virš ＋).

## 2026-12-12 – planšetė (strėlė = kablio siekis Lstr)

- Vartotojo kopija: strėlė 60 m, karutis sustojo ties 58,5 m (riba buvo strėlė − 1,5 m) – nepasiekė brėžinio R60000. Dabar „Strėlės siekis (Lstr)“ = didžiausias kablio siekis: karutis važiuoja iki c.jib, strėlės konstrukcija ištempiama iki c.jib + 1,0 m (`JIB_TIP`, `kjOf`), susidūrimų strėlė – iki c.jib + 1 m.

## 2026-12-12 – planšetė (plano mastelis: apskritimas, du taškai, PDF 1:N)

- Vartotojas: vienam kranui du apskritimai – strėlės siekis ir pavojinga krovinio kritimo zona (DVP: 45/52, 40/47 m – +7 m). Mastelis – pagal vidinį (strėlės siekio); bokšto aukštis iš viršaus neišmatuojamas.
- ◯: kai mastelis jau yra – rodomas pažymėto apskritimo spindulys metrais (patikra / atpažinimas, kuris apskritimas), mastelį galima perrašyti.
- ⟷ (mode 3): du taškai + atstumas m (krano ašis – strėlės galas, mastelio liniuotė, matmuo).
- 1:N (tik PDF): `PhotoPlan.paperMmPx` (PDF taškas 1/72 colio, atvaizduota 4096 px) – mpp = paperMmPx × N / 1000; po ištiesinimo nebetinka (NaN).

## 2026-12-12 – planšetė (plano nuotrauka / PDF – kranų erdvė be koordinačių)

- Sutarta debesų sesijoje „Pagrindinis_Kodas“ (vartotojo ekrano kopija): A – bokštas pagal du įstrižus kampus + „Bokšto pasukimas“; B – kranai pririšti prie brėžinio; C – plano erdvė iš nuotraukos / PDF. Vartotojas parodė C pavyzdį (nufotografuotas statybvietės planas su R40000 / R45000 apskritimais) – daroma pirma.
- `PhotoPlan` (PlanGeo): JPEG/PNG (EXIF pasukimas, ≤ 4096 px) arba PDF pirmas puslapis (PdfRenderer, 4096 px) → files/photoplan.png; tariamas ryšys su žemėlapiu: plano centras – įkėlimo metu žemėlapio kryželis, viršus – šiaurė, m/px – iš mastelio (kol nenustatyta – 2 cm).
- Ištiesinimas ⛶: 4 rėmelio kampai (kryželis + ＋), perspektyva → stačiakampis (Matrix.setPolyToPoly), kraštinių santykis iš vidutinių ilgių. Mastelis ◯: 3 taškai ant krano apskritimo → apskritimo centras ir spindulys px, įvedamas spindulys m → m/px; ant plano esantys kranai lieka plano vietoje; pasiūloma pastatyti kraną apskritimo centre (strėlė = spindulys).
- PlanView: `PlanGeo` (PgdGeo / PhotoPlan), `marks`, `centrePx()`. NLO – mygtukas „Plano nuotrauka“ (yra – atidaro, nėra – parinkti failą; 📂 viduje – kitas planas).
- Liko: A (du bokšto kampai, bokšto pasukimas, pagrindo kontūras, tikslinimas rodyklėmis), B (kranų pririšimas prie brėžinio), georeferencija 2–3 taškais.

## 2026-12-12 – planšetė (modeliai pagal brėžinį: CTT-332, CTT-181, Bėginis)

- Vartotojas: modelių pasirinkimas pagal brėžinio kranus (du tipai). Uodegos išmatuotos DVP (juodas atsvarų strėlės kontūras nuo bokšto ašies): CTT-332 ~19,9 m, CTT-181 ~15,2–15,6 m.
- `MODELS`: 0 „CTT-332“ (Flat Top tinklas; bokštas iki kabinos 39,0 ≈ Ho − 0,5; strėlė 45; uodega 19,9; bokšto plotis 1,76), 1 „Bėginis“, 2 „CTT-181“ (32,4; 45; 15,4; 1,90). `Model.defTw` – numatytas bokšto plotis (geometrijos plotis `mastW` 2,28 lieka); tinklas su tuo pačiu failu įkeliamas kartą. Kortelėje tvarka CTT-332, CTT-181, Bėginis (`MODEL_ORDER`). Buvę „Stacionarus“ kranai → CTT-332.

## 2026-12-12 – planšetė (DVP brėžinio mastelis ir bokštų plotis; geltonas modelis pašalintas)

- Vartotojo DVP „Visorių g. 27“ (2026-08-17, A3, 1 lapas, vektorinis): tekstas – CID glifai (kodas + 29 = ASCII); brėžinys perpieštas be įrankių (scratchpad dvp/rend.py). Mastelio užrašo nėra; iš 45 m apskritimo apie CTT-332 (spindulys 2087 vnt.) – 46,4 vnt./m, t. y. ~1:505 (≈ M 1:500 A3).
- Bokštų kvadratai (sužymėti brėžinyje): CTT-332 (Qmax 16 t, Lstr 45 m, Ho 39,45 m) – 1760 mm; abu CTT-181 (Lstr 45 m Ho 32,9 m ir Lstr 40 m Ho 21,1 m) – 1900 mm. Platesni kvadratai (4500, 6000, 5100) – pamatų / aptvėrimo.
- Geltonas (SketchUp) modelis pašalintas (vartotojas: ne toks bokštas): crane.bin ištrintas; modeliai: 0 „Stacionarus“ (Flat Top), 1 „Bėginis“; migracija `models_v2` (senas 0 ir 2 → 0).
- Kortelėje „Bokšto plotis“ (m, 2 skaitmenys; numatyta 2,28 / 2,99): stiebas ištempiamas skersai (bėginio – tik virš važiuoklės), susidūrimų bokšto spindulys = plotis / 2.

## 2026-12-12 – planšetė (savas „Flat Top“ krano modelis pagal Terex CTT 331-16 HD23)

- Vartotojas atsiuntė CTT 331-16 HD23 lankstinuką (PDF) ir nuotrauką, paklausė, ar galiu pats padaryti modelį. PDF tekstas ištrauktas be įrankių (zlib srautai): stiebo sekcija HD23 2,28 m, strėlė 32–75 m, sukimas 0,73 aps./min., kėlimas iki 72 m/min., karutis iki 95 m/min.
- `tools/crane_models/flat_top_gen.py` – procedūrinis modelis (CRN2): juodas grotelių stiebas 2,28 m (1,5 m segmentai), oranžinis sukimo mazgas, balta strėlė trikampio pjūvio (oranžinės sekcijos 0–12 ir 20–26 m kaip nuotraukoje), uodega su taku ir turėklais, gervė, betoniniai atsvarai uodegos gale, žalia lenta, kabina šone su langais, oranžinis karutis, du lynai, kablys. 5 028 / 2 100 trik. → assets/crane_ft.bin.
- `MODELS[2]` „Flat Top“: strėlė 50, uodega 17, kabina +0,5, kablys −6…−7,5, lyno viršus +1,55, karutis 25 m, numatytas bokštas 35 m. Kortelėje – trys modelio mygtukai (be užrašo „Modelis“, kad tilptų).

## 2026-12-12 – planšetė (2D plano peržiūroje – kranai ir pasvirimas)

- Vartotojas turėjo omenyje 2D plano peržiūrą (PlanView): ten sustatyti kranus, dviem pirštais paversti ir tikrinti veikimą / avarijas; kampe šalia 📐 – krano ženkliukas.
- PlanView: pasvirimas dviem pirštais (abu kartu aukštyn, iki 70°; atpažinimas kaip gaublyje) – planas kaip žemės plokštuma, perspektyva apie ekrano centrą (F = 1,4 × ilgesnė kraštinė); planas piešiamas 8 × 8 dalimis su apkirpimu (už kameros – dalijama iki 5 lygių). Žymės (padėtis, kalibravimo taškai, šiaurė) – per tą pačią projekciją.
- Kranai PlanView: `Crane3D.project(..., publish = false, tiltDepth = false)` – akies sistema iš plano (uvOf → ekranas, metrai pagal plano mastelį); Scr dabar turi ir bokštų vietas (`hl`) – ilgai palaikius bokštą – krano kortelė toje pačioje peržiūroje (`craneParent`). Kranai juda – perpiešiama kas kadrą.
- Ženkliukas 🏗 (apačioje kairėje šalia 📐): kranų meniu; kryželis – plano peržiūros centras (`planCentre`), įjungia „Kranų 3D modeliai“, jei išjungta.

## 2026-12-12 – planšetė (kryžiukai kaip krano pultas, NLO „Plano peržiūra“ + 🛠, kampamačio slėpimas)

- Modeliai: „Stacionarus“ ir „Bėginis“ (abu bokštiniai). Varnelė „Ant bėgių“ pašalinta – bėginis visada ant bėgių (`rail` iš modelio), stacionarus važiuoti negali (`moveRail` nieko nedaro). Bėgių kryptis – tik bėginiui.
- Abu kryžiukai visada: kairysis „Karutis / posūkis“ – ▲ karutis tolyn nuo kabinos, ▼ atgal, ◀ ▶ posūkis; dešinysis „Krovinys / važiavimas“ – ▲ kelti, ▼ nuleisti, ◀ ▶ važiuoti bėgiais.
- NLO: „Plano peržiūra (plokščiai)“ → eilutė „Plano peržiūra“ (3D – `travelToPlan`), „2D“ (plokščia peržiūra) ir 🛠 (kranų meniu: pridėti, sąrašas); po ja „Kranų 3D modeliai“ varnelė. Senas „Kranai 3D: sąrašas, pridėti“ mygtukas pašalintas iš panelės.
- Kampamatis (kryželis, N kampas, centro koordinatės): ilgai palaikius – susideda į mygtuką ⌖ po 🛸 (kairėje); bakstelėjus – vėl rodomas; ⌖ ilgai – kalibravimų sąrašas (anksčiau – ilgai palaikius kampamatį). Išsaugoma (`gauge_hidden`).

## 2026-12-12 – planšetė (krano modelio pasirinkimas: bokštinis / bėginis)

- Vartotojo bėginis kranas (3D Warehouse, 72 844 trik.) → assets/crane_rail.bin (scratchpad crane3d/simp_rail.py 0,14 m / LOD 0,4 m, vežimėliai ×3 grubiau; mkbin_rail.py): 11 924 / 6 511 trik. Ašis x 10,5 y 3,14, sukimosi lygis 14,5 m; strėlė 31,14, uodega 18,28, kabinos grindys +1,4, atsvarai iki −16,24, kablys −3,35…−2,3, lyno viršus +0,8, karutis 9,1 m. Važiuoklė iki 3,92 m neištempiama, stiebas virš – iki sukimosi aukščio. Žmogus ir bėgiai išmesti.
- Crane3D: `Model` (failas + matmenys), `MODELS` (0 bokštinis, 1 bėginis), `C.model` (išsaugoma). Visi konstantų naudojimai (strėlė, uodega, kabina, kablys, lynas, karutis, atsvarai, susidūrimų aukščiai) – iš modelio. Stiebas / važiuoklė ant bėgių pasukami bėgių kryptimi.
- Kortelėje „Modelis: Bokštinis | Bėginis“: pakeitus – naujo modelio numatytieji matmenys (bėginis 15,9 / 31,1 / 18,3 m), bėginis – iškart „Ant bėgių“.

## 2026-12-12 – planšetė (kranų valdymas kryžiukais: krovinys, karutis, bėgiai)

- Vartotojas: krovinio kėlimui – tik rodyklės; reikia karučio stumdymo per strėlę (kryžiukas) ir kryžiuko kranui ant bėgių (pirmyn / atgal).
- crane.bin: rūšis 5 – karutis (ID582 be lyno, ID750 skridiniai, 456 trik.). Krovinys, lynas ir karutis kartu pastumiami išilgai strėlės (`C.tr`, 3 m … strėlė − 1,5 m).
- Kortelėje vietoj „Kelti / Iki žemės“ – kryžiukas „Krovinys / karutis“: ▲▼ kablys (3 m/s, iki 0,6 m po bloku / iki žemės), ◀▶ karutis (2 m/s); laikant pirštą juda. Varnelė „Ant bėgių“ + bėgių kryptis (°) → antras kryžiukas „Bėgiai / sukimas“: ▲▼ važiuoja bėgiais (1,5 m/s, `railPos` ±500 m), ◀▶ suka strėlę (6°/s). Susidūrimų paieška naudoja karučio ir bėgių padėtį (`posOf`, `trolleyY`). Viskas išsaugoma (tr, rail, rail_az, rail_pos).
- Vartotojas atsiuntė bėginio bokštinio krano modelį (3D Warehouse, Collada, 72 844 trik., 12 × 49 × 22 m, vežimėliai ant bėgių) – išlygintas į scratchpad rail_out/flat.pkl, dar neįdėtas.

## 2026-12-12 – planšetė (pasvirus mirgėjo ortofoto / planas – dalinimas vietoj išmetimo)

- Vartotojas judino vaizdą, įrašyta 30 s (adb screenrecord, 118 kadr./s); mirgėjimo kadrai rasti automatiškai (pikselis skiriasi nuo abiejų kaimynų, o kaimynai tarpusavyje panašūs). Kadrai 1199, 297 (60 kadr./s): ekrano apačioje ortofoto plytelės dingsta ir vėl atsiranda, PGD planas persijungia iš Canvas (šviesus, „blend“) į GL kelią (tamsus).
- Priežastis: plytelė / planas, kurių bent vienas kampas arčiau artimosios plokštumos ar už kameros, buvo išmetami visi (planas – į GL kelią); pasvirus apatinės plytelės nuolat ties ta riba.
- Pataisa: `quadSplit` – keturkampis dalijamas į 4 (iki 6 lygių, bilinijinė interpoliacija akies sistemoje), atmetamos tik už kameros esančios dalys; PlanOverlayView piešia paveikslo dalį (u0, v0, u1, v1) su apkirpimu (`drawQuad`). PGD – `PgdOverlay.screenQuads`; GL kelias lieka tik toli (> ~500 m).

## 2026-12-12 – planšetė (kranų susidūrimai raudonai; uodega baigiasi atsvarais)

- Vartotojo kopija: mažesnio krano uodega sukdamasi kliudo aukštesniojo lynus; aukštesnio uodega baigiasi konstrukcija, ne atsvarais.
- Atsvarai (ID1808, rūšis 4 crane.bin): piešiant pastumiami (ne ištempiami), kad išorinis kraštas (modelyje −14,63 m) būtų uodegos gale.
- Susidūrimai (`Crane3D.findHits`, kas kadrą): kiekvienas kranas – 6 kapsulės (bokštas r 1,1; strėlė r 1,7 ties +2,9 m; uodega r 1,7 ties +3,05 m; viršūnė iki +11,3 m r 1,1; lynas r 0,15; krovinys r 1,6), skaičiuojama nuo sukimosi aukščio; tarp skirtingų kranų atkarpų atstumas < r1 + r2 – abiejų kranų tos dalys piešiamos raudonai (bokštas, strėlė, uodega, viršūnė / kabina, lynas, krovinys). Veikia su ▶ 360° ir kroviniu.

## 2026-12-12 – planšetė (krovinys aukštyn / iki žemės; pasvirimo sukimo taškas – žemė)

- Krovinys: crane.bin perdarytas (scratchpad crane3d/mkbin3.py) – dalies baitas dabar rūšis: 0 bokštas, 1 sukasi, 2 kablys + stropai + padėklai (1 584 trik.), 3 lynas (ID600). Modelyje krovinio apačia −10,0 m, kablio viršus −5,47 m, lyno viršus (vežimėlio blokas) +1,84 m nuo sukimosi aukščio.
- Kortelėje „Krovinys N m“ + „⤒ Kelti“ (kablio viršus iki 0,6 m po vežimėlio bloku) ir „⤓ Iki žemės“ (krovinio apačia ant žemės / ortofoto); 3 m/s, paspaudus judant ta kryptimi – sustoja; lynas tempiasi tarp bloko ir kablio. Padėtis išsaugoma (`hook`).
- Mirgėjimo priežastis: pasvirimas sukosi apie jūros lygio tašką (0, 0, −aukštis), o sluoksniai – reljefo aukštyje (~175 m aukščiau): pasvirus žemė kildavo į kamerą, kamera atsidurdavo sluoksniuose. Dabar sukimo taškas – žemės paviršius po kamera; artimoji plokštuma = 0,3 × aukštis virš reljefo (buvo virš jūros lygio – arti žemės ~50 m kirpdavo artimus objektus).

## 2026-12-12 – planšetė (▶ 360° kranams, pasvirimo pataisa, „Daugiau…“ sutrumpintas)

- Vartotojo ekrano kopijos 13:46 / 13:50: pasvirus „lenda į sluoksnius“ – juodas piramidės formos darinys ties kryželiu, plano / plytelių dalys išsitempia.
- Pataisa: `eyeToScreen` ir plano kampai priima tik taškus už artimosios kirpimo plokštumos (`camNear` = GL near, aukštis × 0,3), ne tik w > 0 – plytelės / planas, kurių kampas prie pat kameros ar už jos, nebetempiami per ekraną (planas tada piešiamas GL keliu, kuris kerpa teisingai). Ar piramidė dingo – nepatikrinta (Vault ne priekyje).
- „Daugiau…“: vartotojas pažymėjo nereikalingus – pašalinti „Į Vault vietą dabar“, „Strėlė dabar rodo į kryželį“, „↶ Grąžinti, kur buvo“. Liko: Perkelti ties kryželiu, Į paskutinį geltoną tašką, Ištrinti.
- Kortelėje „▶ 360°“ / „⏸“: kiekvienas kranas sukasi atskirai 6°/s (ratas per 60 s; `C.spinT0`, neišsaugoma); sustabdžius kryptis lieka ir įrašoma. Keli kartu – matyti strėlių susikirtimo (avarijų) vietos. Kortelė 272 dp.

## 2026-12-12 – planšetė (pasvirimas dviem pirštais – kranai iš šono)

- Vartotojas: dviem pirštais paversti žemėlapį, kad kranai būtų matomi iš šono.
- Laisvame gaublyje abu pirštai kartu aukštyn – vaizdas pasvyra (iki 75°), žemyn – atgal iki vaizdo iš viršaus. Atpažįstama, kai abu pirštai pajuda ≥ 24 dp ta pačia kryptimi, o atstumas tarp jų kinta < ½ poslinkio; tada priartinimas / sukimas tame geste nevyksta. Sukti vaizdą – kaip anksčiau (du pirštai ratu).
- Įgyvendinimas: akies sistemoje pasukimas apie ekrano X ašį per žemės tašką po kamera (0, 0, −aukštis) – įdėtas į `pv` (GL) ir `camProj` (planas, OSM, kranai – dvigubo tikslumo keliu); kranų gylio rikiavimas po pasvirimo (`Crane3D.tS/tC/tPz`).
- Neperskaičiuota: ekrano taškas → vieta (bakstelėjimai ant žemės) pasvirus gali būti netikslūs; planas dingsta, jei jo kampas atsiduria už kameros.

## 2026-12-12 – planšetė (krano „Daugiau…“ tamsioje kortelėje, geltonas taškas)

- Vartotojas: „Daugiau…“ atidarydavo seną baltą nejudinamą langą; „Į išmatuotą bokšto centrą“ krano 2 vietą perrašė į krano 1 centrą (DEF_LAT/LON) – kranas atsidūrė ant krano 1 ir nebesimatė (neištrintas; planšetės prefs patvirtino).
- Dabar „Daugiau…“ pakeičia tos pačios kortelės turinį: Perkelti ties kryželiu (N m) / Į paskutinį geltoną tašką (HH:mm–HH:mm, N m) / Į Vault vietą dabar / Strėlė dabar rodo į kryželį / ↶ Grąžinti, kur buvo / Ištrinti (raudona, du paspaudimai) / ‹ Atgal. „Į išmatuotą bokšto centrą“ pašalintas (tiko tik kranui 1).
- `PosFilter.yellow`: kol žymeklis geltonas ir nejudama – įsimenamas paskutinis geltonas taškas ir nuo–iki laikas (prefs crane3d `yel`, išsaugoma kas ≥ 30 s pokytis).
- Krano 2 senoji vieta neatkurta (perrašyta prieš šią versiją).

## 2026-12-12 – planšetė (kranai 3D: su planšete sukasi tas kranas, prie kurio ji yra)

- Vartotojas: būnant prie kito krano sukosi ankstesnis („mano“ buvo rankinė žymė, galiojo visur).
- Dabar `Crane3D.updateActive` (kiekviename piešime): su planšete sukasi artimiausias kranas, kai Vault vieta ≤ 12 m nuo bokšto (išeina > 20 m; perjungia į kitą, jei tas < 12 m ir ≥ 5 m arčiau). Toli nuo visų – nesisuka nė vienas; išeinantis lieka paskutinėje kryptyje.
- Kampas „strėlė − planšetės kryptis“ kiekvienam kranui atskirai (`C.off`; „Strėlė dabar rodo į kryželį“ kalibruoja aktyvų kraną). `own` dabar reiškia „gali suktis su planšete“ (numatyta taip). Migracija (`auto_v2`): visi kranai gali suktis, ankstesnio „mano“ kampas – jam.
- Langelyje vietoj „Mano kranas“: varnelė „Sukasi su planšete, kai ji prie šio bokšto (≤ 12 m)“ ir būsena („Dabar sukasi…, planšetė N m nuo bokšto“ / „nesisuka“); sąraše – „(sukasi su planšete)“.

## 2026-12-12 – planšetė (klausimas „ar aukštis vis dar X m?“)

- Įrašas 10:53–10:58 (gnss_20261212_105843): kito krano bokšto apačia, palypėta ~6 m, bet liko įvesta 23 m. Replay su fiksuotu aukščiu (out_KH, `ReplayKh` vietoj KnownHeight.constraint): 23 m E −39,06 N +22,60; 6 m E −39,11 N +22,42; be aukščio N +22,32 (AGL −2) – horizontaliai tik ~0,2 m. Žymeklis prieš pakeliant planšetę (10:58:30) 54.74022343, 25.25389904; su 6 m ≈ 54.7402218, 25.2538983 (nuo matuoto pirmo krano centro E −39,7 N +22,6). Paskutinės 12 s – planšetė pakelta (žymeklis nuslydo 8 m), nenaudoti.
- Įspėjimas neįsijungė: skirtumas −24 m < ribos ±30 m; lipant kopėčiomis žingsnių nėra.
- Naujas `KnownHeight.askNeeded`: |dhAvg| > max(15 m, ½ ribos) ≥ 60 s iš eilės (po ≥ 60 patikrų) → MainActivity kas 2 s rodo klausimą: „Taip, X m“ (daugiau neklausia šiai vertei) / „Įrašyti“ (pasiūlytas GNSS aukštis) / „Išjungti aukštį“. Vertė pakeičiama per NLO lauką.
- Pataisa: aukščio laukų (agl, msl) keitimas dabar iš karto `KnownHeight.load` – anksčiau nauja vertė įsigaliodavo tik paleidus paslaugą iš naujo.

## 2026-12-12 – planšetė (eksperimentas: krano 3D modelis ant plano)

- Vartotojas atsiuntė SketchUp modelį (Tower_Crane .skp – SU 2026 formatas, geometrija neišskaitoma; .zip – Collada .dae, ~710 tūkst. trikampių).
- Supaprastinta (scratchpad crane3d/: flat.py → simp.py 0,6 vnt. ≈ 9 cm tinklelio sutraukimas, smulkios detalės → dėžutės, kopėčios / žemė / fizikos sferos išmestos → mkbin.py): 11 744 trikampiai, assets/crane.bin (470 KB).
- Mastelis: strėlė 40 m nuo ašies (CTT-181 Lstr); stiebas tempiamas iki sukimosi lygio (numatytai 22 m: Ho 21,1 m + 1); besisukanti dalis – virš stiebo ir už jo pėdsako (kabina, kablys, krovinys).
- Crane3D.kt: vieta (numatytai išmatuotas bokšto centras 54.7400170, 25.2545162), strėlės azimutas = planšetės kryptis + kalibruotas kampas („Strėlė dabar rodo į kryželį“). Projekcija – dvigubu tikslumu kaip PGD planas / OSM (eyeOfDir → eyeToScreen), piešia PlanOverlayView (drawVertices, tolimesni pirmiau, plokščias šešėliavimas).
- UI: NLO skydelyje „Krano 3D modelis ant plano“ ir „Kranas 3D: vieta ir kryptis“ (pastatyti ties kryželiu, kalibruoti kryptį, grąžinti į centrą, sukimosi aukštis).
- Papildyta (vartotojas: objekte būna iki 11 bokštinių kranų): kranų sąrašas (prefs crane3d `list` JSON), kiekvienam – bokšto aukštis iki kabinos grindų, strėlės ir uodegos ilgiai (m; modelis ištempiamas už ±1 m šerdies, modelio strėlė 39,8, uodega 17,0 m), kryptis; vienas „mano“ – sukasi su planšete. Ilgai palaikius bokštą žemėlapyje – nustatymų langelis (CraneEditPanel: mažas, stumdomas už antraštės, permatomumo šliaužiklis – matyti brėžinio duomenys po juo; pakeitimai pritaikomi gyvai; vieta ir permatomumas išsaugomi). Du detalumo lygiai (11 744 / 4 303 trikampiai), už ekrano esantys nepiešiami.

## 2026-12-12 – planšetė (NLO skydelio nustatymai išlieka)

- Vartotojas: NLO skydelyje neišlieka varnelės; apvalūs pasirinkimai nepatogūs.
- Išsaugoma (prefs `panel_ui`): „Įtraukti ekrano kopiją“, „Rinkti GNSS matavimus“, įrašo trukmė (s, išsaugoma paleidus įrašą), permatomumas, aplinka.
- Žemės aukščio šaltinis (Pasaulinis / FABDEM) – išskleidžiamas sąrašas vietoj apvalių mygtukų (kaip ir anksčiau saugomas `sky_cal` dem_src).

## 2026-12-12 – planšetė (geltonas žymeklis – vieta nusistovėjo)

- Vartotojas: kai taškas jau tinka vertinti, žymeklio spalva – geltona.
- PosFilter.settled: stovima, lange ≥ 120 s, o stovėjimo vidurkis per paskutines ~60 s pasislinko ≤ 0,3 m. Pajudėjus / perstačius (lusto šuolis, > 30 s tarpas) – vėl raudonas.
- Žemėlapio (PlanOverlayView) taškas ir tikslumo ratas bei plano peržiūros (PlanView) taškas – geltoni (#FFD600); be palydovų (žingsniai) lieka oranžinis.
- Papildyta: geltonas tik kai sprendinio PDOP ≤ 4 (panaudoti palydovai virš 10°, LiveRtk.pdopOf → PosFilter.pdop) – kaip geodezininkų riba „PDOP ≤ 3–4“.
- Pastaba: „nusistovėjo“ reiškia, kad vidurkis nebejuda, ne kad be atspindžių poslinkio.

## 2026-12-11 – planšetė (PGD brėžinio kalibravimas taškais)

- Vartotojas: brėžinys AlpineQuest sudėtas ranka (apytiksliai); vieno taško (bokšto centro) neužtenka – AlpineQuest kalibruoja 4 taškais.
- PgdCal: brėžinio taškas (plano peržiūros kryželis, u v 0..1) ↔ koordinatės (išsaugotas „Matuoti tašką“ rezultatas, dabartinė Vault vieta arba ranka, ETRS89). 1 taškas – poslinkis; 2 (arba visi vienoje linijoje) – panašumo (poslinkis, pasukimas, mastelis, mažiausi kvadratai); ≥ 3 išsklaidyti – afininė; liekana prie kiekvieno taško, RMS. Pritaikius – nauji 4 kampai (PgdOverlay.setCorners), išsaugoma pagal plano pavadinimą; „Grąžinti AlpineQuest kampus“; naujai importavus planą – nauji pradiniai kampai, taškai lieka.
- UI: plano peržiūroje (pilnas ekranas) mygtukas 📐 apačioje kairėje; plane žydri ratai – brėžinio taškai su numeriu ir liekana, geltoni kryžiukai – kur išmatuota vieta pagal dabartinius kampus.
- Sintetinis testas (planas pasuktas 3°, pastumtas 2 m): 1 taškas – kampų paklaida 7,7 m (tik poslinkis), 2+ taškai – 0,00 m; 3 taškai vienoje linijoje – automatiškai panašumo.

## 2026-12-11 – planšetė (kabinos spindulys išmatuotas ruletė)

- Vartotojas ruletė: planšetė kabinoje 2,80–3,0 m nuo bokšto centro (ne 5 m, ne 3–4 m). Vertinimams R = 2,9 m (metrics.py D3 tiesa ir Replay.kt Crane.radius vis dar 2,0).
- Pasekmės: 12-10 15:57 posūkis ~150° → kabina pasislinko ~5,6 m (ne ~10 m); TDCP stūmimas (~2 m) pagavo ~40 %; TDCP greitis 0,13 m/s, tikėtinas 4,5°/s × 2,9 m ≈ 0,23 m/s. Lusto ir Vault padėtys kabinoje dažnai r ≈ 5 m – ~2 m atspindžių poslinkis.
- Apskritimo (r 2,9) pritaikymas 67 nesustingusiems lusto taškams (12-10) – ašis E +0,5 N −2,8 m nuo brėžinio, liekanos 0,9 m, kryptys netolygios; prieštarauja bokšto pagrindo matavimui (lustas 0,54 m) – kabinos duomenys ašiai netinka.

## 2026-12-11 – planšetė (nauja ikona: tikroviškas kranas, diena / naktis)

- Ikona ir paleidimo animacija perpieštos: bokštinis kranas su viršūne – grotelinis bokštas, pamato blokai, sukimosi mazgas, kabina, grotelinė strėlė su vežimėliu ir kabliu, atgalinė konsolė su priešsvoriu, tempimo lynai (generatorius – scratchpad icon/gen.py, Android vector be brūkšnių – punktyras atskirais segmentais).
- Naktį D (naktinis dangus, Šiaurinė žvaigždė), dieną J (dienos dangus, Saulė). DayIcon: Saulės regimasis aukštis > −0,27° (SunCal, paskutinė Vault vieta arba Vilnius); MainActivity.onStop – perjungiami activity-alias LauncherDay / LauncherNight (DONT_KILL_APP, pirmiau įjungiamas naujas) ir Android 13+ setSplashScreenTheme (Theme.GnssApp.Day – dangaus mėlynas fonas, splash_anim_day).
- LAUNCHER intent-filter perkeltas iš MainActivity į alias – senos pradinio ekrano nuorodos / programų poros gali tekti sukurti iš naujo; `am start -n lt.example.gnss/.MainActivity` veikia kaip anksčiau.

## 2026-12-10 – planšetė (krano sukimosi krypties šablonas – vartotojo idėja)

- TurnDir: kabinos judėjimo krypties kampas planšetės krypties (giroskopas) atžvilgiu išmokstamas iš TDCP sukantis (apskritiminis vidurkis, prieš laikrodžio rodyklę +180°, ≥ 15 mėginių, pastovumas R ≥ 0,6), įsimenamas `krano_kryptis.txt`. Kol kranas sukasi, PosFilter išlyginta vieta negali eiti prieš šią kryptį (atgalinė dalis atmetama). Atstumas nemodeliuojamas, ašis nenaudojama. Ataskaitoje – „Krano sukimosi krypties šablonas“.
- Kampas pastovus tarp sesijų: 12-09 tab 165° (R 0,72), zip 159° (0,80), 12-10 15:57 157° (0,85); mv2 (maži posūkiai) R 0,11.
- Replay: visi rinkiniai nepakito (žymeklis tuose posūkiuose atgal beveik nėjo – jį laikė sustingęs lustas); 15:57 posūkyje skirtumas ≤ 0,2 m. Poveikis matysis, kai žymeklis sukantis klaidžios atgal.

## 2026-12-10 – planšetė (didelis posūkis 15:57–15:59 – S → N)

- Vartotojas: kranas sukosi iš S per E į N; 15:59:10 šuolis – teisingas. Giroskopas (heading_log): 158° → 6° per 15:57:30–15:58:15 (~150°); lustas pajudėjo tik 15:59:10 (55 s po posūkio); TDCP stūmimas pagavo ~2 m iš ~10 m (kabina ~5 m nuo ašies).
- Bandyta: po posūkio ≥ 30° sustingusio lusto nenaudoti, kol pajudės – replay blogiau (žymeklio |r−3| p90: tab 2,80 → 6,21, zip 4,29 → 10,83, D2 1,66 → 2,30); šio posūkio metu Vault be lusto nuklydo į W (E −5,7) ir grįžo į S, N nerado. Atšaukta – Vault paties matavimai kabinoje posūkio neišsprendžia, belieka laukti lusto (~1 min.).

## 2026-12-10 – planšetė (žymeklis nesekė krano posūkio – 16:01 ZIP)

- 15:57:30–15:59 kranas pasisuko ~25° (az 85 → 95, per 67): neišlyginta padėtis pasislinko ~2 m (TDCP stūmimas veikė, 58 k.), o žymeklis stovėjo E −0,1 N −5,3 iki 15:59:10 (lusto šuolis 10 m). Priežastis: krano sukimasis (giroskopas) judesiu laikytas tik su krano geometrija (Crane.geoValid), planšetėje ji neįvesta – PosFilter vidurkino 10 min. lange. Replay įrankis geometriją nustato pats, todėl replay žymeklis posūkį sekė – skirtumas nebuvo matomas.
- Pataisa: `mv = … || (TURN_MOVE && now < turnUntil)` – sukimasis judesys ir be geometrijos (prop turn.move=false – kaip anksčiau). Replay rezultatai nepakito (ten jau taip veikė).

## 2026-12-10 – planšetė (sustingęs lustas sukantis kranui – TDCP stūmimas)

- 15:07 ir 15:10 kranas pasisuko 14–19°, lusto vieta nepakito (sustingęs nuo 15:05:20), Vault žymeklis taip pat – lustas tempė į seną vietą.
- ChipFix.onDisp: kol lustas nejuda, jo vieta pastumiama sukauptu TDCP poslinkiu (fazė, paties prietaiso); nunulinama lustui pajudėjus. Sukantis (giroskopas ±3 s) imami visi poslinkiai nuo 5 palydovų, kitaip – tik ≥ 0,15 m ir ≥ 8 palydovai; visada σ ≤ 5 cm, ≤ 1 m/s (12-02 06:59:51 – 5 palydovai, „4,3 m per 1 s“). Krano ašis nenaudojama.
- Replay |r − 3 m| p50/p90: D2 1,20/1,66 → 1,29/1,66; tab 1,09/2,79 → 0,86/2,80; zip 2,78/4,28 → 2,79/4,19; mv, mv2 nepakito. Šiandien: 15:07 žymeklis pasislenka E +0,9 N −0,5, 15:10 atgal E −1,0 N +0,8 (be jo stovėjo). Sukantis fazę mato tik 5–7 palydovai, ~1/3 epochų be TDCP – poslinkis dalinis.

## 2026-12-10 – planšetė (lusto žadinimas atšauktas)

- Žadinimas (1.0.1000–1.0.1002) pablogino žymeklį: 14:35:30 kranas pasisuko (az 95 → 75°), lustas sekė (E +3,3), o žymeklis liko E −4 ir ~4 min. slinko pamažu – po žadinimo 40 s lustas buvo silpnas (σ 10 m) ir šuolis nebeperstatė vidurkio. Be to, 1.0.1001 GPS užklausų atsisakymas lusto neperkrovė. Visas žadinimas (GnssKick, kickDue, WRITE_SECURE_SETTINGS) pašalintas – ChipFix, NavRecordService, MainActivity, manifestas kaip 87343d3.
- Išvada: sustingusio lusto problemai sprendimo programoje kol kas nėra; rankinis pajudinimas / vietos nustatymo perjungimas pažadina.

## 2026-12-10 – planšetė (sustingusio lusto perkrovimas)

- Bandymas per adb (13:56–14:01, kranas nesisuko, az 74–76°): vietos nustatymą išjungus 6 s ir įjungus lustas kaskart „atsibunda“ ir per ~30 s sustoja naujoje vietoje: E+2,7 N+0,2 → (−1,3; −2,4), (+0,8; −2,6), (+3,1; −1,1) – r 2,7–3,3 m nuo ašies.
- 1.0.1000: „delete_aiding_data“ (tik position) – Android ignoruoja („sendExtraCommand from uid 10741 ignored“).
- 1.0.1001: Vault 6 s atsisako GPS užklausų – lustas neperkraunamas (14:33:05 restartas, ta pati vieta prieš ir po, sustingęs 208 s).
- 1.0.1002: GnssKick – Settings.Secure LOCATION_MODE 0 → atgal po 6 s (adb `settings put secure location_mode 0/3` lustą pažadino); reikia leidimo WRITE_SECURE_SETTINGS (`adb shell pm grant lt.example.gnss android.permission.WRITE_SECURE_SETTINGS`, suteikia vartotojas; be jo nežadinama); nutrūkus programai vieta grąžinama paleidus (recover). Kai lusto vieta nekito ≥ 90 s, ne dažniau kaip kas 2 min.; 40 s po to lusto vieta silpnai (σ ≥ 10 m).

## 2026-12-10 – planšetė (žymeklio šuolis 13:40:15 – sustingęs lustas)

- 13:34:43–13:40:14 (332 s) lusto vieta nekito nė per cm (54.73992000, 25.25455167), ~10 m nuo tikrosios, skelbė ±1,5 m, greitis 0. Vault ją naudojo (σ 4 m) – žymeklis stovėjo ten pat. 13:40:15 lustas „atsibudo“ (greitis 0,13), jo, neišlygintos ir žymeklio vieta vienu metu peršoko 10 m į tikrąją. Akselerometras ramus, giroskopas ≤ 4°/s, Vault judesio nepažymėjo. Laikų derinimas čia nepadėtų – klaida buvo lusto vietoje, ne vėlavime.
- Planšetės lustas stovint beveik visada „sustingęs“ (mv 601/634, 12-09 6705/7225, 12-02 kabina 25553/29146 fiksų tos pačios vietos > 8 s; telefonas – retai). Bandyta nenaudoti sustingusios (> 8 s) lusto vietos – replay blogiau visur (|r−3 m| p90: D2 1,7 → 11,5; tab 2,8 → 10,9; zip 4,3 → 15,2; mv 8,4 → 8,9), atšaukta. Paprastai sustingusi vieta gera; Vault be lusto kabinoje klysta 4–6 m.

## 2026-12-10 – telefonas (kalibravimo kamera – padidintas langelis)

- Padidintas dėmės langelis šokinėdavo po kampus: kampas buvo parenkamas priešingas dėmei pagal kadro vidurį, o taikant į centrą dėmė nuolat perkopia vidurį. Dabar kampas keičiamas tik kai dėmė priartėja prie langelio (24 dp), naujas kampas – toliausiai nuo dėmės, langelis slenka sklandžiai (τ 0,3 s, ~1 s iki vietos).

## 2026-12-10 – planšetė (DGNSS koordinačių sistemos klaida)

- **Klaida**: DGNSS pataisos (Rtk.baseEpoch) skaičiuojamos su bazės 1005 koordinatėmis (ETRS89) ir ITRF orbitomis – DGNSS sprendinys jau ETRS89, bet LiveRtk jį dar kartą perskaičiuodavo ITRF → ETRS89 (~1 m dvigubai). DGNSS įjungiamas funkcijoje „Matuoti tašką“ (PointMeasure) – projekto taško matavimui. Taip pat DGNSS epochomis lusto (ITRF) ir žinomos vietos (ETRS → ITRF) apribojimai buvo ne toje sistemoje.
- Pataisa: `inEtrs = obs === dObs` – tada sprendinys neperskaičiuojamas, lusto vieta perskaičiuojama į ETRS89, žinoma vieta – nebeperskaičiuojama į ITRF, laisvos padėties palyginimas be dvigubo perskaičiavimo.
- Replay bokšto įrašas (06:45–06:49, `-Ddgnss=true`, Replay.kt papildytas „dgnss“): prieš E −5,05 N −1,50, po E −4,26 N −0,90 – skirtumas tiksliai +0,79 / +0,60 m (ITRF → ETRS89 poslinkis); be DGNSS nepakito.

## 2026-12-10 – planšetė (Vault ir lustas – koordinačių sistema)

- „Vault ir lustas skiriasi ~1,1 m“ – tai koordinačių sistema: gnss_vault.csv (Vault) – ETRS89 (kaip brėžinys, LKS-94), gnss_fix.csv (lustas) – WGS84/ITRF; poslinkis ITRF → ETRS89 rytai −0,78, šiaurė −0,60 m (0,98 m). Vault − lustas: telefonas −0,76 / −0,75 m, planšetė −0,66 / −0,53 m → atėmus poslinkį skiriasi ~0,1–0,2 m.
- Pataisa: bokšto matavime (06:45–06:49) lustas ETRS89 sistemoje 0,54 m nuo brėžinio ašies (ne 0,68 m); Vault neišlygintas 1,07 m. Lyginant su brėžiniu – visada ETRS89.

## 2026-12-10 – planšetė (PROJEKTO TIKSLAS; bokšto centro matavimas)

- **Projekto tikslas (vartotojas)**: atvykus telefonu ar planšete pamatuoti bokštinio krano bokšto centrą apačioje ir gauti tikslumą, kad projekto brėžinyje (PGD) būtų sukalibruota, kur brėžinio kranas yra realybėje. Krano ašies apribojimų ir žymeklio „miego“ nereikia; išorinių geodezininkų antenų nesiūlyti. NLO langas – Vault „antena“ (ryšys spalvomis ir C/N0 juostomis) – lieka.
- Pastatų šešėlis matavimo metu buvo įjungtas: ataskaitoje „užstotų 17 iš 27 (nenaudojami, 15 m)“, bet > pusė → saugiklis jį išjungė, visi palydovai naudoti (matavimui įtakos nebuvo). Ataskaitos tekstas pataisytas – rašo „NETAIKOMAS“.
- Pirmas matavimas 06:45–06:49 (telefonas ~4 m bokšte virš centro, ~4 min., įrašas `irasai/2026-12-10_064931_telefonas`): nuo brėžinio ašies 54.7400167, 25.2545248 – lustas 0,68 m (sklaida p50 0,23), Vault neišlygintas 1,07 m (0,70), Vault žymeklis 1,65 m (vidurkinimas dar artėjo: 2,6 → 1,2 m). Brėžinio ašis su realybe sutampa ~1 m tikslumu.

## 2026-12-09 – planšetė (3D sluoksnių kaina telefone)

- `FrameProf` – kiekvieno 3D sluoksnio CPU laikas (ms per kadrą) ataskaitoje („3D sluoksnių kaina“).
- Telefonas 23:00 (59 kadr./s, judant): kadras 13,7 ms; „kita“ (vėliau paaiškėjo – kliūčių skliautas) 5,7, Žemė 2,8, palydovų modeliai 1,3, žvaigždės 1,3, dangaus fonas 0,8, lazerių spinduliai 0,17, NTRIP banga 0,13 ms. 23:06 ramybėje 19 kadr./s (FramePace veikia; GL gija ~36 % vietoj ~90 %): kadras 19 ms, kliūčių skliautas 6,7 (35 %), Žemė 4,7.
- Kliūčių skliautas: geometrija vietinėje sistemoje, perskaičiuojama kas 2 s / pasisukus kabinai > 0,5° (anksčiau kas kadrą su Float objektais), kiekvieną kadrą – tik vietos matrica. Vien to nepakako (6,0 ms) – brangiausia buvo ~370 KB taškų kopijavimas kas kadrą; 991: geometrija VBO – **0,23 ms** (26× pigiau). Telefonas 23:18 ramybėje: GL gija ~50 % (buvo ~90 %), GPU 31 % (buvo 49–58 %), SKIN 37,9 °C (buvo 39–41 °C, būsena 1 → 0). Dabar brangiausia – Žemė, toliau žvaigždės ir palydovų modeliai.

## 2026-12-09 – planšetė (auto tildymas telefone; žemi stiprūs palydovai)

- Telefono ataskaita 22:38 (slenkstis auto 20–26): tildymas kiekvienai juostai atskirai – viena sistema kitos neužtildo (GPS1 14,9 dB-Hz „silpnas“, kitų sistemų nepaveikė); silpni iki 6 dB po slenksčiu naudojami su svoriu 0,3 (GPS16 18,3, GPS18 20,5 – 100 %); slenkstis vienas visoms sistemoms. Žemiau 10° atmetami ir stiprūs: BDS12 39,5, GLO7 34,2 dB-Hz.
- Bandyta (`Sp3V5.elevOk`, prop „low.cn“): 3–10° palydovai ≥ 35 dB-Hz – replay D3 paklaida p50 / p90 2,3 / 8,1 → 2,5 / 8,2 m, kitur be pokyčio, GSDC 4,30 → 4,30. **Neįjungta** (numatyta 0).

## 2026-12-09 – planšetė (telefonas kaista – kadrų dažnis)

- Telefonas su atidarytu Vault: GL gija („GLThread“) 87 % branduolio, visas Vault 107 %, GPU 49 %, surfaceflinger + komponuoklis ~30 %, ekranas 120 Hz (Vault `setFrameRate(120)`, RENDERMODE_CONTINUOUSLY); NLO burbulas – antra GL gija be ribos. Iki pakroviklio srovė 1,2–1,6 A, baterija 34,7 → 40,8 °C, AP 54 °C. Fone Vault ~6 %. Papildomai „Trading 212“ fone 100 % branduolio.
- „Trading 212“ (batterystats nuo įkrovimo): 47 mAh, CPU ~3 min. 51 s per ~2 val. – ne pagrindinė priežastis; Vault 1 115 mAh (28 %): atidarytas 309 mAh / 1 val. 7 min., fone su įrašymu 646 mAh / 8 val. 24 min.; Wi-Fi pažadinimų daugiausiai (NTRIP srautas, ~202 tūkst. paketų per 7 val.).
- NLO lango fonas (ryšio „antena“): spalva sklandžiai nuo šviesiai mėlynos (blogas, ≤ 20 dB-Hz) iki geltonos (geras, ≥ 38) – be juodos / raudonos / tamsiai mėlynos (uždengdavo tekstą). Kokybė – tik iš juostų, panaudotų programos padėtyje (bandStatus USED), kitaip kaip anksčiau.
- NLO: silpno signalo skraidančios tamsios dalelės („kaukolės“) pašalintos (GL burbulas), nenaudojamo 2D burbulo kaukolė – nebepiešiama.
- Pataisa: `FramePace` – 3D vaizdas 60 kadr./s judant (lietimas, giroskopas > ~3 °/s, skrydis, laiko eiga) ir 20 kadr./s ramybėje (po 3 s), `setFrameRate(60)`; NLO burbulas 20 kadr./s.

## 2026-12-09 – planšetė (nustatymai išlieka, paleidimas po atnaujinimo)

- Kiekvieną paleidimą (ir po atnaujinimo) 15 „sky_cal“ nustatymų buvo priverstinai grąžinami (palydovai išjungiami, tinklelis, orientyrai, Saulės sluoksniai, kosminiai orai, stabili šiaurė, horizontas, laisvas vaizdas ir kt.) ir „cabin/use“ išjungiamas. Dabar numatytosios reikšmės – tik kai nustatymo dar nėra; toliau – kaip paliko naudotojas.
- Vartotojo pageidavimas: po atnaujinimo kabinos žemėlapis išvalomas (UpdateReceiver: CabinMap.clear() + cabin_clean_v2), varnelės lieka kaip telefone nustatyta (prietaisų nustatymai skirtingi – kiekvienas saugo savo).
- `UpdateReceiver` (MY_PACKAGE_REPLACED): po atnaujinimo Vault paleidžiamas pats (fono paleidimą leidžia „rodyti virš kitų programų“).
- Telefonas po perkrovimo: susietas iš naujo (kodas + prievadas), įjungtas 5555; 192.168.1.160.

## 2026-12-09 – planšetė (lusto padėtis Vault skaičiavime – ChipFix)

- Kabinoje lusto režimas tikslesnis: nuo krano ašies lustas p50 3,5–7,4 m, Vault žymeklis 12–14 m (poslinkis į PR). Dalis priežasties – aukščio riba per aukšta: FABDEM 175,2 + 42 m → 242 m elips., lustas 227–231 m; 15:03 įraše be ribos Vault 9,2 m nuo ašies, su riba 15,7 m.
- Naujas `ChipFix`: lusto padėtis – papildomas matavimas (rytai, šiaurė; σ = max(4 m, 2 × lusto tikslumas)) per `HCon.pos` (kaip žinoma vieta; ji, jei įvesta, turi pirmenybę). Šaltiniai: NMEA GGA/GST (tiesiai iš lusto – veikia ir kai Vault perduoda savo vietą kitoms programoms) ir ne bandomoji Android GPS vieta. Ataskaitoje eilutė „Lusto padėtis Vault skaičiavime“. Replay.kt (~/tools/vregress) – lusto vietos iš gnss_fix.csv (-Dchip.fixfile).
- Lustas stovint „užšąla“: 977 gyvai 17:11–17:16 kabina sukosi 69–218°, lustas 97 % sekundžių nepajudėjo; per 10 s su posūkiu ≥ 15° (laukta ~1,9 m) lustas 0,28 m, Vault 0,65 m. Bandyta lusto vietą sukantis (giroskopas) neįtraukti – replay blogiau (p90 D2 1,2 → 2,1, rytas 2,2 → 2,9, 15:03 2,4 → 7,7 m; stovint Vault 0,3 → 1,3 m per 10 s) – sukimasis lusto **neatjungia** (prop „chip.yaw“). Lieka tik nešimo / padėjimo apsauga: judesio jutiklis / žingsniai, o lustas ≥ 3 s nepajudina vietos – lusto vieta nenaudojama, kol jis pajuda (≤ 20 s). Replay to nepatikrina (nėra judesio duomenų).
- 978 gyvai 17:43 (po 11 min. pertraukos): lustas pirmas ~100 s klydo (76 → 14 m nuo ašies, skelbė ±1,4 m), Vault jį sekė; 17:45:14 lustas pašoko į 4,9 m, neišlygintas Vault – iš karto 4,4 m, bet žymeklis (PosFilter stovėjimo mediana iki 10 min.) liko 14,5 → 12,6 m. Prieš tai 17:30–17:32 Vault 2,0–2,5 m nuo ašies.
  Pataisa: lusto vieta nenaudojama pirmas 120 s po GNSS pradžios (pertrauka > 30 s; prop „chip.warm“); lustui pašokus ≥ 8 m (naudotam) – PosFilter.reset() (prop „chip.jump“). Replay: 8 m šuolio riba D2 / 15:03 ≈ be pokyčio, rytas šuolių 13 → 20, p90 2,2 → 2,4; laukimas replay'uje blogina tik dėl to, kad įrašai prasideda vidury sesijos.
- 979 gyvai 17:58: lustas nuo pradžios geras (4,7 → 2,5 m), bet 120 s be jo Vault nuklydo iki 40 m (žymeklis 39 m), po to per ~2 min. grįžo į 2,2 m. Pataisa (980): pirmas 120 s lusto vieta naudojama silpnai (σ ≥ 10 m, prop „chip.warmsig“), pasibaigus – PosFilter.reset().
- Replay, |atstumas nuo ašies − 3,5 m| p50 / p90 (auto slenkstis): D2 1,9 / 10,4 → 0,6 / 0,8 m (vien lustas 1,8 / 2,7); šiandienos rytas 2,4 / 9,0 → 0,7 / 2,2 (lustas 1,7 / 2,3); 15:03 6,1 / 13,8 → 1,9 / 2,4 (lustas 2,5 / 3,0). Šuoliai > 2 m: rytas 30 → 13. σ 2 / 4 / 8 m – panašiai; palikta 4 m. D3 ir GSDC lusto vietų neturi – nepalyginta.

## 2026-12-09 – planšetė (lusto C/N0 triukšmas ir glodinimas)

- Telefono C/N0 triukšmas (naktis namuose, stovint, 0,1 dB-Hz žingsnis): kitimas per 1 s 0,99–1,15, per 30 s 1,66–2,15 dB-Hz; lusto (nuo laiko nepriklausoma) dalis ≈ 0,57–0,75 dB-Hz. Kabinoje linijos šokinėja keliais dB-Hz – daugiausia tikri atspindžių pokyčiai.
- `CnoSmooth` (eksponentinis, τ 3 s, kiekvienai juostai): C/N0 grafike – įjungta (linijos be lusto drebėjimo). **Vėliau išjungta ir grafike** (vartotojas: vaizdas turi rodyti tai, ką naudoja padėtis; telefono neglodintas C/N0 per 1 s 1,10, per 30 s 1,92 dB-Hz – lygios linijos buvo tik vaizdas). Programos padėtyje – **išjungta** (prop „cno.tau“): replay 6 įrašai × 20 / auto – sąrašo keitimų −20…−50 %, bet D3 paklaida p50 2,0 → 2,7 m (20), D2 p90 11,2 → 14,2 / 17,3, zip sklaida p50 2,1 → 4,1; tab2 ir D1 geriau. Visuma – neapsimoka.

## 2026-12-09 – planšetė (atspindžių mokymasis pagal kryptį – tyrimas)

Kodas nekeistas. Duomenys: rytas (12-09 08:50–10:53, kabina sukosi 286°) ir zip (15:03–15:19, 112°); naudotų matavimų liekanos iš replay, kryptis kabinos atžvilgiu = palydovo azimutas − vaizdo kryptis (heading_log).
- Mokymasis (mediana pagal 30° / 45° kryptį × 3 aukščio juostas, taip pat palydovas + kryptis; kabinos ir pasaulio rėmai), tikrinta kitoje įrašo pusėje ir kitame įraše: |liekana| p50 / p90 7,2 / 26,8 → 7,3–8,6 / 27,2–30,3 m (rytas), 5,9 / 26,2 → 5,8–6,6 / 25,5–26,5 m (zip). RMS −6 … +6 %. **Neišmokstama** – kryptiniai poslinkiai nepasikartoja.
- Liekanų koreliacija laike: 1 s 0,89–0,96, 15 s 0,59–0,70, 30 s 0,45–0,56, 60 s 0,28–0,36, 120 s 0,13–0,17, 300 s ~0. Atspindžio klaida „gyvena“ ~0,5–2 min. ir keičiasi kartu su kabinos sukimu ir palydovų judėjimu.
- Išvada: kabinos atspindžių pagal kryptį iš anksto pataisyti negalima; mažinti galima tik vidurkinant ilgiau nei ~2 min., kai kabina stovi (60 s Hatch langas jų nepanaikina).

## 2026-12-09 – planšetė (fazės glodinimas ir BeiDou poslinkiai – bandymai)

- **Glodinimas pagal fazę (ADR)** – `Sp3V5.Smoother(adrEpoch)`, LiveRtk prop „adr.spp“ (numatyta **išjungta**, tik pakartojimui): kai ADR VALID be RESET / CYCLE_SLIP – Hatch pagal fazę, kitaip Dopleris. Replay (6 įrašai × slenkstis 20 / auto):
  - D3 (tiesa): paklaida p50 / p90 2,0 / 8,2 → 3,4 / 10,6 m (20), 2,3 / 8,1 → 3,5 / 10,6 m (auto).
  - D1, D2, zip (12-09 15:03–15:19) – sklaida ir atstumas nuo ašies blogesni (D2 sklaida p50 1,7 → 4,9 m); tab – šuolių mažiau (61 → 32), bet tikslumas nepagerėjo.
  - Išvada: kabinoje fazė (lusto šuolių žymės ~21 %, nepažymėti šuoliai) glodinimui netinka – neįjungta.
- **BeiDou pastovūs poslinkiai**: to paties palydovo liekanos mediana įrašuose keičia ženklą (BDS37: −10,8 / +13,5 / +3,6 / −0,7 m; BDS36: +7,1 / +13,3 / +0,4 m); |mediana| BeiDou 2,9–5,4 m – kaip GPS / Galileo. Tai atspindžiai, ne orbitų ar vėlinimų klaida – taisyti orbitų pusėje nėra ką. Vienintelis nuoseklus – BDS28 +2,5…+4,9 m (mažas).

## 2026-12-09 – planšetė (GPS / Galileo be SP3 – iš BRDC)

- `LiveRtk.spp`: GPS ir Galileo palydovai, kurių SP3 neturi, skaičiuojami iš transliuojamų efemeridžių (kaip BeiDou), tas pats sistemos laikrodis; ataskaitoje – „GPS / Galileo, kurių nėra SP3, iš BRDC: N“.
- Replay planšetės kabina 13:41–14:32 (52 min., CODE ultra be G32): G32 naudotas 0 → 3 009 epochų.

| versija | slenkstis | sklaida p50 / p90 / p99 | nuo ašies p50 / p90 | šuoliai > 2 m |
|---|---|---|---|---|
| prieš | 20 | 3,4 / 9,2 / 13,2 | 7,6 / 12,6 | 10 |
| su BRDC | 20 | 2,8 / 8,9 / 11,8 | 6,1 / 12,0 | 7 |
| prieš | auto | 2,9 / 9,8 / 68,4 | 7,5 / 15,2 | 22 |
| su BRDC | auto | 2,9 / 9,6 / 73,8 | 7,8 / 14,6 | 21 |

- D1–D3 ir GSDC – identiška (juose visi palydovai SP3 yra).

## 2026-12-09 – planšetė (GnssLogger palyginimas)

- GnssLogger kodas GitHub (google/gps-measurement-tools, GNSSLogger, 2017 m. versija): `registerGnssMeasurementsCallback` be GnssMeasurementRequest, GPS_PROVIDER kas 1 s, GnssStatus, NMEA, nav. žinutės; C/N0 grafike rodomi **visi** matavimai be filtrų (be TOW, C/N0 slenksčio, aukščio). Įdiegta versija naujesnė (raktai „E:6:E1“, „E:6:E5A“) – jos kodas viešai nerastas. Slapto būdo „matyti daugiau“ nėra – skiriasi tik tai, ką Vault atmeta.
- Gyvas palyginimas planšetėje (~14:30, ta pati minutė): GnssLogger ir Vault gnss_raw.csv – **tie patys palydovai**: GPS 12, Galileo 12, GLONASS 10, BeiDou 13, SBAS 1 (GnssLogger S29 = Vault 129). Vault gauna viską, ką mato GnssLogger.
- Planšetė kabinoje (ataskaita 14:22, 30 min.): matoma 58, naudojama 44. Vault atmetimo priežastys: žemiau 10°, silpnas (< slenkstis), RAIM (atspindžiai), per mažai juostos palydovų (B1C), GAL14 nesveikas.
- **Spraga**: GPS32 (31,7 dB-Hz) nenaudojamas 98 % – „nėra orbitos“: CODE ultra SP3 jo neturi, o BRDC G32 sveikas (health 0, URA 2 m). Vault BRDC naudoja tik BeiDou, kai SP3 yra. Siūloma: GPS/Galileo palydovams, kurių nėra SP3, – transliuojamos efemeridės.
- Telefonas po perkrovimo dalija internetą (planšetė 172.18.222.33, telefonas .34); 5555 uždarytas, belaidžio derinimo prievadas 35933 – „offline“ (belaidis derinimas veikia tik prisijungus prie Wi-Fi).

## 2026-12-09 – planšetė (telefonas beveik nemato Galileo)

- Telefono (SM-S938B) Vault įrašuose Galileo: 11-15 ir 12-01 – daug (GAL ≈ GPS eilučių), 12-07 ir 12-09 naktį – 0. Šiandien kabinoje 12:54–13:12: tik E7, E21, E29 (C/N0 39–43 dB-Hz, laiko žyma iššifruota), visų **aukštis 0°**; planšetė tuo pačiu metu – 12 Galileo su aukščiais. E5a telefone nėra visai.
- Išvada: telefono lustas neturi Galileo almanacho / efemeridžių (pagalbinių PSDS/XTRA duomenų) – randa tik kelis palydovus. Vault kodas sistemų nefiltruoja; `gnss_satellite_blocklist` tuščias; dumpsys KPI nuo perkrovimo (12-05 ~22 val.) Galileo kažkada naudotas.
- Atlikta: `cmd location providers send-extra-command gps force_psds_injection` ir `force_time_injection` (priimta). **Nepadėjo**: paleidus Vault 13:52–13:54 – 3 Galileo (aukštis 0°, be TOW), 13:58–14:00 – 0; planšetė tuo pačiu metu – 13 Galileo su aukščiais.
- **Išspręsta perkrovimu** (14:06): po telefono perkrovimo GnssLogger rodo Galileo E1 ir E5a (~15 palydovų), Vault C/N0 grafike Galileo (12). Lusto Galileo sekimas „užstrigo“ po ankstesnio paleidimo; PSDS įkėlimas be perkrovimo nepadėjo. Po perkrovimo adb 5555 užsidaro.
- Telefonas: Android 17, programinė įranga 2026-11-06, paleistas iš naujo ~12-05 22 val. (galbūt atnaujinimas); Galileo dingo tarp 12-01 ir 12-07. Liko: perkrauti telefoną; jei nepadės – patikrinti kita GNSS programa (pvz. GPSTest) ir laikyti lusto programinės įrangos klaida.

## 2026-12-09 – planšetė (NLO langas: plotis tempiant už šono)

- NLO langą galima platinti / siaurinti tempiant už kairiojo ar dešiniojo krašto (±22 dp juosta, krašto viduryje – baltos rankenėlės); min. 220 dp, maks. – visas ekranas (virš kitų programų) arba programos langas; plotis išsaugomas (`sky_cal/nlo_w`).
- Virš kitų programų (padalintame ekrane, leidimas SYSTEM_ALERT_WINDOW abiejuose prietaisuose yra) langas stumdomas po visą ekraną per visas padalintas dalis ir už kraštų visomis kryptimis, kol lieka 10 % (anksčiau viršuje – ne aukščiau krašto).

## 2026-12-09 – planšetė (C/N0 grafike juostų būsena)

- Vartotojas: grafike nesimatė, kuri juosta automatiškai atmesta. `LiveRtk.bandStatus` – kiekvienos juostos („GPS12/L1“, „/L5“, „/B1C“) būsena kiekvienai epochai: naudota, „naudojama kita juosta“ (nauja `SatStats.ALT_BAND`), silpnas, RAIM, per mažai juostos palydovų, žemiau 10°, užtildyta ir kt.
- `CnoFallView`: kiekviena linijos atkarpa piešiama pagal tos sekundės būseną – ryški (naudojama), blyški (programa atmetė), pilka brūkšninė (užtildyta ranka); antraštė – 3 eilutės, tekstas sumažinamas, kad nepersidengtų. Jungiklių lange prie juostos – būsena („naudojama“ arba priežastis).
- Pataisa (vartotojas: BeiDou ties geru signalu „punktyrinė“): juosta „naudojama kita juosta“ (pvz. B1C, kai naudojamas B1I – BDS21/22/30/39 B1C 35–40 dB-Hz, stabilus) piešiama plona ryškia linija, ne blyškia kaip atmesta.
- NLO žaibavimas (linkQuality) – pagal stipriausią palydovo juostą, ne pirmą pasitaikiusį signalą. 3D užtildymo ženklelis – kaip buvo (palydovui: užtildytas, kai nepanaudota nė viena juosta).

## 2026-12-09 – planšetė (962 stebėjimas kabinoje, 11:08–11:28)

- Tildymas pagal juostas veikia dinamiškai (sprendžiama kiekvienai epochai), ataskaitoje BDS19, BDS22 kartais – „per mažai juostos palydovų“. Slenkstis automatinis, p50 29 dB-Hz.
- BeiDou su tinkamu tik B1C per epochą (1 193 epochos): 0 – 676, 1 – 389, 2 – 111, 3 – 14, 4 – 2, 5 – 1. B1C naudotas (≥ 3) tik 1 % epochų; 42 % epochų 1–2 B1C palydovai atmesti dėl ribos.
- Vault palydovų: 961 vid. 25,3 (p50 25), 962 vid. 25,2 (p50 26) – padaugėjimo praktiškai nėra.
- Idėja (nedaryta): B1C − B1I poslinkį įvertinti iš palydovų, turinčių abu signalus (~1/3 BeiDou palydovų-epochų), ir B1C matuoti su B1I laikrodžiu – tada tiktų ir 1–2 B1C palydovai be atskiro laikrodžio.

## 2026-12-09 – planšetė (BeiDou B1C kaip atskira juosta)

- Planšetė kabinoje (1.0.961, 10:21–10:28 LT): BeiDou palydovų-epochų tik B1I 2 900, B1I+B1C 2 488, **tik B1C 2 210** (laiko žyma iššifruota, C/N0 p50 26,8 dB-Hz) – iki šiol nenaudoti (Sp3V5 ėmė tik B1I). Planšetė L5 neturi – juostų atranka joje veikia tik per B1C.
- Pakeista: `Sp3V5.readRaw` – B1C (`M.prC/cnC`, `Ep.onlyC`); `LiveRtk.spp` – B1C naudojamas, kai B1I nėra / silpnas / užtildytas, savas glodinimas ir **savas imtuvo laikrodis** (`SatEp.b1c`, laikrodžio raktas sys+200 – B1C ir B1I vėlinimai skiriasi, RINEX 3 BRDC B1C TGD neturi), tik kai B1C palydovų ≥ 3; ataskaitoje eilutė „BeiDou B1C“. Atmesti dėl < 3 – nauja priežastis „per mažai juostos palydovų“ (anksčiau tokie rodyti „nėra orbitos“). `ManualMute`: juostos „L1“, „L5“, „B1C“ („BDS37/B1C“); C/N0 grafike B1C – atskira, tamsesnė linija ir jungiklis (`Sat.band`).
- Replay šiandienos planšetės kabina (2 h, be tiesos; „nuo ašies“ – nuo krano ašies):

| versija | slenkstis | sklaida p50 / p90 / p99 | nuo ašies p50 / p90 | šuoliai > 2 m | BDS naud. |
|---|---|---|---|---|---|
| 961 | 20 | 5,1 / 12,9 / 23,1 | 6,6 / 14,7 | 64 | 39 828 |
| B1C ≥ 3 | 20 | 5,1 / 12,9 / 23,1 | 6,6 / 14,7 | 64 | 40 142 |
| 961 | auto | 4,7 / 14,4 / 17,0 | 6,0 / 13,9 | 33 | 36 680 |
| B1C ≥ 3 | auto | 4,5 / 12,6 / 16,5 | 5,8 / 13,8 | 34 | 37 351 |
| B1C ≥ 2 | auto | 4,7 / 12,7 / 16,5 | 6,1 / 14,3 | 36 | 38 806 |

- D1–D3 (senesni kabinos įrašai, tik-B1C ~0,5 palyd./epochą) ir GSDC – praktiškai be pokyčio (D1 paklaida p50 0,7 → 0,6; GSDC 4,30 → 4,30 m). Paliktas ≥ 3.

## 2026-12-09 – planšetė (tildymas pagal juostas)

- Vartotojo prašymu: kiekviena palydovo juosta (L1 / B1 / G1 ir L5 / E5a / B2a) tikrinama ir tildoma atskirai – silpna juosta nebeužtildo stiprios. `Sp3V5.readRaw`: palydovai tik su L5 (be L1) – nauja `Ep.only5` (L1 keliai – RTK, glodinimas, DGNSS, kabinos mokymasis – jų nemato). `LiveRtk.spp`: palydovas naudojamas, jei tinka bent viena juosta (pirmumas L5, kaip anksčiau); „silpnas“ – tik kai silpnos abi; DGNSS L1 atsarga tik su tinkamu L1; sistemoje < 3 L5 – palydovas be tinkamo L1 praleidžiamas. NLO automatinis slenkstis (MainActivity.autoCno) ima stipriausią palydovo juostą, ne pirmą pasitaikiusią. Rankinis tildymas – kaip buvo (visam palydovui).
- Replay, telefono naktis namuose 12-08 22–24 UTC (2 h, be aukščio ribos), nuo lusto medianos:

| versija | slenkstis | p50 | p90 | p99 | sklaida p90 | šuoliai > 2 m | naud. palyd. p50 / p10 |
|---|---|---|---|---|---|---|---|
| prieš | 20 | 16,4 | 39,2 | 174,0 | 45,2 | 129 | 10 / 7 |
| pagal juostas | 20 | 14,4 | 41,6 | 82,1 | 31,4 | 35 | 12 / 9 |
| prieš | 26 | 18,2 | 64,4 | 167,1 | 70,0 | 135 | 9 / 7 |
| pagal juostas | 26 | 17,1 | 37,0 | 102,7 | 28,8 | 39 | 11 / 9 |

- GSDC (4 važiavimai su tiesa): (p50+p90)/2 4,31 → 4,30 m; S22 Ultra p50 1,47 → 1,43, p90 3,01 → 2,91 m; kiti nepakito. Planšetei (L1Only) pakeitimas nieko nekeičia.
- NLO C/N0 grafikas pagal juostas: kiekvieno palydovo L1 ir L5 – atskiros linijos (L5 šviesesnė), stulpelio skaičius – palydovų; bakstelėjus stulpelį jungiklis kiekvienai juostai („GPS12 L1“, „GPS12 L5“). `ManualMute`: juostos raktai „GPS12/L1“, „GPS12/L5“; senas viso palydovo raktas veikia kaip abi juostos (palydovo kortelės mygtukas – visas palydovas). `Sat.l5` iš GnssStatus nešlio dažnio. Programos padėtis rankinį tildymą taiko pagal juostą.
- Liko: tikrinti telefone (ataskaitoje L5 pirmumo eilutė, „silpnas“ priežasčių dalis); p50 namuose vis dar ~15 m – likusi priežastis silpni patalpos signalai, ne juostos.

## 2026-12-09 – planšetė (telefono naktinis įrašas namuose, šiukšlinės, tildymas pagal juostas)

Programos kodas nekeistas. Aukščio žymos: ~40 m – bokštinio krano kabina, ~25 m – butas 9 aukšte; naktimis nedirbama.

- Telefonas (SM-S938B, 952) 12-08 23:01 – 12-09 06:18 LT gulėjo namuose (~7,3 h), paskui nuvežtas į krano aikštelę (~2,5 km). Programoje paliktas **krano aukštis 41 m** (turėjo būti 25 m) – Vault aukštis 228,9 m elips., lusto 214,8 m (≈ 25 m buto). Programa pati rodė „be aukščio −15 m nuo įvesto“, bet riba ±49 m – taikyta visą naktį.
- Stovint: lustas sklaida p50 1,0 / p90 2,1 m, naudoja ~16 palyd.; Vault nuo lusto medianos p50 20 / p90 97 m, šuoliai > 2 m per 1 s – beveik kiekvieną epochą; Vault palydovų p50 8 (slenkstis 26 dB-Hz). Paklaida pagal palydovų sk.: 6 – p50 44 m, 7 – 28 m, 10 – 16 m, ≥ 16 – 4–5 m. RTK (be ADR) p50 4,5 m nuo lusto. Galileo telefonas nemato visai (tik GPS, GLO, BDS).
- VRS 02:03 persikūrė (ID 646 → 647/648/650/656), pozicija pasislinko 27,6 m (`tools/rtcm_base_pos.py`).
- **Tildymas pagal juostas nevyksta**: raktas ir priežastis – palydovui („GPS12“), ne signalui. Silpnumas tikrinamas tik pagal L1 (B1/G1) C/N0; L5 / B2a naudojamas tik jei palydovas praėjo L1 filtrą ir L5 ≥ slenkstis−6. Palydovas tik su L5 (be L1 matavimo) Sp3V5.readRaw neįtraukiamas visai. NLO automatinis slenkstis (MainActivity.autoCno) ima vieną C/N0 palydovui – pirmą pasitaikiusį GnssStatus įrašą (distinctBy), t. y. atsitiktinai L1 arba L5.
- Naktį (kas 10-a s): 52 411 palydovų-epochų, iš jų **11 484 (22 %) tik su L5 / B2a** (GPS 6 952, BDS 4 532), visi su iššifruota laiko žyma, C/N0 p50 23,7 dB-Hz – tinkami, bet nenaudojami. L1 silpnas, o L5 stiprus – tik 140.
- Šiukšlinės: parsiųsti 6 planšetės ir 13 telefono ZIP (11-15 … 12-07) į `irasai/siuksline` (ne repozitorijoje). Visi telefono stovėjimo įrašai su lusto fiksais: Vault 8–25 m nuo lusto medianos (lustas stovint „užšąla“ – p50 0–1,4 m, todėl tai ne tiesa, tik palyginimas).

**Liko (laukia patvirtinimo)**: replay naktinio įrašo su 25 m aukščiu ir su tik-L5 palydovais; aukščio ribos atmetimas, kai GNSS aukštis skiriasi > ~10 m; tildymas / svoris pagal juostą, ne pagal palydovą.

## 2026-12-09 – planšetė (bazės 1005 pozicijos patikra)

Programos kodas nekeistas. Naujas `tools/rtcm_base_pos.py` (išvestyje tik stoties ID, laikai, atstumai – be koordinačių).

- `irasai/2026-12-02_kabina`: VRS pozicija (1005) keitėsi du kartus, kai NTRIP sukūrė naują VRS su nauju ID: stotis 68 (21:15–21:47 UTC) → 77 (21:47–21:57, 4,95 m nuo 68) → 86 (21:58–05:26, 3,88 m nuo 68). Fizinė stotis (1032, ID 1025) visą laiką ta pati.
- Nuo 21:58 iki įrašo pabaigos bazės pozicija pastovi – apima ir mūsų FIX (03:40–03:59), ir RTKLIB palyginimą (04:59–05:27).
- 12-08 RTKLIB bandymas naudojo stoties 86 poziciją (`ref pos` .pos antraštėje sutampa su 86) – teisinga.
- **Hipotezė paneigta**: bazės pozicijos kaita RTKLIB FIX sklaidos (p50 7,1 m) nepaaiškina. Tikėtina priežastis – roverio duomenų kokybė kabinoje (atspindžiai), ne bazė.
- Kodas: `Rtk.kt` (replay) bazės poziciją saugo kiekvienai epochai, `LiveRtk.kt` ima naujausią 1005 ir pereina prie naujos stoties po > 5 s tylos. Ar pasikeitus stočiai LiveRtk float filtras paleidžiamas iš naujo – nepatikrinta (šiame įraše keitimai buvo ~6 val. prieš FIX, todėl įtakos neturėjo).

**Liko**: roverio RINEX visam įrašo laikui; RTKLIB/Vault palyginimas lauke žinomame taške; 3–5 sesijos; ADR slenkstis po tikros atskaitos.

## 2026-12-08 – planšetė (eksperimentas: ADR šuoliai ir RTKLIB demo5)

Programos kodas (MainActivity, pseudoatstumai, Rtk.kt) nekeistas. Nauji: `tools/adr_slip_check.py`, `tools/rtklib_vs_vault.py`. Duomenys tik vienas įrašas (`irasai/2026-12-02_kabina`), ne 3–5 sesijos – todėl skaičiai preliminarūs.

**1. ADR šuoliai**
- Google (`opensource/ProcessAdr.m`, `GpsAdrResiduals.m`): galioja tik bit 0 (VALID); RESET (bit 1) – fazės atskaitos iš naujo; CYCLE_SLIP (bit 2) nenaudojamas kaip sprendimas – šuolis aptinkamas iš ΔADR−∫Doplerio liekanos. Mūsų Rtk.kt: VALID, RESET, SLIP vėliavos + TDCP tarp palydovų + Doplerio patikra (|liekana| > 1 m).
- Lustas (MT6686) SLIP vėliavą nustato ~21 % ADR matavimų (15 k iš ~70 k porų), RESET – vos keli. Tai per dažnai, kad vėliavai būtų galima tikėti be patikros.
- Mūsų Doplerio detektorius (paprastas, kaip Rtk.kt patikra per 1 s): ΔADR ≈ ∫ṙ dt, nuolydis 0,97, švarių porų mediana 0,04 m, bet p10/p90 ±17 m (tik 14 % porų < 1 m). Bendras laikrodžio narys (mediana per 0,1 s) sumažina iki ±10 m – vis dar per didelis, kad L1 ciklas (0,19 m) būtų matomas. Išvada: 1 m slenkstis 1 s intervale pažymi ~85 % porų – suveikimai nėra patikimi.

| slenkstis | mūsų suveikimų | sutapo su lustu (±1,5 s) | lustas pažymėjo, mes ne | mūsų be lusto |
|---|---|---|---|---|
| 0,5 m | 63 972 | 18 850 | 1 846 | 41 909 |
| 1,0 m | 59 830 | 18 038 | 2 658 | 39 339 |
| 2,0 m | 53 027 | 16 564 | 4 132 | 34 963 |

Be tikros atskaitos (nežinomas tiesos šuolių skaičius) negalima pasakyti, kas teisingas – lentelė rodo tik apimtį. Pataisos (pvz., ±1 m liekanos → 3σ nuo bendro nario) nekomituota, laukiama patvirtinimo.

**2. RTKLIB demo5 (rtklibexplorer/RTKLIB, `rnx2rtkp`/`convbin` sukompiliuoti)**
- Konfigūracija: L1, GPS+GAL (navsys 9), kinematic, fix-and-hold, ratio 3, elmask 15, SP3 + BRDC (dienos 335–336), bazė iš gnss_rtcm.csv per convbin.
- Sutapimas laiku: tik 1 615 epochų (roveris nuo 12-02 04:59:33; FIX mūsų – 03:40–03:59, be roverio RINEX).
- Mūsų FIX abiejuose: 0; tik RTKLIB FIX: 92; nei vieno FIX: 1 523. RTKLIB išvestis: Q1 95, Q2 1 357, Q4 175.
- RTKLIB FIX epochos išsibarsčiusios apie savo medianą: p50 7,1 m, p90 17,2 m – tai nėra tikras FIX. Mūsų ir RTKLIB sprendiniai skiriasi: Q1 p50 10,5 m, Q2 p50 5,5 m.
- Hipotezė (dar nepatikrinta): RTCM 1005 bazės pozicija gali kisti (dekodavimas rodo kelias reikšmes, skirtumai metrų eilės) – o RTKLIB naudoja vieną iš antraštės. Patikrinti reikia prieš bet kokią išvadą apie RTK.
- Išvada: RTKLIB šiuose duomenyse nepatikimas kaip atskaita; mūsų FIX negalima patvirtinti nei paneigti (nėra žinomo taško ir tinkamo laiko sutapimo).

**Liko**: antras įrašas su roverio RINEX visam laikui (ne tik 04:59–05:27); bazės 1005 pozicijos patikra; 3–5 sesijos; ADR detektoriaus slenkstis po tikros atskaitos.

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
