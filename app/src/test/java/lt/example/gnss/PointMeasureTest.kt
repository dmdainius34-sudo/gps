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

    /** Be FIX ir be lusto – neapibrėžtis mažėja su laiku (didelė sklaida), bet ne žemiau 0,3 sklaidos; su ≥ 10 FIX – centimetrai. */
    @Test
    fun accuracyAndFix() {
        val rnd = Random(4); val lat0 = 54.7; val lon0 = 25.3; val k = 111_320.0 * Math.cos(Math.toRadians(lat0))
        PointMeasure.start("Bandymas", 1.0, 0L)
        for (i in 0 until 600) PointMeasure.onSpp(lat0, lon0, 200.0, lat0 + 30.0 * rnd.nextGaussian() / 111_320.0, lon0 + 30.0 * rnd.nextGaussian() / k)
        val r1 = PointMeasure.current(60_000L); val r2 = PointMeasure.current(600_000L)
        assertNotNull(r1); assertNotNull(r2)
        assertTrue(r2!!.acc < r1!!.acc)
        assertTrue(r2.acc >= PointMeasure.APP_FLOOR)
        for (i in 0 until 12) PointMeasure.onFix(lat0 + 0.01 / 111_320.0, lon0, 201.0, 0.03)
        val r3 = PointMeasure.current(610_000L)!!
        assertEquals("RTK FIX", r3.how); assertTrue(r3.acc < 0.1)
        PointMeasure.cancel()
    }

    /**
     * Lusto mediana + programa: lustas stabilus (sklaida 1 m), programa – 10 m į pietus nuo lusto ir išsibarsčiusi; rezultatas arčiau lusto (apatinės σ ribos
     * 4 m ir 10 m), neapibrėžtis ≥ pusė skirtumo; aukštis – iš lusto. Su viena programa – jos neapibrėžtis ≥ APP_FLOOR.
     */
    @Test
    fun chipFusion() {
        Etrs.enabled = false
        val rnd = Random(8); val lat0 = 54.7; val lon0 = 25.3; val k = 111_320.0 * Math.cos(Math.toRadians(lat0))
        PointMeasure.start("Lusto bandymas", 1.0, 0L)
        for (i in 0 until 600) {
            PointMeasure.onSpp(lat0 - 10.0 / 111_320.0, lon0, 190.0, lat0 - 10.0 / 111_320.0 + 5.0 * rnd.nextGaussian() / 111_320.0, lon0 + 5.0 * rnd.nextGaussian() / k)
            PointMeasure.onChip(lat0 + 0.7 * rnd.nextGaussian() / 111_320.0, lon0 + 0.7 * rnd.nextGaussian() / k, 225.0, 3.8, 0L)
        }
        val r = PointMeasure.current(600_000L)!!
        assertTrue(r.how.startsWith("lusto mediana"))
        assertEquals(10.0, r.diff, 1.5)
        val fromChip = Math.abs((r.lat - lat0) * 111_320.0)
        assertTrue("rezultatas arčiau lusto: $fromChip m", fromChip < 3.0)
        assertTrue(r.acc >= 0.5 * r.diff - 1e-6)
        assertEquals(225.0, r.h, 0.01)
        assertTrue(PointMeasure.reportText(600_000L).contains("VYKSTA"))
        PointMeasure.cancel()
        // tik programa: neapibrėžtis ne žemiau apatinės ribos
        PointMeasure.start("Be lusto", 1.0, 0L)
        for (i in 0 until 100) PointMeasure.onSpp(lat0, lon0, 200.0, lat0 + 0.5 * rnd.nextGaussian() / 111_320.0, lon0 + 0.5 * rnd.nextGaussian() / k)
        val ra = PointMeasure.current(600_000L)!!
        assertTrue(ra.acc >= PointMeasure.APP_FLOOR - 1e-6)
        PointMeasure.cancel(); Etrs.enabled = true
    }
}
