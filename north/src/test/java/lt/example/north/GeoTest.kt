package lt.example.north

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    @Test
    fun lksRoundTrip() {
        for ((la, lo) in listOf(54.6872 to 25.2797, 55.9 to 21.1, 53.95 to 26.8, 55.0 to 24.0)) {
            val p = Geo.toLks(la, lo); val b = Geo.fromLks(p[0], p[1])
            assertEquals(la, b[0], 1e-8); assertEquals(lo, b[1], 1e-8)
        }
        // ašinis dienovidinis: E = 500 000
        assertEquals(500_000.0, Geo.toLks(55.0, 24.0)[0], 1e-6)
        // Vilnius (Katedros a.) – LKS-94 apie E 582 600, N 6 061 700
        val v = Geo.toLks(54.6857, 25.2877)
        println("Vilnius LKS-94: E %.1f N %.1f".format(java.util.Locale.US, v[0], v[1]))
        assertEquals(583_000.0, v[0], 2_000.0); assertEquals(6_061_500.0, v[1], 2_000.0)
    }

    @Test
    fun convergenceInVilnius() {
        val c = Geo.convergence(54.6872, 25.2797)
        println("konvergencija Vilniuje: %.3f°".format(java.util.Locale.US, c))
        assertEquals(1.05, c, 0.05)
        // LKS tinklelio linija „į šiaurę“ (N didėja, E pastovus) rytuose nuo 24° tikrovėje pasukta į rytus konvergencijos dydžiu
        val p = Geo.toLks(54.6872, 25.2797); val q = Geo.fromLks(p[0], p[1] + 500.0)
        assertEquals(c, Geo.azimuth(54.6872, 25.2797, q[0], q[1]), 0.02)
    }

    @Test
    fun azimuthBasics() {
        assertEquals(0.0, Geo.azimuth(54.0, 25.0, 54.01, 25.0), 1e-6)
        assertEquals(90.0, Geo.azimuth(54.0, 25.0, 54.0, 25.01), 0.01)
        assertEquals("PR", Geo.compassName(139.0)); assertEquals("ŠV", Geo.compassName(319.0)); assertEquals("Š", Geo.compassName(359.0))
    }

    @Test
    fun geoJsonLksAndEdge() {
        // stačiakampis pastatas LKS-94 koordinatėmis (20 × 10 m, kraštinės – pagal LKS tinklelį)
        val e0 = 582_600.0; val n0 = 6_061_700.0
        val gj = """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[$e0,$n0],[${e0 + 20},$n0],[${e0 + 20},${n0 + 10}],[$e0,${n0 + 10}],[$e0,$n0]]]}}]}"""
        Buildings.list.clear(); Buildings.add(Buildings.parseGeoJson(gj))
        assertEquals(1, Buildings.list.size)
        val s = Geo.fromLks(e0 + 10, n0 - 1.0)                       // 1 m į pietus nuo pietinės sienos
        val ed = Buildings.nearestEdge(s[0], s[1], 5.0)
        assertNotNull(ed)
        val c = Geo.convergence(s[0], s[1])
        // pietinė siena eina LKS „rytų“ kryptimi → tikrasis azimutas 90° + konvergencija
        assertEquals(90.0 + c, ed!!.axis, 0.05)
        assertTrue(ed.len in 19.0..21.0)
        Buildings.list.clear()
    }

    @Test
    fun calibrateAndTrack() {
        Heading.rel = 37.0; Heading.offset = Double.NaN
        Heading.calibrate(139.0, "siena")
        assertEquals(139.0, Heading.trueHeading()!!, 1e-9)
        Heading.rel = 57.0                                             // pasisuko 20° pagal laikrodžio rodyklę
        assertEquals(159.0, Heading.trueHeading()!!, 1e-9)
        // kompaso atkūrimas: kompasas + deklinacija − klaida
        Heading.offset = Double.NaN; Heading.mag = 150.0
        assertTrue(Heading.restoreFromMag(magErr = 5.0, decl = 9.0))
        assertEquals(154.0, Heading.trueHeading()!!, 1e-9)
    }
}
