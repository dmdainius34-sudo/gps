package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class PgdEdgeTest {
    /** Baltas lapas su juoda 3 px linija kampu ang (°, nuo x ašies), atkarpa nuo (x0, y0) ilgio len. */
    private fun sheet(w: Int, h: Int, ang: Double, x0: Double, y0: Double, len: Double): IntArray {
        val px = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        val dx = cos(Math.toRadians(ang)); val dy = sin(Math.toRadians(ang))
        var t = 0.0
        while (t <= len) { for (s in -1..1) for (q in -1..1) {
            val x = (x0 + dx * t - dy * s * 0.9 + q * 0.3).toInt(); val y = (y0 + dy * t + dx * s * 0.9).toInt()
            if (x in 0 until w && y in 0 until h) px[y * w + x] = 0xFF000000.toInt() }
            t += 0.25 }
        return px
    }

    @Test
    fun findsLineDirectionAndEnds() {
        for (ang in doubleArrayOf(0.0, 17.0, 33.5, 90.0, 128.0)) {
            val w = 400; val h = 400
            val px = sheet(w, h, ang, 120.0, 120.0, 180.0)
            // bakstelėta šalia linijos vidurio (4 px šonu)
            val mx = 120 + cos(Math.toRadians(ang)) * 90 - sin(Math.toRadians(ang)) * 4
            val my = 120 + sin(Math.toRadians(ang)) * 90 + cos(Math.toRadians(ang)) * 4
            val ln = PgdEdge.detect(px, w, h, mx, my, 12)
            assertNotNull("linija $ang°", ln)
            var a = Math.toDegrees(atan2(ln!!.v2 - ln.v1, ln.u2 - ln.u1)); a = ((a % 180) + 180) % 180
            val want = ((ang % 180) + 180) % 180
            var d = a - want; if (d > 90) d -= 180; if (d < -90) d += 180
            val len = Math.hypot(ln.u2 - ln.u1, ln.v2 - ln.v1)
            println("kampas %.1f°: rasta %.2f°, ilgis %.0f px".format(java.util.Locale.US, ang, a, len))
            assertEquals(0.0, d, 1.0)
            assertEquals(180.0, len, 15.0)
        }
    }

    @Test
    fun emptyPaperGivesNothing() {
        val px = IntArray(100 * 100) { 0xFFFFFFFF.toInt() }
        assertNull(PgdEdge.detect(px, 100, 100, 50.0, 50.0, 10))
    }
}
