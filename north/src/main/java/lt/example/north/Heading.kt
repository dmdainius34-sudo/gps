package lt.example.north

import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Telefono kryptis: giroskopas (žaidimų sukimo vektorius, be kompaso) seka pasisukimus, kalibravimas pagal sieną duoda
 * pataisą (offset): tikroji kryptis = santykinė + offset. Kompasas (sukimo vektorius su magnetometru) naudojamas tik atkurti
 * kryptį paleidus iš naujo: kalibruojant įsimenama, kiek kompasas toje vietoje klysta.
 */
object Heading {
    /** Santykinė (giroskopo) ir kompaso kryptis (°) – paskutinės reikšmės. */
    @Volatile var rel = Double.NaN
    @Volatile var mag = Double.NaN
    /** Telefonas paguldytas (tada kryptis – ekrano viršus, kitaip – nugarėlė / kamera). */
    @Volatile var flat = false
    @Volatile var fieldUt = Double.NaN
    /** Pataisa (°): NaN – nekalibruota šioje sesijoje. */
    @Volatile var offset = Double.NaN
    @Volatile var source = ""
    @Volatile var calMs = 0L

    /**
     * Rodomo krypties vektorius pasaulio koordinatėse (rytai, šiaurė) iš sukimo matricos R (pasaulis = R · prietaisas):
     * paguldytas – ekrano viršus (+Y), kitaip – nugarėlė (−Z, kamera). Grąžina azimutą (°) ir ar paguldytas.
     */
    fun pointing(r: FloatArray): Pair<Double, Boolean> {
        val isFlat = abs(r[8]) > 0.8f
        val e: Double; val n: Double
        if (isFlat) { e = r[1].toDouble(); n = r[4].toDouble() } else { e = -r[2].toDouble(); n = -r[5].toDouble() }
        if (hypot(e, n) < 1e-6) return Double.NaN to isFlat
        return (Math.toDegrees(atan2(e, n)) + 360.0) % 360.0 to isFlat
    }

    /** Tikroji kryptis (°) arba null. */
    fun trueHeading(): Double? = if (offset.isNaN() || rel.isNaN()) null else (rel + offset + 360.0) % 360.0

    /** Kalibravimas: telefonas dabar žiūri tikruoju azimutu az. Grąžina pataisą (kiek pasikeitė kryptis, °). */
    fun calibrate(az: Double, src: String, now: Long = System.currentTimeMillis()): Double {
        val before = trueHeading()
        offset = Geo.wrap(az - rel)
        source = src; calMs = now
        return if (before == null) Double.NaN else Geo.wrap(az - before)
    }

    /** Kompaso atkūrimas: magErr – kompaso klaida toje vietoje (kompasas + deklinacija − tikroji), decl – deklinacija. */
    fun restoreFromMag(magErr: Double, decl: Double, now: Long = System.currentTimeMillis()): Boolean {
        if (mag.isNaN() || rel.isNaN()) return false
        val t = (mag + decl - magErr + 720.0) % 360.0
        offset = Geo.wrap(t - rel); source = "atkurta pagal kompasą"; calMs = now
        return true
    }

    /** Kompasas patikimas: Žemės laukas Lietuvoje ~51 µT; armatūra / elektra jį iškraipo. */
    fun magOk() = !fieldUt.isNaN() && fieldUt in 40.0..62.0
}

/** Kalibravimų žurnalas (CSV programos aplanke). */
object CalLog {
    const val FILE = "kalibravimai.csv"
    class Rec(val ms: Long, val lat: Double, val lon: Double, val trueAz: Double, val corr: Double, val magErr: Double, val how: String)

    fun all(dir: File): List<Rec> = try {
        val f = File(dir, FILE); if (!f.exists()) emptyList() else f.readLines().drop(1).mapNotNull { l ->
            val v = l.split(','); if (v.size < 7) null else try {
                Rec(v[0].toLong(), v[1].toDouble(), v[2].toDouble(), v[3].toDouble(), v[4].toDoubleOrNull() ?: Double.NaN, v[5].toDoubleOrNull() ?: Double.NaN, v[6])
            } catch (_: Exception) { null } }
    } catch (_: Exception) { emptyList() }

    fun add(dir: File, r: Rec) {
        val f = File(dir, FILE)
        if (!f.exists()) f.writeText("laikas_ms,platuma,ilguma,tikroji_kryptis,pataisa,kompaso_klaida,budas\n")
        fun d(x: Double, n: Int) = if (x.isNaN()) "" else "%.${n}f".format(Locale.US, x)
        f.appendText("${r.ms},${d(r.lat, 7)},${d(r.lon, 7)},${d(r.trueAz, 2)},${d(r.corr, 2)},${d(r.magErr, 2)},${r.how.replace(',', ' ')}\n")
    }

    fun write(dir: File, rs: List<Rec>) {
        File(dir, FILE).delete(); rs.forEach { add(dir, it) }
    }

    /** Naujausias įrašas su kompaso klaida iki 100 m, ne senesnis nei 30 d. */
    fun nearestMag(dir: File, lat: Double, lon: Double, now: Long = System.currentTimeMillis()): Rec? =
        all(dir).filter { !it.magErr.isNaN() && now - it.ms < 30L * 86_400_000L && !lat.isNaN() && Geo.dist(lat, lon, it.lat, it.lon) <= 100.0 }.maxByOrNull { it.ms }
}
