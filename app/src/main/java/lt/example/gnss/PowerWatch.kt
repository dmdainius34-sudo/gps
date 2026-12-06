package lt.example.gnss

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.Locale
import kotlin.math.sqrt

/**
 * Pakrovėjo poveikio matavimas: prijungus / atjungus – vidurkiai 30 s prieš ir 5–35 s po
 * (palydovų C/N0, AGC, magnetinio lauko stipris ir vektoriaus pokytis) įrašomi į gap_log.txt.
 * Nieko netaiso – tik matuoja, ar šis pakrovėjas kenkia (radijo triukšmas, laido srovės laukas).
 */
object PowerWatch {
    private class S(val ms: Long, val cn0: Double, val agc: Double, val mag: Double, val v: DoubleArray?)
    private val buf = ArrayDeque<S>()
    @Volatile var charging: Boolean? = null
        private set
    @Volatile var lastText = "pakrovėjo pokyčių dar nebuvo"
        private set

    /** Kas sekundę (palydovų būsena): naudojamų palydovų vidutinis C/N0. */
    @Synchronized fun sample(ms: Long, cn0Used: Double) {
        buf.addLast(S(ms, cn0Used, AgcCheck.last, MagWatch.fieldUt, MagWatch.lastVec?.copyOf()))
        while (buf.isNotEmpty() && ms - buf.first().ms > 120_000L) buf.removeFirst()
    }

    private class Avg(val n: Int, val cn0: Double, val agc: Double, val mag: Double, val v: DoubleArray?)
    @Synchronized private fun avg(from: Long, to: Long): Avg {
        val w = buf.filter { it.ms in from..to }
        fun m(f: (S) -> Double) = w.map(f).filter { !it.isNaN() }.let { if (it.isEmpty()) Double.NaN else it.average() }
        val vs = w.mapNotNull { it.v }
        val v = if (vs.isEmpty()) null else DoubleArray(3) { i -> vs.sumOf { it[i] } / vs.size }
        return Avg(w.size, m { it.cn0 }, m { it.agc }, m { it.mag }, v)
    }

    private val events = ArrayList<String>()

    /** USB-C / maitinimo būsena be root: jungties tipas, įtampa, srovė (greitasis krovimas – didelė srovė), temperatūra. */
    fun usbState(ctx: Context): String = try {
        val b = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
        val plug = when (b?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, -1)) {
            android.os.BatteryManager.BATTERY_PLUGGED_AC -> "tinklo pakrovėjas (AC)"
            android.os.BatteryManager.BATTERY_PLUGGED_USB -> "USB (kompiuteris / USB-C be greitojo krovimo)"
            android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS -> "belaidis"
            0 -> "neprijungta"
            else -> "?"
        }
        val mv = b?.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val tc = (b?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE).let { if (it == Int.MIN_VALUE) Double.NaN else it / 10.0 }
        val ua = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val ma = if (ua == Int.MIN_VALUE) Double.NaN else (if (kotlin.math.abs(ua) > 20_000) ua / 1000.0 else ua.toDouble())   // kai kurie prietaisai – mA, kiti – µA
        "maitinimas: %s, baterija %d %%, %.2f V, srovė %s mA, %.1f °C".format(Locale.US, plug,
            bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY), mv / 1000.0, if (ma.isNaN()) "?" else "%+.0f".format(Locale.US, ma), tc)
    } catch (e: Exception) { "maitinimas: nežinoma (${e.javaClass.simpleName})" }

    /** Ataskaitos (NLO ZIP) skyrius. */
    @Synchronized fun report(ctx: Context): String = buildString {
        appendLine("=== PAKROVĖJAS IR USB-C ===")
        appendLine("Dabar: " + usbState(ctx))
        appendLine("Kraunama: " + when (charging) { true -> "taip"; false -> "ne"; null -> "?" })
        if (events.isEmpty()) appendLine("Prijungimų / atjungimų nuo programos paleidimo nebuvo (matuojama 30 s prieš ir 5–35 s po; planšetę laikykite ramiai)")
        else { appendLine("Prijungimai / atjungimai (C/N0, AGC, magnetinis laukas prieš → po):"); events.forEach { appendLine("  $it") } }
        appendLine("Vertinimas: C/N0 kritimas > 1 dB – pakrovėjas skleidžia radijo triukšmą (vieta blogesnė, ± turi didėti); lauko pokytis > 5 µT – kompasas kraunant klysta (Vault tada magnetometro pataisų nedaro)")
    }

    fun init(on: Boolean) { if (charging == null) charging = on }

    fun onPower(ctx: Context, on: Boolean) {
        if (charging == on) return
        charging = on
        val t0 = System.currentTimeMillis()
        val before = avg(t0 - 30_000L, t0)
        val app = ctx.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({
            val after = avg(t0 + 5_000L, t0 + 35_000L)
            fun f(x: Double, d: Int = 1) = if (x.isNaN()) "?" else "%.${d}f".format(Locale.US, x)
            fun df(a: Double, b: Double) = if (a.isNaN() || b.isNaN()) "" else " (%+.1f)".format(Locale.US, b - a)
            val dv = if (before.v != null && after.v != null) sqrt((0..2).sumOf { (after.v[it] - before.v[it]).let { d -> d * d } }) else Double.NaN
            val dvTxt = if (before.v != null && after.v != null) "; lauko vektoriaus pokytis %s µT (x %+.1f, y %+.1f, z %+.1f)".format(Locale.US, f(dv),
                after.v[0] - before.v[0], after.v[1] - before.v[1], after.v[2] - before.v[2]) else ""
            lastText = "pakrovėjas " + (if (on) "PRIJUNGTAS" else "ATJUNGTAS") +
                ": C/N0 " + f(before.cn0) + " → " + f(after.cn0) + " dB-Hz" + df(before.cn0, after.cn0) +
                ", AGC " + f(before.agc) + " → " + f(after.agc) + " dB" + df(before.agc, after.agc) +
                ", magnetinis laukas " + f(before.mag) + " → " + f(after.mag) + " µT" + df(before.mag, after.mag) + dvTxt +
                " (mėginių prieš ${before.n}, po ${after.n}; planšetę laikykite ramiai)"
            lastText += "; " + usbState(app)
            synchronized(this) { events.add(java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date(t0)) + " " + lastText); while (events.size > 30) events.removeAt(0) }
            try { GapLog.event(app, "PAKROVĖJAS $lastText") } catch (_: Exception) {}
        }, 35_000L)
    }
}
