package lt.example.gnss

import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lusto padėtis Vault skaičiavime (2026-12-09): lusto vieta jau turi jo vidinį atspindžių mažinimą ir filtrą (kabinoje
 * ji 3,5–7 m nuo krano ašies, Vault žymeklis 12–14 m), todėl ji įtraukiama į programos padėtį kaip papildomas matavimas –
 * dvi eilutės (rytai, šiaurė) su σ, kaip „žinoma vieta“ (KnownPos; ji, jei įvesta, turi pirmenybę).
 * Šaltiniai: NMEA GGA (+GST, jei lustas siunčia) – tiesiai iš lusto, ir kai Vault perduoda savo vietą kitoms programoms
 * (tada Android GPS vieta – pačios Vault); Android GPS vieta – kai ji ne bandomoji. Prop „chip.fuse“, „chip.sig“, „chip.k“ – pakartojimui.
 */
object ChipFix {
    @Volatile var enabled = (System.getProperty("chip.fuse") ?: "true") == "true"
    /** Mažiausia σ (m) ir daugiklis lusto skelbiamam tikslumui (lustas kabinoje savo tikslumą skelbia per optimistiškai, ~1,5 m). */
    val SIG_MIN = System.getProperty("chip.sig")?.toDoubleOrNull() ?: 4.0
    val K = System.getProperty("chip.k")?.toDoubleOrNull() ?: 2.0
    private const val MAX_AGE_MS = 2_500L

    @Volatile private var lat = Double.NaN; @Volatile private var lon = Double.NaN; @Volatile private var h = Double.NaN
    @Volatile private var acc = Double.NaN; @Volatile private var ms = 0L
    @Volatile private var gstAcc = Double.NaN; @Volatile private var gstMs = 0L
    /** Kiek epochų lusto padėtis įtraukta (ataskaitai) ir paskutinė σ. */
    @Volatile var used = 0L; private set
    @Volatile var lastSigma = Double.NaN; private set
    @Volatile var source = ""; private set

    /** t – laikas ms (programoje – dabar, pakartojime – įrašo laikas); hEll – elipsoidinis aukštis arba NaN. */
    fun set(t: Long, la: Double, lo: Double, hEll: Double, a: Double, src: String) {
        lat = la; lon = lo; h = hEll; acc = a; ms = t; source = src
    }

    /** Android GPS vieta (ne bandomoji). */
    fun onLocation(loc: android.location.Location) {
        @Suppress("DEPRECATION") if (loc.isFromMockProvider) return
        set(System.currentTimeMillis(), loc.latitude, loc.longitude, if (loc.hasAltitude()) loc.altitude else Double.NaN,
            if (loc.hasAccuracy()) loc.accuracy.toDouble() else Double.NaN, "Android GPS")
    }

    /** NMEA: GGA (vieta, aukštis) ir GST (platumos / ilgumos σ). */
    val nmea = android.location.OnNmeaMessageListener { msg, _ -> try { onNmea(msg, System.currentTimeMillis()) } catch (_: Exception) {} }

    fun onNmea(msg: String, t: Long) {
        val s = msg.trim().substringBefore('*')
        if (s.length < 7 || s[0] != '$') return
        val f = s.split(',')
        when (f[0].takeLast(3)) {
            "GGA" -> {
                if (f.size < 12) return
                val q = f[6].toIntOrNull() ?: return
                if (q == 0) return
                val la = deg(f[2], 2) ?: return; val lo = deg(f[4], 3) ?: return
                val laS = if (f[3] == "S") -la else la; val loS = if (f[5] == "W") -lo else lo
                val alt = f[9].toDoubleOrNull(); val sep = f[11].toDoubleOrNull()
                val hEll = if (alt != null && sep != null) alt + sep else Double.NaN
                val a = if (t - gstMs < 2_000L) gstAcc else (f[8].toDoubleOrNull()?.let { it * 3.0 } ?: Double.NaN)   // be GST – HDOP × 3 m
                set(t, laS, loS, hEll, a, "NMEA")
            }
            "GST" -> {
                if (f.size < 8) return
                val sLa = f[6].toDoubleOrNull() ?: return; val sLo = f[7].toDoubleOrNull() ?: return
                gstAcc = kotlin.math.sqrt(sLa * sLa + sLo * sLo); gstMs = t
            }
        }
    }

    private fun deg(v: String, dd: Int): Double? {
        if (v.length < dd + 2) return null
        val d = v.substring(0, dd).toDoubleOrNull() ?: return null; val m = v.substring(dd).toDoubleOrNull() ?: return null
        return d + m / 60.0
    }

    /** Lusto padėtis kaip apribojimas (rytai, šiaurė) – jei žinoma vieta neįvesta ir lusto vieta šviežia; now – ms. */
    fun sppConstraint(base: Sp3V5.HCon?, now: Long, hFallback: Double): Sp3V5.HCon? {
        if (!enabled || lat.isNaN() || now - ms > MAX_AGE_MS || now < ms - 1_000L) return base
        if (base?.pos != null) return base
        val la = Math.toRadians(lat); val lo = Math.toRadians(lon)
        val p = PositionSolver.llhToEcef(la, lo, if (h.isNaN()) hFallback else h)
        val c = base ?: Sp3V5.HCon(Double.NaN, 0.0, p)
        c.pos = p
        c.east = doubleArrayOf(-sin(lo), cos(lo), 0.0)
        c.north = doubleArrayOf(-sin(la) * cos(lo), -sin(la) * sin(lo), cos(la))
        c.pSigma = maxOf(SIG_MIN, if (acc.isNaN()) SIG_MIN else K * acc)
        lastSigma = c.pSigma; used++
        return c
    }

    fun text(): String = "Lusto padėtis Vault skaičiavime: " + (if (!enabled) "išjungta" else
        "įjungta (σ ≥ %.0f m, %.0f × lusto tikslumas); įtraukta epochų %d%s; šaltinis %s".format(Locale.US, SIG_MIN, K, used,
            if (lastSigma.isNaN()) "" else ", paskutinė σ %.1f m".format(Locale.US, lastSigma), source.ifEmpty { "—" }))
}
