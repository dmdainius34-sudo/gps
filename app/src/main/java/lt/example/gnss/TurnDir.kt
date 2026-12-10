package lt.example.gnss

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Krano sukimosi krypties šablonas (vartotojo idėja, 2026-12-10): sukantis kranui kabina juda kryptimi, kuri planšetės krypties
 * (giroskopas, sukalibruota šiaurė) atžvilgiu visada ta pati – planšetė kabinoje pritvirtinta. Kampas išmokstamas iš TDCP poslinkių
 * sukantis (apskritiminis vidurkis; sukant į kitą pusę – +180°). Kol kranas sukasi, žymeklis negali eiti prieš šią kryptį
 * (atgalinė poslinkio dalis atmetama), į šonus ir pirmyn – kaip įprasta. Atstumas nemodeliuojamas, krano ašis nenaudojama.
 * Įrašai (12-09 tab 165°, zip 159°, 12-10 157°; R 0,72–0,85) – kampas tarp sesijų pastovus, todėl įsimenamas faile.
 */
object TurnDir {
    @Volatile var enabled = System.getProperty("turn.dir") != "false"
    private const val MIN_N = 15
    private const val MIN_R = 0.6
    private const val DECAY = 0.995              // senesni mėginiai pamažu pamirštami (planšetę perdėjus kampas pasikeičia)
    private var sx = 0.0; private var sy = 0.0; private var sw = 0.0
    @Volatile var samples = 0L; private set
    @Volatile var clipped = 0L; private set
    var store: java.io.File? = null
        set(v) { field = v; load() }
    private var lastSave = 0L

    @Synchronized private fun load() {
        try { store?.takeIf { it.exists() }?.readText()?.trim()?.split(',')?.map { it.toDouble() }?.let { if (it.size >= 3) { sx = it[0]; sy = it[1]; sw = it[2] } } } catch (_: Exception) {}
    }
    @Synchronized private fun save(now: Long) {
        if (now - lastSave < 30_000L) return
        lastSave = now
        try { store?.writeText("%.6f,%.6f,%.3f".format(java.util.Locale.US, sx, sy, sw)) } catch (_: Exception) {}
    }

    /** Išmoktas kampas (°) tarp kabinos judėjimo krypties ir planšetės krypties, kai sukasi pagal laikrodžio rodyklę; null – dar nežinomas. */
    @Synchronized fun offset(): Double? {
        if (sw < MIN_N || hypot(sx, sy) / sw < MIN_R) return null
        return Math.toDegrees(atan2(sy, sx))
    }

    /** Mokymasis: TDCP poslinkis (rytai, šiaurė, m) sukantis kranui; yaw – planšetės kryptis (°), omega – sukimosi greitis (°/s). */
    @Synchronized fun learn(now: Long, dE: Double, dN: Double, n: Int, sigma: Double, yaw: Double, omega: Double) {
        if (kotlin.math.abs(omega) < 2.0 || hypot(dE, dN) < 0.05 || n < 5 || sigma > 0.05) return
        val a = Math.toRadians(Math.toDegrees(atan2(dE, dN)) - yaw + (if (omega < 0) 180.0 else 0.0))
        sx = sx * DECAY + cos(a); sy = sy * DECAY + sin(a); sw = sw * DECAY + 1.0
        samples++; save(now)
    }

    /** Laukiama judėjimo kryptis (rytai, šiaurė – vienetinis vektorius) arba null. */
    fun dir(yaw: Double?, omega: Double): DoubleArray? {
        if (!enabled || yaw == null || kotlin.math.abs(omega) < 1.0) return null
        val off = offset() ?: return null
        val az = Math.toRadians(yaw + off + (if (omega < 0) 180.0 else 0.0))
        return doubleArrayOf(sin(az), cos(az))
    }

    fun noteClip() { clipped++ }

    fun text(): String = "Krano sukimosi krypties šablonas: " + (if (!enabled) "išjungtas" else offset()?.let {
        "kryptis %.0f° nuo planšetės krypties (mėginių %d, pastovumas %.2f); žymeklis neleistas atgal %d k.".format(java.util.Locale.US, it, samples, hypot(sx, sy) / maxOf(sw, 1e-9), clipped)
    } ?: "mokomasi (mėginių %.0f iš %d)".format(java.util.Locale.US, sw, MIN_N))
}
