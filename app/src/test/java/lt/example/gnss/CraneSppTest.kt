package lt.example.gnss

import org.junit.Assert.assertNotNull
import org.junit.Test

/** Kabinos atvejis (2026-12-02): krano ašis žinoma, aukštis nežinomas (NaN), tikra / matuojama padėtis ~20 m nuo ašies, r = 6 m. */
class CraneSppTest {
    private fun sat(xT: DoubleArray, lat: Double, lon: Double, azD: Double, elD: Double, svid: Int, clk: Double, err: Double): Sp3V5.SatEp {
        val az = Math.toRadians(azD); val el = Math.toRadians(elD)
        val sf = kotlin.math.sin(lat); val cf = kotlin.math.cos(lat); val sl = kotlin.math.sin(lon); val cl = kotlin.math.cos(lon)
        val e = doubleArrayOf(-sl, cl, 0.0); val n = doubleArrayOf(-sf * cl, -sf * sl, cf); val u = doubleArrayOf(cf * cl, cf * sl, sf)
        val dir = DoubleArray(3) { kotlin.math.cos(el) * kotlin.math.sin(az) * e[it] + kotlin.math.cos(el) * kotlin.math.cos(az) * n[it] + kotlin.math.sin(el) * u[it] }
        val range = 21_000_000.0
        val pos = DoubleArray(3) { xT[it] + dir[it] * range }
        val probe = Sp3V5.SatEp('G', svid, pos, DoubleArray(3), 0.0, range / 299_792_458.0, 40.0, 0.0, null)
        repeat(4) { probe.rotate(xT) }
        val rp = probe.rp
        val rho = kotlin.math.sqrt((0..2).sumOf { (xT[it] - rp[it]) * (xT[it] - rp[it]) })
        val l = Sp3Solver.look(xT, rp, rho)
        val prc = rho + clk + err + Sp3Solver.saastamoinen(l[0], l[2], l[4])
        return Sp3V5.SatEp('G', svid, pos, DoubleArray(3), prc, range / 299_792_458.0, 40.0, 0.0, null).also { it.ifree = true }
    }

    private fun run(distSouth: Double, noise: Double, seed: Long): Sp3V5.Fit? {
        val axLat = 54.7400167; val axLon = 25.2545248
        val latD = axLat - distSouth / 111_320.0; val lonD = axLon; val h = 225.0
        val lat = Math.toRadians(latD); val lon = Math.toRadians(lonD)
        val xT = PositionSolver.llhToEcef(lat, lon, h)
        val rnd = java.util.Random(seed)
        val sats = (0 until 14).map { i -> sat(xT, lat, lon, i * 360.0 / 14, 15.0 + (i * 37) % 70, i + 1, 3000.0, rnd.nextGaussian() * noise) }
        Crane.lat = axLat; Crane.lon = axLon; Crane.radius = 6.0; Crane.height = Double.NaN; Crane.sppOn = true; Crane.on = true
        Etrs.enabled = false
        val hc = Crane.sppConstraint(null, latD, lonD)
        println("CraneSppTest dist=$distSouth noise=$noise hc=${hc != null} n=${hc?.n}")
        val f = Sp3V5.solveSats(100.0, sats, isb = true, raim = true, hCon = hc)
        println("CraneSppTest -> ${f?.sol?.let { "%.7f %.7f %.1f".format(it.lat, it.lon, it.h) } ?: "NULL"}")
        Crane.sppOn = false; Crane.on = false; Crane.radius = 0.0
        return f
    }

    @Test fun onCircle() { assertNotNull(run(6.0, 0.0, 1)) }
    @Test fun farFromCircleNoisy() { assertNotNull(run(20.0, 5.0, 2)) }
    @Test fun manyCases() {
        var bad = 0
        for (s in 0 until 30) { val dist = doubleArrayOf(3.0, 6.0, 10.0, 20.0, 30.0, 50.0)[s % 6]; if (run(dist, doubleArrayOf(0.0, 5.0, 12.0)[s % 3], 100L + s) == null) bad++ }
        org.junit.Assert.assertEquals(0, bad)
    }
}
