package lt.example.gnss

import java.io.File
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/**
 * Taško matavimas (kaip geodezininko matuoklis): stovint vietoje kaupiamos dvi nepriklausomos padėtys –
 *  (1) programos (kodas + Doplerio glodinimas + bazės DGNSS pataisos, be vietos atminties ir be krano / žinomo aukščio / žinomos vietos apribojimų) ir
 *  (2) Android lusto fiksai (jų mediana) –
 * ir RTK FIX, jei jis pasiekiamas (tik įrenginiai su nešlio faze). Be fazės rezultatas – abiejų sujungimas pagal atvirkštines dispersijas.
 *
 * Dispersijos (2026-12-01 įrašai, 7 sesijos kabinoje ir 2 matavimai su A/B žurnalu):
 *  – lusto fiksas stovint UŽSIFIKSUOJA: sklaida 0,0–0,1 m per 4 min., nors pats lustas nurodo ±3,8…9,9 m. Todėl sklaida tikslumo nerodo,
 *    lusto σ imama iš paties lusto nurodyto tikslumo (hAcc), ne mažiau CHIP_FLOOR;
 *  – programos kodo sprendinys: sesijų medianos nuo lusto medianos nutolusios 2–24 m (vidurkis ~10 m), sklaida p50 ~9 m → σ ≥ APP_FLOOR.
 * Tai nėra tikroji paklaida: nepriklausomai žinomo taško nėra. Skirtumas tarp abiejų sprendinių rodomas ir didina nurodomą neapibrėžtį.
 * Rezultatai – matuoti_taskai.csv (ETRS89 = LKS-94 pagrindas; ir LKS-94 E, N); kas 30 s tarpinė eiga – matuojamas_taskas.csv.
 */
object PointMeasure {
    const val FILE = "matuoti_taskai.csv"
    const val PROGRESS_FILE = "matuojamas_taskas.csv"
    const val CHIP_FLOOR = 4.0
    const val APP_FLOOR = 10.0
    @Volatile var active = false; private set
    @Volatile var name = ""; private set
    @Volatile var target = 1.0; private set
    private var startMs = 0L
    private var dir: File? = null
    private var lastProgressMs = 0L
    private var out: DoubleArray? = null                 // paskutinė išlyginta padėtis (lat, lon, h)
    private val raw = ArrayList<DoubleArray>()           // neišlygintos padėtys (lat, lon)
    private val fix = ArrayList<DoubleArray>()           // FIX (lat, lon, h, σ)
    private val chip = ArrayList<DoubleArray>()          // lusto fiksai ETRS89 (lat, lon, h, tikslumas)

    class Result(val lat: Double, val lon: Double, val h: Double, val acc: Double, val how: String, val secs: Double, val n: Int,
                 val chipLat: Double = Double.NaN, val chipLon: Double = Double.NaN, val chipN: Int = 0,
                 val appLat: Double = Double.NaN, val appLon: Double = Double.NaN, val diff: Double = Double.NaN,
                 val chipScatter: Double = Double.NaN, val chipAcc: Double = Double.NaN) {
        val lks get() = toLks(lat, lon)
    }

    @Synchronized fun start(name: String, target: Double, now: Long = System.currentTimeMillis(), dir: File? = null) {
        this.name = name.replace(',', ' ').trim().ifEmpty { "Taškas" }; this.target = target
        startMs = now; out = null; raw.clear(); fix.clear(); chip.clear(); this.dir = dir; lastProgressMs = 0L
        TdcpFilter.memoryOff = true; TdcpFilter.reset()                 // naujas vidurkis nuo nulio, be atminties
        active = true
    }

    @Synchronized fun cancel() { active = false; TdcpFilter.memoryOff = false; TdcpFilter.reset() }

    /** Programos padėtis kas epochą: išlyginta (lat, lon, h) ir neišlyginta (rLat, rLon). */
    @Synchronized fun onSpp(lat: Double, lon: Double, h: Double, rLat: Double, rLon: Double) {
        if (!active || lat.isNaN() || rLat.isNaN()) return
        out = doubleArrayOf(lat, lon, h); raw.add(doubleArrayOf(rLat, rLon))
        if (raw.size > 7200) raw.removeAt(0)
        val now = System.currentTimeMillis()
        if (now - lastProgressMs >= 30_000L) { lastProgressMs = now; saveProgress(now) }
    }

    @Synchronized fun onFix(lat: Double, lon: Double, h: Double, sigma: Double) {
        if (!active) return
        fix.add(doubleArrayOf(lat, lon, h, sigma)); if (fix.size > 7200) fix.removeAt(0)
    }

    /** Android lusto fiksas (WGS84, ITRF) – perskaičiuojamas į ETRS89 kaip ir programos padėtis. */
    @Synchronized fun onChip(lat: Double, lon: Double, h: Double, acc: Double, now: Long = System.currentTimeMillis()) {
        if (!active || lat.isNaN() || lon.isNaN()) return
        val e = try { if (Etrs.enabled && !h.isNaN()) Etrs.llh(Etrs.yearOf(now), lat, lon, h) else doubleArrayOf(lat, lon, h) } catch (_: Exception) { doubleArrayOf(lat, lon, h) }
        chip.add(doubleArrayOf(e[0], e[1], e[2], acc)); if (chip.size > 7200) chip.removeAt(0)
    }

    private fun med(l: List<Double>): Double = l.sorted()[l.size / 2]

    @Synchronized fun current(now: Long = System.currentTimeMillis()): Result? {
        if (!active) return null
        val secs = (now - startMs) / 1000.0
        // lusto mediana
        var cLa = Double.NaN; var cLo = Double.NaN; var cH = Double.NaN; var cSig = Double.NaN; var cSc = Double.NaN; var cRep = Double.NaN
        if (chip.size >= 5) {
            cLa = med(chip.map { it[0] }); cLo = med(chip.map { it[1] }); cH = med(chip.filter { !it[2].isNaN() }.map { it[2] }.ifEmpty { listOf(Double.NaN) })
            val k = 111_320.0 * cos(Math.toRadians(cLa))
            val sc = chip.map { hypot((it[0] - cLa) * 111_320.0, (it[1] - cLo) * k) }.sorted()
            val rep = chip.mapNotNull { it[3].takeIf { a -> !a.isNaN() } }
            cSc = sc[(sc.size * 0.68).toInt().coerceAtMost(sc.size - 1)]; cRep = if (rep.isEmpty()) Double.NaN else med(rep)
            cSig = maxOf(CHIP_FLOOR, cSc, if (rep.isEmpty()) 0.0 else med(rep))
        }
        if (fix.size >= 10) {
            val la = med(fix.map { it[0] }); val lo = med(fix.map { it[1] }); val h = med(fix.map { it[2] })
            val k = 111_320.0 * cos(Math.toRadians(la))
            val sc = sqrt(fix.sumOf { (it[0] - la).let { d -> d * d } * 111_320.0 * 111_320.0 + (it[1] - lo).let { d -> d * d } * k * k } / fix.size)
            return Result(la, lo, h, maxOf(0.02, sc, med(fix.map { it[3] })), "RTK FIX", secs, fix.size, cLa, cLo, chip.size, chipScatter = cSc, chipAcc = cRep)
        }
        val o = out
        // programos sprendinys
        var aLa = Double.NaN; var aLo = Double.NaN; var aH = Double.NaN; var aSig = Double.NaN
        if (o != null && raw.size >= 5) {
            aLa = o[0]; aLo = o[1]; aH = o[2]
            val mLa = med(raw.map { it[0] }); val mLo = med(raw.map { it[1] })
            val k = 111_320.0 * cos(Math.toRadians(mLa))
            val d = raw.map { hypot((it[0] - mLa) * 111_320.0, (it[1] - mLo) * k) }.sorted()
            val scatter = d[(d.size * 0.68).toInt().coerceAtMost(d.size - 1)]           // 68 % neišlygintų padėčių – per tiek metrų
            aSig = maxOf(APP_FLOOR, scatter / sqrt(1.0 + secs / 60.0), 0.3 * scatter)
        }
        val haveA = !aLa.isNaN(); val haveC = !cLa.isNaN()
        if (!haveA && !haveC) return o?.let { Result(it[0], it[1], it[2], 99.0, "programa", secs, raw.size) }
        if (haveA && !haveC) return Result(aLa, aLo, aH, aSig, "programa (be lusto fiksų)", secs, raw.size, appLat = aLa, appLon = aLo)
        if (!haveA) return Result(cLa, cLo, cH, cSig, "lusto fiksų mediana", secs, chip.size, cLa, cLo, chip.size, chipScatter = cSc, chipAcc = cRep)
        // sujungimas pagal atvirkštines dispersijas; neapibrėžtis ne mažesnė už pusę skirtumo tarp sprendinių
        val wc = 1.0 / (cSig * cSig); val wa = 1.0 / (aSig * aSig)
        val la = (wc * cLa + wa * aLa) / (wc + wa); val lo = (wc * cLo + wa * aLo) / (wc + wa)
        val k = 111_320.0 * cos(Math.toRadians(la))
        val diff = hypot((aLa - cLa) * 111_320.0, (aLo - cLo) * k)
        val acc = maxOf(sqrt(1.0 / (wc + wa)), 0.5 * diff)
        // aukštis – iš lusto (programos kodo aukštis kabinoje ir pasaulyje nuklysdavo 10–27 m), jei lusto aukščio nėra – iš programos
        val h = if (!cH.isNaN()) cH else aH
        return Result(la, lo, h, acc, "lusto mediana + programa (DGNSS kodas)", secs, raw.size, cLa, cLo, chip.size, aLa, aLo, diff, cSc, cRep)
    }

    /** Tarpinė eiga (kas 30 s): net jei matavimas nebaigtas, eksportuojamame ZIP lieka paskutinis rezultatas. */
    private fun saveProgress(now: Long) {
        val d = dir ?: return
        try {
            val r = current(now) ?: return
            val f = File(d, PROGRESS_FILE); val head = !f.exists()
            f.appendText((if (head) "laikas_ms,pavadinimas,trukme_s,platuma,ilguma,aukstis_m,tikslumas_m,budas,lusto_platuma,lusto_ilguma,lusto_fiksu,programos_platuma,programos_ilguma,skirtumas_m\n" else "") +
                "%d,%s,%.0f,%.8f,%.8f,%.2f,%.2f,%s,%.8f,%.8f,%d,%.8f,%.8f,%.1f\n".format(Locale.US, now, name, r.secs, r.lat, r.lon, r.h, r.acc, r.how,
                    r.chipLat, r.chipLon, r.chipN, r.appLat, r.appLon, r.diff))
        } catch (_: Exception) {}
    }

    /** Baigia ir įrašo (dir – programos aplankas). */
    @Synchronized fun finish(dir: File?, now: Long = System.currentTimeMillis()): Result? {
        val r = current(now)
        active = false; TdcpFilter.memoryOff = false; TdcpFilter.reset()
        if (r == null || dir == null) return r
        try {
            val f = File(dir, FILE); val head = !f.exists()
            val e = r.lks
            f.appendText((if (head) "laikas_ms,pavadinimas,platuma,ilguma,aukstis_m,lks94_e,lks94_n,tikslumas_m,budas,trukme_s,epochu\n" else "") +
                "%d,%s,%.8f,%.8f,%.2f,%.2f,%.2f,%.2f,%s,%.0f,%d\n".format(Locale.US, now, name, r.lat, r.lon, r.h, e[0], e[1], r.acc, r.how, r.secs, r.n))
        } catch (_: Exception) {}
        return r
    }

    fun text(r: Result): String {
        val e = r.lks
        return "%s · %d:%02d · %s\n%.7f, %.7f  h %.1f m\nLKS-94: E %.2f  N %.2f\nTikslumas ±%s m%s%s".format(Locale.US,
            name, (r.secs / 60).toInt(), (r.secs % 60).toInt(), r.how, r.lat, r.lon, r.h, e[0], e[1],
            if (r.acc >= 99.0) "?" else if (r.acc < 0.1) "%.2f".format(Locale.US, r.acc) else "%.1f".format(Locale.US, r.acc),
            if (r.acc <= target) "  ✓ pasiektas (riba ±%.1f m)".format(Locale.US, target) else "  (riba ±%.1f m – laikykite ramiai)".format(Locale.US, target),
            (if (!r.diff.isNaN()) "\nLusto mediana (%d fiksų) ir programa skiriasi %.1f m".format(Locale.US, r.chipN, r.diff) else "") +
            (if (!r.chipScatter.isNaN()) "\nLusto fiksų sklaida %.1f m%s%s".format(Locale.US, r.chipScatter,
                if (r.chipScatter < 0.5 && r.chipN >= 30) " (užsifiksavęs – sklaida tikslumo nerodo)" else "",
                if (!r.chipAcc.isNaN()) ", pats lustas nurodo ±%.1f m".format(Locale.US, r.chipAcc) else "") else ""))
    }

    /** Ataskaitos skiltis: ar matavimas vyksta (ir fone), kiek laiko, dabartinis rezultatas ir abiejų sprendinių skirtumas. */
    fun reportText(now: Long = System.currentTimeMillis()): String {
        if (!active) return "Taško matavimas: nevyksta"
        val r = current(now) ?: return "Taško matavimas „$name“: vyksta %.0f s, padėties dar nėra".format(Locale.US, (now - startMs) / 1000.0)
        val e = r.lks
        return "Taško matavimas „%s“: VYKSTA (nebaigtas, neišsaugotas – tarpinė eiga %s), %.0f s, %s: %.7f, %.7f, h %.1f m, LKS-94 E %.2f N %.2f, tikslumas ±%.1f m; lusto fiksų %d, programos epochų %d%s; apatinės σ ribos: lustas %.0f m, programa %.0f m".format(Locale.US,
            name, PROGRESS_FILE, r.secs, r.how, r.lat, r.lon, r.h, e[0], e[1], r.acc, chip.size, raw.size,
            (if (!r.diff.isNaN()) ", sprendinių skirtumas %.1f m".format(Locale.US, r.diff) else "") +
                (if (!r.chipScatter.isNaN()) ", lusto fiksų sklaida %.1f m%s".format(Locale.US, r.chipScatter, if (!r.chipAcc.isNaN()) " (lusto nurodytas tikslumas ±%.1f m)".format(Locale.US, r.chipAcc) else "") else ""),
            CHIP_FLOOR, APP_FLOOR)
    }

    // ---- LKS-94 (EPSG:3346): GRS80, ašinis dienovidinis 24°, mastelis 0,9998, E0 500 000 (Krūgerio eilutės) ----
    private const val A = 6378137.0
    private const val F = 1 / 298.257222101
    private val N = F / (2 - F)
    private val AA = A / (1 + N) * (1 + N * N / 4 + N * N * N * N / 64)
    private val E = sqrt(F * (2 - F))
    private val alpha = doubleArrayOf(N / 2 - 2 * N * N / 3 + 5 * N * N * N / 16, 13 * N * N / 48 - 3 * N * N * N / 5, 61 * N * N * N / 240)

    /** ETRS89 (°) → LKS-94 (E, N, m). */
    fun toLks(lat: Double, lon: Double): DoubleArray {
        val phi = Math.toRadians(lat); val lam = Math.toRadians(lon - 24.0)
        val t = sinh(atanh(sin(phi)) - E * atanh(E * sin(phi)))
        val xi = atan2(t, cos(lam)); val eta = atanh(sin(lam) / sqrt(1 + t * t))
        var x = xi; var y = eta
        for (j in 1..3) { x += alpha[j - 1] * sin(2 * j * xi) * cosh(2 * j * eta); y += alpha[j - 1] * cos(2 * j * xi) * sinh(2 * j * eta) }
        return doubleArrayOf(500_000.0 + 0.9998 * AA * y, 0.9998 * AA * x)
    }
}
