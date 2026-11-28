package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class IndoorLearnTest {
    @Test
    fun magGridLearnsPerCell() {
        MagGrid.clear()
        repeat(20) { MagGrid.learn(54.70000, 25.30000, 12.0) }
        repeat(20) { MagGrid.learn(54.70010, 25.30000, -30.0) }           // ~11 m toliau – kita klaida
        assertEquals(12.0, MagGrid.errAt(54.70000, 25.30000)!!.first, 0.01)
        assertEquals(-30.0, MagGrid.errAt(54.70010, 25.30000)!!.first, 0.01)
        assertNull(MagGrid.errAt(54.71, 25.31))
        MagGrid.clear()
    }

    @Test
    fun wifiFingerprintLocates() {
        WifiFp.clear()
        WifiFp.record(54.70000, 25.30000, mapOf("a" to -40, "b" to -70, "c" to -80))
        WifiFp.record(54.70010, 25.30000, mapOf("a" to -75, "b" to -45, "c" to -60))
        val p = WifiFp.locate(mapOf("a" to -42, "b" to -68, "c" to -79))
        assertNotNull(p); assertEquals(54.70000, p!![0], 0.00003)
        assertNull(WifiFp.locate(mapOf("x" to -50, "y" to -60, "z" to -70)))
        WifiFp.clear()
    }

    @Test
    fun magNorthNeedsSteadyOffset() {
        var r: Double? = null
        for (k in 0 until 20) r = MagNorth.onSample(6.0, 1_000_000L + k * 1000L) ?: r
        assertNotNull(r); assertEquals(3.0, r!!, 1e-6)
    }
}
