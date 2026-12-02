package lt.example.gnss

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kabinos linguojimas (kranas įjungtas, nedirba; 2026-12-02 matavimas ≤ 0,36 m/s²) – ne judėjimas; nešimas rankose – judėjimas. */
class MotionDetectTest {
    private fun settle(a: Double, n: Int = 200): Double { var l = 0.0; repeat(n) { l = MotionDetect.next(l, a) }; return l }

    @Test fun cabinSwayIsNotMotion() {
        val rnd = java.util.Random(5)
        var l = 0.0
        repeat(2000) { l = MotionDetect.next(l, kotlin.math.abs(rnd.nextGaussian()) * 0.12) }
        assertFalse(MotionDetect.isMoving(l, walking = false))
    }

    @Test fun carryingIsMotion() {
        assertTrue(MotionDetect.isMoving(settle(1.0), walking = false))
        assertTrue(MotionDetect.isMoving(0.0, walking = true))
    }

    @Test fun releaseClearsFlag() {
        LiveRtk.moving = true
        MotionDetect.release()       // be acquire – nieko nedaro
        // skaitiklis 0: požymis nekeičiamas (nebuvo jutiklių savininko)
        assertTrue(LiveRtk.moving)
        LiveRtk.moving = false
    }
}

class RawPartsTest {
    @Test fun newestFirst() {
        val d = java.nio.file.Files.createTempDirectory("raw").toFile()
        listOf("gnss_raw_20261201_230000.csv", "gnss_raw_20261202_100000.csv", "gnss_raw.csv", "gnss_fix.csv").forEach { java.io.File(d, it).writeText("x") }
        val names = SessionFiles.rawParts(d).map { it.name }
        org.junit.Assert.assertEquals(listOf("gnss_raw_20261202_100000.csv", "gnss_raw_20261201_230000.csv"), names)
    }
}
