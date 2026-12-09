package lt.example.gnss

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Gyvas Vault Kalmano filtras (be apribojimų): būsena [x, y, z, vx, vy, vz, dreifas, laikrodis kiekvienai sistemai].
 * Kiekvienoje epochoje kartu naudojami pseudoatstumai (σ pagal C/N0 ir Vault svorius wMul) ir Doppler (≈ cm/s tikslumo greitis),
 * todėl pavienis atspindžio šuolis kode „neprasimuša“ į padėtį. Proceso triukšmas – pagal judėjimą (stovint mažas, važiuojant didelis).
 * Inovacijų vartai: kodas 5σ, Doppler 6σ; jei atmesta dauguma – filtras paleidžiamas iš naujo nuo MKM sprendinio.
 * Skiriasi nuo Sp3V5.Kalman (atgalinis v5/v6): GLONASS, wMul svoriai, judėjimui pritaikytas Q, grąžina greitį.
 */
class VaultKf(val slots: Int = 16) {
    private val MASK = Math.toRadians(10.0)
    var qMove = 1.0            // (m/s²)² · s – važiuojant
    var qStat = 0.01           // stovint
    var codeBase = 0.2         // kodo σ esant 45 dB-Hz, m (glodintas kodas; perleidimas GSDC + kabina 2026-12-02: 5 → 0,2)
    var dopSigma = 0.15        // Doppler σ, m/s
    var codeGate = 5.0
    var dopGate = 6.0
    /**
     * Nulinio greičio pataisa (ZUPT): kai jutikliai ≥ [ZUPT_N] epochų iš eilės rodo, kad prietaisas stovi (nėra pagreičio,
     * kranas nesisuka) – filtrui pridedamas matavimas „greitis = 0“ (σ [zuptSigma]). Padėtis toliau tikslinama kiekvienos
     * epochos GNSS matavimais (neužšaldoma), tik atspindžiai nebegali jos „pastumti“ per greitį.
     */
    var zupt = System.getProperty("zupt")?.let { it == "true" } ?: false
    var zuptSigma = 0.01
    private val ZUPT_N = 5
    private var stillN = 0
    var zuptApplied = 0; private set

    val n = 7 + slots
    /** Laikrodžių grupės kaip Vault MKM (Sp3V5.ck): sistema, L5 / be jonosferos – mažoji raidė, DGNSS +100. */
    private val clk = HashMap<Char, Int>()
    private fun ck(s: Sp3V5.SatEp): Char = if (s.b1c) s.sys + 200 else if (s.dgnss) (if (s.l5) s.sys.lowercaseChar() + 100 else s.sys + 100) else if (s.ifree || s.l5) s.sys.lowercaseChar() else s.sys
    private var x = DoubleArray(n)
    private var p = Array(n) { DoubleArray(n) }
    private var t = Double.NaN
    var resets = 0; private set
    private val dbg = System.getProperty("kf.debug") != null
    private var dbgN = 0
    private val dzAll = ArrayList<Double>(); private val czAll = ArrayList<Double>()
    private val zs = ArrayList<Double>()
    private val dzs = ArrayList<Double>()
    private var prevClk: Map<Char, Double> = emptyMap(); private var prevT = Double.NaN
    var realigned = 0; private set
    var lastUsed = 0; private set
    val ready get() = !t.isNaN()

    fun reset() { t = Double.NaN }

    private fun init(fit: Sp3V5.Fit, time: Double) {
        x = DoubleArray(n); p = Array(n) { DoubleArray(n) }
        for (k in 0..2) { x[k] = fit.x[k]; p[k][k] = 100.0 }
        for (k in 3..5) p[k][k] = 25.0
        p[6][6] = 1e4
        clk.clear()
        for ((k, v) in fit.clocks) { if (clk.size >= slots) break; val i = clk.size; clk[k] = i; x[7 + i] = v; p[7 + i][7 + i] = 1e4 }
        // dreifas iš dviejų paskutinių MKM sprendinių (telefono laikrodis plaukia šimtais m/s – 0 netinka)
        val g = fit.clocks.keys.firstOrNull { it in prevClk } 
        if (g != null && time - prevT in 0.2..5.0) x[6] = (fit.clocks.getValue(g) - prevClk.getValue(g)) / (time - prevT)
        t = time
    }

    private fun predict(dt: Double, moving: Boolean) {
        // x' = F x: padėtis += v·dt, kiekvienas laikrodis += dreifas·dt
        for (k in 0..2) x[k] += x[3 + k] * dt
        for (i in 0 until slots) x[7 + i] += x[6] * dt
        // P' = F P Fᵀ (išrašyta be pilnų matricų: F skiriasi nuo I tik keliuose elementuose)
        val f = Array(n) { i -> DoubleArray(n).also { it[i] = 1.0 } }
        for (k in 0..2) f[k][3 + k] = dt
        for (i in 0 until slots) f[7 + i][6] = dt
        val fp = Array(n) { i -> DoubleArray(n) { j -> var s = 0.0; for (k in 0 until n) if (f[i][k] != 0.0) s += f[i][k] * p[k][j]; s } }
        val np2 = Array(n) { i -> DoubleArray(n) { j -> var s = 0.0; for (k in 0 until n) if (f[j][k] != 0.0) s += fp[i][k] * f[j][k]; s } }
        val q = if (moving) qMove else qStat
        for (k in 0..2) { np2[k][k] += q * dt * dt * dt / 3; np2[k][3 + k] += q * dt * dt / 2; np2[3 + k][k] += q * dt * dt / 2; np2[3 + k][3 + k] += q * dt }
        np2[6][6] += 1.0 * dt                                 // telefono laikrodžio dreifo kitimas
        for (i in 0 until slots) np2[7 + i][7 + i] += 1.0 * dt
        x = x; p = np2
    }

    private fun update(h: DoubleArray, nu: Double, r: Double, gate: Double): Double {
        val ph = DoubleArray(n) { i -> var s = 0.0; for (k in 0 until n) if (h[k] != 0.0) s += p[i][k] * h[k]; s }
        var s = r; for (k in 0 until n) if (h[k] != 0.0) s += h[k] * ph[k]
        val z = nu / sqrt(s)
        if (abs(z) > gate) return z
        for (i in 0 until n) x[i] += ph[i] / s * nu
        for (i in 0 until n) for (j in 0 until n) p[i][j] -= ph[i] * ph[j] / s
        return z
    }

    /**
     * Viena epocha. sats – palydovai su paruoštais pseudoatstumais (prc) ir svoriais (wMul), fit – tos epochos MKM sprendinys
     * (pradžiai, paleidimui iš naujo). Grąžina ECEF padėtį ir greitį arba null.
     */
    fun step(time: Double, tow: Double, sats: List<Sp3V5.SatEp>, fit: Sp3V5.Fit?, moving: Boolean): DoubleArray? {
        if (!ready || time - t <= 0.0 || time - t > 10.0) {
            if (fit == null) { t = Double.NaN; return null }
            init(fit, time); prevClk = fit.clocks; prevT = time; lastUsed = fit.sats.size; return state()
        }
        predict(time - t, moving); t = time
        stillN = if (moving) 0 else stillN + 1
        if (zupt && stillN >= ZUPT_N) {
            for (k in 0..2) { val hv = DoubleArray(n); hv[3 + k] = 1.0; update(hv, -x[3 + k], zuptSigma * zuptSigma, 1e9) }
            zuptApplied++
        }
        if (fit != null) { prevClk = fit.clocks; prevT = time }
        realign(tow, sats, fit)
        var big = 0; var total = 0; var used = 0
        for (s in sats) {
            val si = clk[ck(s)] ?: run {                          // nauja laikrodžių grupė – pradinė vertė iš MKM
                val v = fit?.clocks?.get(ck(s)) ?: return@run null
                if (clk.size >= slots) return@run null
                val i = clk.size; clk[ck(s)] = i; x[7 + i] = v; for (j in 0 until n) { p[7 + i][j] = 0.0; p[j][7 + i] = 0.0 }; p[7 + i][7 + i] = 1e4; i
            } ?: continue
            s.rotate(x)
            val dx = x[0] - s.rp[0]; val dy = x[1] - s.rp[1]; val dz = x[2] - s.rp[2]
            val rho = sqrt(dx * dx + dy * dy + dz * dz)
            val l = Sp3Solver.look(x, s.rp, rho)
            if (l[4] < MASK) continue
            val corr = if (s.dgnss) 0.0 else Sp3Solver.saastamoinen(l[0], l[2], l[4]) +
                (if (s.ifree) 0.0 else Sp3Solver.klobuchar(l[0], l[1], l[3], l[4], tow) * (if (s.l5) DualFreq.GAMMA else 1.0))
            val h = DoubleArray(n); h[0] = dx / rho; h[1] = dy / rho; h[2] = dz / rho; h[7 + si] = 1.0
            val cnF = 10.0.pow((45.0 - s.cn0) / 20.0)
            val elF = sqrt(1.0 + 1.0 / kotlin.math.sin(l[4]).pow(2)) / sqrt(2.0)
            val w = s.wMul.coerceIn(0.01, 1.0) * (if (s.sys == 'R') 0.25 else 1.0)
            val sig = (codeBase * cnF * elF / sqrt(w)).coerceIn(1.5, 150.0)
            val z = update(h, s.prc - (rho + x[7 + si] + corr), sig * sig, codeGate)
            total++; if (dbg) zs.add(z); if (abs(z) > codeGate) big++ else used++
            val prr = s.prr
            if (prr != null) {
                val ux = -dx / rho; val uy = -dy / rho; val uz = -dz / rho
                val pred = ux * (s.vel[0] - x[3]) + uy * (s.vel[1] - x[4]) + uz * (s.vel[2] - x[5]) + x[6] - s.clkDrift
                val hd = DoubleArray(n); hd[3] = -ux; hd[4] = -uy; hd[5] = -uz; hd[6] = 1.0
                val sd = (dopSigma * cnF.coerceAtMost(4.0) / sqrt(w)).coerceIn(0.05, 5.0)
                val zd = update(hd, prr - pred, sd * sd, dopGate); if (dbg) { dzs.add(zd) }
            }
        }
        lastUsed = used
        if (dbg && dbgN < 5) System.err.println("KF t=%.0f dt? total=%d big=%d zs=%s clk=%s drift=%.1f v=%.1f,%.1f,%.1f".format(java.util.Locale.US, time, total, big,
            zs.take(8).joinToString(",") { "%.1f".format(java.util.Locale.US, it) }, clk.keys.joinToString(""), x[6], x[3], x[4], x[5]))
        if (dbg) dbgStat()
        zs.clear(); dzs.clear()
        if (total >= 4 && big * 2 > total) {
            resets++
            if (fit == null) { t = Double.NaN; return null }
            init(fit, time); prevClk = fit.clocks; prevT = time; return state()
        }
        return state()
    }

    /** Bendras kiekvienos laikrodžių grupės kodo šuolis (mediana > 10 m – telefono laikrodžio šuolis / dreifo klaida) – į laikrodžio būseną. */
    private fun realign(tow: Double, sats: List<Sp3V5.SatEp>, fit: Sp3V5.Fit?) {
        val byGroup = HashMap<Char, ArrayList<Double>>()
        for (s in sats) {
            val si = clk[ck(s)] ?: continue
            s.rotate(x)
            val dx = x[0] - s.rp[0]; val dy = x[1] - s.rp[1]; val dz = x[2] - s.rp[2]
            val rho = sqrt(dx * dx + dy * dy + dz * dz)
            val l = Sp3Solver.look(x, s.rp, rho)
            if (l[4] < MASK) continue
            val corr = if (s.dgnss) 0.0 else Sp3Solver.saastamoinen(l[0], l[2], l[4]) +
                (if (s.ifree) 0.0 else Sp3Solver.klobuchar(l[0], l[1], l[3], l[4], tow) * (if (s.l5) DualFreq.GAMMA else 1.0))
            byGroup.getOrPut(ck(s)) { ArrayList() }.add(s.prc - (rho + x[7 + si] + corr))
        }
        for ((g, v) in byGroup) {
            if (v.size < 3) continue
            v.sort(); val med = v[v.size / 2]
            if (abs(med) > 10.0) {
                val i = clk.getValue(g); x[7 + i] += med; p[7 + i][7 + i] += med * med; realigned++
            }
        }
    }

    private fun zst(a: List<Double>): String = "n=%d |z|>6=%.0f%% rms=%.2f".format(java.util.Locale.US, a.size, 100.0 * a.count { abs(it) > 6.0 } / a.size, sqrt(a.filter { abs(it) <= 6.0 }.map { it * it }.average()))
    private fun dbgStat() {
        dzAll.addAll(dzs); czAll.addAll(zs); dbgN++
        if (dbgN % 200 == 0 && dzAll.isNotEmpty()) { System.err.println("KFSTAT dop " + zst(dzAll) + " code " + zst(czAll) + " drift=%.1f v=%.1f".format(java.util.Locale.US, x[6], sqrt(x[3]*x[3]+x[4]*x[4]+x[5]*x[5]))); dzAll.clear(); czAll.clear() }
    }

    private fun state() = doubleArrayOf(x[0], x[1], x[2], x[3], x[4], x[5])
}
