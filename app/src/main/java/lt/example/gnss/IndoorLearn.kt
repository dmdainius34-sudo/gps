package lt.example.gnss

import java.io.File
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Smulkus magnetinis žemėlapis (2×2 m langeliai): kiek kompasas klysta kiekvienoje patalpos vietoje (plienas, armatūra, kabeliai).
 * Mokomasi, kai šiaurė ką tik sukalibruota (≤ 15 min.), o vieta žinoma (palydovai, žingsniai po „Čia esu“, Wi-Fi). Grįžus į tą pačią
 * vietą be palydovų – tikroji kryptis = kompasas + deklinacija − išmokta klaida, ir šiaurė pataisoma.
 */
object MagGrid {
    const val FILE = "mag_grid.csv"
    private const val CELL = 2.0
    private class C(var sc: Double, var ss: Double, var n: Int)
    private val cells = HashMap<Long, C>()
    private const val M = 111_320.0
    private const val COS = 0.578                 // cos(54,7°) – Lietuvos platumoje pakanka (langelis ~2 m)

    private fun ix(lat: Double, lon: Double): Pair<Int, Int> = floor(lat * M / CELL).toInt() to floor(lon * M * COS / CELL).toInt()
    private fun key(a: Int, b: Int) = (a.toLong() shl 32) or (b.toLong() and 0xFFFFFFFFL)

    /** err – kompaso klaida (°): kompasas + deklinacija − tikroji kryptis. */
    @Synchronized fun learn(lat: Double, lon: Double, err: Double) {
        val (a, b) = ix(lat, lon)
        val c = cells.getOrPut(key(a, b)) { C(0.0, 0.0, 0) }
        if (c.n >= 300) { c.sc /= 2; c.ss /= 2; c.n /= 2 }
        c.sc += cos(Math.toRadians(err)); c.ss += sin(Math.toRadians(err)); c.n++
    }

    /** Išmokta klaida vietoje (savas langelis arba 3×3 aplinka) ir jos patikimumas (vektoriaus ilgis 0…1), arba null. */
    @Synchronized fun errAt(lat: Double, lon: Double): Pair<Double, Double>? {
        val (a, b) = ix(lat, lon)
        cells[key(a, b)]?.takeIf { it.n >= 5 }?.let { return Math.toDegrees(atan2(it.ss, it.sc)) to sqrt(it.sc * it.sc + it.ss * it.ss) / it.n }
        var sc = 0.0; var ss = 0.0; var n = 0
        for (da in -1..1) for (db in -1..1) cells[key(a + da, b + db)]?.let { sc += it.sc; ss += it.ss; n += it.n }
        if (n < 8) return null
        return Math.toDegrees(atan2(ss, sc)) to sqrt(sc * sc + ss * ss) / n
    }

    val size get() = cells.size

    @Synchronized fun clear() = cells.clear()

    @Synchronized fun save(d: File) {
        try { File(d, FILE).bufferedWriter().use { w -> w.write("raktas,cos,sin,n\n")
            for ((k, c) in cells) w.write(String.format(Locale.US, "%d,%.4f,%.4f,%d\n", k, c.sc, c.ss, c.n)) } } catch (_: Exception) {}
    }

    @Synchronized fun load(d: File) {
        try { val f = File(d, FILE); if (!f.exists()) return
            f.readLines().drop(1).forEach { l -> val v = l.split(','); if (v.size >= 4) cells[v[0].toLong()] = C(v[1].toDouble(), v[2].toDouble(), v[3].toInt()) }
        } catch (_: Exception) {}
    }
}

/**
 * Vieta pagal Wi-Fi „pirštų atspaudus“: kai vieta tiksliai žinoma, įsimenama, kokie tinklai kokiu stiprumu girdimi. Vėliau be palydovų
 * dabartinis vaizdas lyginamas su įsimintais (3 artimiausi) – gaunama apytikslė vieta (~2–5 m), ja pataisoma vieta iš žingsnių.
 */
object WifiFp {
    const val FILE = "wifi_fp.csv"
    class Fp(val lat: Double, val lon: Double, val rssi: Map<String, Int>)
    private val list = ArrayList<Fp>()
    private const val MISS = -100
    @Volatile var lastMatchM = Double.NaN
        private set

    val size get() = list.size

    /** Įsiminti (jei arti jau yra įrašas – ne dažniau kaip kas 3 m). */
    @Synchronized fun record(lat: Double, lon: Double, scan: Map<String, Int>) {
        if (scan.size < 3) return
        if (list.any { dist(it.lat, it.lon, lat, lon) < 3.0 }) return
        list.add(Fp(lat, lon, scan)); while (list.size > 3000) list.removeAt(0)
    }

    private fun dist(a: Double, b: Double, c: Double, d: Double) = kotlin.math.hypot((c - a) * 111_320.0, (d - b) * 111_320.0 * cos(Math.toRadians(a)))

    private fun diff(a: Map<String, Int>, b: Map<String, Int>): Double {
        val keys = a.keys + b.keys; var s = 0.0; var common = 0
        for (k in keys) { val x = a[k] ?: MISS; val y = b[k] ?: MISS; if (a.containsKey(k) && b.containsKey(k)) common++; s += (x - y).toDouble() * (x - y) }
        return if (common < 3) Double.MAX_VALUE else sqrt(s / keys.size)
    }

    /** Vieta (lat, lon) iš 3 artimiausių atspaudų arba null (per mažai bendrų tinklų ar per skirtingi). */
    @Synchronized fun locate(scan: Map<String, Int>): DoubleArray? {
        if (scan.size < 3 || list.isEmpty()) return null
        val best = list.map { it to diff(it.rssi, scan) }.filter { it.second < 12.0 }.sortedBy { it.second }.take(3)
        if (best.isEmpty()) return null
        var w = 0.0; var la = 0.0; var lo = 0.0
        for ((f, d) in best) { val k = 1.0 / (d + 1.0); w += k; la += f.lat * k; lo += f.lon * k }
        lastMatchM = best.first().second
        return doubleArrayOf(la / w, lo / w)
    }

    @Synchronized fun clear() = list.clear()

    @Synchronized fun save(d: File) {
        try { File(d, FILE).bufferedWriter().use { w -> for (f in list) w.write(String.format(Locale.US, "%.7f;%.7f;", f.lat, f.lon) + f.rssi.entries.joinToString(",") { "${it.key}=${it.value}" } + "\n") } } catch (_: Exception) {}
    }

    @Synchronized fun load(d: File) {
        try { val f = File(d, FILE); if (!f.exists()) return
            f.readLines().forEach { l -> val p = l.split(';'); if (p.size >= 3) list.add(Fp(p[0].toDouble(), p[1].toDouble(),
                p[2].split(',').mapNotNull { e -> e.split('=').takeIf { it.size == 2 }?.let { it[0] to it[1].toInt() } }.toMap())) }
        } catch (_: Exception) {}
    }
}

/** Šiaurės palaikymas patalpoje pagal magnetinį žemėlapį: 20 s langas, pataisa tik pastoviam skirtumui. */
object MagNorth {
    private val hist = ArrayDeque<Pair<Long, Double>>()
    @Volatile var fixes = 0
        private set
    private var lastFixMs = 0L

    /** d – vaizdo kryptis − tikroji pagal magnetinį žemėlapį (°). Grąžina pataisą arba null. */
    @Synchronized fun onSample(d: Double, now: Long = System.currentTimeMillis()): Double? {
        hist.addLast(now to d); while (hist.isNotEmpty() && now - hist.first().first > 20_000L) hist.removeFirst()
        if (hist.size < 15 || now - lastFixMs < 20_000L) return null
        var c = 0.0; var s = 0.0
        for ((_, x) in hist) { c += cos(Math.toRadians(x)); s += sin(Math.toRadians(x)) }
        val r = sqrt(c * c + s * s) / hist.size
        val m = Math.toDegrees(atan2(s, c))
        if (r < 0.996 || kotlin.math.abs(m) < 2.0) return null
        lastFixMs = now; hist.clear(); fixes++
        return 0.5 * m
    }

    fun text(): String = "Magnetinis žemėlapis (2×2 m): langelių %d, pataisų %d; Wi-Fi atspaudų %d%s".format(Locale.US, MagGrid.size, fixes, WifiFp.size,
        if (WifiFp.lastMatchM.isNaN()) "" else ", paskutinis atitikimas %.1f dB".format(Locale.US, WifiFp.lastMatchM))
}
