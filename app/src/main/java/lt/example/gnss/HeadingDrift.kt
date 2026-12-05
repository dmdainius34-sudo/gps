package lt.example.gnss

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Giroskopo nuplaukimas: kiek kryptis „nuplaukia“ per valandą, išmatuota tarp dviejų kalibravimų toje pačioje programos sesijoje
 * (10 min.–6 val. tarpas). Toliau šis greitis atimamas nuolat – po kalibravimo patalpoje šiaurė išsilaiko ilgiau.
 */
object HeadingDrift {
    /** Nuplaukimo greitis (°/val.), taikomas kaip pataisa. */
    @Volatile var rate = 0.0
    private var lastCalMs = 0L
    @Volatile var lastMeasured = Double.NaN
        private set

    /** Kalibravimas pataisė kryptį d (°, kaip calibrateTo: kryptis − tikroji) – nauja nuplaukimo greičio informacija. */
    @Synchronized fun onCalibration(d: Double, now: Long = System.currentTimeMillis()) {
        val prev = lastCalMs; lastCalMs = now
        if (prev == 0L) return
        val h = (now - prev) / 3_600_000.0
        if (h < 10.0 / 60.0 || h > 6.0) return
        val r = d / h                                         // likęs (dar nepataisytas) nuplaukimas
        // didelė pataisa – ne nuplaukimas (kryptis buvo bloga dėl kitų priežasčių: paleidimas iš naujo, klaidingas kalibravimas)
        if (abs(d) > 6.0 || abs(r) > 4.0) return
        lastMeasured = r
        rate = (rate + 0.3 * r).coerceIn(-MAX_RATE, MAX_RATE)
    }

    /** Didžiausias taikomas nuplaukimas (°/val.): geras telefono giroskopas nuplaukia ~1–3 °/val. */
    const val MAX_RATE = 3.0

    /** Pataisa (°) laiko tarpui dtSec. */
    fun step(dtSec: Double): Double = rate * dtSec / 3600.0

    fun text(): String = "Giroskopo nuplaukimas: taisoma %+.1f °/val.%s".format(Locale.US, rate,
        if (lastMeasured.isNaN()) " (dar neišmatuota – reikia dviejų kalibravimų 10 min.–6 val. tarpu)" else ", paskutinis matavimas %+.1f °/val.".format(Locale.US, lastMeasured))
}

/**
 * Pastato kryptys (Heuristic Drift Elimination): patalpose dažniausiai einama lygiagrečiai sienoms. Iš tiesių ėjimo atkarpų netrukus po
 * kalibravimo išmokstama pastato ašis (kryptis kas 90°); vėliau, einant tiesiai beveik ta kryptimi (±8°), mažas nukrypimas
 * laikomas giroskopo nuplaukimu ir dalis jo pataisoma.
 */
object Hde {
    @Volatile var axis = Double.NaN
        private set
    private var axLat = Double.NaN; private var axLon = Double.NaN
    private var sc = 0.0; private var ss = 0.0; private var nAx = 0
    private val win = ArrayDeque<Double>()
    @Volatile var fixes = 0
        private set
    const val SEG = 10

    @Synchronized fun reset() { axis = Double.NaN; sc = 0.0; ss = 0.0; nAx = 0; win.clear(); fixes = 0 }

    /**
     * Žingsnis kryptimi h (°). fresh – neseniai kalibruota (kryptis patikima: mokomasi ašies); indoor – palydovų nėra (taisoma).
     * Grąžina pataisą (°, kaip nudgeNorth: kryptis − tikroji) arba null.
     */
    @Synchronized fun onStep(h: Double, lat: Double, lon: Double, fresh: Boolean, indoor: Boolean): Double? {
        win.addLast(h); while (win.size > SEG) win.removeFirst()
        if (win.size < SEG) return null
        // tiesi atkarpa: krypčių sklaida < 4°
        var c = 0.0; var s = 0.0
        for (x in win) { c += cos(Math.toRadians(x)); s += sin(Math.toRadians(x)) }
        val r = sqrt(c * c + s * s) / win.size
        if (r < 0.9976) return null
        val m = Math.toDegrees(atan2(s, c))
        win.clear()
        if (!axis.isNaN() && !lat.isNaN() && kotlin.math.hypot((lat - axLat) * 111_320.0, (lon - axLon) * 111_320.0 * cos(Math.toRadians(lat))) > 300.0) reset()
        if (fresh) {
            val a = Math.toRadians(4 * m); sc += cos(a); ss += sin(a); nAx++
            if (nAx >= 3) { axis = ((Math.toDegrees(atan2(ss, sc)) / 4.0) % 90.0 + 90.0) % 90.0; axLat = lat; axLon = lon }
            return null
        }
        if (axis.isNaN() || !indoor) return null
        var dev = ((m - axis) % 90.0 + 90.0) % 90.0; if (dev > 45.0) dev -= 90.0
        if (abs(dev) < 0.5 || abs(dev) > 8.0) return null
        fixes++
        return 0.3 * dev
    }

    fun text(): String = if (axis.isNaN()) "Pastato kryptys: dar neišmoktos (einant tiesiai per 15 min. po kalibravimo)"
        else "Pastato kryptys: %.0f° / %.0f° (kas 90°); pataisų patalpose %d".format(Locale.US, axis, axis + 90.0, fixes)
}
