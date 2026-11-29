package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HeadingDriftTest {
    @Test
    fun driftRateFromTwoCalibrations() {
        HeadingDrift.rate = 0.0
        HeadingDrift.onCalibration(0.0, 1_000_000L)
        HeadingDrift.onCalibration(4.0, 1_000_000L + 2 * 3_600_000L)      // per 2 val. nuplaukė 4°
        assertEquals(0.6, HeadingDrift.rate, 1e-9)                          // 2 °/val. × 0,3
        assertEquals(0.6 / 3600.0, HeadingDrift.step(1.0), 1e-12)
        // didelė pataisa (pvz. −43° po paleidimo iš naujo) – ne nuplaukimas: greitis nekinta
        HeadingDrift.onCalibration(-43.0, 1_000_000L + 5 * 3_600_000L)
        assertEquals(0.6, HeadingDrift.rate, 1e-9)
        HeadingDrift.rate = 0.0
    }

    @Test
    fun buildingAxisLearnedThenDriftCorrected() {
        Hde.reset()
        // po kalibravimo – einama koridoriais 32° ir 122° kryptimis
        for (seg in 0 until 4) repeat(Hde.SEG) { Hde.onStep(if (seg % 2 == 0) 32.0 else 122.0, 54.7, 25.3, fresh = true, indoor = true) }
        assertEquals(32.0, Hde.axis, 0.5)
        // vėliau giroskopas nuplaukė +5°: einant tuo pačiu koridoriumi gaunama 37°
        var c: Double? = null
        repeat(Hde.SEG) { c = Hde.onStep(37.0, 54.7, 25.3, fresh = false, indoor = true) }
        assertNotNull(c); assertEquals(1.5, c!!, 1e-6)
        // kreivas ėjimas (sklaida) – nepataisoma
        var c2: Double? = null
        for (k in 0 until Hde.SEG) c2 = Hde.onStep(37.0 + (if (k % 2 == 0) 15.0 else -15.0), 54.7, 25.3, fresh = false, indoor = true)
        assertNull(c2)
        Hde.reset()
    }
}
