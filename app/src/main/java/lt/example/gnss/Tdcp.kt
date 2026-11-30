package lt.example.gnss

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Laike skirta nešlio fazė (TDCP, time-differenced carrier phase): imtuvo poslinkis tarp dviejų gretimų epochų iš fazės (ADR)
 * pokyčio. Sveikųjų ciklų spręsti nereikia – tarp gretimų sekundžių jie nesikeičia, todėl poslinkis tikslus iki centimetrų
 * (Google GSDC 2022 nugalėtojų metodas). Modelis kiekvienam palydovui, matytam abiejose epochose be fazės trūkio:
 *   Δφ − (|s₂ − x₁| − |s₁ − x₁|) + ḋts·Δt = −e₂·d + Δb
 * d – poslinkis (ECEF, m), Δb – imtuvo laikrodžio pokytis (m). Mažiausių kvadratų sprendimas, blogiausios liekanos atmetamos.
 */
object Tdcp {
    /** Palydovo stebėjimas epochoje: raktas, fazė (m), palydovo padėtis (ECEF, m), palydovo laikrodžio dreifas (m/s), svoris. */
    class Ob(val key: Int, val adr: Double, val sat: DoubleArray, val clkDrift: Double, val w: Double)
    class Disp(val d: DoubleArray, val sigma: Double, val n: Int)

    private var prev: Map<Int, Ob>? = null
    private var prevT = Double.NaN
    @Volatile var epochs = 0; private set
    @Volatile var okEpochs = 0; private set
    @Volatile var lastN = 0; private set
    @Volatile var lastSigma = Double.NaN; private set

    @Synchronized fun reset() { prev = null; prevT = Double.NaN; epochs = 0; okEpochs = 0 }

    /**
     * Naujos epochos stebėjimai (t – laikas s, x – apytikslė imtuvo padėtis ECEF). Grąžina poslinkį nuo ankstesnės epochos
     * arba null (per mažai palydovų su nenutrūkusia faze, per didelis tarpas, nesutampa).
     */
    @Synchronized fun step(t: Double, x: DoubleArray, obs: List<Ob>): Disp? {
        val p = prev; val dt = t - prevT
        prev = obs.associateBy { it.key }; prevT = t
        epochs++
        if (p == null || dt.isNaN() || dt <= 0.0 || dt > 2.5) return null
        val r = solve(p, obs, x, dt) ?: return null
        okEpochs++; lastN = r.n; lastSigma = r.sigma
        return r
    }

    /** Grynas sprendimas (testams): ankstesnė epocha p, dabartinė obs, padėtis x, tarpas dt (s). */
    fun solve(p: Map<Int, Ob>, obs: List<Ob>, x: DoubleArray, dt: Double): Disp? {
        class Row(val h: DoubleArray, val y: Double, val w: Double)
        val rows = ArrayList<Row>()
        for (o in obs) {
            val q = p[o.key] ?: continue
            fun rng(s: DoubleArray) = sqrt((s[0] - x[0]).let { it * it } + (s[1] - x[1]).let { it * it } + (s[2] - x[2]).let { it * it })
            val r2 = rng(o.sat); val r1 = rng(q.sat); if (r2 < 1e6) continue
            val e = DoubleArray(3) { (o.sat[it] - x[it]) / r2 }
            val y = (o.adr - q.adr) - (r2 - r1) + 0.5 * (o.clkDrift + q.clkDrift) * dt
            rows.add(Row(doubleArrayOf(-e[0], -e[1], -e[2], 1.0), y, minOf(o.w, q.w)))
        }
        var use: List<Row> = rows
        repeat(4) { iter ->
            if (use.size < 5) return null
            val sol = lsq(use.map { it.h }, use.map { it.y }, use.map { it.w }) ?: return null
            val res = use.map { r -> r.y - (0..3).sumOf { k -> r.h[k] * sol[k] } }
            val worst = res.indices.maxByOrNull { abs(res[it]) }!!
            // fazės trūkis (lustas jo nepažymėjo) ar atspindžio šuolis – ciklo dalys, ne centimetrai
            if (abs(res[worst]) > 0.08 && use.size >= 6 && iter < 3) { use = use.filterIndexed { i, _ -> i != worst }; return@repeat }
            val sw = use.sumOf { it.w }
            val rms = sqrt(res.indices.sumOf { i -> use[i].w * res[i] * res[i] } / sw)
            if (rms > 0.05) return null
            return Disp(doubleArrayOf(sol[0], sol[1], sol[2]), maxOf(0.01, rms * 2.0), use.size)
        }
        return null
    }

    private fun lsq(h: List<DoubleArray>, y: List<Double>, w: List<Double>): DoubleArray? {
        val n = 4; val a = Array(n) { DoubleArray(n) }; val b = DoubleArray(n)
        for (i in h.indices) for (r in 0 until n) { b[r] += w[i] * h[i][r] * y[i]; for (c in 0 until n) a[r][c] += w[i] * h[i][r] * h[i][c] }
        // Gauso eliminacija
        for (c in 0 until n) {
            var piv = c; for (r in c + 1 until n) if (abs(a[r][c]) > abs(a[piv][c])) piv = r
            if (abs(a[piv][c]) < 1e-12) return null
            val tr = a[c]; a[c] = a[piv]; a[piv] = tr; val tb = b[c]; b[c] = b[piv]; b[piv] = tb
            for (r in 0 until n) if (r != c) { val f = a[r][c] / a[c][c]; for (k in c until n) a[r][k] -= f * a[c][k]; b[r] -= f * b[c] }
        }
        return DoubleArray(n) { b[it] / a[it][it] }
    }

    /** ECEF poslinkis → (šiaurė, rytai, aukštyn), m. */
    fun toNeu(d: DoubleArray, latDeg: Double, lonDeg: Double): DoubleArray {
        val la = Math.toRadians(latDeg); val lo = Math.toRadians(lonDeg)
        val sl = kotlin.math.sin(la); val cl = kotlin.math.cos(la); val so = kotlin.math.sin(lo); val co = kotlin.math.cos(lo)
        val e = -so * d[0] + co * d[1]
        val n = -sl * co * d[0] - sl * so * d[1] + cl * d[2]
        val u = cl * co * d[0] + cl * so * d[1] + sl * d[2]
        return doubleArrayOf(n, e, u)
    }

    fun text(): String = if (epochs == 0) "TDCP (fazės poslinkis tarp sekundžių): duomenų dar nėra"
        else "TDCP (fazės poslinkis tarp sekundžių): %d %% epochų (%d iš %d), paskutinė – %d palydovų, σ %.0f cm".format(Locale.US,
            100 * okEpochs / epochs, okEpochs, epochs, lastN, if (lastSigma.isNaN()) 0.0 else lastSigma * 100)
}

/**
 * Padėties išlyginimas su TDCP poslinkiais: kiekvienos sekundės palydovų padėtis „atsukama“ į bendrą tašką sukauptu poslinkiu
 * (TDCP – centimetrai; be fazės: judant – Doplerio greitis, stovint – 0), tada vidurkinama su atspindžių atmetimu. Taip vidurkinti
 * galima ir judant (kranui sukantis): poslinkis žinomas tiksliai, o kodo (pseudoatstumų) triukšmas ir šuoliai susividurkina.
 * Mėginiai, kurių ryšys su dabartimi per netikslus (sukaupta poslinkio dispersija > (2 m)²), išmetami.
 */
object TdcpFilter {
    private class S(val n: Double, val e: Double, val h: Double, val cv: Double, val ms: Long)
    private val win = ArrayDeque<S>()
    private var lat0 = Double.NaN; private var lon0 = Double.NaN
    private var cn = 0.0; private var ce = 0.0; private var cu = 0.0; private var cvar = 0.0
    private var lastMs = 0L
    private val tdcpHist = ArrayDeque<Boolean>()
    private const val M = 111_320.0
    /** Paskutinio žingsnio būsena ataskaitai. */
    @Volatile var lastN = 0; private set
    @Volatile var used = false; private set

    @Synchronized fun reset() { win.clear(); lat0 = Double.NaN; cn = 0.0; ce = 0.0; cu = 0.0; cvar = 0.0; tdcpHist.clear(); used = false }

    /**
     * disp – TDCP poslinkis nuo ankstesnės epochos (šiaurė, rytai, aukštyn, m) arba null; vel – Doplerio greitis (š, r, m/s).
     * Grąžina (platuma, ilguma, aukštis, tikslumas) arba null, kai TDCP grandinė per silpna (naudoti įprastą filtrą).
     */
    @Synchronized fun step(ms: Long, lat: Double, lon: Double, h: Double, real: Double, disp: DoubleArray?, dispSigma: Double,
                           moving: Boolean, vel: DoubleArray?): DoubleArray? {
        val dt = ((ms - lastMs) / 1000.0)
        if (lat0.isNaN() || dt > 5.0 || dt <= 0.0) { reset(); lat0 = lat; lon0 = lon }
        lastMs = ms
        val k = M * kotlin.math.cos(Math.toRadians(lat0))
        val dts = dt.coerceIn(0.2, 5.0)
        when {
            disp != null -> { cn += disp[0]; ce += disp[1]; cu += disp[2]; cvar += dispSigma * dispSigma }
            !moving -> cvar += 0.02 * 0.02 * dts
            vel != null -> { cn += vel[0] * dts; ce += vel[1] * dts; cvar += (0.3 * dts).let { it * it } }
            else -> { reset(); lat0 = lat; lon0 = lon; lastMs = ms }
        }
        tdcpHist.addLast(disp != null); while (tdcpHist.size > 60) tdcpHist.removeFirst()
        win.addLast(S((lat - lat0) * M - cn, (lon - lon0) * k - ce, h - cu, cvar, ms))
        while (win.isNotEmpty() && (cvar - win.first().cv > 4.0 || ms - win.first().ms > 600_000L)) win.removeFirst()
        lastN = win.size
        // TDCP grandinė silpna (mažai epochų su fazės poslinkiu) – sprendžia įprastas filtras
        val share = tdcpHist.count { it }.toDouble() / tdcpHist.size
        used = win.size >= 10 && share >= 0.3
        if (!used) return null
        val ns = win.map { it.n }.sorted(); val es = win.map { it.e }.sorted()
        val mn = ns[ns.size / 2]; val me = es[es.size / 2]
        val d = win.map { kotlin.math.hypot(it.n - mn, it.e - me) }
        val mad = d.sorted()[d.size / 2].coerceAtLeast(0.5)
        var sw = 0.0; var an = 0.0; var ae = 0.0; var ah = 0.0; var cnt = 0
        for ((i, s) in win.withIndex()) {
            if (d[i] > 3 * mad) continue
            val w = 1.0 / (1.0 + (cvar - s.cv)); sw += w; an += w * s.n; ae += w * s.e; ah += w * s.h; cnt++
        }
        if (cnt < 5) return null
        an /= sw; ae /= sw; ah /= sw
        var rr = 0.0; for ((i, s) in win.withIndex()) if (d[i] <= 3 * mad) rr += (s.n - an).let { it * it } + (s.e - ae).let { it * it }
        val rms = sqrt(rr / cnt)
        val acc = maxOf(0.5 * real, rms / sqrt(maxOf(1.0, cnt / 30.0)), 0.5)
        return doubleArrayOf(lat0 + (an + cn) / M, lon0 + (ae + ce) / k, ah + cu, acc)
    }

    fun text(): String = "TDCP išlyginimas: " + if (used) "naudojamas (lange %d sek.)".format(Locale.US, lastN) else "nenaudojamas (per mažai fazės poslinkių – įprastas filtras)"
}
