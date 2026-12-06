package lt.example.gnss

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Magnetinio trikdžio sargas (nekalibruotas magnetometras: neapdorotas laukas + sistemos įvertintas poslinkis).
 * Trikdis, kai išvalyto lauko stipris toli nuo Žemės (Lietuvoje ~51 µT), kai jis per paskutines 5 s svyruoja
 * (metalas, srovė šalia) arba kai per 30 s smarkiai pasikeitė poslinkis (prijungtas laidas, magnetas, dėklas).
 */
object MagWatch {
    const val EARTH_UT = 51.5
    private class S(val ms: Long, val b: Double, val bias: DoubleArray)
    private val hist = ArrayDeque<S>()
    @Volatile var fieldUt = Double.NaN
        private set
    @Volatile var disturbed = false
        private set
    /** Paskutinis lauko vektorius prietaiso ašyse (µT) – pakrovėjo poveikiui (PowerWatch). */
    @Volatile var lastVec: DoubleArray? = null
        private set
    @Volatile var why = "dar nėra duomenų"
        private set

    /** Lauko pokytis vienam baterijos srovės amperui prietaiso ašyse (µT/A); + kraunama, − eikvojama. Tik išmatuotam modeliui. */
    private val K: DoubleArray = if (android.os.Build.MODEL == "SM-X926B") doubleArrayOf(1.58, -3.74, -8.81) else doubleArrayOf(0.0, 0.0, 0.0)
    val hasCurrentModel get() = K.any { it != 0.0 }
    /** Baterijos srovė A (PowerWatch, kas sekundę). */
    @Volatile var currentA = Double.NaN
    /** Laukas be srovės pataisos (palyginimui ir pakrovejo_log.csv). */
    @Volatile var rawVec: DoubleArray? = null
        private set
    @Volatile var rawUt = Double.NaN
        private set
    /** Kompaso kryptis (magnetinė, °) su srovės pataisa ir be jos – ta pačia taisykle kaip vaizdo kryptis (nugarėlė; gulint – viršus). */
    @Volatile var headingCorr = Double.NaN
        private set
    @Volatile var headingRaw = Double.NaN
        private set

    /** up – „aukštyn“ prietaiso ašyse (iš rotation vector matricos 3 eilutės). */
    fun updateHeading(ux: Double, uy: Double, uz: Double) {
        fun hd(m: DoubleArray?): Double {
            if (m == null) return Double.NaN
            val d = m[0] * ux + m[1] * uy + m[2] * uz
            val n = doubleArrayOf(m[0] - d * ux, m[1] - d * uy, m[2] - d * uz)            // horizontali lauko dalis = magnetinė šiaurė
            val nl = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]); if (nl < 3.0) return Double.NaN
            for (k in 0..2) n[k] /= nl
            val e = doubleArrayOf(n[1] * uz - n[2] * uy, n[2] * ux - n[0] * uz, n[0] * uy - n[1] * ux)   // rytai = šiaurė × aukštyn
            // nugarėlė (−Z); beveik vertikali – viršutinis kraštas (+Y) arba apatinis
            var b = doubleArrayOf(0.0, 0.0, -1.0)
            var be = b[0] * e[0] + b[1] * e[1] + b[2] * e[2]; var bn = b[0] * n[0] + b[1] * n[1] + b[2] * n[2]
            if (kotlin.math.hypot(be, bn) < 0.3) { val sg = if (-uz > 0) -1.0 else 1.0; b = doubleArrayOf(0.0, sg, 0.0); be = b[1] * e[1]; bn = b[1] * n[1] }
            return (Math.toDegrees(kotlin.math.atan2(be, bn)) + 360.0) % 360.0
        }
        headingCorr = hd(lastVec); headingRaw = hd(rawVec)
    }

    @Synchronized fun onUncal(ms: Long, raw: FloatArray) {
        val bias = doubleArrayOf(raw[3].toDouble(), raw[4].toDouble(), raw[5].toDouble())
        val x0 = raw[0] - bias[0]; val y0 = raw[1] - bias[1]; val z0 = raw[2] - bias[2]
        // baterijos / pakrovėjo srovės laukas atimamas (išmatuota 2026-12-06: laukas tiesiškai seka srovę, liekana σ ≈ 1–2 µT)
        val i = currentA.let { if (it.isNaN()) 0.0 else it }
        val x = x0 - K[0] * i; val y = y0 - K[1] * i; val z = z0 - K[2] * i
        rawVec = doubleArrayOf(x0, y0, z0); rawUt = sqrt(x0 * x0 + y0 * y0 + z0 * z0)
        val b = sqrt(x * x + y * y + z * z)
        hist.addLast(S(ms, b, bias)); while (hist.isNotEmpty() && ms - hist.first().ms > 30_000L) hist.removeFirst()
        fieldUt = b; lastVec = doubleArrayOf(x, y, z)
        val recent = hist.filter { ms - it.ms <= 5_000L }.map { it.b }
        val mean = recent.average(); val sd = sqrt(recent.sumOf { (it - mean) * (it - mean) } / recent.size)
        val first = hist.first().bias
        val dBias = sqrt((0..2).sumOf { (bias[it] - first[it]).let { d -> d * d } })
        disturbed = true
        why = when {
            abs(mean - EARTH_UT) > 12.0 -> "lauko stipris %.0f µT (Žemės ~%.0f)".format(java.util.Locale.US, mean, EARTH_UT)
            sd > 3.0 -> "laukas svyruoja ±%.1f µT".format(java.util.Locale.US, sd)
            dBias > 5.0 -> "pasikeitė magnetometro poslinkis %.0f µT (laidas, magnetas?)".format(java.util.Locale.US, dBias)
            else -> { disturbed = false; "švarus (%.0f µT)".format(java.util.Locale.US, mean) }
        }
    }
}

/** Žingsniai: einama, jei paskutinis žingsnis ne senesnis nei 3 s. */
object Steps {
    @Volatile var lastMs = 0L
    @Volatile var count = 0
    fun onStep(ms: Long) { prevMs = lastMs; lastMs = ms; count++ }
    @Volatile private var prevMs = 0L
    // ėjimas – ≥ 2 žingsniai per 3 s (vienas – dažnai tik prisilietimas prie ekrano)
    fun walking(now: Long = System.currentTimeMillis()) = now - lastMs < 3_000L && lastMs - prevMs < 3_000L
}

/**
 * Ar magnetometru galima keisti / tvirtinti šiaurę. Krano kabinoje (2026-12-02: laukas 73 µT, metalas sukasi kartu su kabina)
 * magnetinis žemėlapis šiaurę numušdavo 38°, o magnetometras paskui klaidingą kryptį dar „patvirtindavo“.
 * null – galima; kitaip – priežastis (įrašoma į įvykių žurnalą).
 */
object MagGate {
    @Volatile var inCabin: () -> Boolean = { false }

    fun block(): String? = when {
        inCabin() -> "krano kabina – magnetometras matuoja kabinos metalą" + (if (!MagWatch.fieldUt.isNaN()) " (%.0f µT)".format(java.util.Locale.US, MagWatch.fieldUt) else "")
        MagWatch.disturbed -> "magnetinis trikdis: ${MagWatch.why}"
        else -> null
    }

    /** Šaltinis remiasi magnetometru (magnetinis žemėlapis, žurnalas+magnetometras). */
    fun isMagnetic(src: String) = src.contains("magnet", ignoreCase = true)
}
