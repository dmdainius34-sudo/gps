package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PointMeasureTest {
    /** LKS-94: Krūgerio eilutės – ašiniame dienovidinyje (24°) E = 500 000 m; atstumas tarp dviejų taškų atitinka geodezinį (mastelis 0,9998). */
    @Test
    fun lks94() {
        val a = PointMeasure.toLks(55.0, 24.0)
        assertEquals(500_000.0, a[0], 0.001)
        assertEquals(6_096_011.0, a[1], 5.0)                 // GRS80 dienovidinio lankas iki 55° × 0,9998
        val b = PointMeasure.toLks(54.6872, 25.2797); val c = PointMeasure.toLks(54.6872 + 0.001, 25.2797)
        assertEquals(111.3 * 0.9998, Math.hypot(c[0] - b[0], c[1] - b[1]), 0.3)
    }

    /** Be FIX – sąžingas tikslumas mažėja su laiku, bet ne mažiau 0,3 sklaidos; su ≥ 10 FIX – centimetrai. */
    @Test
    fun accuracyAndFix() {
        val rnd = Random(4); val lat0 = 54.7; val lon0 = 25.3; val k = 111_320.0 * Math.cos(Math.toRadians(lat0))
        PointMeasure.start("Bandymas", 1.0, 0L)
        for (i in 0 until 600) PointMeasure.onSpp(lat0, lon0, 200.0, lat0 + 3.0 * rnd.nextGaussian() / 111_320.0, lon0 + 3.0 * rnd.nextGaussian() / k)
        val r1 = PointMeasure.current(60_000L); val r2 = PointMeasure.current(600_000L)
        assertNotNull(r1); assertNotNull(r2)
        assertTrue(r2!!.acc < r1!!.acc)
        assertTrue(r2.acc >= 0.3 * 3.0)
        for (i in 0 until 12) PointMeasure.onFix(lat0 + 0.01 / 111_320.0, lon0, 201.0, 0.03)
        val r3 = PointMeasure.current(610_000L)!!
        assertEquals("RTK FIX", r3.how); assertTrue(r3.acc < 0.1)
        PointMeasure.cancel()
    }
}
