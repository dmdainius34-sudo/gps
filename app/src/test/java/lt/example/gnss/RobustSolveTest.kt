package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

class RobustSolveTest {
    private fun scene(rnd: Random, outliers: Set<Int>, jump: Double, extraVarFor: Set<Int> = emptySet()): List<Sp3V5.SatEp> {
        val la = Math.toRadians(54.7); val lo = Math.toRadians(25.3)
        val x0 = PositionSolver.llhToEcef(la, lo, 200.0)
        val east = doubleArrayOf(-sin(lo), cos(lo), 0.0)
        val north = doubleArrayOf(-sin(la) * cos(lo), -sin(la) * sin(lo), cos(la))
        val up = doubleArrayOf(cos(la) * cos(lo), cos(la) * sin(lo), sin(la))
        val out = ArrayList<Sp3V5.SatEp>()
        for (k in 0 until 14) {
            val az = Math.toRadians(k * 360.0 / 14 + 7); val el = Math.toRadians(20.0 + 55.0 * ((k * 5) % 14) / 14.0)
            val dir = DoubleArray(3) { cos(el) * sin(az) * east[it] + cos(el) * cos(az) * north[it] + sin(el) * up[it] }
            val p = DoubleArray(3) { x0[it] + 2.1e7 * dir[it] }
            val rho = Math.sqrt((0..2).sumOf { (p[it] - x0[it]) * (p[it] - x0[it]) })
            val tau = rho / PositionSolver.C; val th = PositionSolver.OMEGA_E * tau
            val pos = doubleArrayOf(cos(th) * p[0] - sin(th) * p[1], sin(th) * p[0] + cos(th) * p[1], p[2])
            val err = 2.0 * rnd.nextGaussian() + (if (k in outliers) jump else 0.0)
            out.add(Sp3V5.SatEp('G', k + 1, pos, DoubleArray(3), rho + 12.0 + err, tau, 40.0, 0.0, null).also { if (k in extraVarFor) it.extraVar = 900.0 })
        }
        return out
    }

    private fun horizErr(a: Sp3V5.Fit, b: Sp3V5.Fit): Double {
        val k = 111_320.0 * Math.cos(Math.toRadians(54.7))
        return Math.hypot((a.sol.lat - b.sol.lat) * 111_320.0, (a.sol.lon - b.sol.lon) * k)
    }

    /** Du atspindžiai (+60 m) iš 14 palydovų: Huber IRLS pastumia padėtį žymiai mažiau nei paprasti svertiniai MKM (be RAIM). */
    @Test
    fun huberReducesOutlierInfluence() {
        var plainSum = 0.0; var robSum = 0.0
        for (seed in 1..20) {
            val clean = Sp3V5.solveSats(0.0, scene(Random(seed.toLong()), emptySet(), 0.0), isb = false, raim = false)!!
            val bad = scene(Random(seed.toLong()), setOf(2, 9), 60.0)
            val plain = Sp3V5.solveSats(0.0, bad, isb = false, raim = false, huber = 0.0)!!
            val rob = Sp3V5.solveSats(0.0, scene(Random(seed.toLong()), setOf(2, 9), 60.0), isb = false, raim = false, huber = 1.0)!!
            plainSum += horizErr(plain, clean); robSum += horizErr(rob, clean)
        }
        println("Huber: vidutinė horizontali klaida %.2f m (paprasti MKM %.2f m)".format(java.util.Locale.US, robSum / 20, plainSum / 20))
        assertTrue(robSum < 0.6 * plainSum)
    }

    /** Be išskirčių patikimas svėrimas sprendinio beveik nekeičia (< 0,5 m). */
    @Test
    fun huberHarmlessWithoutOutliers() {
        val s1 = Sp3V5.solveSats(0.0, scene(Random(3), emptySet(), 0.0), isb = false, raim = false, huber = 0.0)!!
        val s2 = Sp3V5.solveSats(0.0, scene(Random(3), emptySet(), 0.0), isb = false, raim = false, huber = 1.0)!!
        assertTrue(horizErr(s1, s2) < 0.5)
    }

    /** Papildoma dispersija (extraVar) mažina palydovo svorį: išskirtis su didele papildoma dispersija pastumia padėtį mažiau. */
    @Test
    fun extraVarDownweights() {
        val clean = Sp3V5.solveSats(0.0, scene(Random(5), emptySet(), 0.0), isb = false, raim = false)!!
        val full = Sp3V5.solveSats(0.0, scene(Random(5), setOf(4), 80.0), isb = false, raim = false)!!
        val down = Sp3V5.solveSats(0.0, scene(Random(5), setOf(4), 80.0, setOf(4)), isb = false, raim = false)!!
        assertTrue(horizErr(down, clean) < 0.5 * horizErr(full, clean))
        assertEquals(0.0, 0.0, 1e-9)
    }
}
