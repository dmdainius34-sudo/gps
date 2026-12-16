package lt.example.craneplan

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TopdownTest {
    private fun mesh(m: CModel) = Topdown.parse(File("src/main/assets/${m.file}").readBytes())!!

    @Test
    fun defaultCraneEndsWhereConfigured() {
        for (name in arrayOf("CTT-331", "CTT-181", "LH 290 HC")) {
            val m = Models.all.first { it.name == name }
            val b = Topdown.build(mesh(m), m, m.defJib, m.defTail, m.defH, true)
            assertTrue("$name: trikampių nėra", b.tris > 1000)
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (i in 0 until b.tris * 3) {
                val y = b.v[2 * i + 1]
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
            // v: (x, −y). Uodegos galas (didžiausias v.y) = uodegos ilgis, strėlės galas (mažiausias v.y) – už siekio ne daugiau kaip ~4 m
            assertEquals("$name uodega", m.defTail, maxY.toDouble(), 0.3)
            assertTrue("$name strėlė ${-minY}", -minY >= m.defJib - 0.5 && -minY <= m.defJib + 4.0)
        }
    }

    @Test
    fun longerJibMovesTipOnly() {
        val m = Models.all.first { it.name == "LH 290 HC" }
        val me = mesh(m)
        fun tip(j: Double): Double { val b = Topdown.build(me, m, j, m.defTail, m.defH, true); return -(b.v.indices.filter { it % 2 == 1 }.minOf { b.v[it] }).toDouble() }
        assertTrue(tip(60.0) - tip(40.0) > 15.0)
    }
}
