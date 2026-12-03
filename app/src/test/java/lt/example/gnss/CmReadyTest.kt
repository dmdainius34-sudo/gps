package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Test

class CmReadyTest {
    private fun m(sys: Char, sv: Int, cn0: Double, adrState: Int = 1, adr: Double = 1000.0) = Sp3V5.M(sys, sv, 2.2e7, cn0, 8, 0, adr, adrState, 0.0)
    private val ids = listOf('G' to 1, 'G' to 2, 'E' to 3, 'E' to 4, 'C' to 5, 'R' to 6)

    private fun run(cn0: Double, seconds: Int, base: Boolean, slipAt: Int = -1, realJump: Boolean = true) {
        val used = ids.map { "%c%02d".format(it.first, it.second) }.toSet()
        for (i in 0..seconds) {
            val meas = ids.map { (s, v) -> m(s, v, cn0, if (i == slipAt) 1 or Sp3V4.ADR_CYCLE_SLIP else 1, if (realJump && slipAt in 0..i) 1005.0 else 1000.0) }
            CmReady.update(1000.0 * (1 + cn0) + i, meas, used, if (base) used else null)
        }
    }

    @Test fun strongLongArcsWithBaseAreReady() {
        run(35.0, 70, base = true)
        assertEquals(5, CmReady.ready)                 // GLONASS neskaičiuojamas
        assertEquals("GALIMI", CmReady.verdict())
    }

    @Test fun weakSignalsNotReady() {
        run(25.0, 70, base = true)
        assertEquals(0, CmReady.strong)
        assertEquals("NEGALIMI", CmReady.verdict())
    }

    @Test fun slipRestartsArc() {
        run(36.0, 70, base = true, slipAt = 30)
        assertEquals(0, CmReady.phaseOk)               // po šuolio tik 40 s
    }

    @Test fun falseChipFlagKeepsArc() {
        run(38.0, 70, base = true, slipAt = 30, realJump = false)   // fazė atitinka Doppler – žymė netikra
        assertEquals(5, CmReady.phaseOk)
    }

    @Test fun noBaseNotReady() {
        run(37.0, 70, base = false)
        assertEquals(5, CmReady.phaseOk)
        assertEquals(0, CmReady.ready)
    }
}
