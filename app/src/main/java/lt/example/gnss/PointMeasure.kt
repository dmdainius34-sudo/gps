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
 * Taško matavimas (kaip geodezininko matuoklis): stovint vietoje kaupiama programos padėtis (TDCP išlyginimas be vietos atminties,
 * be krano / žinomo aukščio / žinomos vietos apribojimų – kita vieta, kitas kranas) ir RTK FIX, jei jis pasiekiamas.
 * Rodomas sąžiningas tikslumas: neišlygintos padėties sklaida mažėja tik ~kas minutę (atspindžių paklaidos koreliuotos minutėmis),
 * ir ne mažiau kaip 0,3 jos (nesusividurkinantis poslinkis). FIX (≥ 10 epochų) – centimetrai.
 * Rezultatai – matuoti_taskai.csv (ETRS89 = LKS-94 pagrindas; ir LKS-94 E, N).
 */
object PointMeasure {
    const val FILE = "matuoti_taskai.csv"
    @Volatile var active = false; private set
    @Volatile var name = ""; private set
    @Volatile var target = 1.0; private set
    private var startMs = 0L
    private var out: DoubleArray? = null                 // paskutinė išlyginta padėtis (lat, lon, h)
    private val raw = ArrayList<DoubleArray>()           // neišlygintos padėtys (lat, lon)
    private val fix = ArrayList<DoubleArray>()           // FIX (lat, lon, h, σ)

    class Result(val lat: Double, val lon: Double, val h: Double, val acc: Double, val how: String, val secs: Double, val n: Int) {
        val lks get() = toLks(lat, lon)
    }

    @Synchronized fun start(name: String, target: Double, now: Long = System.currentTimeMillis()) {
        this.name = name.replace(',', ' ').trim().ifEmpty { "Taškas" }; this.target = target
        startMs = now; out = null; raw.clear(); fix.clear()
        TdcpFilter.memoryOff = true; TdcpFilter.reset()                 // naujas vidurkis nuo nulio, be atminties
        active = true
    }

    @Synchronized fun cancel() { active = false; TdcpFilter.memoryOff = false; TdcpFilter.reset() }

    /** Programos padėtis kas epochą: išlyginta (lat, lon, h) ir neišlyginta (rLat, rLon). */
    @Synchronized fun onSpp(lat: Double, lon: Double, h: Double, rLat: Double, rLon: Double) {
        if (!active || lat.isNaN() || rLat.isNaN()) return
        out = doubleArrayOf(lat, lon, h); raw.add(doubleArrayOf(rLat, rLon))
        if (raw.size > 7200) raw.removeAt(0)
    }

    @Synchronized fun onFix(lat: Double, lon: Double, h: Double, sigma: Double) {
        if (!active) return
        fix.add(doubleArrayOf(lat, lon, h, sigma)); if (fix.size > 7200) fix.removeAt(0)
    }

    @Synchronized fun current(now: Long = System.currentTimeMillis()): Result? {
        if (!active) return null
        val secs = (now - startMs) / 1000.0
        if (fix.size >= 10) {
            val la = fix.map { it[0] }.sorted()[fix.size / 2]; val lo = fix.map { it[1] }.sorted()[fix.size / 2]
            val h = fix.map { it[2] }.sorted()[fix.size / 2]
            val k = 111_320.0 * cos(Math.toRadians(la))
            val sc = sqrt(fix.sumOf { (it[0] - la).let { d -> d * d } * 111_320.0 * 111_320.0 + (it[1] - lo).let { d -> d * d } * k * k } / fix.size)
            return Result(la, lo, h, maxOf(0.02, sc, fix.map { it[3] }.sorted()[fix.size / 2]), "RTK FIX", secs, fix.size)
        }
        val o = out ?: return null
        if (raw.size < 5) return Result(o[0], o[1], o[2], 99.0, "programa", secs, raw.size)
        val mLa = raw.map { it[0] }.sorted()[raw.size / 2]; val mLo = raw.map { it[1] }.sorted()[raw.size / 2]
        val k = 111_320.0 * cos(Math.toRadians(mLa))
        val d = raw.map { hypot((it[0] - mLa) * 111_320.0, (it[1] - mLo) * k) }.sorted()
        val scatter = d[(d.size * 0.68).toInt().coerceAtMost(d.size - 1)]           // 68 % neišlygintų padėčių – per tiek metrų
        val acc = maxOf(0.5, scatter / sqrt(1.0 + secs / 60.0), 0.3 * scatter)
        return Result(o[0], o[1], o[2], acc, "programa (TDCP vidurkis)", secs, raw.size)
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
        return "%s · %d:%02d · %s\n%.7f, %.7f  h %.1f m\nLKS-94: E %.2f  N %.2f\nTikslumas ±%s m%s".format(Locale.US,
            name, (r.secs / 60).toInt(), (r.secs % 60).toInt(), r.how, r.lat, r.lon, r.h, e[0], e[1],
            if (r.acc >= 99.0) "?" else if (r.acc < 0.1) "%.2f".format(Locale.US, r.acc) else "%.1f".format(Locale.US, r.acc),
            if (r.acc <= target) "  ✓ pasiektas (riba ±%.1f m)".format(Locale.US, target) else "  (riba ±%.1f m – laikykite ramiai)".format(Locale.US, target))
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
