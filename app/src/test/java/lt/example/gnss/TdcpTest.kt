package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.sqrt

class TdcpTest {
    private fun norm(v: DoubleArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])

    /** Sintetinė scena: 8 palydovai ~20 000 km, imtuvas pasislenka d, laikrodis +12 m, fazė su 3 mm triukšmu ir savo pradine dviprasmybe. */
    @Test
    fun displacementFromPhase() {
        val rnd = Random(5)
        val x1 = doubleArrayOf(3_330_000.0, 1_570_000.0, 5_190_000.0)
        val d = doubleArrayOf(0.31, -0.42, 0.17)
        val x2 = DoubleArray(3) { x1[it] + d[it] }
        val p = HashMap<Int, Tdcp.Ob>(); val o = ArrayList<Tdcp.Ob>()
        for (k in 0 until 8) {
            val az = k * 0.8; val el = 0.3 + 0.12 * k
            val up = x1.map { it / norm(x1) }
            val dir = doubleArrayOf(Math.cos(el) * Math.cos(az), Math.cos(el) * Math.sin(az), Math.sin(el))
            fun sat(t: Double) = DoubleArray(3) { x1[it] + 2.0e7 * (dir[it] * 0.6 + up[it] * 0.8) / norm(doubleArrayOf(dir[0] * 0.6 + up[0] * 0.8, dir[1] * 0.6 + up[1] * 0.8, dir[2] * 0.6 + up[2] * 0.8)) + t * 800.0 * dir[(it + 1) % 3] }
            val s1 = sat(0.0); val s2 = sat(1.0)
            val amb = rnd.nextDouble() * 1e6
            val a1 = norm(DoubleArray(3) { s1[it] - x1[it] }) + amb + 3.0 + 0.003 * rnd.nextGaussian()
            val a2 = norm(DoubleArray(3) { s2[it] - x2[it] }) + amb + 15.0 + 0.003 * rnd.nextGaussian()
            p[k] = Tdcp.Ob(k, a1, s1, 0.0, 1.0); o.add(Tdcp.Ob(k, a2, s2, 0.0, 1.0))
        }
        val r = Tdcp.solve(p, o, x1, 1.0)
        assertNotNull(r)
        for (i in 0..2) assertEquals(d[i], r!!.d[i], 0.02)
        println("TDCP: %.3f %.3f %.3f (tikra %.2f %.2f %.2f), σ %.3f".format(java.util.Locale.US, r!!.d[0], r.d[1], r.d[2], d[0], d[1], d[2], r.sigma))
        // per mažai palydovų – nėra sprendinio
        assertNull(Tdcp.solve(p, o.take(4), x1, 1.0))
    }

    /** Kranas sukasi: tikras judėjimas ratu, palydovų padėtis su 6 m triukšmu ir šuoliais; TDCP poslinkiai tikslūs. */
    @Test
    fun filterAveragesWhileMoving() {
        TdcpFilter.resetAll()
        val rnd = Random(9)
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0))
        var errRaw = 0.0; var errF = 0.0; var nF = 0
        var pn = 0.0; var pe = 0.0
        for (i in 0 until 600) {
            val a = i * 0.01                                     // ~0,6°/s posūkis, 45 m spindulys
            val tn = 45.0 * Math.cos(a); val te = 45.0 * Math.sin(a)
            val noise = if (i % 40 == 0) 40.0 else 0.0
            val mn = tn + 6.0 * rnd.nextGaussian() + noise; val me = te + 6.0 * rnd.nextGaussian()
            val disp = if (i == 0) null else doubleArrayOf(tn - pn + 0.01 * rnd.nextGaussian(), te - pe + 0.01 * rnd.nextGaussian(), 0.0)
            pn = tn; pe = te
            val q = TdcpFilter.step(1_000_000L + i * 1000L, lat0 + mn / 111_320.0, lon0 + me / k, 200.0, 6.0, disp, 0.02, true, null)
            if (i > 120 && q != null) {
                val fn = (q[0] - lat0) * 111_320.0; val fe = (q[1] - lon0) * k
                errF += Math.hypot(fn - tn, fe - te); errRaw += Math.hypot(mn - tn, me - te); nF++
            }
        }
        assertTrue(nF > 400)
        println("TDCP filtras sukantis: vidutinė klaida %.2f m (be filtro %.2f m)".format(java.util.Locale.US, errF / nF, errRaw / nF))
        assertTrue(errF / nF < 1.5)
        TdcpFilter.reset()
    }

    /**
     * Vietos atmintis: dvi ankstesnės sesijos šalia tikrosios vietos – naujos sesijos atspindžių poslinkis (12 m) taško nebeatitraukia;
     * įsimenamas savas sesijos taškas (be atminties įtakos). Kita vieta (80 m) – atmintis nenaudojama.
     */
    @Test
    fun siteMemoryFromPreviousSessions() {
        val f = java.io.File.createTempFile("vietos", ".csv"); TdcpFilter.resetAll(); TdcpFilter.store = f
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0)); val t0 = 1_000_000_000L
        f.writeText(listOf(
            SiteMemory.Rec(t0 - 7_200_000L, t0 - 6_000_000L, lat0 + 2.0 / 111_320.0, lon0 - 1.0 / k, 200.0, 600),
            SiteMemory.Rec(t0 - 3_600_000L, t0 - 2_400_000L, lat0 - 2.0 / 111_320.0, lon0 + 1.0 / k, 200.0, 600)
        ).joinToString("") { SiteMemory.format(it) + "\n" })
        val rnd = Random(3); var q: DoubleArray? = null
        for (i in 0 until 150) q = TdcpFilter.step(t0 + i * 1000L, lat0 + (12.0 + rnd.nextGaussian()) / 111_320.0, lon0 + rnd.nextGaussian() / k, 200.0, 5.0,
            doubleArrayOf(0.0, 0.0, 0.0), 0.01, false, null)
        val err = Math.hypot((q!![0] - lat0) * 111_320.0, (q[1] - lon0) * k)
        println("Su vietos atmintimi po 150 s: %.1f m (be jos ~12 m)".format(java.util.Locale.US, err))
        assertNotNull(TdcpFilter.siteUsed); assertEquals(2, TdcpFilter.siteUsed!!.count); assertTrue(err < 3.0)
        // įsimintas savas šios sesijos taškas – ~12 m į šiaurę (ne atminties paveiktas)
        val own = SiteMemory.parse(f.readLines()).maxByOrNull { it.last }!!
        assertEquals(12.0, (own.lat - lat0) * 111_320.0, 1.0)
        // kita vieta (80 m) – atmintis nenaudojama
        TdcpFilter.reset()
        for (i in 0 until 60) TdcpFilter.step(t0 + 400_000L + i * 1000L, lat0 + 80.0 / 111_320.0, lon0, 200.0, 5.0, doubleArrayOf(0.0, 0.0, 0.0), 0.01, false, null)
        assertNull(TdcpFilter.siteUsed)
        TdcpFilter.store = null; TdcpFilter.resetAll(); f.delete()
    }

    /** Vietos taškas: atokus (25 m) sesijos taškas atmetamas, senesnis nei 30 d. – neįtraukiamas, svoris pagal mėginius ir senumą. */
    @Test
    fun siteMemoryAveragesSessions() {
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0)); val now = 2_000_000_000_000L; val day = 86_400_000L
        fun rec(key: Long, n: Double, e: Double, ageD: Double, cnt: Int = 600) =
            SiteMemory.Rec(key, now - (ageD * day).toLong(), lat0 + n / 111_320.0, lon0 + e / k, 200.0, cnt)
        val recs = listOf(rec(1, 3.0, 0.0, 1.0), rec(2, -3.0, 1.0, 2.0), rec(3, 0.0, -2.0, 0.5), rec(4, 25.0, 5.0, 1.0), rec(5, 1.0, 1.0, 40.0))
        val s = SiteMemory.site(recs, lat0, lon0, 30.0, now, exclude = 99)
        assertNotNull(s)
        assertEquals(3, s!!.count)                        // 25 m atokus ir 40 d. senumo – ne
        assertEquals(0.0, (s.lat - lat0) * 111_320.0, 1.5); assertEquals(-0.3, (s.lon - lon0) * k, 1.5)
        assertTrue(s.sessions in 2.5..3.0)
        // dabartinė sesija neįtraukiama
        assertEquals(2, SiteMemory.site(recs, lat0, lon0, 30.0, now, exclude = 3)!!.count)
        // per toli – nieko
        assertNull(SiteMemory.site(recs, lat0 + 0.01, lon0, 30.0, now, exclude = 99))
    }

    /**
     * Istorijos įkėlimas iš gnss_vault.csv: sesijos dalijamos iki valandos, judant (> 20 %) ir trumpos (< 2 min.) praleidžiamos,
     * atokūs taškai neįtraukiami; su jau įsiminta sesija persidengianti dalis nekeliama antrą kartą.
     */
    @Test
    fun siteMemoryFromVaultHistory() {
        val lat0 = 54.74; val lon0 = 25.25; val k = 111_320.0 * Math.cos(Math.toRadians(lat0)); val t0 = 1_800_000_000_000L
        val rnd = Random(21)
        val lines = ArrayList<String>()
        lines.add("laikas_ms,platuma,ilguma,aukstis_m,islyg_platuma,islyg_ilguma,islyg_aukstis_m,palydovu,silpnu,hacc_m,su_aukscio_riba,su_krano_riba,slenkstis_dbhz,orbitos,judama")
        fun row(t: Long, n: Double, e: Double, mv: Int) = "%d,%.8f,%.8f,%.2f,0,0,0,20,0,1.0,0,0,20,SP3,%d".format(java.util.Locale.US, t,
            lat0 + n / 111_320.0, lon0 + e / k, 230.0, mv)
        // 1: 90 min. stovint 3 m į šiaurę (atokūs 1 % – 200 m) → 2 dalys; 2: 10 min. judant (50 %) → praleidžiama; 3: 60 s → per trumpa
        var t = t0
        for (i in 0 until 5400) { val far = i % 100 == 7; lines.add(row(t, if (far) 200.0 else 3.0 + rnd.nextGaussian(), rnd.nextGaussian(), 0)); t += 1000 }
        t += 120_000
        for (i in 0 until 600) { lines.add(row(t, rnd.nextGaussian(), rnd.nextGaussian(), i % 2)); t += 1000 }
        t += 120_000
        for (i in 0 until 60) { lines.add(row(t, 0.0, 0.0, 0)); t += 1000 }
        val recs = SiteMemory.fromVault(lines.asSequence(), Long.MAX_VALUE)
        assertEquals(2, recs.size)
        for (r in recs) { assertEquals(3.0, (r.lat - lat0) * 111_320.0, 0.3); assertEquals(0.0, (r.lon - lon0) * k, 0.3); assertEquals(600, r.n) }
        assertTrue(recs[1].key - recs[0].key >= 3_600_000L)
        // before – tik ankstesnės epochos
        assertEquals(1, SiteMemory.fromVault(lines.asSequence(), t0 + 3_000_000L).size)
        // įkėlimas: persidengianti su jau įsiminta sesija dalis neįkeliama
        val f = java.io.File.createTempFile("vietos", ".csv"); TdcpFilter.resetAll(); TdcpFilter.store = f
        f.writeText(SiteMemory.format(SiteMemory.Rec(recs[1].key + 600_000L, recs[1].last, lat0, lon0, 230.0, 600)) + "\n")
        assertEquals(1, TdcpFilter.importHistory(recs, recs[1].last + 1000L))
        assertEquals(2, SiteMemory.parse(f.readLines()).size)
        TdcpFilter.store = null; TdcpFilter.resetAll(); f.delete()
    }

    /** Poslinkių grandinė RTK prognozei: sumuojama tik ištisinė. */
    @Test
    fun chainBetweenEpochs() {
        Tdcp.reset()
        assertNull(Tdcp.between(0.0, 1.0))
    }

    /**
     * Fazės šuolių patikra: palydovas su lusto žyme, bet be šuolio – netikra žymė; su 2 ciklų šuoliu – pataisoma (2λ);
     * su 7 cm (ne sveikų ciklų) šuoliu – tikras; be žymės, bet su 30 cm šuoliu – nepažymėtas (tikras).
     */
    @Test
    fun slipCheckClassifiesFlags() {
        val rnd = Random(11)
        val lam = Rtk.LAMBDA_L1
        val x1 = doubleArrayOf(3_330_000.0, 1_570_000.0, 5_190_000.0)
        val d = doubleArrayOf(0.12, -0.05, 0.03)
        val x2 = DoubleArray(3) { x1[it] + d[it] }
        val jumps = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 2 * lam, 0.07, 0.30)
        val flagged = setOf(6, 7, 8)                      // 6 – netikra žymė, 7 – 2 ciklai, 8 – 7 cm; 9 – be žymės 30 cm
        val p = HashMap<Int, Tdcp.Ob>(); val o = ArrayList<Tdcp.Ob>()
        // vietinė horizonto sistema (rytai, šiaurė, zenitas) – palydovai tolygiai aplink, 15–75° aukštyje
        val up = DoubleArray(3) { x1[it] / norm(x1) }
        val east = doubleArrayOf(-x1[1], x1[0], 0.0).let { e -> val n = norm(e); DoubleArray(3) { e[it] / n } }
        val north = doubleArrayOf(up[1] * east[2] - up[2] * east[1], up[2] * east[0] - up[0] * east[2], up[0] * east[1] - up[1] * east[0])
        for (k in jumps.indices) {
            val az = k * 2 * Math.PI / jumps.size + 0.3; val el = Math.toRadians(15.0 + 60.0 * ((k * 7) % jumps.size) / jumps.size)
            val dir = DoubleArray(3) { Math.cos(el) * Math.sin(az) * east[it] + Math.cos(el) * Math.cos(az) * north[it] + Math.sin(el) * up[it] }
            val vel = DoubleArray(3) { Math.cos(az) * east[it] - Math.sin(az) * north[it] }
            fun sat(t: Double) = DoubleArray(3) { x1[it] + 2.02e7 * dir[it] + t * 800.0 * vel[it] }
            val s1 = sat(0.0); val s2 = sat(1.0)
            val amb = rnd.nextDouble() * 1e5
            val a1 = norm(DoubleArray(3) { s1[it] - x1[it] }) + amb + 0.004 * rnd.nextGaussian()
            val a2 = norm(DoubleArray(3) { s2[it] - x2[it] }) + amb + 7.0 + jumps[k] + 0.004 * rnd.nextGaussian()
            p[k] = Tdcp.Ob(k, a1, s1, 0.0, 1.0); o.add(Tdcp.Ob(k, a2, s2, 0.0, 1.0))
        }
        val c = Tdcp.check(p, o, x1, 1.0, flagged, lam)
        assertNotNull(c)
        for (i in 0..2) assertEquals(d[i], c!!.disp.d[i], 0.02)
        assertEquals(0.0, c!!.jump[6]!!, 1e-9)           // netikra žymė
        assertEquals(2 * lam, c.jump[7]!!, 1e-9)          // pataisoma 2 ciklais
        assertTrue(8 in c.bad && 8 !in c.jump)            // tikras šuolis
        assertTrue(9 in c.bad)                            // nepažymėtas šuolis
        for (k in 0..5) assertEquals(0.0, c.jump[k]!!, 1e-9)
        // fazės tiltui: tikro šuolio dydis įvertinamas iš kitų palydovų centimetrų tikslumu
        assertEquals(0.07, c.res[8]!!, 0.02)
        assertEquals(0.30, c.res[9]!!, 0.02)
        println("Šuolių patikra: σ %.3f m, poslinkis %.3f %.3f %.3f".format(java.util.Locale.US, c.rms, c.disp.d[0], c.disp.d[1], c.disp.d[2]))
    }

    /** Lusto RESET (ADR pradedamas iš naujo – šuolis bet koks, ne sveikų ciklų): dydis įvertinamas, kad dviprasmybę būtų galima pernešti. */
    @Test
    fun resetJumpSizeForBridge() {
        val rnd = Random(5)
        val x1 = doubleArrayOf(3_330_000.0, 1_570_000.0, 5_190_000.0)
        val d = doubleArrayOf(-0.04, 0.10, 0.02)
        val x2 = DoubleArray(3) { x1[it] + d[it] }
        val reset = -23_465.121                                    // ADR po RESET – nuo kitos pradžios
        val up = DoubleArray(3) { x1[it] / norm(x1) }
        val east = doubleArrayOf(-x1[1], x1[0], 0.0).let { e -> val n = norm(e); DoubleArray(3) { e[it] / n } }
        val north = doubleArrayOf(up[1] * east[2] - up[2] * east[1], up[2] * east[0] - up[0] * east[2], up[0] * east[1] - up[1] * east[0])
        val p = HashMap<Int, Tdcp.Ob>(); val o = ArrayList<Tdcp.Ob>()
        for (k in 0 until 8) {
            val az = k * 2 * Math.PI / 8 + 0.2; val el = Math.toRadians(20.0 + 50.0 * ((k * 3) % 8) / 8)
            val dir = DoubleArray(3) { Math.cos(el) * Math.sin(az) * east[it] + Math.cos(el) * Math.cos(az) * north[it] + Math.sin(el) * up[it] }
            val vel = DoubleArray(3) { Math.cos(az) * east[it] - Math.sin(az) * north[it] }
            fun sat(t: Double) = DoubleArray(3) { x1[it] + 2.02e7 * dir[it] + t * 800.0 * vel[it] }
            val s1 = sat(0.0); val s2 = sat(1.0); val amb = rnd.nextDouble() * 1e5
            val a1 = norm(DoubleArray(3) { s1[it] - x1[it] }) + amb + 0.004 * rnd.nextGaussian()
            val a2 = norm(DoubleArray(3) { s2[it] - x2[it] }) + amb + 3.0 + (if (k == 7) reset else 0.0) + 0.004 * rnd.nextGaussian()
            p[k] = Tdcp.Ob(k, a1, s1, 0.0, 1.0); o.add(Tdcp.Ob(k, a2, s2, 0.0, 1.0))
        }
        val c = Tdcp.check(p, o, x1, 1.0, setOf(7), Rtk.LAMBDA_L1)!!
        assertTrue(7 in c.bad)
        assertEquals(reset, c.res[7]!!, 0.02)
        for (i in 0..2) assertEquals(d[i], c.disp.d[i], 0.02)
    }
}
