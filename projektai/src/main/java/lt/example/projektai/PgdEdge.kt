package lt.example.projektai

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sienos linija PGD plane (brėžinys – paveikslėlis, ne vektoriai): aplink bakstelėtą tašką iš vaizdo gradientų (struktūros
 * tenzorius) randama vyraujanti linijos kryptis, taškas pritraukiamas prie linijos, o ji sekama į abi puses iki galo.
 */
object PgdEdge {
    /** Rezultatas pikseliais: linijos galai (u1, v1, u2, v2) ir kryptingumas 0…1. */
    class Line(val u1: Double, val v1: Double, val u2: Double, val v2: Double, val coherence: Double)

    private fun lum(c: Int) = ((c shr 16 and 255) * 0.299 + (c shr 8 and 255) * 0.587 + (c and 255) * 0.114) * ((c ushr 24) / 255.0) +
        255.0 * (1 - (c ushr 24) / 255.0)                   // permatomas fonas – baltas

    /** px – ARGB pikseliai (w × h). (u, v) – bakstelėtas taškas, r – paieškos spindulys (px). */
    fun detect(px: IntArray, w: Int, h: Int, u: Double, v: Double, r: Int): Line? {
        fun L(x: Int, y: Int) = lum(px[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)])
        fun grad(x: Int, y: Int): DoubleArray {
            val gx = (L(x + 1, y - 1) + 2 * L(x + 1, y) + L(x + 1, y + 1)) - (L(x - 1, y - 1) + 2 * L(x - 1, y) + L(x - 1, y + 1))
            val gy = (L(x - 1, y + 1) + 2 * L(x, y + 1) + L(x + 1, y + 1)) - (L(x - 1, y - 1) + 2 * L(x, y - 1) + L(x + 1, y - 1))
            return doubleArrayOf(gx, gy)
        }
        val cx = u.toInt(); val cy = v.toInt()
        if (cx < 0 || cy < 0 || cx >= w || cy >= h) return null
        // 1) pritraukiama prie stipriausio krašto netoli taško
        var bx = cx; var by = cy; var bm = -1.0
        for (y in cy - r..cy + r) for (x in cx - r..cx + r) {
            if ((x - cx) * (x - cx) + (y - cy) * (y - cy) > r * r) continue
            val g = grad(x, y); val m = hypot(g[0], g[1]) - 0.02 * hypot((x - cx).toDouble(), (y - cy).toDouble())
            if (m > bm) { bm = m; bx = x; by = y }
        }
        if (bm < 40.0) return null
        // 2) kryptis: struktūros tenzorius aplink tą tašką
        var jxx = 0.0; var jyy = 0.0; var jxy = 0.0
        val rr = maxOf(4, r / 2)
        for (y in by - rr..by + rr) for (x in bx - rr..bx + rr) {
            val g = grad(x, y); jxx += g[0] * g[0]; jyy += g[1] * g[1]; jxy += g[0] * g[1]
        }
        val tr = jxx + jyy; if (tr <= 0) return null
        val coh = sqrt((jxx - jyy) * (jxx - jyy) + 4 * jxy * jxy) / tr
        if (coh < 0.5) return null
        val gAng = 0.5 * atan2(2 * jxy, jxx - jyy)          // gradiento kryptis; linija jai statmena
        val dx = -sin(gAng); val dy = cos(gAng)
        // 3) linija sekama į abi puses, kol skersai jos yra stiprus kraštas
        fun strong(t: Double): Boolean {
            val x = bx + dx * t; val y = by + dy * t
            if (x < 1 || y < 1 || x >= w - 1 || y >= h - 1) return false
            for (s in -2..2) { val g = grad((x + cos(gAng) * s).toInt(), (y + sin(gAng) * s).toInt())
                if (hypot(g[0], g[1]) > bm * 0.35) return true }
            return false
        }
        val maxT = maxOf(w, h).toDouble()
        fun walk(sign: Int): Double { var t = 0.0; var miss = 0
            while (t < maxT) { t += 1.0; if (strong(sign * t)) miss = 0 else if (++miss > 4) return t - miss }
            return t }
        val a = walk(-1); val b = walk(1)
        if (a + b < 8) return null
        // 4) patikslinimas per visą ilgį: kas 2 px skersai linijos – tamsumo centras; per taškus – tiesė (pagrindinė ašis)
        val nx = cos(gAng); val ny = sin(gAng)
        val pts = ArrayList<DoubleArray>()
        var t = -a
        while (t <= b) {
            val x0 = bx + dx * t; val y0 = by + dy * t
            var sw = 0.0; var ss = 0.0
            for (k in -12..12) { val s = k * 0.5
                val dk = 255.0 - L((x0 + nx * s + 0.5).toInt(), (y0 + ny * s + 0.5).toInt()); if (dk > 60) { sw += dk; ss += dk * s } }
            if (sw > 0) pts.add(doubleArrayOf(x0 + nx * ss / sw, y0 + ny * ss / sw))
            t += 2.0
        }
        var fx = dx; var fy = dy; var mx = bx.toDouble(); var my = by.toDouble()
        if (pts.size >= 4) {
            mx = pts.sumOf { it[0] } / pts.size; my = pts.sumOf { it[1] } / pts.size
            var sxx = 0.0; var syy = 0.0; var sxy = 0.0
            for (q in pts) { val ex = q[0] - mx; val ey = q[1] - my; sxx += ex * ex; syy += ey * ey; sxy += ex * ey }
            val th = 0.5 * atan2(2 * sxy, sxx - syy)
            fx = cos(th); fy = sin(th)
        }
        // galai – kraštutinių taškų projekcijos į tiesę
        var lo = Double.MAX_VALUE; var hi = -Double.MAX_VALUE
        for (q in pts) { val pr = (q[0] - mx) * fx + (q[1] - my) * fy; if (pr < lo) lo = pr; if (pr > hi) hi = pr }
        if (pts.size < 4) { lo = -a; hi = b }
        return Line(mx + fx * lo, my + fy * lo, mx + fx * hi, my + fy * hi, coh)
    }
}
