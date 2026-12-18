package lt.example.projektai

import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Geometrija: LKS-94 (EPSG:3346, Gauso–Krūgerio projekcija, GRS80, ašinis dienovidinis 24°, mastelis 0,9998, E0 = 500 000)
 * ↔ WGS84 (Krūgerio eilutės, tikslumas < 1 mm), azimutas tarp taškų, vietinė plokščia projekcija.
 */
object Geo {
    private const val A = 6378137.0
    private const val F = 1 / 298.257222101
    private const val K0 = 0.9998
    private const val LON0 = 24.0
    private const val E0 = 500_000.0
    private val N = F / (2 - F)
    private val AA = A / (1 + N) * (1 + N * N / 4 + N * N * N * N / 64)
    private val E = sqrt(F * (2 - F))
    private val alpha = doubleArrayOf(
        N / 2 - 2 * N * N / 3 + 5 * N * N * N / 16,
        13 * N * N / 48 - 3 * N * N * N / 5,
        61 * N * N * N / 240)
    private val beta = doubleArrayOf(
        N / 2 - 2 * N * N / 3 + 37 * N * N * N / 96,
        N * N / 48 + N * N * N / 15,
        17 * N * N * N / 480)
    private val delta = doubleArrayOf(
        2 * N - 2 * N * N / 3 - 2 * N * N * N,
        7 * N * N / 3 - 8 * N * N * N / 5,
        56 * N * N * N / 15)

    /** WGS84 (°) → LKS-94 (rytai E, šiaurė N, m). */
    fun toLks(lat: Double, lon: Double): DoubleArray {
        val phi = Math.toRadians(lat); val lam = Math.toRadians(lon - LON0)
        val t = sinh(atanh(sin(phi)) - E * atanh(E * sin(phi)))
        val xi = atan2(t, cos(lam)); val eta = atanh(sin(lam) / sqrt(1 + t * t))
        var x = xi; var y = eta
        for (j in 1..3) { x += alpha[j - 1] * sin(2 * j * xi) * cosh(2 * j * eta); y += alpha[j - 1] * cos(2 * j * xi) * sinh(2 * j * eta) }
        return doubleArrayOf(E0 + K0 * AA * y, K0 * AA * x)
    }

    /** LKS-94 (E, N, m) → WGS84 (platuma, ilguma, °). */
    fun fromLks(e: Double, n: Double): DoubleArray {
        val xi = n / (K0 * AA); val eta = (e - E0) / (K0 * AA)
        var x = xi; var y = eta
        for (j in 1..3) { x -= beta[j - 1] * sin(2 * j * xi) * cosh(2 * j * eta); y -= beta[j - 1] * cos(2 * j * xi) * sinh(2 * j * eta) }
        val chi = kotlin.math.asin(sin(x) / cosh(y))
        var phi = chi
        for (j in 1..3) phi += delta[j - 1] * sin(2 * j * chi)
        val lam = atan2(sinh(y), cos(x))
        return doubleArrayOf(Math.toDegrees(phi), LON0 + Math.toDegrees(lam))
    }

    /** Dienovidinių konvergencija (°): kiek LKS-94 tinklelio „šiaurė“ pasukta nuo tikrosios (rytuose nuo 24° – teigiama). */
    fun convergence(lat: Double, lon: Double): Double = Math.toDegrees(atan(tan(Math.toRadians(lon - LON0)) * sin(Math.toRadians(lat))))

    /** Pradinis azimutas (°, 0–360) iš taško 1 į tašką 2 (sfera; trumpoms atkarpoms paklaida ≪ 0,01°). */
    fun azimuth(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2); val dl = Math.toRadians(lon2 - lon1)
        val y = sin(dl) * cos(p2); val x = cos(p1) * sin(p2) - sin(p1) * cos(p2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun dist(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
        hypot((lat2 - lat1) * 111_320.0, (lon2 - lon1) * 111_320.0 * cos(Math.toRadians((lat1 + lat2) / 2)))

    /** Kampo skirtumas a − b į (−180, 180]. */
    fun wrap(d: Double): Double { var x = (d + 540.0) % 360.0; if (x < 0) x += 360.0; return x - 180.0 }

    val compass = arrayOf("Š", "ŠR", "R", "PR", "P", "PV", "V", "ŠV")
    fun compassName(az: Double) = compass[(((az % 360 + 360) % 360 + 22.5) / 45).toInt() % 8]
}
