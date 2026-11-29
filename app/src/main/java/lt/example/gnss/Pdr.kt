package lt.example.gnss

import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vieta be palydovų (bunkeryje, patalpose): skaičiavimas iš žingsnių. Lauke nuolat įsimenama paskutinė gera palydovų vieta;
 * kai palydovų (< 4 naudojamų) nebėra ilgiau nei 5 s ir einama – nuo tos vietos skaičiuojama žingsniais ir prietaiso kryptimi
 * (giroskopas). Tikslumo apskritimas didėja ~4 % nueito kelio. Žinomoje vietoje „Čia esu“ (žemėlapio kryžiukas) – paklaida vėl maža.
 * Vėl atsiradus geriems palydovams – grįžtama prie jų. Koordinatės ETRS89 (kaip žemėlapiai).
 */
object Pdr {
    @Volatile var active = false
        private set
    @Volatile private var lat = Double.NaN
    @Volatile private var lon = Double.NaN
    @Volatile private var acc = Double.NaN
    @Volatile var steps = 0
        private set
    /** Žingsnio ilgis (m): pradžioje 0,7, lauke derinamas pagal palydovų vietą. */
    @Volatile var stepLen = 0.7
        private set
    private var goodLat = Double.NaN; private var goodLon = Double.NaN; private var goodAcc = Double.NaN; private var goodMs = 0L
    private var satOkMs = 0L
    private var segLat = Double.NaN; private var segLon = Double.NaN; private var segSteps = 0
    private const val M = 111_320.0

    /** Gera palydovų vieta (ETRS89): įsimenama; jei skaičiuota iš žingsnių – grįžtama prie palydovų. */
    @Synchronized fun onGnss(la: Double, lo: Double, a: Double, used: Int, now: Long = System.currentTimeMillis()) {
        if (a.isNaN() || a > 8.0 || used < 6) return
        goodLat = la; goodLon = lo; goodAcc = a; goodMs = now
        // ranka nustatyta vieta („Čia esu“) 3 min. svarbesnė už palydovus patalpoje; vėliau – tik labai geras fiksas
        if (active && a <= (if (now - manualMs < 180_000L) 2.5 else 6.0)) { active = false }
        // žingsnio ilgis: ≥ 20 žingsnių atkarpa tarp gerų vietų
        if (segLat.isNaN()) { segLat = la; segLon = lo; segSteps = Steps.count; return }
        val n = Steps.count - segSteps
        if (n >= 20) {
            val d = dist(segLat, segLon, la, lo)
            if (a <= 4.0 && d / n in 0.45..0.95) stepLen = stepLen * 0.8 + d / n * 0.2
            segLat = la; segLon = lo; segSteps = Steps.count
        }
    }

    /** Kas sekundę: kiek palydovų galima naudoti. Ilgiau nei 5 s < 4 ir einama – pradedama nuo paskutinės geros vietos. */
    @Synchronized fun onStatus(usable: Int, now: Long = System.currentTimeMillis()) {
        if (usable >= 4) { satOkMs = now; return }
        if (active || goodLat.isNaN() || now - goodMs > 120_000L) return
        if (now - satOkMs > 5_000L && Steps.walking(now)) start(goodLat, goodLon, goodAcc.coerceAtLeast(2.0))
    }

    /** Žingsnis kryptimi headingDeg (null – kryptis nežinoma: tik didėja neapibrėžtumas). */
    @Synchronized fun onStep(headingDeg: Double?) {
        if (!active) return
        steps++
        if (headingDeg == null) { acc += stepLen; return }
        val h = Math.toRadians(headingDeg)
        lat += stepLen * cos(h) / M
        lon += stepLen * sin(h) / (M * cos(Math.toRadians(lat)))
        acc += 0.04 * stepLen
    }

    /** Wi-Fi vieta (apytikslė, tikslumas a m): vieta iš žingsnių patraukiama link jos. */
    @Synchronized fun correct(la: Double, lo: Double, a: Double) {
        if (!active || lat.isNaN()) return
        val w = (acc * acc / (acc * acc + a * a)).coerceIn(0.0, 0.6)
        lat += (la - lat) * w; lon += (lo - lon) * w
        acc = kotlin.math.sqrt((1 - w) * acc * acc).coerceAtLeast(minOf(acc, a * 0.8))
    }

    /** „Čia esu“: žinoma vieta (žemėlapio kryžiukas) – skaičiavimas tęsiamas nuo jos. */
    @Synchronized fun setHere(la: Double, lo: Double, now: Long = System.currentTimeMillis()) { manualMs = now; start(la, lo, 1.0) }
    private var manualMs = 0L

    private fun start(la: Double, lo: Double, a: Double) { lat = la; lon = lo; acc = a; steps = 0; active = true }

    @Synchronized fun stop() { active = false }

    /** Ištrinti viską: vietą iš žingsnių, įsimintą paskutinę palydovų vietą ir išmoktą žingsnio ilgį. */
    @Synchronized fun reset() {
        active = false; lat = Double.NaN; lon = Double.NaN; acc = Double.NaN; steps = 0; stepLen = 0.7
        goodLat = Double.NaN; goodLon = Double.NaN; goodAcc = Double.NaN; goodMs = 0L; segLat = Double.NaN; segLon = Double.NaN
    }

    /** (platuma, ilguma, tikslumas m) arba null. */
    fun pos(): DoubleArray? = if (active && !lat.isNaN()) doubleArrayOf(lat, lon, acc) else null

    private fun dist(a: Double, b: Double, c: Double, d: Double) = kotlin.math.hypot((c - a) * M, (d - b) * M * cos(Math.toRadians(a)))

    fun text(): String = if (active) "Vieta iš žingsnių: %d žingsnių po %.2f m, tikslumas ~%.1f m".format(Locale.US, steps, stepLen, acc)
        else "Vieta iš žingsnių: neįjungta (palydovų pakanka); žingsnio ilgis %.2f m".format(Locale.US, stepLen)
}
