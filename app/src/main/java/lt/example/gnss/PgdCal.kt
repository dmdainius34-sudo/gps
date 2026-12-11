package lt.example.gnss

import android.content.Context
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * PGD brėžinio kalibravimas išmatuotais taškais (kaip AlpineQuest – keli kontroliniai taškai): brėžinio taškas (u, v; 0..1 nuo kairio
 * viršutinio kampo) ↔ vietoje išmatuotos koordinatės (ETRS89, kaip plano kampai). Iš taškų apskaičiuojami nauji 4 kampai:
 *   1 taškas – tik poslinkis (pasukimas ir mastelis – kaip AlpineQuest faile);
 *   2 taškai – poslinkis, pasukimas ir mastelis (panašumo transformacija);
 *   ≥ 3 taškai – afininė (dar ir skirtingas mastelis kryptimis / kreivumas), mažiausių kvadratų; liekana prie kiekvieno taško
 *   parodo, kuris taškas netinka. Pradiniai (AlpineQuest) kampai išsaugomi – galima grąžinti.
 */
object PgdCal {
    class Pt(val u: Double, val v: Double, val lat: Double, val lon: Double, val label: String) {
        var res = Double.NaN   // liekana m (po pritaikymo)
    }
    class Fit(val corners: Array<DoubleArray>, val rms: Double, val kind: String)

    private const val PREF = "pgd_cal"
    val points = ArrayList<Pt>()
    @Volatile var orig: Array<DoubleArray>? = null; private set
    @Volatile var applied = false; private set
    private var forName = ""

    private fun key(name: String) = name.ifEmpty { "planas" }.replace(Regex("[^A-Za-z0-9ąčęėįšųūžĄČĘĖĮŠŲŪŽ._-]"), "_")

    private fun enc(c: Array<DoubleArray>) = c.joinToString(";") { "%.9f,%.9f".format(Locale.US, it[0], it[1]) }
    private fun dec(s: String?): Array<DoubleArray>? = try {
        s?.split(';')?.map { p -> p.split(',').let { doubleArrayOf(it[0].toDouble(), it[1].toDouble()) } }?.takeIf { it.size == 4 }?.toTypedArray()
    } catch (_: Exception) { null }

    /** Įkelti taškus ir, jei buvo pritaikyta, kalibruotus kampus (kviesti įkėlus planą). */
    @Synchronized fun load(ctx: Context) {
        val name = PgdOverlay.name; val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE); val k = key(name)
        if (forName == name && orig != null) return
        forName = name; points.clear(); applied = false
        orig = dec(p.getString("$k.orig", null)) ?: PgdOverlay.corners?.map { it.copyOf() }?.toTypedArray()
        p.getString("$k.pts", null)?.split('\n')?.forEach { l ->
            val f = l.split('\t'); if (f.size >= 5) try { points.add(Pt(f[0].toDouble(), f[1].toDouble(), f[2].toDouble(), f[3].toDouble(), f[4])) } catch (_: Exception) {}
        }
        dec(p.getString("$k.cal", null))?.let { c -> PgdOverlay.setCorners(c); applied = true }
        residuals()
    }

    /** Naujai importuotas planas (gal perkalibruotas AlpineQuest) – pradiniai kampai iš failo, ankstesnis taikymas pamirštamas, taškai lieka. */
    @Synchronized fun onImport(ctx: Context) {
        val k = key(PgdOverlay.name)
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("$k.orig").remove("$k.cal").apply()
        forName = "\u0000"; orig = null; load(ctx)
    }

    @Synchronized private fun save(ctx: Context) {
        val k = key(forName)
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("$k.orig", orig?.let { enc(it) })
            .putString("$k.pts", points.joinToString("\n") { "%.7f\t%.7f\t%.9f\t%.9f\t%s".format(Locale.US, it.u, it.v, it.lat, it.lon, it.label.replace('\t', ' ').replace('\n', ' ')) })
            .putString("$k.cal", if (applied) PgdOverlay.corners?.let { enc(it) } else null).apply()
    }

    @Synchronized fun add(ctx: Context, p: Pt) { load(ctx); points.add(p); save(ctx); residuals() }
    @Synchronized fun remove(ctx: Context, i: Int) { if (i in points.indices) points.removeAt(i); save(ctx); residuals() }

    // vietinė metrinė sistema apie pradinio plano kairį viršutinį kampą
    private fun frame(): DoubleArray? { val c = orig ?: return null; return doubleArrayOf(c[0][0], c[0][1], 111_320.0 * cos(Math.toRadians(c[0][0]))) }
    private fun toEN(f: DoubleArray, lat: Double, lon: Double) = doubleArrayOf((lon - f[1]) * f[2], (lat - f[0]) * 111_320.0)
    private fun toLL(f: DoubleArray, e: Double, n: Double) = doubleArrayOf(f[0] + n / 111_320.0, f[1] + e / f[2])
    private fun bil(c: Array<DoubleArray>, u: Double, v: Double, k: Int) = (1 - v) * ((1 - u) * c[0][k] + u * c[1][k]) + v * ((1 - u) * c[3][k] + u * c[2][k])

    /** Nauji kampai iš taškų arba null (nėra taškų / plano). */
    @Synchronized fun fit(): Fit? {
        val c = orig ?: return null; val f = frame() ?: return null
        if (points.isEmpty()) return null
        // plano dydis metrais (pradinis) – (u, v) paverčiami apytiksliais metrais, kad sprendinys būtų gerai sąlygotas; v žemyn → −y
        val W = hypot((c[1][1] - c[0][1]) * f[2], (c[1][0] - c[0][0]) * 111_320.0); val H = hypot((c[3][1] - c[0][1]) * f[2], (c[3][0] - c[0][0]) * 111_320.0)
        fun xy(u: Double, v: Double) = doubleArrayOf(u * W, -v * H)
        val X = points.map { xy(it.u, it.v) }; val Y = points.map { toEN(f, it.lat, it.lon) }
        val n = points.size
        val T: (Double, Double) -> DoubleArray
        val kind: String
        when {
            n == 1 -> {   // poslinkis: pradinė vieta (dvitiesiškai pagal pradinius kampus) → išmatuota
                val pr = toEN(f, bil(c, points[0].u, points[0].v, 0), bil(c, points[0].u, points[0].v, 1))
                val de = Y[0][0] - pr[0]; val dn = Y[0][1] - pr[1]
                T = { u, v -> toEN(f, bil(c, u, v, 0), bil(c, u, v, 1)).let { doubleArrayOf(it[0] + de, it[1] + dn) } }
                kind = "poslinkis (1 taškas)"
            }
            n == 2 || collinear(X) -> {   // panašumo (mažiausi kvadratai; 2 taškams – tiksliai): kompleksiškai w = a·z + b
                val mx = X.sumOf { it[0] } / n; val my = X.sumOf { it[1] } / n; val me = Y.sumOf { it[0] } / n; val mn = Y.sumOf { it[1] } / n
                var d = 0.0; var ar = 0.0; var ai = 0.0
                for (i in 0 until n) { val zx = X[i][0] - mx; val zy = X[i][1] - my; val wx = Y[i][0] - me; val wy = Y[i][1] - mn
                    d += zx * zx + zy * zy; ar += wx * zx + wy * zy; ai += wy * zx - wx * zy }
                if (d < 1e-6) return null
                ar /= d; ai /= d
                val br = me - (ar * mx - ai * my); val bi = mn - (ai * mx + ar * my)
                T = { u, v -> xy(u, v).let { p -> doubleArrayOf(ar * p[0] - ai * p[1] + br, ai * p[0] + ar * p[1] + bi) } }
                kind = if (n == 2) "poslinkis, pasukimas, mastelis (2 taškai)" else "poslinkis, pasukimas, mastelis ($n taškai vienoje linijoje – afininei reikia išsklaidytų)"
            }
            else -> {     // afininė: E = a·x + b·y + c, N = d·x + e·y + f (mažiausi kvadratai)
                val A = Array(3) { DoubleArray(3) }; val be = DoubleArray(3); val bn = DoubleArray(3)
                for (i in 0 until n) { val r = doubleArrayOf(X[i][0], X[i][1], 1.0)
                    for (a in 0..2) { for (b in 0..2) A[a][b] += r[a] * r[b]; be[a] += r[a] * Y[i][0]; bn[a] += r[a] * Y[i][1] } }
                val pe = solve3(A, be) ?: return null; val pn = solve3(A, bn) ?: return null
                T = { u, v -> xy(u, v).let { p -> doubleArrayOf(pe[0] * p[0] + pe[1] * p[1] + pe[2], pn[0] * p[0] + pn[1] * p[1] + pn[2]) } }
                kind = "afininė ($n taškai)"
            }
        }
        var ss = 0.0
        for (i in 0 until n) { val p = T(points[i].u, points[i].v); val r = hypot(p[0] - Y[i][0], p[1] - Y[i][1]); points[i].res = r; ss += r * r }
        val cs = arrayOf(0.0 to 0.0, 1.0 to 0.0, 1.0 to 1.0, 0.0 to 1.0).map { (u, v) -> T(u, v).let { toLL(f, it[0], it[1]) } }.toTypedArray()
        return Fit(cs, sqrt(ss / n), kind)
    }

    /** Taškai beveik vienoje linijoje (mažiausias / didžiausias išsibarstymo ašies santykis < 0,05) – afininė neapibrėžta. */
    private fun collinear(X: List<DoubleArray>): Boolean {
        val n = X.size; val mx = X.sumOf { it[0] } / n; val my = X.sumOf { it[1] } / n
        var sxx = 0.0; var syy = 0.0; var sxy = 0.0
        for (p in X) { val dx = p[0] - mx; val dy = p[1] - my; sxx += dx * dx; syy += dy * dy; sxy += dx * dy }
        val tr = sxx + syy; val det = sxx * syy - sxy * sxy
        val l2 = tr / 2 - sqrt(maxOf(0.0, tr * tr / 4 - det)); val l1 = tr - l2
        return l1 <= 0.0 || sqrt(maxOf(0.0, l2) / l1) < 0.05
    }

    private fun residuals() { try { fit() } catch (_: Exception) {} }

    private fun solve3(a0: Array<DoubleArray>, b0: DoubleArray): DoubleArray? {
        val a = Array(3) { a0[it].copyOf() }; val b = b0.copyOf()
        for (i in 0..2) {
            var p = i; for (r in i + 1..2) if (kotlin.math.abs(a[r][i]) > kotlin.math.abs(a[p][i])) p = r
            if (kotlin.math.abs(a[p][i]) < 1e-9) return null
            val t = a[i]; a[i] = a[p]; a[p] = t; val tb = b[i]; b[i] = b[p]; b[p] = tb
            for (r in 0..2) if (r != i) { val k = a[r][i] / a[i][i]; for (cI in i..2) a[r][cI] -= k * a[i][cI]; b[r] -= k * b[i] }
        }
        return DoubleArray(3) { b[it] / a[it][it] }
    }

    /** Pritaikyti: plano kampai pakeičiami apskaičiuotais. */
    @Synchronized fun apply(ctx: Context): Fit? {
        val r = fit() ?: return null
        PgdOverlay.setCorners(r.corners); applied = true; save(ctx); return r
    }

    /** Grąžinti pradinius (AlpineQuest) kampus; taškai lieka. */
    @Synchronized fun revert(ctx: Context) {
        orig?.let { PgdOverlay.setCorners(it.map { p -> p.copyOf() }.toTypedArray()) }
        applied = false; save(ctx)
    }

    /** Kiek pasislinko plano centras ir pasisuko (°) nuo pradinio – ataskaitai. */
    fun shiftText(): String {
        val o = orig ?: return ""; val c = PgdOverlay.corners ?: return ""; val f = frame() ?: return ""
        val oc = toEN(f, o.sumOf { it[0] } / 4, o.sumOf { it[1] } / 4); val cc = toEN(f, c.sumOf { it[0] } / 4, c.sumOf { it[1] } / 4)
        fun az(a: DoubleArray, b: DoubleArray) = Math.toDegrees(kotlin.math.atan2((b[1] - a[1]) * f[2], (b[0] - a[0]) * 111_320.0))
        val rot = ((az(c[0], c[1]) - az(o[0], o[1]) + 540.0) % 360.0) - 180.0
        return "centras pasislinko %.2f m (rytai %+.2f, šiaurė %+.2f), pasisuko %+.2f°".format(Locale.US, hypot(cc[0] - oc[0], cc[1] - oc[1]), cc[0] - oc[0], cc[1] - oc[1], rot)
    }
}
