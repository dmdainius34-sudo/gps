package lt.example.projektai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Bokštinių kranų 3D modeliai ant plano (vartotojo SketchUp → Collada, supaprastinta, assets/crane.bin – du detalumo lygiai).
 * Kranų gali būti keli (objekte būna iki ~11). Kiekvienas: vieta, krano aukštis Ho (nuo pagrindo iki sukimosi pradžios), strėlės ir uodegos ilgiai (m), strėlės kryptis.
 * „Mano“ kranas (planšetė jo kabinoje) – strėlės azimutas = planšetės kryptis + kalibruotas kampas; kiti – nustatyta kryptis.
 * Piešia PlanOverlayView (dvigubo tikslumo projekcija kaip PGD plano), visų kranų trikampiai kartu, tolimesni pirmiau.
 *
 * crane.bin: "CRN2", tada 2 tinklai (detalus, grubus): n; kiekvienam trikampiui 9 float (x, y, z) + RGB + požymis (1 – sukasi).
 * Vietinė sistema: x – skersai strėlės, y – išilgai (+ strėlė, − uodega), z – aukštyn, m; ašis (0, 0).
 * Besisukančios dalies z – nuo sukimosi lygio (m); stiebo z – dalis 0..1; rūšis 6 – nesisukanti bokšto viršaus dalis (atraminio žiedo
 * pagrindas, montažinės aikštelės), z metrais nuo sukimosi lygio (≤ 0).
 */
object Crane3D {
    const val CORE = 1.0

    /**
     * Krano modelis: failas ir jo matmenys (m; besisukančios dalies aukščiai – nuo sukimosi lygio, y – išilgai strėlės nuo ašies).
     * Stiebo z: norm – dalis 0..1 (ištempiama iki sukimosi aukščio − mastTop), kitaip metrai: iki base – nekinta (važiuoklė), virš – ištempiama iki slew0 → slew.
     */
    class Model(val name: String, val file: String, val jib0: Double, val tail0: Double, val cab0: Double,
                val cwOut: Double, val loadBot0: Double, val hookTop0: Double, val ropeTop: Double, val trolley0: Double,
                val norm: Boolean, val base: Double, val slew0: Double, val jibZ: Double, val tailZ: Double, val apexH: Double,
                val defH: Double, val defJib: Double, val defTail: Double, val rail: Boolean,
                /** Stiebo plotis modelyje, m (keičiamas pagal projektą – bokšto kvadratas brėžinyje). */
                val mastW: Double,
                /** Numatytas bokšto plotis, m (iš projekto). */
                val defTw: Double = mastW,
                /** Stiebo grotelių viršus žemiau sukimosi lygio, m (tarp jų – nesisukantis atraminio žiedo pagrindas, rūšis 6). */
                val mastTop: Double = 0.0,
                /** Kėlimo būgno ašis modelyje (y, z nuo sukimosi lygio); NaN – būgno nėra (rūšis 9 nesisuka). */
                val drumY: Double = Double.NaN, val drumZ: Double = Double.NaN,
                /** Papildomos strėlės sekcijos (~5 m; rūšys 21…): 40 m konfigūracija – be jų, kiekviena +5 m; galas – rūšis 30. */
                val jibOpt: DoubleArray = DoubleArray(0),
                /** Bazinės konfigūracijos siekis, m (be papildomų sekcijų): kiekviena +5 m rodo dar vieną sekciją (CTT-331 – 40, CTT-181 – 35). */
                val jibBase: Double = 40.0,
                /** Galo variantas: nuo tiek papildomų sekcijų rodomas žemesnis (rūšis 31); aukščiai tipHi / tipLo (m virš apatinių juostų) ir galo ilgis / aukštis lyno skridiniui. */
                val tipSwitch: Int = 2, val tipHi: Double = 2.01, val tipLo: Double = 1.68, val tipLen: Double = 2.26, val tipEnd: Double = 1.30,
                /** Kėlimo būgnas juda kartu su uodegos galu (CTT-331 – gale); false – prie bokšto (CTT-181), uodegos ilgis jo nekeičia. */
                val drumTail: Boolean = true,
                /** Karučio gervės būgno ašies y modelyje (CTT-331 – virš kabinos 2,2; CTT-181 – už kabinos). */
                val tdY: Double = 2.2,
                /** Karučio gervės būgno ašies z (m nuo sukimosi lygio); NaN – ropeTop + 1,0. */
                val tdZ: Double = Double.NaN,
                /** Viršutinis (būgno lyno) skridinys strėlės viduje: y (m), z virš strėlės apačios, lyno x prie jo (iš galo / į būgną). */
                val tsY: Double = 3.2, val tsZ: Double = 1.95, val tsX1: Double = 0.2, val tsX2: Double = -0.1,
                /** Strėlės galas už nominalaus siekio (c.jib – kablys ties ribotuvu), m: visiems 1,5 (Terex brėžinys: kablys 65 m, strėlės galas 66,5 m). */
                val tipOff: Double = 1.5,
                /** Kėlimo skridinių bloko poslinkis į priekį (m) lyginant su CTT-331 (2,6 / 1,6 / 3,2 m nuo ašies). */
                val pulShift: Double = 0.0,
                /** Matavimui (📏): papildomų sekcijų (rūšys 21…) numeriai, bazinės strėlės sekcijų numeriai ir jų galai (y modelyje, m). */
                val optNames: List<String> = emptyList(), val baseNames: List<String> = emptyList(), val baseEnds: DoubleArray = DoubleArray(0)) {
        var mesh: Array<Mesh> = emptyArray()
    }
    private val JIB_OPT = doubleArrayOf(5.28, 5.26, 5.23, 5.18, 5.16, 5.13, 5.11)   // sekcijos 7…13 (Arcomet)
    private val JIB_OPT_181 = doubleArrayOf(5.22, 5.2, 5.2, 5.2, 5.2, 5.2)   // sekcijos 5…10 (Terex CTT 181B-8)
    val MODELS = arrayOf(
        // stacionarus „Flat Top“ (pagal Terex CTT 331-16 HD23 lankstinuką ir nuotraukas) – sugeneruotas tools/crane_models/flat_top_gen.py;
        // aukštis (defH) – projekto Ho: nuo pagrindo iki sukimo guolio (viršutinio, sukamo masyvaus žiedo apačios; vartotojas 2026-12-14);
        // nesisuka apatinis masyvus žiedas tiesiai ant bokšto sekcijos (0,85 m; vartotojo kranas be TSK 212), sukasi: viršutinis žiedas 0,8 + Cab Tower Section 3,61 m; kabinos grindys Ho + 2,25 m
        // DVP „Visorių g. 27“ (M ~1:500): CTT-331 (brėžinyje klaidingai „CTT-332“, vartotojas 2026-12-14) – Lstr 45 m, Ho 39,45 m, bokštas 1,76 m, uodega ~19,9 m;
        // CTT-181 – Lstr 45 / 40 m, Ho 32,9 / 21,1 m, bokštas 1,90 m, uodega ~15,4 m. Abu – „Flat Top“ modelis.
        Model("CTT-331", "crane_ft.bin", 43.35, 17.0, 2.25, -18.0, -8.01, -6.0, 3.96, 25.0, true, 0.0, 1.0, 5.51, 4.16, 6.73, 39.45, 45.0, 19.9, false, 2.44, 2.44, 0.85, -15.98, 5.51, JIB_OPT, tdY = 5.8, tdZ = 4.81, tsY = 6.7, tsX1 = -0.05, tsX2 = -0.05,
            // lankstinukas CTT 331-16 HD23: 40 m = sekcijos 14+15+4+5+6 + galas P1, kiekviena +5 m – sekcijos 7…13 (iki 75 m);
            // kablys (karučio centras) prie ribotuvo – 1,3 m iki strėlės galo (CTT-181 – 1,5 m: 65 + 1,5 = 66,5 m); galas P1 modelyje 1,3 m – karutis sustoja ties jo pradžia
            // brėžinys: 7 sekcija žemėja 2,18→1,85 – 45 m strėlės galas jau žemas (tipSwitch 1); galai nukirsti stačiai (tipEnd NaN);
            // P1 – galo uždarymas su skridiniu (ne santvara): paskutinė sekcija baigiasi ties kablys + 1,3 m, P1 už jos (jib0 = sekcijų galas)
            jibBase = 40.0, tipOff = 1.3, tipLen = 1.3, tipSwitch = 1, tipEnd = Double.NaN,
            optNames = listOf("7", "8", "9", "10", "11", "12", "13"), baseNames = listOf("14", "15", "4", "5", "6"), baseEnds = doubleArrayOf(7.18, 17.39, 22.77, 33.06, 43.35)),
        Model("Bėginis", "crane_rail.bin", 31.14, 18.28, 1.4, -16.24, -3.35, -2.3, 0.8, 9.1, false, 3.92, 14.5, 2.2, 1.4, 7.9, 14.5, 31.1, 18.3, true, 2.99),
        // CTT-181/B-8 TS21 (Terex dalių sąrašas ir nuotraukos 2026-12-15; tools/crane_models/ctt181_gen.py): bokštas TS21 2,1 m (brėžinyje 1,90), strėlė 1,11 m pločio,
        // bazinė 35 m = sekcijos 22 + 23 + 24 + 25 + galas, papildomos 5…10 (+5 m iki 65 m), uodega 15,4 m, gervė prie bokšto
        Model("CTT-181", "crane_181.bin", 36.7, 15.4, 1.15, -15.4, -8.01, -6.0, 3.25, 20.0, true, 0.0, 1.0, 4.8, 3.45, 5.93, 32.9, 45.0, 15.4, false, 2.10, 2.10, 0.6, -5.2, 4.4, JIB_OPT_181,
            jibBase = 35.0, tipSwitch = 2, tipHi = 1.63, tipLo = 1.13, tipLen = 1.5, tipEnd = Double.NaN, drumTail = false, tdY = -3.2, tipOff = 1.5, pulShift = 1.8,
            optNames = listOf("5", "6", "7", "8", "9", "10"), baseNames = listOf("22", "23", "24", "25"), baseEnds = doubleArrayOf(5.8, 16.1, 26.4, 36.7)),
        // Liebherr 290 HC (1983 m. lankstinukas, vartotojo PDF 2026-12-16; tools/crane_models/liebherr290_gen.py): bokštas 2,3 m, strėlė 31,7…70 m, uodega 22,7 m
        Model("LH 290 HC", "crane_290.bin", 55.59, 22.7, 0.6, -22.7, -8.01, -6.0, 2.85, 25.0, true, 0.0, 1.0, 4.235, 3.01, 12.1, 30.0, 48.3, 22.7, false, 2.30, 2.30, 1.9, -15.8, 4.47,
            tipOff = 1.5, drumTail = true))
    /** Mygtukų tvarka kortelėje. */
    val MODEL_ORDER = intArrayOf(0, 2, 3, 1)
    fun md(c: C) = MODELS[c.model.coerceIn(0, MODELS.size - 1)]
    const val DEF_LAT = 54.7400170; const val DEF_LON = 25.2545162      // išmatuotas bokšto centras (ETRS89, 2026-12-10)

    class C(var id: Int, var lat: Double, var lon: Double,
            /** Krano aukštis Ho, m: nuo pagrindo (kur kranas stovi) iki sukimosi pradžios (atraminio žiedo); kabina ir strėlė – virš jo. */
            var h: Double = 19.5, var jib: Double = 40.0, var tail: Double = 17.0,
            /** Strėlės azimutas (°), kai ne „mano“. */
            var az: Double = 0.0,
            /** Gali suktis su planšete – kai planšetė prie šio bokšto (≤ NEAR m). */
            var own: Boolean = true,
            /** Strėlės kryptis − planšetės kryptis šio krano kabinoje (°); NaN – bendras offset. */
            var off: Double = Double.NaN) {
        /** Modelis (MODELS indeksas). */
        @Volatile var model = 0
        /** „Projektai“ (followMode): kranas sukasi su planšetės kryptimi (varnelė) – be vietos sąlygos; vienu metu – vienas. Vault nenaudoja. */
        @Volatile var follow = false
        /** Bokšto plotis, m (NaN – modelio). */
        @Volatile var tw = Double.NaN
        /** Bokšto (stiebo kvadrato) pasukimas, ° nuo šiaurės (pagal laikrodžio rodyklę); 0..90. */
        @Volatile var trot = 0.0
        /** Kabina dešinėje bokšto pusėje, žiūrint išilgai strėlės (strėlė į E – kabina pietuose); numatyta. false – kairėje (modelio pradinė). */
        @Volatile var cabR = true
        /** 360° sukimas (▶): pradžios laikas (0 – nesisuka) ir kryptis tada; neišsaugoma. */
        @Volatile var spinT0 = 0L
        var spinAz0 = 0.0
        /** Kablio poslinkis nuo modelio padėties (m, + aukštyn), išsaugomas; animacija – hookFrom → hookTo nuo hookT0. */
        var hook = 0.0
        var hookFrom = 0.0; var hookTo = 0.0; @Volatile var hookT0 = 0L
        /** Karučio (vežimėlio) atstumas nuo ašies, m; NaN – kaip modelyje. */
        @Volatile var tr = Double.NaN
        /** Kranas ant bėgių: bėgių kryptis (°) ir nuvažiuota nuo pastatymo vietos (m, + bėgių kryptimi). */
        @Volatile var rail = false; @Volatile var railAz = 0.0; @Volatile var railPos = 0.0
    }
    /** Sukimo greitis ▶ režime, °/s (apsisukimas per 60 s). */
    const val SPIN_DPS = 24.0
    // krovinys modelyje (m nuo sukimosi aukščio): apačia, kablio viršus, lyno viršus (vežimėlio blokas)
    /** Atsvarų išorinis kraštas modelyje (m); piešiant pastumiami, kad baigtųsi uodegos gale (ne ištempiami). */
    /** Kablio greitis animacijoje, m/s. */
    const val HOOK_MPS = 6.0
    /** Pakeisti modelį: matmenys – naujo modelio numatytieji, bėginis – ant bėgių. */
    fun setModel(c: C, m: Int) {
        if (c.model == m) return
        c.model = m; val M = md(c); c.h = M.defH; c.jib = M.defJib; c.tail = M.defTail; c.tr = Double.NaN; c.hook = 0.0; c.hookT0 = 0L
        c.rail = M.rail; if (!c.rail) c.railPos = 0.0; c.tw = Double.NaN
    }
    /** Bokšto (stiebo) plotis, m. */
    fun towerW(c: C) = if (c.tw.isNaN()) md(c).defTw else c.tw
    /** Kiek kablys gali pakilti: viršus ~0,6 m po vežimėlio bloku. */
    fun hookMax(c: C) = md(c).let { it.ropeTop - 0.6 - it.hookTop0 }
    /** Kiek nuleisti, kad krovinio apačia būtų ant žemės (ortofoto). */
    fun hookMin(c: C) = md(c).let { -(c.h + it.loadBot0) }
    fun hookDz(c: C): Double {
        if (c.hookT0 == 0L) return c.hook
        val t = (System.currentTimeMillis() - c.hookT0) / 1000.0
        val d = c.hookTo - c.hookFrom; val s = HOOK_MPS * t
        if (s >= kotlin.math.abs(d)) { c.hook = c.hookTo; c.hookT0 = 0L; return c.hook }
        return c.hookFrom + kotlin.math.sign(d) * s
    }
    fun hookMoving(c: C) = c.hookT0 != 0L
    /** Karučio vieta nuo ašies (m). */
    /** „Strėlė“ (c.jib) – didžiausias kablio siekis (Lstr, brėžinio apskritimas); konstrukcija – dar JIB_TIP m toliau. */
    const val JIB_TIP = 1.5   // karutis (±0,8 m) kraštinėje padėtyje – dar ~0,7 m strėlės gale (vartotojas)
    /** Kiek papildomų strėlės sekcijų rodoma pagal siekį (Arcomet: 40, 45 … 75 m – 8 ilgiai). */
    fun nOpt(c: C): Int = md(c).jibOpt.let { if (it.isEmpty()) 0 else kotlin.math.round((c.jib - md(c).jibBase) / 5.0).toInt().coerceIn(0, it.size) }
    fun optShift(c: C): Double { val o = md(c).jibOpt; var s = 0.0; for (i in 0 until nOpt(c)) s += o[i]; return s }
    fun kjOf(c: C) = (c.jib + md(c).tipOff - CORE) / (md(c).jib0 + optShift(c) - CORE)
    fun trolleyY(c: C) = if (c.tr.isNaN()) stretch(md(c).trolley0, kjOf(c), 1.0) else c.tr.coerceIn(TR_MIN, c.jib)
    const val TR_MIN = 3.0
    /** Bokšto vieta dabar (pastatymo vieta + nuvažiuota bėgiais). */
    fun posOf(c: C): DoubleArray {
        if (!c.rail || c.railPos == 0.0) return doubleArrayOf(c.lat, c.lon)
        val a = Math.toRadians(c.railAz)
        return doubleArrayOf(c.lat + c.railPos * cos(a) / 111_320.0, c.lon + c.railPos * sin(a) / (111_320.0 * cos(Math.toRadians(c.lat))))
    }
    // ---- valdymas kryžiukais (laikant – juda) ----
    fun moveHook(c: C, dm: Double) { c.hook = (hookDz(c) + dm).coerceIn(minOf(hookMin(c), hookMax(c)), hookMax(c)); c.hookT0 = 0L }
    fun moveTrolley(c: C, dm: Double) { c.tr = (trolleyY(c) + dm).coerceIn(TR_MIN, c.jib) }
    fun moveRail(c: C, dm: Double) { if (!md(c).rail) return; c.railPos = (c.railPos + dm).coerceIn(-500.0, 500.0) }
    fun slew(c: C, dDeg: Double, devHead: Double) {
        val a = azOf(c, devHead) + dDeg
        if (spinning(c)) c.spinAz0 += dDeg else c.az = ((a % 360) + 360) % 360
    }
    /** Kelti (up) arba leisti iki žemės; jei jau juda ta kryptimi – sustabdyti. */
    fun hookGo(c: C, up: Boolean) {
        val cur = hookDz(c); val tgt = if (up) hookMax(c) else hookMin(c)
        if (hookMoving(c) && (c.hookTo > c.hookFrom) == up) { c.hook = cur; c.hookT0 = 0L; return }
        c.hookFrom = cur; c.hookTo = tgt; c.hookT0 = System.currentTimeMillis()
    }
    /** Krovinio apačios aukštis virš žemės, m. */
    fun loadAgl(c: C) = md(c).let { c.h + it.loadBot0 + hookDz(c) }
    /** Kabinos grindų aukštis virš pagrindo, m. */
    fun cabFloor(c: C) = c.h + md(c).cab0
    fun spinning(c: C) = c.spinT0 != 0L
    fun toggleSpin(c: C, devHead: Double) {
        if (spinning(c)) { c.az = azOf(c, devHead); c.spinT0 = 0L }
        else { c.spinAz0 = azOf(c, devHead); c.spinT0 = System.currentTimeMillis() }
    }

    /** Planšetė laikoma „šiame krane“, kai Vault vieta ≤ NEAR m nuo bokšto ašies (išeina > FAR m). */
    const val NEAR = 12.0
    const val FAR = 20.0
    /** Grubus krano modelis piešiamas tik kai mastelis < LOD_PXM px/m (strėlė 45 m < ~68 px). */
    const val LOD_PXM = 1.5
    /** Kranas, kuris dabar sukasi su planšete (artimiausias), arba null. */
    @Volatile var activeId: Int? = null
        private set
    @Volatile var activeDist = Double.NaN
        private set
    fun distTo(c: C, la: Double, lo: Double) = hypot((lo - c.lon) * 111_320.0 * cos(Math.toRadians(c.lat)), (la - c.lat) * 111_320.0)
    /** Atnaujina, kuris kranas sukasi su planšete (pagal Vault vietą). */
    /** true („Projektai“): sukasi kranas su varnele (C.follow) – planšetės vietos nereikia; false (Vault): artimiausias ≤ NEAR m pagal vietą. */
    @Volatile var followMode = false
    fun updateActive(devHead: Double) {
        if (followMode) {
            val t = if (devHead.isNaN()) null else list.firstOrNull { it.follow }
            if (t?.id != activeId) {
                // išeinantis kranas lieka paskutinėje kryptyje
                activeId?.let { byId(it) }?.let { c -> if (!devHead.isNaN()) c.az = (((devHead + offOf(c)) % 360) + 360) % 360 }
                activeId = t?.id
            }
            activeDist = if (t != null) 0.0 else Double.NaN
            return
        }
        val p = LiveRtk.ownPos()
        if (p == null) return   // vietos nėra – paliekama, kaip buvo
        var best: C? = null; var bd = Double.MAX_VALUE
        for (c in list) if (c.own) { val d = distTo(c, p[0], p[1]); if (d < bd) { bd = d; best = c } }
        val cur = activeId?.let { byId(it) }?.takeIf { it.own }
        val curD = cur?.let { distTo(it, p[0], p[1]) } ?: Double.MAX_VALUE
        val next = when {
            cur != null && curD <= FAR && !(best != null && best !== cur && bd < NEAR && bd < curD - 5.0) -> cur
            best != null && bd <= NEAR -> best
            else -> null
        }
        if (next?.id != activeId) {
            // išeinantis kranas lieka paskutinėje kryptyje
            cur?.let { c -> if (!devHead.isNaN()) c.az = (((devHead + offOf(c)) % 360) + 360) % 360 }
            activeId = next?.id
        }
        activeDist = next?.let { distTo(it, p[0], p[1]) } ?: (best?.let { bd } ?: Double.NaN)
    }
    fun offOf(c: C) = if (c.off.isNaN()) offset else c.off

    @Volatile var on = false
    /** Vaizdo pasvirimas (renderis): akies z po pasukimo apie X ašį per (0, 0, tPz). */
    @Volatile var tS = 0.0; @Volatile var tC = 1.0; @Volatile var tPz = 0.0
    @Volatile var list: List<C> = emptyList()
    /** „Mano“ krano strėlės azimutas = planšetės kryptis + offset (°). */
    @Volatile var offset = 0.0
    @Volatile var calibrated = false
    @Volatile var lastAz = 0.0

    /** kind: 0 – bokštas, 1 – sukasi, 2 – kablys su kroviniu (juda aukštyn / žemyn), 3 – lynas (tempiasi). */
    class Mesh(val n: Int, val pos: FloatArray, val col: IntArray, val kind: ByteArray)

    class Scr(val v: FloatArray, val c: IntArray, val cnt: Int, val hl: List<FloatArray> = emptyList(), val ht: List<FloatArray> = emptyList())
    @Volatile var scr: Scr? = null

    /**
     * OpenGL piešimui (gylio buferis, apšvietimas, šešėlis): v – po 13 float viršūnei (kirpimo x y w – suskaičiuota dvigubu tikslumu,
     * akies x y z, normalė, spalva r g b, blizgesys), s – šešėlio trikampiai (kirpimo x y w), L / up – Saulės ir „aukštyn“ kryptys
     * akies sistemoje, near / far – gylio ribos (w vienetais). GPU float tikslumo nepakanka kamerai su dideliais nariais –
     * projekcija daroma čia (kitaip viršūnės „išsprogdavo“ į juostas). Kirpimo ir akies koordinatės – metrais (gaublyje 1 m ≈ 4·10⁻⁸
     * vieneto: tokie maži w GPU sutraukdavo kranus į mažyčius), cam – tikroji kameros vieta akies sistemoje (pasvirus vaizdui ji
     * ne koordinačių pradžioje – nuo jos skaičiuojama, į kurią pusę atsukta sienelė, ir blizgesys).
     */
    class Gl(val v: FloatArray, val nv: Int, val s: FloatArray, val ns: Int, val L: FloatArray, val up: FloatArray, val near: Float, val far: Float, val sun: Boolean,
             val cam: FloatArray = FloatArray(3), val ref: FloatArray? = null)
    /** Šešėlis ant žemės (vartotojas: nereikia) – išjungtas. */
    const val SHADOWS = false
    @Volatile var gl: Gl? = null
    /** Saulės kryptis ENU (rytai, šiaurė, aukštyn; vienetinė) – nustato MainActivity; null – numatyta šviesa. */
    @Volatile var sunEnu: DoubleArray? = null
    private class FB(n: Int) { var a = FloatArray(n); var n = 0
        fun add(x: Float) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = x } }
    /** Bokštų vietos ekrane (id, apačia x y, viršus x y) – ilgam palaikymui. */
    @Volatile var hits: List<FloatArray> = emptyList()

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE)
        on = p.getBoolean("on", false)
        offset = p.getFloat("offset", 0f).toDouble(); calibrated = p.getBoolean("cal", false)
        if (PosFilter.yTo == 0L) p.getString("yel", null)?.split(',')?.takeIf { it.size == 4 }?.let { a ->
            PosFilter.yLat = a[0].toDouble(); PosFilter.yLon = a[1].toDouble(); PosFilter.yFrom = a[2].toLong(); PosFilter.yTo = a[3].toLong() }
        // modeliai v2: geltonas (senas 0) pašalintas, „Flat Top“ (senas 2) → 0 „Stacionarus“, bėginis lieka 1
        val mv2 = p.getBoolean("models_v2", false)
        val js = p.getString("list", null)
        list = if (js != null) try {
            val a = JSONArray(js)
            (0 until a.length()).map { i -> val o = a.getJSONObject(i)
                C(o.getInt("id"), o.getDouble("lat"), o.getDouble("lon"), o.optDouble("h", 19.5), o.optDouble("jib", 40.0),
                    o.optDouble("tail", 17.0), o.optDouble("az", 0.0), o.optBoolean("own", false), o.optDouble("off", Double.NaN)).apply { model = o.optInt("model", 0).let { mo -> if (mv2) mo else if (mo == 1) 1 else 0 }; tw = o.optDouble("tw", Double.NaN); trot = o.optDouble("trot", 0.0); cabR = o.optBoolean("cab_r", true); hook = o.optDouble("hook", 0.0); tr = o.optDouble("tr", Double.NaN)
                        follow = o.optBoolean("fol", false); rail = MODELS[model.coerceIn(0, MODELS.size - 1)].rail; railAz = o.optDouble("rail_az", 0.0); railPos = o.optDouble("rail_pos", 0.0) } }
        } catch (_: Exception) { emptyList() } else {
            // ankstesnė versija – vienas kranas (vieta dviem float dalimis)
            val la = p.getFloat("lat_hi", 0f).toDouble().let { if (it == 0.0) DEF_LAT else it + p.getFloat("lat_lo", 0f) }
            val lo = p.getFloat("lon_hi", 0f).toDouble().let { if (it == 0.0) DEF_LON else it + p.getFloat("lon_lo", 0f) }
            listOf(C(1, la, lo, own = true))
        }
        if (!p.getBoolean("auto_v2", false)) {
            // ankstesnė versija: vienas „mano“ visur – dabar sukasi tas, prie kurio planšetė; „mano“ kampas lieka jam
            for (c in list) { if (c.own && c.off.isNaN()) c.off = offset; c.own = true }
            save(ctx); p.edit().putBoolean("auto_v2", true).apply()
        }
        for (M in MODELS) if (M.mesh.isEmpty()) try {
            M.mesh = MODELS.firstOrNull { it !== M && it.file == M.file && it.mesh.isNotEmpty() }?.mesh ?: parse(ctx.assets.open(M.file).use { it.readBytes() })
        } catch (_: Exception) {}
    }

    fun save(ctx: Context) {
        val a = JSONArray()
        for (c in list) a.put(JSONObject().put("id", c.id).put("lat", c.lat).put("lon", c.lon).put("h", c.h).put("jib", c.jib)
            .put("tail", c.tail).put("az", c.az).put("own", c.own).put("model", c.model).apply { if (!c.tw.isNaN()) put("tw", c.tw); if (c.trot != 0.0) put("trot", c.trot); put("cab_r", c.cabR) }.put("hook", hookDz(c)).put("rail", c.rail).put("rail_az", c.railAz).put("rail_pos", c.railPos)
            .apply { if (!c.off.isNaN()) put("off", c.off); if (!c.tr.isNaN()) put("tr", c.tr); if (c.follow) put("fol", true) })
        ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE).edit().putBoolean("on", on).putString("list", a.toString())
            .putBoolean("models_v2", true).putFloat("offset", offset.toFloat()).putBoolean("cal", calibrated)
            .apply { if (PosFilter.yTo > 0L) putString("yel", "${PosFilter.yLat},${PosFilter.yLon},${PosFilter.yFrom},${PosFilter.yTo}") }.apply()
    }

    fun byId(id: Int) = list.firstOrNull { it.id == id }
    fun add(lat: Double, lon: Double): C {
        val last = list.lastOrNull()
        val c = C((list.maxOfOrNull { it.id } ?: 0) + 1, lat, lon, last?.h ?: 19.5, last?.jib ?: 40.0, last?.tail ?: 17.0, 0.0, true)
        if (last != null) c.model = last.model
        list = list + c; return c
    }
    fun remove(id: Int) { list = list.filter { it.id != id } }

    private fun parse(b: ByteArray): Array<Mesh> {
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val mg = ByteArray(4); bb.get(mg); if (String(mg) != "CRN2") return emptyArray()
        return Array(2) {
            val k = bb.int
            val ps = FloatArray(9 * k); val cs = IntArray(k); val rs = ByteArray(k)
            for (i in 0 until k) {
                for (j in 0 until 9) ps[9 * i + j] = bb.float
                val r = bb.get().toInt() and 255; val g = bb.get().toInt() and 255; val bl = bb.get().toInt() and 255
                cs[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
                rs[i] = bb.get()
            }
            Mesh(k, ps, cs, rs)
        }
    }

    fun azOf(c: C, devHead: Double): Double =
        if (c.spinT0 != 0L) ((c.spinAz0 + (System.currentTimeMillis() - c.spinT0) / 1000.0 * SPIN_DPS) % 360 + 360) % 360
        else if (c.id == activeId) { if (!devHead.isNaN()) lastAz = ((devHead + offOf(c)) % 360 + 360) % 360; lastAz } else c.az

    /** Strėlė dabar rodo į tašką (la, lo): „mano“ – kalibruojamas kampas, kitam – nustatoma kryptis. */
    fun pointTo(c: C, la: Double, lo: Double, devHead: Double): Boolean {
        val k = 111_320.0
        val e = (lo - c.lon) * k * cos(Math.toRadians(c.lat)); val nn = (la - c.lat) * k
        if (hypot(e, nn) < 2.0) return false
        val az = (Math.toDegrees(kotlin.math.atan2(e, nn)) + 360) % 360
        if (c.id == activeId) { if (devHead.isNaN()) return false; c.off = ((az - devHead) % 360 + 360) % 360; offset = c.off; calibrated = true; lastAz = az }
        else c.az = az
        return true
    }

    /** Ekrano taškas → artimiausio bokšto id (≤ tol px) arba null. */
    fun hit(x: Float, y: Float, tol: Float, list: List<FloatArray> = hits): Int? {
        var best: Int? = null; var bd = tol
        for (h in list) {
            val ax = h[1]; val ay = h[2]; val bx = h[3]; val by = h[4]
            val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
            val t = if (l2 < 1e-6f) 0f else (((x - ax) * dx + (y - ay) * dy) / l2).coerceIn(0f, 1f)
            val d = hypot((x - ax - t * dx).toDouble(), (y - ay - t * dy).toDouble()).toFloat()
            if (d < bd) { bd = d; best = h[0].toInt() }
        }
        return best
    }

    /** Vietinis išilginis atstumas: strėlė / uodega ištempiamos už bokšto šerdies (±1 m). */
    // ---- susidūrimai tarp kranų: dalys – kapsulės (atkarpa + spindulys), m ----
    /** Dalys: 0 bokštas, 1 strėlė, 2 uodega (su atsvarais), 3 viršūnė / kabina, 4 lynas, 5 krovinys. */
    const val P_TOWER = 0; const val P_JIB = 1; const val P_TAIL = 2; const val P_TOP = 3; const val P_ROPE = 4; const val P_LOAD = 5
    // spinduliai pagal tikrus matmenis (susiliečia – raudona): bokštas (plotis / 2), strėlė ±0,85, uodega ±0,95, viršūnė / kabina ±0,9,
    // lynas ±5 cm, kablys ±0,5, atsvarai ±1,1 (7-oji atkarpa, žymima kaip uodega)
    private val PR = doubleArrayOf(1.1, 0.85, 0.95, 0.9, 0.05, 0.5, 1.1)
    const val RED_R = 2.2   // raudonos zonos spindulys aplink susidūrimo tašką, m
    private val PART = intArrayOf(P_TOWER, P_JIB, P_TAIL, P_TOP, P_ROPE, P_LOAD, P_TAIL)
    /** Kiekvieno krano susidūrusios dalys (bitai pagal P_*) – piešiamos raudonai. */
    @Volatile var hitParts: Map<Int, Int> = emptyMap()
    /** Susidūrimo taškai (E, N, U m nuo krano pagrindo) – raudonai dažomos tik arti jų esančios detalės. */
    @Volatile var hitPts: Map<Int, List<DoubleArray>> = emptyMap()
    /** Ar yra susidūrimų (kortelei / sąrašui). */
    val anyHit get() = hitParts.isNotEmpty()
    /** Krano dalių atkarpos (E, N, U nuo atskaitos taško; 6 skaičiai vienai daliai). */
    private fun segs(c: C, e0: Double, n0: Double, devHead: Double): Array<DoubleArray> {
        val M = md(c); val slew = c.h; val az = Math.toRadians(azOf(c, devHead)); val ue = sin(az); val un = cos(az)
        val hd = hookDz(c); val ty = trolleyY(c)
        fun s(y0: Double, z0: Double, y1: Double, z1: Double) = doubleArrayOf(e0 + ue * y0, n0 + un * y0, z0, e0 + ue * y1, n0 + un * y1, z1)
        return arrayOf(
            s(0.0, 0.0, 0.0, slew),                                         // bokštas
            s(1.2, slew + M.jibZ, c.jib + M.tipOff, slew + M.jibZ),                       // strėlė
            s(-1.2, slew + M.tailZ, -c.tail, slew + M.tailZ),                  // uodega
            s(0.0, slew, 0.0, slew + M.apexH),                                 // viršūnė
            s(ty, slew + M.ropeTop, ty, slew + M.hookTop0 + hd),               // lynas
            s(ty, minOf(slew + M.loadBot0 + hd + 0.5, slew + M.hookTop0 + hd), ty, slew + M.hookTop0 + hd),   // kablys / krovinys
            s(-c.tail + 1.1, slew + M.tailZ - 2.7, -c.tail + 1.1, slew + M.tailZ))                         // atsvarai (kabo uodegos gale)
    }
    /** Mažiausias atstumas tarp atkarpų p0–p1 ir q0–q1 (3D). */
    private val cpA = DoubleArray(3); private val cpB = DoubleArray(3)   // artimiausi taškai (po segDist)
    private fun segDist(a: DoubleArray, b: DoubleArray): Double {
        val d1 = DoubleArray(3) { a[3 + it] - a[it] }; val d2 = DoubleArray(3) { b[3 + it] - b[it] }; val r = DoubleArray(3) { a[it] - b[it] }
        fun dot(x: DoubleArray, y: DoubleArray) = x[0] * y[0] + x[1] * y[1] + x[2] * y[2]
        val aa = dot(d1, d1); val ee = dot(d2, d2); val f = dot(d2, r)
        var s: Double; var t: Double
        if (aa < 1e-9 && ee < 1e-9) { s = 0.0; t = 0.0 }
        else if (aa < 1e-9) { s = 0.0; t = (f / ee).coerceIn(0.0, 1.0) }
        else { val c = dot(d1, r)
            if (ee < 1e-9) { t = 0.0; s = (-c / aa).coerceIn(0.0, 1.0) }
            else { val bb = dot(d1, d2); val den = aa * ee - bb * bb
                s = if (den > 1e-12) ((bb * f - c * ee) / den).coerceIn(0.0, 1.0) else 0.0
                t = (bb * s + f) / ee
                if (t < 0) { t = 0.0; s = (-c / aa).coerceIn(0.0, 1.0) } else if (t > 1) { t = 1.0; s = ((bb - c) / aa).coerceIn(0.0, 1.0) } } }
        var d = 0.0; for (k in 0 until 3) { cpA[k] = a[k] + d1[k] * s; cpB[k] = b[k] + d2[k] * t; val q = cpA[k] - cpB[k]; d += q * q }
        return sqrt(d)
    }
    private fun findHits(devHead: Double) {
        val l = list; if (l.size < 2) { hitParts = emptyMap(); hitPts = emptyMap(); return }
        val out = HashMap<Int, Int>(); val pts = HashMap<Int, ArrayList<DoubleArray>>()
        val pos = l.map { posOf(it) }
        for (i in l.indices) for (j in i + 1 until l.size) {
            // poros vietinė sistema – kranas i centre, platuma – poros (kitaip skirtingose vietose esantys kranai „suartėdavo“)
            val pi = pos[i]; val pj = pos[j]
            if (kotlin.math.abs(pi[0] - pj[0]) > 0.01 || kotlin.math.abs(pi[1] - pj[1]) > 0.02) continue   // > ~1 km – susidurti negali
            val k = 111_320.0 * cos(Math.toRadians((pi[0] + pj[0]) / 2))
            val si = segs(l[i], 0.0, 0.0, devHead); val sj = segs(l[j], (pj[1] - pi[1]) * k, (pj[0] - pi[0]) * 111_320.0, devHead)
            val sg = arrayOf(si, sj); val ii = 0; val jj = 1
            for (p in 0 until 7) for (q in 0 until 7) {
            val rp = if (p == P_TOWER) towerW(l[i]) / 2 else PR[p]; val rq = if (q == P_TOWER) towerW(l[j]) / 2 else PR[q]
            if (segDist(sg[ii][p], sg[jj][q]) < rp + rq) {
                out[l[i].id] = (out[l[i].id] ?: 0) or (1 shl PART[p]); out[l[j].id] = (out[l[j].id] ?: 0) or (1 shl PART[q])
                val oE = (pj[1] - pi[1]) * k; val oN = (pj[0] - pi[0]) * 111_320.0
                pts.getOrPut(l[i].id) { ArrayList() }.add(doubleArrayOf(cpA[0], cpA[1], cpA[2]))
                pts.getOrPut(l[j].id) { ArrayList() }.add(doubleArrayOf(cpB[0] - oE, cpB[1] - oN, cpB[2]))
            }
            }
        }
        hitParts = out; hitPts = pts
    }
    /** Trikampio dalis pagal rūšį ir padėtį modelyje. */
    private fun partOf(kd: Int, y0: Double, z0: Double) = when (kd) {
        0, 6 -> P_TOWER; 2 -> P_LOAD; 3, 7, 8 -> P_ROPE; 4, 9 -> P_TAIL
        else -> if (y0 > 1.2) P_JIB else if (y0 < -1.2) P_TAIL else P_TOP
    }

    private fun stretch(y: Double, kj: Double, kt: Double): Double =
        if (y > CORE) CORE + (y - CORE) * kj else if (y < -CORE) -CORE + (y + CORE) * kt else y

    /**
     * Krano modelio viršūnė → vieta (rytai, šiaurė, aukštis; m nuo krano pagrindo) – piešiant (project) ir matuojant (📏) ta pati.
     * Karutis ir kablys – standūs: tik perkeliami į karučio vietą (anksčiau buvo suspaudžiami kartu su strėle – karutis atrodė trumpesnis).
     */
    private class Xf(val c: C, devHead: Double) {
        val M = md(c); val slew = c.h
        val kj = kjOf(c); val kt = (c.tail - CORE) / (M.tail0 - CORE)
        val hd = hookDz(c); val twk = towerW(c) / M.mastW
        val mx = if (c.cabR) -1.0 else 1.0
        val nO = nOpt(c); val oSh = optShift(c)
        val ty = trolleyY(c); val trD = ty - stretch(M.trolley0, kj, 1.0)
        val az = Math.toRadians(azOf(c, devHead)); val ca = cos(az); val sa = sin(az)
        private val rA = Math.toRadians((if (c.rail) c.railAz else 0.0) + c.trot); val rc = cos(rA); val rsn = sin(rA)
        /** Ar ši rūšis rodoma (papildomos sekcijos – pagal siekį, galas – pagal paskutinės sekcijos aukštį). */
        /** Galas: aukštas / žemas pagal paskutinę sekciją (tipSwitch), spalva – kaip paskutinės sekcijos (sekcijos pakaitomis mėlyna / balta, pirma – mėlyna). */
        private val tipKind = (if (nO >= M.tipSwitch) 31 else 30) + (if (M.baseNames.isNotEmpty() && (M.baseNames.size - 1 + nO) % 2 == 0) 2 else 0)
        fun shown(kd: Int) = !(kd in 21..29 && kd - 21 >= nO) && !(kd in 30..33 && kd != tipKind)
        fun apply(kd: Int, x0: Double, y0: Double, z0: Double, out: DoubleArray) {
            if (kd != 0 && kd != 6) {
                val x = x0 * mx   // kabina kitoje pusėje
                // 9 – kėlimo būgnas: sukasi apie savo ašį pagal kablio padėtį (lynas vyniojamas, r ≈ 0,6 m), juda su uodegos galu
                var yb = y0; var zb = z0
                if (kd == 9 && !M.drumY.isNaN()) { val a = hd / 0.6; val cs = cos(a); val sn = sin(a); val dy = y0 - M.drumY; val dzz = z0 - M.drumZ
                    yb = M.drumY + dy * cs - dzz * sn; zb = M.drumZ + dy * sn + dzz * cs }
                // 10 – karučio būgnas (strėlėje virš kabinos): sukasi pagal karučio poslinkį
                if (kd == 10) { val gy = M.tdY; val gz = if (M.tdZ.isNaN()) M.ropeTop + 1.0 else M.tdZ; val a = trD / 0.2; val cs = cos(a); val sn = sin(a)
                    val dy = y0 - gy; val dzz = z0 - gz; yb = gy + dy * cs - dzz * sn; zb = gz + dy * sn + dzz * cs }
                val y = when (kd) {
                    4 -> yb - M.cwOut - c.tail
                    9 -> if (M.drumTail) yb - M.cwOut - c.tail else stretch(yb, kj, kt)
                    8 -> if (y0 <= M.cwOut + 3.5) y0 - M.cwOut - c.tail else stretch(y0, kj, kt)       // lynas: būgno galas – su atsvarais
                    7 -> if (y0 >= M.trolley0 - 0.01) y0 - M.trolley0 + ty else stretch(y0, kj, kt)     // lynas: karučio galas – su karučiu
                    2, 3, 5 -> y0 - M.trolley0 + ty                                                       // karutis, kablys – standūs
                    in 30..33 -> stretch(y0 + oSh, kj, kt)                                                // strėlės galas – už paskutinės sekcijos
                    10 -> stretch(yb, kj, kt)
                    else -> stretch(y0, kj, kt) }
                out[0] = x * ca + y * sa; out[1] = -x * sa + y * ca
                out[2] = slew + zb + when (kd) { 2 -> hd; 3 -> hd * ((M.ropeTop - z0) / (M.ropeTop - M.hookTop0)).coerceIn(0.0, 1.0); else -> 0.0 }
            } else {
                val sx = if (M.norm || z0 > M.base) twk else 1.0; val xx = x0 * sx; val yy = y0 * sx
                out[0] = xx * rc + yy * rsn; out[1] = -xx * rsn + yy * rc
                out[2] = if (kd == 6) slew + z0 else if (M.norm) z0 * (slew - M.mastTop) else if (z0 <= M.base) z0 else M.base + (z0 - M.base) * (slew - M.base) / (M.slew0 - M.base)
            }
        }
    }

    // ---- 📏 matavimas ant krano modelio ----
    /** Matavimo taškas – krano modelio viršūnė (detalusis modelis): kranas, trikampis, viršūnė. Juda kartu su detale (karutis, kablys, strėlė). */
    class VRef(val id: Int, val tri: Int, val v: Int)

    /** Viršūnės vieta dabar (rytai, šiaurė, aukštis m nuo krano pagrindo); false – krano / detalės nebėra (pvz. pakeista strėlė). */
    fun vertexNow(r: VRef, devHead: Double, out: DoubleArray): Boolean {
        val c = byId(r.id) ?: return false; val m = md(c).mesh.firstOrNull() ?: return false
        if (r.tri !in 0 until m.n) return false
        val xf = Xf(c, devHead); val kd = m.kind[r.tri].toInt(); if (!xf.shown(kd)) return false
        val b = 9 * r.tri + 3 * r.v; xf.apply(kd, m.pos[b].toDouble(), m.pos[b + 1].toDouble(), m.pos[b + 2].toDouble(), out); return true
    }

    /** Viršūnė ekrane (ta pati projekcija kaip piešiant). */
    fun vertexScr(r: VRef, devHead: Double, frame: (Double, Double, DoubleArray) -> Boolean, toScr: (DoubleArray, FloatArray, Int) -> Boolean, out: FloatArray): Boolean {
        val c = byId(r.id) ?: return false; val w = DoubleArray(3); if (!vertexNow(r, devHead, w)) return false
        val pp = posOf(c); val fr = DoubleArray(12); if (!frame(pp[0], pp[1], fr)) return false
        val ey = DoubleArray(3); for (j in 0 until 3) ey[j] = fr[j] + w[0] * fr[3 + j] + w[1] * fr[6 + j] + w[2] * fr[9 + j]
        return toScr(ey, out, 0)
    }

    /**
     * Bakstelėjimas → artimiausia matoma krano viršūnė (detalės kampas): randamas priekinis trikampis po pirštu (gylis – perspektyvos
     * interpoliacija), tada viršūnė ne giliau kaip 0,3 m už to paviršiaus, artimiausia pirštui ekrane (iki tol px); jei tokios nėra – artimiausia
     * to trikampio viršūnė. Nepataikius į trikampį (plonos detalės) – artimiausia viršūnė ekrane iki tol px. null – šalia nėra krano.
     */
    fun pick(devHead: Double, sx: Float, sy: Float, tol: Float, frame: (Double, Double, DoubleArray) -> Boolean, toScr: (DoubleArray, FloatArray, Int) -> Boolean): VRef? {
        if (!on) return null
        val fr = DoubleArray(12); val w = DoubleArray(3); val ey = DoubleArray(3); val s = FloatArray(6); val d = DoubleArray(3); val t2 = FloatArray(2)
        var front = Double.MAX_VALUE; var frontV: VRef? = null
        val cR = ArrayList<VRef>(); val cS = ArrayList<Float>(); val cD = ArrayList<Double>()
        for (c in list) {
            val m = md(c).mesh.firstOrNull() ?: continue
            val pp = posOf(c); if (!frame(pp[0], pp[1], fr)) continue
            val unit = sqrt(fr[3] * fr[3] + fr[4] * fr[4] + fr[5] * fr[5]).takeIf { it > 1e-12 } ?: continue   // akies vienetų metre
            val xf = Xf(c, devHead); val p = m.pos
            for (i in 0 until m.n) {
                val kd = m.kind[i].toInt(); if (!xf.shown(kd)) continue
                var all = true
                for (v in 0 until 3) {
                    val b = 9 * i + 3 * v; xf.apply(kd, p[b].toDouble(), p[b + 1].toDouble(), p[b + 2].toDouble(), w)
                    for (j in 0 until 3) ey[j] = fr[j] + w[0] * fr[3 + j] + w[1] * fr[6 + j] + w[2] * fr[9 + j]
                    d[v] = -ey[2]
                    if (!toScr(ey, t2, 0)) { all = false; continue }
                    s[2 * v] = t2[0]; s[2 * v + 1] = t2[1]
                    val sd = hypot(t2[0] - sx, t2[1] - sy)
                    if (sd < tol) { cR.add(VRef(c.id, i, v)); cS.add(sd); cD.add(d[v] / unit) }
                }
                if (!all) continue
                val den = (s[3] - s[5]) * (s[0] - s[4]) + (s[4] - s[2]) * (s[1] - s[5]); if (abs(den) < 1e-6f) continue
                val b0 = ((s[3] - s[5]) * (sx - s[4]) + (s[4] - s[2]) * (sy - s[5])) / den
                val b1 = ((s[5] - s[1]) * (sx - s[4]) + (s[0] - s[4]) * (sy - s[5])) / den
                val b2 = 1f - b0 - b1
                if (b0 < 0f || b1 < 0f || b2 < 0f) continue
                val inv = b0 / d[0] + b1 / d[1] + b2 / d[2]; if (inv <= 0) continue
                val dep = 1.0 / inv / unit   // gylis metrais
                if (dep < front) {
                    front = dep
                    var bv = 0; var bd = Float.MAX_VALUE
                    for (v in 0 until 3) { val q = hypot(s[2 * v] - sx, s[2 * v + 1] - sy); if (q < bd) { bd = q; bv = v } }
                    frontV = VRef(c.id, i, bv)
                }
            }
        }
        var best = -1
        for (q in cR.indices) {
            if (front < Double.MAX_VALUE && cD[q] > front + 0.3) continue   // už matomo paviršiaus
            if (best < 0 || cS[q] < cS[best] - 1f || (abs(cS[q] - cS[best]) <= 1f && cD[q] < cD[best])) best = q
        }
        return if (best >= 0) cR[best] else frontV
    }

    /** Matavimas: atstumas, jo dalys (išilgai A krano strėlės, skersai, aukštyn), modelio matmuo (NaN – sutampa / netaikoma), detalių pavadinimai. */
    class Meas(val d: Double, val along: Double, val across: Double, val up: Double, val model: Double, val a: String, val b: String)
    fun measure(ra: VRef, rb: VRef, devHead: Double): Meas? {
        val ca = byId(ra.id) ?: return null; val cb = byId(rb.id) ?: return null
        val pa = DoubleArray(3); val pb = DoubleArray(3)
        if (!vertexNow(ra, devHead, pa) || !vertexNow(rb, devHead, pb)) return null
        if (cb.id != ca.id) { val A = posOf(ca); val B = posOf(cb)   // kitas kranas – pagrindų skirtumas metrais
            pb[0] += (B[1] - A[1]) * 111_320.0 * cos(Math.toRadians(A[0])); pb[1] += (B[0] - A[0]) * 111_320.0 }
        val de = pb[0] - pa[0]; val dn = pb[1] - pa[1]; val du = pb[2] - pa[2]
        val d = sqrt(de * de + dn * dn + du * du)
        val az = Math.toRadians(azOf(ca, devHead))
        var model = Double.NaN
        if (ca.id == cb.id) {
            val qa = DoubleArray(3); val qb = DoubleArray(3)
            if (modelPt(ca, ra, qa) && modelPt(cb, rb, qb)) {
                val x = qa[0] - qb[0]; val y = qa[1] - qb[1]; val z = qa[2] - qb[2]; val dm = sqrt(x * x + y * y + z * z)
                if (abs(dm - d) > 0.0005) model = dm
            }
        }
        return Meas(d, de * sin(az) + dn * cos(az), de * cos(az) - dn * sin(az), du, model, partName(ra), partName(rb))
    }
    /** Taškas modelio koordinatėmis – strėlei, uodegai ir galvai (jos pritaikomos prie siekio / uodegos ilgio); false – kita detalė. */
    private fun modelPt(c: C, r: VRef, out: DoubleArray): Boolean {
        val m = md(c).mesh.firstOrNull() ?: return false; val kd = m.kind[r.tri].toInt()
        if (kd in 0..10 && kd != 1) return false
        val b = 9 * r.tri + 3 * r.v
        out[0] = m.pos[b].toDouble(); out[1] = m.pos[b + 1].toDouble() + (if (kd in 30..33) optShift(c) else 0.0); out[2] = m.pos[b + 2].toDouble()
        return true
    }
    /** Detalės pavadinimas matavimui (strėlės sekcijos numeris – pagal modelį). */
    fun partName(r: VRef): String {
        val c = byId(r.id) ?: return ""; val M = md(c); val m = M.mesh.firstOrNull() ?: return ""
        if (r.tri !in 0 until m.n) return ""
        val kd = m.kind[r.tri].toInt(); val y0 = m.pos[9 * r.tri + 3 * r.v + 1].toDouble()
        val n = when (kd) {
            0, 6 -> "bokštas"; 2 -> "kablys"; 3, 7, 8 -> "lynas"; 4 -> "uodegos galas"; 5 -> "karutis"; 9 -> "kėlimo būgnas"; 10 -> "karučio būgnas"
            in 21..29 -> M.optNames.getOrNull(kd - 21)?.let { "sekcija $it" } ?: "strėlės sekcija"
            in 30..33 -> "strėlės galas (P1)"
            else -> if (y0 > 1.2) M.baseEnds.indexOfFirst { y0 <= it + 0.01 }.let { k -> if (k >= 0) "sekcija ${M.baseNames.getOrElse(k) { "" }}" else "strėlė" }
                    else if (y0 < -1.2) "uodega" else "galva / kabina"
        }
        return if (list.size > 1) "$n (kr. ${c.id})" else n
    }

    /**
     * Projekcija į ekraną (GL gija, kas kadrą). frame(lat, lon, out) – pagrindo akies taškas ir ENU ašys akies sistemoje (12 double:
     * e0, eE, eN, eU, ašys – vienam metrui); toScr – akies taškas → ekranas. Akis žiūri į −z.
     */
    /**
     * publish – rezultatas į scr / hits (gaublio sluoksnis); kitaip tik grąžinamas (plano peržiūra). tiltDepth – gylis pagal gaublio
     * pasvirimą (tS, tC, tPz); kitaip – akies z (kuo mažesnis, tuo toliau).
     */
    /**
     * clipW – akies taško atstumas iki artimos ribos (> 0 – prieš ją; tiesinis akies koordinatėms): trikampiai, kertantys ribą,
     * apkerpami (anksčiau išmesdavo visą trikampį – priartinus dalys dingdavo paeiliui). null – trikampis be visų viršūnių ekrane išmetamas.
     */
    fun project(devHead: Double, w: Int, h: Int, frame: (Double, Double, DoubleArray) -> Boolean,
                toScr: (DoubleArray, FloatArray, Int) -> Boolean, publish: Boolean = true, tiltDepth: Boolean = true,
                clipW: ((DoubleArray) -> Double)? = null, glOut: Boolean = false, glSink: ((Gl?) -> Unit)? = null, glProj: FloatArray? = null): Scr? {
        if (!on || MODELS[0].mesh.isEmpty() || list.isEmpty()) { if (publish) { scr = null; gl = null; hits = emptyList() }; glSink?.invoke(null); return null }
        // OpenGL išvestis: trikampiai akies koordinatėmis su normale ir spalva + šešėlis ant žemės pagal Saulę
        val gv = if (glOut) FB(1 shl 18) else null; val gs = if (glOut) FB(1 shl 16) else null
        var gMin = Double.MAX_VALUE; var gMax = 0.0; var gMaxS = 0.0; var gScale = 0.0
        var gRef: FloatArray? = null
        var kS = 1.0   // kirpimo / akies koordinatės GPU – metrais (1 / gScale)
        val sunV = sunEnu; val sunOk = sunV != null && sunV[2] > 0.06
        val gL = FloatArray(3); val gUp = FloatArray(3); var gFrameSet = false
        val pj = glProj
        fun clipAdd(f: FB, x: Double, y: Double, z: Double): Double {
            val q = pj!!
            f.add(((q[0] * x + q[4] * y + q[8] * z + q[12]) * kS).toFloat()); f.add(((q[1] * x + q[5] * y + q[9] * z + q[13]) * kS).toFloat())
            val w = (q[3] * x + q[7] * y + q[11] * z + q[15]) * kS; f.add(w.toFloat()); return w
        }
        fun glTri(ev: DoubleArray, cc: Int) {
            val g = gv ?: return; if (pj == null) return
            val ux = ev[3] - ev[0]; val uy = ev[4] - ev[1]; val uz = ev[5] - ev[2]; val vx = ev[6] - ev[0]; val vy = ev[7] - ev[1]; val vz = ev[8] - ev[2]
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val nl = sqrt(nx * nx + ny * ny + nz * nz); if (nl < 1e-300) return; nx /= nl; ny /= nl; nz /= nl
            val r = (cc shr 16 and 255) / 255f; val gg = (cc shr 8 and 255) / 255f; val b = (cc and 255) / 255f
            // blizgesys: stiklas (tamsiai mėlynas) – stiprus, betonas / pilki – silpnas, dažytas metalas – vidutinis
            val glass = r < 0.09f && gg < 0.10f && b > 0.04f && b < 0.13f
            val spec = if (glass) 0.9f else if (kotlin.math.abs(r - gg) < 0.06f && kotlin.math.abs(gg - b) < 0.06f && r > 0.55f) 0.08f else 0.3f
            for (v in 0 until 3) {
                val d = clipAdd(g, ev[3 * v], ev[3 * v + 1], ev[3 * v + 2])
                g.add((ev[3 * v] * kS).toFloat()); g.add((ev[3 * v + 1] * kS).toFloat()); g.add((ev[3 * v + 2] * kS).toFloat())
                g.add(nx.toFloat()); g.add(ny.toFloat()); g.add(nz.toFloat()); g.add(r); g.add(gg); g.add(b); g.add(spec)
                if (d > 0 && d < gMin) gMin = d; if (d > gMax) gMax = d
            }
        }
        val fr = DoubleArray(12); val ey = DoubleArray(3); val tmp = FloatArray(2); val tmp2 = FloatArray(2)
        val wE = DoubleArray(3); val wN = DoubleArray(3); val wU = DoubleArray(3)
        val ev = DoubleArray(9); val dv = DoubleArray(3); val wv = DoubleArray(3); val poly = DoubleArray(12); val pd = DoubleArray(4); val ps = FloatArray(8)
        val lx = -0.45; val ly = -0.55; val lz = 0.70
        var total = 0
        val parts = ArrayList<Triple<FloatArray, FloatArray, IntArray>>()   // (ekrano viršūnės 6/trik., gylis, spalva)
        val hl = ArrayList<FloatArray>()
        val ht = ArrayList<FloatArray>()   // krano viršaus atkarpos (galva, strėlė, uodega) – ilgam palaikymui
        try { updateActive(devHead) } catch (_: Exception) {}
        try { findHits(devHead) } catch (_: Exception) {}
        for (c in list) {
            val pp = posOf(c)
            if (!frame(pp[0], pp[1], fr)) continue
            val trD = trolleyY(c) - stretch(md(c).trolley0, kjOf(c), 1.0)   // karučio poslinkis nuo modelio vietos
            val M = md(c); if (M.mesh.isEmpty()) continue
            val slew = c.h   // Ho – sukimosi pradžia
            // bokšto apačia ir viršus ekrane (paspaudimui) ir mastelis (px / m) – detalumo lygiui; kamera arti (pagrindas už jos) –
            // kranas nebeslepiamas (anksčiau priartinus dingdavo visas)
            if (glOut && !gFrameSet) {   // Saulės ir „aukštyn“ kryptys akies sistemoje (pagal pirmo krano rėmą)
                gScale = sqrt(fr[3] * fr[3] + fr[4] * fr[4] + fr[5] * fr[5]); kS = if (gScale > 1e-300) 1.0 / gScale else 1.0
                val se = sunV?.takeIf { sunOk } ?: doubleArrayOf(-0.45, -0.55, 0.70)
                val lx = se[0] * fr[3] + se[1] * fr[6] + se[2] * fr[9]; val ly = se[0] * fr[4] + se[1] * fr[7] + se[2] * fr[10]; val lz = se[0] * fr[5] + se[1] * fr[8] + se[2] * fr[11]
                val ll = sqrt(lx * lx + ly * ly + lz * lz); gL[0] = (lx / ll).toFloat(); gL[1] = (ly / ll).toFloat(); gL[2] = (lz / ll).toFloat()
                val ul = sqrt(fr[9] * fr[9] + fr[10] * fr[10] + fr[11] * fr[11]); for (j in 0 until 3) gUp[j] = (fr[9 + j] / ul).toFloat()
                gFrameSet = true
            }
            for (j in 0 until 3) ey[j] = fr[j]
            val bOk = toScr(ey, tmp, 0)
            if (glOut && bOk && gRef == null) gRef = floatArrayOf(tmp[0], tmp[1])   // pirmo krano pagrindas ekrane – vėlavimo kompensavimui
            for (j in 0 until 3) ey[j] = fr[j] + slew * fr[9 + j]
            val tOk = toScr(ey, tmp2, 0)
            if (bOk && tOk) hl.add(floatArrayOf(c.id.toFloat(), tmp[0], tmp[1], tmp2[0], tmp2[1]))
            run {   // krano viršus: ilgai palaikant galvą, strėlę ar uodegą atsiranda krano kortelė
                val ta = Math.toRadians(azOf(c, devHead)); val ts = sin(ta); val tc = cos(ta)
                val pa = FloatArray(2); val pb = FloatArray(2)
                fun sg(y0: Double, z0: Double, y1: Double, z1: Double) {
                    for (j in 0 until 3) ey[j] = fr[j] + y0 * ts * fr[3 + j] + y0 * tc * fr[6 + j] + (slew + z0) * fr[9 + j]
                    val ok0 = toScr(ey, pa, 0)
                    for (j in 0 until 3) ey[j] = fr[j] + y1 * ts * fr[3 + j] + y1 * tc * fr[6 + j] + (slew + z1) * fr[9 + j]
                    if (ok0 && toScr(ey, pb, 0)) ht.add(floatArrayOf(c.id.toFloat(), pa[0], pa[1], pb[0], pb[1]))
                }
                sg(0.0, 0.0, 0.0, M.apexH); sg(0.0, M.jibZ, c.jib, M.jibZ); sg(0.0, M.tailZ, -c.tail, M.tailZ)
                val ty = trolleyY(c)
                sg(ty, M.jibZ, ty, M.loadBot0 + hookDz(c)); sg(ty - 1.0, M.jibZ, ty + 1.0, M.jibZ)   // karutis ir kablys su kroviniu
                sg(-c.tail, M.tailZ, -c.tail, M.tailZ - 2.7)                                        // atsvarai uodegos gale
                sg(0.0, M.tailZ, 0.0, M.jibZ); sg(-2.0, M.jibZ - 1.0, 2.0, M.jibZ + 1.5)             // kabina ir galva
            }
            for (j in 0 until 3) ey[j] = fr[j] + 10.0 * fr[3 + j]
            val t3 = FloatArray(2); val eOk = toScr(ey, t3, 0)
            val pxm = if (bOk && eOk) hypot((t3[0] - tmp[0]).toDouble(), (t3[1] - tmp[1]).toDouble()) / 10.0 else Double.POSITIVE_INFINITY
            val az = Math.toRadians(azOf(c, devHead)); val ca = cos(az); val sa = sin(az)
            // už ekrano: visi kraštiniai taškai (pagrindas, viršūnė, strėlės ir uodegos galai ore ir ant žemės) už to paties krašto
            run {
                val mg = maxOf(80.0, if (pxm.isFinite()) 5.0 * pxm else 80.0)
                val ex = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, slew + M.apexH, c.jib + M.tipOff, 0.0, 0.0, c.jib + M.tipOff, 0.0, slew + M.jibZ,
                    -c.tail, 0.0, 0.0, -c.tail, 0.0, slew + M.tailZ)
                var l = 0; var r = 0; var t = 0; var b = 0; var all = true
                for (q in 0 until 6) {
                    val yy = ex[3 * q]; val zz = ex[3 * q + 2]; val ee = yy * sa; val nn = yy * ca
                    for (j in 0 until 3) ey[j] = fr[j] + ee * fr[3 + j] + nn * fr[6 + j] + zz * fr[9 + j]
                    if (!toScr(ey, tmp2, 0)) { all = false; break }
                    if (tmp2[0] < -mg) l++; if (tmp2[0] > w + mg) r++; if (tmp2[1] < -mg) t++; if (tmp2[1] > h + mg) b++
                }
                if (all && (l == 6 || r == 6 || t == 6 || b == 6)) null else Unit
            } ?: continue
            // Detalumo lygis: beveik visada detalus (programai reikia tikslumo). Grubus (santvaros sekcija 5,2 m vietoj 2,6 m,
            // be plonų įstrižainių) – tik kai kranas toks mažas, kad skirtumas nematomas: 2,6 m sekcija < LOD_PXM·2,6 px (~4 px).
            // Anksčiau riba buvo „strėlė < 1400 px“ – grubus modelis rodytas ir beveik per visą ekraną, santvara keitėsi priartinant.
            val m = M.mesh[if (!pxm.isFinite() || pxm >= LOD_PXM || M.mesh.size < 2) 0 else 1]
            val rA = Math.toRadians((if (c.rail) c.railAz else 0.0) + c.trot); val rc = cos(rA); val rsn = sin(rA)
            val kj = kjOf(c); val kt = (c.tail - CORE) / (M.tail0 - CORE)
            val hd = hookDz(c)
            val twk = towerW(c) / M.mastW   // stiebo plotis pagal projektą
            val hitMask = hitParts[c.id] ?: 0
            val k = m.n; val p = m.pos
            val hp = hitPts[c.id]
            // raudona – tik susidūrusi dalis IR tik detalės ne toliau kaip RED_R nuo susidūrimo taško (ne visa strėlė / bokštas / kabina)
            fun red(kd: Int, i: Int): Boolean {
                if (hitMask == 0 || hp == null || (hitMask shr partOf(kd, p[9 * i + 1].toDouble(), p[9 * i + 2].toDouble()) and 1) == 0) return false
                // trikampio centras + spindulys (žemo LOD trikampiai ilgi – pagal viršūnes raudonumas dingdavo keičiant atstumą / LOD)
                val ce = (wE[0] + wE[1] + wE[2]) / 3; val cn = (wN[0] + wN[1] + wN[2]) / 3; val cu = (wU[0] + wU[1] + wU[2]) / 3
                var rad = 0.0
                for (v in 0 until 3) { val de = wE[v] - ce; val dn = wN[v] - cn; val du = wU[v] - cu; rad = maxOf(rad, sqrt(de * de + dn * dn + du * du)) }
                val lim = RED_R + minOf(rad, 3.0)
                for (q in hp) { val de = ce - q[0]; val dn = cn - q[1]; val du = cu - q[2]; if (de * de + dn * dn + du * du < lim * lim) return true }
                return false
            }
            val mx = if (c.cabR) -1.0 else 1.0   // kabina kitoje pusėje
            val nO = nOpt(c); val oSh = optShift(c)   // strėlės sekcijos pagal siekį ir galo poslinkis
            val xf = Xf(c, devHead); val tv = DoubleArray(3)   // viršūnių perskaičiavimas (bendras su 📏 matavimu)
            // apkirpus trikampis gali virsti dviem
            val sv = FloatArray(12 * k); val dep = FloatArray(2 * k); val cl = IntArray(2 * k); var o = 0
            for (i in 0 until k) {
                val kd = m.kind[i].toInt(); var front = 0
                if (!xf.shown(kd)) continue   // nereikalinga strėlės sekcija / ne tas galo variantas
                for (v in 0 until 3) {
                    xf.apply(kd, p[9 * i + 3 * v].toDouble(), p[9 * i + 3 * v + 1].toDouble(), p[9 * i + 3 * v + 2].toDouble(), tv)
                    val ee = tv[0]; val nn = tv[1]; val z = tv[2]
                    wE[v] = ee; wN[v] = nn; wU[v] = z
                    for (j in 0 until 3) { ey[j] = fr[j] + ee * fr[3 + j] + nn * fr[6 + j] + z * fr[9 + j]; ev[3 * v + j] = ey[j] }
                    dv[v] = if (tiltDepth) ey[1] * tS + (ey[2] - tPz) * tC + tPz else ey[2]   // gylis po pasvirimo
                    wv[v] = clipW?.invoke(ey) ?: 1.0
                    if (wv[v] > 0) front++
                }
                if (front == 0) continue
                if (glOut) {
                    val cc = if (red(kd, i)) 0xFFFF2A2A.toInt() else m.col[i]
                    if (front == 3) glTri(ev, cc) else {   // kertantis artimą ribą trikampis apkerpamas (anksčiau išmesdavo – priartinus / judinant kamerą dalys dingdavo)
                        var pn = 0
                        for (v in 0 until 3) {
                            val u = (v + 1) % 3; val a = wv[v]; val bb = wv[u]
                            if (a > 0) { for (j in 0 until 3) poly[3 * pn + j] = ev[3 * v + j]; pn++ }
                            if ((a > 0) != (bb > 0)) { val t = (a - 1e-3 * maxOf(a, bb)) / (a - bb); for (j in 0 until 3) poly[3 * pn + j] = ev[3 * v + j] + (ev[3 * u + j] - ev[3 * v + j]) * t; pn++ }
                        }
                        for (f2 in 1 until pn - 1) {
                            val tri = DoubleArray(9)
                            for (j in 0 until 3) { tri[j] = poly[j]; tri[3 + j] = poly[3 * f2 + j]; tri[6 + j] = poly[3 * f2 + 3 + j] }
                            glTri(tri, cc)
                        }
                    }
                    if (SHADOWS && sunOk && gs != null && pj != null) {   // šešėlis: viršūnė nuleidžiama Saulės kryptimi ant žemės (z 0,03 m)
                        val sv0 = sunV!!
                        for (v in 0 until 3) {
                            val e2 = wE[v] - wU[v] * sv0[0] / sv0[2]; val n2 = wN[v] - wU[v] * sv0[1] / sv0[2]
                            val ws = clipAdd(gs, fr[0] + e2 * fr[3] + n2 * fr[6] + 0.03 * fr[9], fr[1] + e2 * fr[4] + n2 * fr[7] + 0.03 * fr[10], fr[2] + e2 * fr[5] + n2 * fr[8] + 0.03 * fr[11])
                            if (ws > gMaxS) gMaxS = ws
                        }
                    }
                    continue
                }
                // artimoji riba: daugiakampis (3–4 viršūnės) po apkirpimo (Sutherland–Hodgman vienai plokštumai)
                var pn = 0
                for (v in 0 until 3) {
                    val u = (v + 1) % 3; val a = wv[v]; val bb = wv[u]
                    if (a > 0) { for (j in 0 until 3) poly[3 * pn + j] = ev[3 * v + j]; pd[pn] = dv[v]; pn++ }
                    if ((a > 0) != (bb > 0)) {
                        val t = (a - 1e-3 * maxOf(a, bb)) / (a - bb)
                        for (j in 0 until 3) poly[3 * pn + j] = ev[3 * v + j] + (ev[3 * u + j] - ev[3 * v + j]) * t
                        pd[pn] = dv[v] + (dv[u] - dv[v]) * t; pn++
                    }
                }
                var good = pn >= 3
                for (q in 0 until pn) { for (j in 0 until 3) ey[j] = poly[3 * q + j]; if (!toScr(ey, tmp, 0)) { good = false; break }; ps[2 * q] = tmp[0]; ps[2 * q + 1] = tmp[1] }
                if (!good) continue
                val ux = wE[1] - wE[0]; val uy = wN[1] - wN[0]; val uz = wU[1] - wU[0]
                val vx = wE[2] - wE[0]; val vy = wN[2] - wN[0]; val vz = wU[2] - wU[0]
                val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
                val nl = sqrt(nx * nx + ny * ny + nz * nz)
                val s = if (nl < 1e-12) 0.95 else 0.90 + 0.10 * abs((nx * lx + ny * ly + nz * lz) / nl)
                val cc = if (red(kd, i)) 0xFFFF2A2A.toInt() else m.col[i]
                val rr = ((cc shr 16 and 255) * s).toInt().coerceIn(0, 255); val gg = ((cc shr 8 and 255) * s).toInt().coerceIn(0, 255); val bb = ((cc and 255) * s).toInt().coerceIn(0, 255)
                val col = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                for (f in 1 until pn - 1) {
                    sv[6 * o] = ps[0]; sv[6 * o + 1] = ps[1]; sv[6 * o + 2] = ps[2 * f]; sv[6 * o + 3] = ps[2 * f + 1]
                    sv[6 * o + 4] = ps[2 * f + 2]; sv[6 * o + 5] = ps[2 * f + 3]
                    cl[o] = col; dep[o] = (pd[0] + pd[f] + pd[f + 1]).toFloat(); o++
                }
            }
            parts.add(Triple(sv, dep, cl.copyOf(o).also { total += o }))
            // lynai po strėle (vartotojas): nuo galvos iki strėlės galo pro karutį, su įlinkiu
            if (M.jibOpt.isNotEmpty()) {
                val rv = ArrayList<Float>(); val rdp = ArrayList<Float>(); val rcl = ArrayList<Int>()
                val pe = DoubleArray(9); val pdv = DoubleArray(3); val pwv = DoubleArray(3)
                fun tri(x: DoubleArray, y: DoubleArray, z: DoubleArray, col: Int) {
                    var fr0 = 0
                    for (v in 0 until 3) {
                        val xm = x[v] * mx   // kabinos pusė – lynai atspindimi kartu su skridiniais ir tvirtinimais
                        val ee = xm * ca + y[v] * sa; val nn = -xm * sa + y[v] * ca; val zz = slew + z[v]
                        for (j in 0 until 3) { ey[j] = fr[j] + ee * fr[3 + j] + nn * fr[6 + j] + zz * fr[9 + j]; pe[3 * v + j] = ey[j] }
                        pdv[v] = if (tiltDepth) ey[1] * tS + (ey[2] - tPz) * tC + tPz else ey[2]
                        pwv[v] = clipW?.invoke(ey) ?: 1.0; if (pwv[v] > 0) fr0++
                    }
                    if (fr0 < 3) return
                    if (glOut) { glTri(pe, col); return }   // lynai ploni – už artimos ribos neapkerpami
                    val sx = FloatArray(6)
                    for (v in 0 until 3) { for (j in 0 until 3) ey[j] = pe[3 * v + j]; if (!toScr(ey, tmp, 0)) return; sx[2 * v] = tmp[0]; sx[2 * v + 1] = tmp[1] }
                    for (q in 0 until 6) rv.add(sx[q]); rdp.add((pdv[0] + pdv[1] + pdv[2]).toFloat()); rcl.add(col)
                }
                fun rope(xo: Double, y0: Double, z0: Double, y1: Double, z1: Double, sag: Double, w: Double, col: Int) {
                    val n = 12
                    for (k in 0 until n) {
                        val t0 = k.toDouble() / n; val t1 = (k + 1.0) / n
                        val ya = y0 + (y1 - y0) * t0; val yb = y0 + (y1 - y0) * t1
                        val za = z0 + (z1 - z0) * t0 - 4 * sag * t0 * (1 - t0); val zb = z0 + (z1 - z0) * t1 - 4 * sag * t1 * (1 - t1)
                        tri(doubleArrayOf(xo - w, xo + w, xo + w), doubleArrayOf(ya, ya, yb), doubleArrayOf(za, za, zb), col)
                        tri(doubleArrayOf(xo - w, xo + w, xo - w), doubleArrayOf(ya, yb, yb), doubleArrayOf(za, zb, zb), col)
                        tri(doubleArrayOf(xo, xo, xo), doubleArrayOf(ya, ya, yb), doubleArrayOf(za - w, za + w, zb + w), col)
                        tri(doubleArrayOf(xo, xo, xo), doubleArrayOf(ya, yb, yb), doubleArrayOf(za - w, zb + w, zb - w), col)
                    }
                }
                val zr = M.ropeTop + 0.2
                val yH = stretch(1.4 + M.pulShift, kj, kt); val yT = stretch(M.jib0 + optShift(c) + 0.3, kj, kt)
                val dark = 0xFF3A3A3E.toInt()
                // lynai nuo galvos iki galo skridinio eina pro karučio skridinius (vartotojo nuotrauka): dvi atkarpos su įlinkiu,
                // ties karučiu – jo skridinių aukštyje; kėlimo lynas kabo labiau, karučio – plonesni, įtempti
                val ty = trolleyY(c); val zt = M.ropeTop - 0.15
                // kėlimo lynas: galva → pro karutį → strėlės galas, kabo labiau
                val jz = M.ropeTop + 0.45   // strėlės apačia
                val yB = stretch(2.6 + M.pulShift, kj, kt); val yS = stretch(1.6 + M.pulShift, kj, kt)   // prie bokšto pirmiau mažas karučio, už jo kėlimo   // dideli (kėlimo) ir maži (karučio) skridiniai po strėle prie bokšto
                rope(0.06, yB, jz - 0.95, ty, zt, 0.025 * (ty - yB), 0.022, dark)
                // kėlimo lyno galas pritvirtintas strėlės gale iš vidaus (vartotojas)
                // kėlimo lynas – x +0,2, karučio – x −0,2 (nesikerta); galo atkarpoje įlinkis kaip karučio, kad kėlimo lynas liktų virš jo
                val yA = stretch(M.jib0 + optShift(c) - 0.29, kj, kt)
                rope(-0.06, ty, zt, yA, jz - 0.02, 0.012 * (yA - ty), 0.022, dark)   // už karučio lynai persikryžiuoja (karučio skridiniai)
                // karučio lynas (vartotojas): nuo karučio gervės strėlėje virš kabinos žemyn, po strėle pro karutį iki galo skridinio,
                // apsuka skridinį ir grįžta strėlės viduje atgal į gervę
                val yD = stretch(M.tdY, kj, kt); val zD = if (M.tdZ.isNaN()) M.ropeTop + 0.45 + 0.55 else M.tdZ   // karučio būgno ašis (r 0,2)
                rope(-0.06, yD, zD - 0.21, yS - 0.22, jz - 0.3, 0.0, 0.012, dark)                          // nuo gervės žemyn į mažą skridinį
                rope(-0.06, yS, jz - 0.52, ty, zt, 0.012 * (ty - yS), 0.012, dark)
                // ties galu lynas gula į skridinį: ateina iš apačios, apsuka jo priekį, grįžta iš viršaus į strėlės vidų
                val zc = jz - 0.25; val sr = 0.19
                rope(0.06, ty, zt, yT, zc - sr, 0.012 * (yT - ty), 0.012, dark)
                for (k in 0 until 6) {
                    val a0 = -Math.PI / 2 + Math.PI * k / 6; val a1 = -Math.PI / 2 + Math.PI * (k + 1) / 6
                    rope(0.06, yT + sr * cos(a0), zc + sr * sin(a0), yT + sr * cos(a1), zc + sr * sin(a1), 0.0, 0.012, dark)
                }
                // gale – du skridiniai (vartotojo nuotrauka): iš išorinio lynas kyla į vidinį po viršutine juosta, nuo jo – strėlės viduje
                // po viršutine juosta į trečią skridinį prie galvos, iš jo – žemyn į karučio gervę
                val hl = if (nO >= M.tipSwitch) M.tipLo else M.tipHi; val zTop = if (M.tipEnd.isNaN()) jz + hl else jz + hl + (M.tipEnd - hl) * (M.tipLen - 1.0) / M.tipLen; val zI = zTop - 0.32
                val yI = stretch(M.jib0 + optShift(c) - 1.0, kj, kt); val y3 = stretch(M.tsY + M.pulShift, kj, kt); val z3 = jz + M.tsZ
                rope(0.06, yT, zc + sr, yI + 0.15, zI, 0.0, 0.012, dark)
                rope(M.tsX1, yI, zI + 0.15, y3, z3 + 0.15, 0.004 * (yI - y3), 0.012, dark)
                rope(M.tsX2, y3 - 0.15, z3, yD, zD + 0.21, 0.0, 0.012, dark)
                val nr = rcl.size
                if (nr > 0) { parts.add(Triple(FloatArray(6 * nr) { rv[it] }, FloatArray(nr) { rdp[it] }, IntArray(nr) { rcl[it] })); total += nr }
            }
        }
        if (publish) hits = hl
        if (glOut) {
            val g = gv!!; val sh = gs!!
            val m1 = gScale * kS   // 1 m kirpimo w vienetais
            val near = maxOf(0.3 * m1, (if (gMin == Double.MAX_VALUE) m1 else gMin) * 0.5)
            val far = maxOf(near * 2, maxOf(gMax, minOf(gMaxS, gMax * 4)) * 1.05 + m1)   // ir šešėlis ant žemės (ne toliau ×4)
            // kameros vieta akies sistemoje: taškas, kurio kirpimo x = y = w = 0 (projekcijos eilutės 0, 1, 3)
            val cam = FloatArray(3)
            pj?.let { q ->
                val a = doubleArrayOf(q[0].toDouble(), q[4].toDouble(), q[8].toDouble(), q[1].toDouble(), q[5].toDouble(), q[9].toDouble(), q[3].toDouble(), q[7].toDouble(), q[11].toDouble())
                val bb = doubleArrayOf(-q[12].toDouble(), -q[13].toDouble(), -q[15].toDouble())
                fun det(m: DoubleArray) = m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6])
                val d0 = det(a)
                if (kotlin.math.abs(d0) > 1e-300) for (j in 0 until 3) {
                    val mj = a.copyOf(); for (r in 0 until 3) mj[3 * r + j] = bb[r]
                    cam[j] = (det(mj) / d0 * kS).toFloat()
                }
            }
            val res = if (g.n == 0) null else Gl(g.a, g.n / 13, sh.a, sh.n / 3, gL, gUp, near.toFloat(), far.toFloat(), sunOk, cam, gRef)
            if (publish) { gl = res; scr = null }
            glSink?.invoke(res)
            return Scr(FloatArray(0), IntArray(0), 0, hl, ht)
        }
        if (total == 0) { if (publish) scr = null; return Scr(FloatArray(0), IntArray(0), 0, hl, ht) }
        // visų kranų trikampiai kartu: tolimesni (labiau neigiamas z) – pirmiau
        val src = IntArray(total); val loc = IntArray(total); val dAll = FloatArray(total); var q = 0
        for ((pi, pt) in parts.withIndex()) for (i in pt.third.indices) { src[q] = pi; loc[q] = i; dAll[q] = pt.second[i]; q++ }
        val idx = (0 until total).sortedBy { dAll[it] }
        val outV = FloatArray(total * 6); val outC = IntArray(total * 3); var o = 0
        for (g in idx) {
            val pt = parts[src[g]]; val i = loc[g]
            System.arraycopy(pt.first, 6 * i, outV, 6 * o, 6)
            val cc = pt.third[i]; outC[3 * o] = cc; outC[3 * o + 1] = cc; outC[3 * o + 2] = cc; o++
        }
        val res = Scr(outV, outC, o * 3, hl, ht)
        if (publish) scr = res
        return res
    }

    fun clear() { scr = null; gl = null; hits = emptyList() }
}
