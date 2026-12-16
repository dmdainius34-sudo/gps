# CLAUDE.md

Android GNSS programa (`lt.example.gnss`), Kotlin, viena veikla `app/src/main/java/lt/example/gnss/MainActivity.kt`.

## Repozitorija ir build

- Moduliai: `:app` (Vault), `:north` (Šiaurė), `:projektai` (Projektai – atskira programa: Vault NLO „Projektai“ kopija; failai PlanView/PhotoPlan/Crane3D/CraneGl/CraneEditPanel/CraneControlBar/ObjectStore – kopijos iš `app`, taisyti abiejose; modelių .bin kopijos `projektai/src/main/assets`).

- Darbo šaka `claude/screens-workflow-setup-9rqg9v`; GitHub `dmdainius34-sudo/gps` (paskyra atkurta) ir GitLab `gitlab.com/dmdainius34/gps` – ta pati šaka abiejose.
- Įprastai push tik į GitHub. Į GitLab siųsti **tik kai vartotojas aiškiai paprašo** – taupyti GitLab CI minutes. GitLab rakto aplinkoje **nėra** (remote `gitlab` nesukonfigūruotas, projektas privatus).
- Build: GitHub `.github/workflows/build.yml` ir GitLab `.gitlab-ci.yml` – vienetų testai ir `app-debug` APK artifact. Vietoje (Termux/proot) Android SDK ir Gradle nėra – kompiliuojama tik CI.

### GitHub raktas

- Fine-grained token (`github_pat_…`) tik repozitorijai `dmdainius34-sudo/gps`; teisės: **Contents – Read and write** (push), **Actions – Read-only** (artifact atsisiuntimas), Metadata – Read-only.
- Laikomas `~/.git-credentials` (proot Debian `root`, `chmod 600`), `git config --global credential.helper store` – `git push` veikia be papildomų veiksmų.
- Raktą rodyti, kopijuoti ar rašyti į failus/commit **draudžiama**; API užklausoms skaityti iš `~/.git-credentials` į kintamąjį.
- Jei push grąžina 403 „Permission denied“ – raktui trūksta Contents: Read and write (vartotojas pataiso rakto nustatymuose, raktas nesikeičia).
- APK į planšetę: Actions API (`/actions/runs?head_sha=…` → `/runs/{id}/artifacts` → `app-debug` zip) atsisiųsti į scratchpad, tada `adb install -r` (duomenys išlieka).

## Įrenginys ir GPS sprendinys

- Planšetė Samsung SM-X926B (MediaTek MT6686) navigacinių žinučių nesiunčia, todėl GPS sprendiniui naudojamos SP3 orbitos.
- `Sp3Reader.kt`, `Sp3Solver.kt` – kol kas tik testui, pavyzdžiai `samples/`.
- Įrašymas fone: `NavRecordService`, `SessionFiles`, `GapLog`.

## Telefono ir planšetės sesijos

- Sesijos vyksta dviejuose įrenginiuose (telefonas ir planšetė); bendra tik repozitorija.
- Sesijos pradžioje: `git pull --ff-only`, tada perskaityk `SESIJOS.md` ir `git log --oneline -10` (ypač `Vault:` ir `RTK:` commit).
- Po pakeitimų ar svarbaus radinio: viršuje `SESIJOS.md` įrašyk `## DATA – telefonas|planšetė` su trumpais punktais, commit ir push į GitHub kartu su darbu.

## Ateities idėjos

- `IDEJOS.md` – atidėti darbai (krano apribojimas programos padėtyje ir kt.); daryti tik vartotojui paprašius.

## Ekrano nuotraukos (NEVEIKIA)

Workflow `.github/workflows/screens.yml` neveikia: GitHub paskyra sustabdyta, o GitLab nemokami serveriai emuliatoriaus ekrano nuotraukų daryti negali. Toliau – tik ankstesnės sąrankos aprašas.

- Workflow (tik `workflow_dispatch`), įvestis `mode`:
  - `shot` (numatytasis) – `shot.png`, 540 px pločio;
  - `video` – `sheet.png`, 6 kadrų lapas (fps=1, tile=6x1, scale=360:-1).
- Fiksavimą atlieka `tools/capture.sh [shot|video] [katalogas]`.
- Rezultatas – artifact `gnss-screens`; atsisiųsti į `screens/`.

## Taisyklės

- Vienoje iteracijoje – ne daugiau kaip **vienas** workflow paleidimas.
- Vienoje iteracijoje peržiūrai – ne daugiau kaip **3** nuotraukos.
- Nekeisk `MainActivity.kt`, jei to aiškiai neprašoma.
- Nekeisk pseudoatstumų, fiksų, žvaigždžių, palydovų rodymo, Žemės, stabilizacijos, geoido, pariteto kodo ir CSV formatų, jei to aiškiai neprašoma.

## Atsakymų stilius

- Dirbk be ilgų komentarų; visą darbą (kodas, kompiliavimas, testai) atlik tyliai, be tarpinių pranešimų.
- Galutiniame atsakyme pateik tik:
  - ar build pavyko;
  - APK artifact pavadinimą (`app-debug` iš `.gitlab-ci.yml`);
  - vieną eilutę apie pakeitimus.
- Ekrano kopijų nežiūrėk ir jų nepasakok, nebent tai tiesiogiai paprašyta.
- Jei build nukrenta – pateik tik klaidos eilutę (`e:` arba `FAILURE`).
