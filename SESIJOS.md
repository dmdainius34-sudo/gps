# SESIJOS.md – bendras telefono ir planšetės sesijų žurnalas

Naujausi įrašai viršuje. Formatas: `## DATA – įrenginys` ir trumpi punktai (kas pakeista, kas sužinota, kas liko).

## 2026-12-05 – telefonas

- Sukurtas šis žurnalas; `CLAUDE.md` papildytas sinchronizavimo taisykle.
- Telefono `/vendor/etc/gnss_antenna_info.conf` – gamintojo šablono reikšmės (PCO 1.2/3.4/5.6 mm, L1 ir L2), ne tikra kalibracija; L5 įrašo nėra. `gps.conf` visi `RF_LOSS_*` = 0. Planšetės (SM-X926B) antenos konfigūracija dar netikrinta.
- Telefone proot aplinkoje `getprop`/`dumpsys` neleidžiami; `adb devices` tuščias.

## 2026-12-04 – ankstesnės sesijos (iš git istorijos)

- `573f2c2` Vault: šilimo metu mažai palydovų turinčios epochos nevidurkinamos; sąžiningas tikslumas ne mažesnis už nuotolį nuo 30 s neišlygintų medianos.
- `c13c2aa` RTK: FIX neleidžiamas stiprių atspindžių aplinkoje; ultra orbitos atnaujinamos kas 6 val.
