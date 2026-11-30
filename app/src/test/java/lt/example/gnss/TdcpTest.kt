package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.sqrt

class TdcpTest {
    private fun norm(v: DoubleArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])

    /** Sintetinė scena: 8 palydovai ~20 000 km, imtuvas pasislenka d, laikrodis +12 m, fazė su 3 mm triukšmu ir savo pradine dviprasmybe. */
    @Test
    fun displacementFromPhase() {
        val rnd = Random(5)
        val x1 = doubleArrayOf(3_330_000.0, 1_570_000.0, 5_190_000.0)
        val d = doubleArrayOf(0.31, -0.42, 0.17)
        val x2 = DoubleArray(3) { x1[it] + d[it] }
        val p = HashMap<Int, Tdcp.Ob>(); val o = ArrayList<Tdcp.Ob>()
        for (k in 0 until 8) {
            val az = k * 0.8; val el = 0.3 + 0.12 * k
            val up = x1.map { it / norm(x1) }
            val dir = doubleArrayOf(Math.cos(el) * Math.cos(az), Math.cos(el) * Math.sin(az), Math.sin(el))
            fun sat(t: Double) = DoubleArray(3) { x1[it] + 2.0e7 * (dir[it] * 0.6 + up[it] * 0.8) / norm(doubleArrayOf(dir[0] * 0.6 + up[0] * 0.8, dir[1] * 0.6 + up[1] * 0.8, dir[2] * 0.6 + up[2] * 0.8)) + t * 800.0 * dir[(it + 1) % 3] }
            val s1 = sat(0.0); val s2 = sat(1.0)
            val amb = rnd.nextDouble() * 1e6
            val a1 = norm(DoubleArray(3) { s1[it] - x1[it] }) + amb + 3.0 + 0.003 * rnd.nextGaussian()
            val a2 = norm(DoubleArray(3) { s2[it] - x2[it] }) + amb + 15.0 + 0.003 * rnd.nextGaussian()
            p[k] = Tdcp.Ob(k, a1, s1, 0.0, 1.0); o.add(Tdcp.Ob(k, a2, s2, 0.0, 1.0))
        }
        val r = Tdcp.solve(p, o, x1, 1.0)
        assertNotNull(r)
        for (i in 0..2) assertEquals(d[i], r!!.d[i], 0.02)
        println("TDCP: %.3f %.3f %.3f (tikra %.2f %.2f %.2f), σ %.3f".format(java.util.Locale.US, r!!.d[0], r.d[1], r.d[2], d[0], d[1], d[2], r.sigma))
        // per mažai palydovų – nėra sprendinio
        assertNull(Tdcp.solve(p, o.take(4), x1, 1.0))
    }

    /** Kranas sukasi: tikras judėjimas ratu, palydovų padėtis su 6 m triukšmu ir šuoliais; TDCP poslinkiai tikslūs. */
    @Test
    fun filterAveragesWhileMoving() {
        TdcpFilter.reset()
        val rnd = Random(9)
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0))
        var errRaw = 0.0; var errF = 0.0; var nF = 0
        var pn = 0.0; var pe = 0.0
        for (i in 0 until 600) {
            val a = i * 0.01                                     // ~0,6°/s posūkis, 45 m spindulys
            val tn = 45.0 * Math.cos(a); val te = 45.0 * Math.sin(a)
            val noise = if (i % 40 == 0) 40.0 else 0.0
            val mn = tn + 6.0 * rnd.nextGaussian() + noise; val me = te + 6.0 * rnd.nextGaussian()
            val disp = if (i == 0) null else doubleArrayOf(tn - pn + 0.01 * rnd.nextGaussian(), te - pe + 0.01 * rnd.nextGaussian(), 0.0)
            pn = tn; pe = te
            val q = TdcpFilter.step(1_000_000L + i * 1000L, lat0 + mn / 111_320.0, lon0 + me / k, 200.0, 6.0, disp, 0.02, true, null)
            if (i > 120 && q != null) {
                val fn = (q[0] - lat0) * 111_320.0; val fe = (q[1] - lon0) * k
                errF += Math.hypot(fn - tn, fe - te); errRaw += Math.hypot(mn - tn, me - te); nF++
            }
        }
        assertTrue(nF > 400)
        println("TDCP filtras sukantis: vidutinė klaida %.2f m (be filtro %.2f m)".format(java.util.Locale.US, errF / nF, errRaw / nF))
        assertTrue(errF / nF < 1.5)
        TdcpFilter.reset()
    }

    /** Ankstesnės sesijos taškas: paleidus iš naujo pirmos minutės (atspindžių poslinkis 12 m) nebeatitraukia taško. */
    @Test
    fun priorFromPreviousSession() {
        val f = java.io.File.createTempFile("tdcp", ".txt"); TdcpFilter.reset(); TdcpFilter.store = f
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0)); val t0 = 1_000_000_000L
        f.writeText("%.8f,%.8f,200.0,1200,%d".format(java.util.Locale.US, lat0, lon0, t0 - 3_600_000L))
        val rnd = Random(3); var q: DoubleArray? = null
        for (i in 0 until 90) q = TdcpFilter.step(t0 + i * 1000L, lat0 + (12.0 + rnd.nextGaussian()) / 111_320.0, lon0 + rnd.nextGaussian() / k, 200.0, 5.0,
            doubleArrayOf(0.0, 0.0, 0.0), 0.01, false, null)
        val err = Math.hypot((q!![0] - lat0) * 111_320.0, (q[1] - lon0) * k)
        println("Su ankstesniu tašku po 90 s: %.1f m (be jo ~12 m)".format(java.util.Locale.US, err))
        assertTrue(TdcpFilter.priorUsed); assertTrue(err < 6.0)
        // kita vieta (> 25 m) – ankstesnis taškas atmetamas
        TdcpFilter.reset()
        for (i in 0 until 60) TdcpFilter.step(t0 + 200_000L + i * 1000L, lat0 + 80.0 / 111_320.0, lon0, 200.0, 5.0, doubleArrayOf(0.0, 0.0, 0.0), 0.01, false, null)
        assertTrue(!TdcpFilter.priorUsed)
        TdcpFilter.store = null; TdcpFilter.reset(); f.delete()
    }

    /** Poslinkių grandinė RTK prognozei: sumuojama tik ištisinė. */
    @Test
    fun chainBetweenEpochs() {
        Tdcp.reset()
        assertNull(Tdcp.between(0.0, 1.0))
    }
}
