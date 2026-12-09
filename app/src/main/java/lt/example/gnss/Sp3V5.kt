package lt.example.gnss

import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * SP3 sprendinys v5 (tik testui): GPS L1 C/A + Galileo E1, atskiras imtuvo laikrodis kiekvienai konsteliacijai,
 * Hatch glodinimas su ADR arba Doppler, RAIM ir Kalmano filtras. v1–v4 nekeičiami.
 * GLONASS nenaudojamas (kitas laiko pagrindas ir FDMA dažniai), BeiDou – tik jei yra SP3 (+14 s BDT).
 * TGD (GPS L1) imamas iš navigacijos pranešimų 1 subkadro, jei jie iššifruoti.
 */
object Sp3V5 {
    const val OUT_FILE_V5 = "gnss_solver_sp3_test_v5.csv"
    private const val C = PositionSolver.C
    private const val W = Sp3Reader.WEEK
    private val MASK = Math.toRadians(10.0)
    /**
     * Žemiau 10° – tik stiprūs palydovai (≥ LOW_CN dB-Hz) ir ne žemiau LOW_EL (2026-12-09: telefone BDS12 39,5 ir GLO7 34,2 dB-Hz
     * buvo atmetami vien dėl aukščio). NUMATYTA IŠJUNGTA: replay su 35 dB-Hz – D3 paklaida p50 / p90 2,3 / 8,1 → 2,5 / 8,2 m, D1, D2, kabina,
     * GSDC be pokyčio (+0,1–1,4 palyd./epochą). Prop „low.cn“ (pvz. 35 – įjungti), „low.el“.
     */
    val LOW_CN = System.getProperty("low.cn")?.toDoubleOrNull() ?: 0.0
    private val LOW_EL = Math.toRadians(System.getProperty("low.el")?.toDoubleOrNull() ?: 3.0)
    fun elevOk(el: Double, cn0: Double) = el >= MASK || (LOW_CN > 0.0 && el >= LOW_EL && cn0 >= LOW_CN)
    const val STATE_TOW_DECODED = 8

    class M(val sys: Char, val svid: Int, val pr: Double, val cn0: Double, val state: Int, val mp: Int,
            val adr: Double?, val adrState: Int, val prr: Double?) {
        /** Antro dažnio (L5 / E5a / B2a) pseudoatstumas tą pačią epochą, jei lustas jį pateikė. */
        var pr5: Double? = null
        /** L5 / E5a / B2a signalo stiprumas (dB-Hz), jei yra. */
        var cn05 = 0.0
        /** Lusto nurodyta palydovo siuntimo laiko neapibrėžtis (ns; 1 ns ≈ 0,3 m), NaN – nėra. */
        var uncNs = Double.NaN
        /** Palydovas matomas tik L5 / E5a / B2a juostoje (L1 matavimo nėra): pr ir cn0 – L5 reikšmės, pr5 = pr. */
        var only5 = false
        /** BeiDou B1C (1575,42 MHz) pseudoatstumas tą pačią epochą, jei lustas jį pateikė (B1I – pagrindinis `pr`). */
        var prC: Double? = null
        /** B1C signalo stiprumas (dB-Hz), jei yra. */
        var cnC = 0.0
        /** BeiDou palydovas tik su B1C (be B1I): pr ir cn0 – B1C reikšmės, prC = pr. */
        var onlyC = false
        val key get() = sys.code * 1000 + svid
        val id get() = "%c%02d".format(Locale.US, sys, svid)
    }
    /** only5 – palydovai tik su L5 / E5a / B2a (be L1): atskirai, kad L1 keliai (RTK, glodinimas, DGNSS) jų nematytų. */
    /** onlyC – BeiDou palydovai tik su B1C (be B1I), atskirai dėl tos pačios priežasties. */
    class Ep(val timeMs: Long, val week: Int, val tow: Double, val meas: List<M>, val only5: List<M> = emptyList(),
             val onlyC: List<M> = emptyList()) { val t get() = week * W + tow }

    /** Antros juostos (L5 / B1C) matavimai vienai epochai: raktas sys*1000+svid; kelios kodo rūšys – imama stipresnė. */
    private class Alt {
        val pr = HashMap<Int, Double>(); val cn = HashMap<Int, Double>(); val st = HashMap<Int, Int>()
        val prr = HashMap<Int, Double?>(); val mp = HashMap<Int, Int>()
        fun put(k: Int, v: Double, c: Double, state: Int, rate: Double?, m: Int) {
            if (k in pr && c <= (cn[k] ?: 0.0)) return
            pr[k] = v; cn[k] = c; st[k] = state; prr[k] = rate; mp[k] = m
        }
        fun m(k: Int) = M((k / 1000).toChar(), k % 1000, pr[k]!!, cn[k] ?: 0.0, st[k] ?: 0, mp[k] ?: 0, null, 0, prr[k])
        fun clear() { pr.clear(); cn.clear(); st.clear(); prr.clear(); mp.clear() }
    }

    /** Pseudoatstumas iš Android laukų; reikia iššifruoto TOW. sysOffsetS – sistemos laiko poslinkis nuo GPS (BDT: −14 s). */
    fun pseudorange(tn: Long, fb: Long, bias: Double, off: Double, state: Int, svt: Long, sysOffsetS: Double): Triple<Double, Int, Double>? {
        if (state and STATE_TOW_DECODED == 0) return null
        val weekNs = 604_800_000_000_000L
        val gpsNs = tn - fb
        val week = Math.floorDiv(gpsNs, weekNs).toInt()
        val tRxNs = (gpsNs - week * weekNs).toDouble() + off - bias
        var dt = (tRxNs + sysOffsetS * 1e9 - svt) % 604_800e9
        if (dt < 0) dt += 604_800e9
        if (dt > 302_400e9) dt -= 604_800e9
        val pr = dt * 1e-9 * C
        if (pr < 1.5e7 || pr > 3.6e7) return null
        return Triple(pr, week, tRxNs * 1e-9)
    }

    /** Antro dažnio signalai (1176,45 MHz): GPS L5, Galileo E5a, BeiDou B2a. */
    private fun sys5Of(c: String, sig: String): Pair<Char, Double>? = when {
        c == "GPS" && sig == "L5" -> 'G' to 0.0
        c == "GAL" && sig == "E5a" -> 'E' to 0.0
        c == "BDS" && sig == "B2a" -> 'C' to -14.0
        else -> null
    }

    private fun sysOf(c: String, sig: String, glo: Boolean): Pair<Char, Double>? = when {
        c == "GPS" && sig == "L1" -> 'G' to 0.0
        c == "GAL" && sig == "E1" -> 'E' to 0.0
        c == "BDS" && sig == "B1I" -> 'C' to -14.0
        glo && c == "GLO" && sig == "G1" -> 'R' to 0.0
        else -> null
    }

    /** GLONASS: palydovo laikas – paros laikas GLONASS sistemoje (UTC(SU) = UTC + 3 h), būsena GLO_TOD_DECODED. */
    const val STATE_GLO_TOD_DECODED = 0x80
    private const val LEAP_S = 18.0
    fun pseudorangeGlo(tn: Long, fb: Long, bias: Double, off: Double, state: Int, svt: Long): Triple<Double, Int, Double>? {
        if (state and STATE_GLO_TOD_DECODED == 0) return null
        val weekNs = 604_800_000_000_000L; val dayNs = 86_400e9
        val gpsNs = tn - fb
        val week = Math.floorDiv(gpsNs, weekNs).toInt()
        val tRxNs = (gpsNs - week * weekNs).toDouble() + off - bias
        var tod = (tRxNs + (10_800.0 - LEAP_S) * 1e9) % dayNs; if (tod < 0) tod += dayNs
        var dt = tod - svt
        if (dt < -dayNs / 2) dt += dayNs; if (dt > dayNs / 2) dt -= dayNs
        val pr = dt * 1e-9 * C
        if (pr < 1.5e7 || pr > 3.6e7) return null
        return Triple(pr, week, tRxNs * 1e-9)
    }

    fun readRaw(raw: File, consumer: (Ep) -> Unit) {
        if (!raw.exists()) return
        raw.bufferedReader().use { br -> readRaw(br, consumer = consumer) }
    }

    /** Tas pats skaitymas iš srauto (antraštė + eilutės) – gyvam RTK. */
    fun readRaw(br: java.io.BufferedReader, glo: Boolean = false, consumer: (Ep) -> Unit) {
        run {
            val head = br.readLine()?.split(',') ?: return
            fun idx(n: String) = head.indexOf(n)
            val iMs = idx("laikas_ms"); val iC = idx("konstelacija"); val iSv = idx("svid"); val iSig = idx("signalas")
            val iTn = idx("time_nanos"); val iFb = idx("full_bias_nanos"); val iB = idx("bias_nanos"); val iOff = idx("time_offset_ns")
            val iSt = idx("state"); val iSvt = idx("recv_sv_time_ns"); val iCn = idx("cn0_dbhz")
            val iAdr = idx("adr_m"); val iAs = idx("adr_state"); val iMp = idx("multipath"); val iPrr = idx("doplerio_mps"); val iUnc = idx("recv_sv_time_unc_ns"); val iCode = idx(RawPick.CODE_COL)
            if (listOf(iMs, iC, iSv, iSig, iTn, iFb, iB, iSt, iSvt, iCn).any { it < 0 }) return
            var curTn = Long.MIN_VALUE; var curMs = 0L; var curWeek = 0; var curTow = 0.0
            val list = ArrayList<M>()
            val a5 = Alt()                                                      // L5 / E5a / B2a
            val aC = Alt()                                                      // BeiDou B1C
            val codes = ArrayList<String>()                                     // kodo tipas kiekvienam list elementui
            fun flush() {
                if (list.isNotEmpty()) {
                    list.forEach { m -> m.pr5 = a5.pr[m.key]; m.cn05 = a5.cn[m.key] ?: 0.0; m.prC = aC.pr[m.key]; m.cnC = aC.cn[m.key] ?: 0.0 }
                    // tildymas pagal juostas: palydovas, kurio L1 (B1I) lustas nematuoja, bet L5 ar B1C matuoja, – nebeprarandamas
                    val have = list.map { it.key }.toSet()
                    val oC = aC.pr.keys.filter { it !in have }.sorted().map { k ->
                        aC.m(k).also { m -> m.prC = m.pr; m.cnC = m.cn0; m.onlyC = true; m.pr5 = a5.pr[k]; m.cn05 = a5.cn[k] ?: 0.0 }
                    }
                    val haveC = oC.map { it.key }.toSet()
                    val o5 = a5.pr.keys.filter { it !in have && it !in haveC }.sorted().map { k ->
                        a5.m(k).also { m -> m.pr5 = m.pr; m.cn05 = m.cn0; m.only5 = true }
                    }
                    consumer(Ep(curMs, curWeek, curTow, ArrayList(list), o5, oC))
                }
                list.clear(); codes.clear(); a5.clear(); aC.clear()
            }
            br.forEachLine { line ->
                val p = line.split(',')
                if (p.size <= maxOf(iSvt, iSt, iTn, iCn, iSig)) return@forEachLine
                (sys5Of(p[iC], p[iSig]) ?: (if (p[iC] == "BDS" && p[iSig] == "B1C") 'c' to -14.0 else null))?.let { s5 ->
                    val tn = p[iTn].toLongOrNull() ?: return@forEachLine
                    val sv = p[iSv].toIntOrNull() ?: return@forEachLine
                    if (tn != curTn) { flush(); curTn = tn }
                    val r = pseudorange(tn, p[iFb].toLongOrNull() ?: return@forEachLine, p[iB].toDoubleOrNull() ?: 0.0,
                        if (iOff >= 0) p.getOrNull(iOff)?.toDoubleOrNull() ?: 0.0 else 0.0,
                        p[iSt].toIntOrNull() ?: return@forEachLine, p[iSvt].toLongOrNull() ?: return@forEachLine, s5.second) ?: return@forEachLine
                    // 'c' – BeiDou B1C (raktas kaip B1I: 'C'); kitaip L5 / E5a / B2a
                    val k5 = (if (s5.first == 'c') 'C' else s5.first).code * 1000 + sv
                    (if (s5.first == 'c') aC else a5).put(k5, r.first, p[iCn].toDoubleOrNull() ?: 0.0, p[iSt].toIntOrNull() ?: 0,
                        if (iPrr >= 0) p.getOrNull(iPrr)?.toDoubleOrNull() else null, if (iMp >= 0) p.getOrNull(iMp)?.toIntOrNull() ?: 0 else 0)
                    return@forEachLine
                }
                val sys = sysOf(p[iC], p[iSig], glo) ?: return@forEachLine
                val tn = p[iTn].toLongOrNull() ?: return@forEachLine
                val fb = p[iFb].toLongOrNull() ?: return@forEachLine
                val b = p[iB].toDoubleOrNull() ?: 0.0
                val off = if (iOff >= 0) p.getOrNull(iOff)?.toDoubleOrNull() ?: 0.0 else 0.0
                val st = p[iSt].toIntOrNull() ?: return@forEachLine
                val svt = p[iSvt].toLongOrNull() ?: return@forEachLine
                val sv = p[iSv].toIntOrNull() ?: return@forEachLine
                if (sys.first == 'R' && sv !in 1..24) return@forEachLine          // dažnio kanalas vietoj orbitinės vietos – nesiejama su SP3
                if (tn != curTn) { flush(); curTn = tn }
                val r = (if (sys.first == 'R') pseudorangeGlo(tn, fb, b, off, st, svt) else pseudorange(tn, fb, b, off, st, svt, sys.second)) ?: return@forEachLine
                curMs = p[iMs].toLongOrNull() ?: curMs
                curWeek = r.second; curTow = r.third - off * 1e-9
                val cn = p[iCn].toDoubleOrNull() ?: 0.0
                val code = if (iCode >= 0) p.getOrNull(iCode) ?: "" else ""
                val dup = list.indexOfFirst { it.sys == sys.first && it.svid == sv }
                if (dup >= 0 && !RawPick.better(code, cn, codes[dup], list[dup].cn0)) return@forEachLine   // GPS III: L1 C/A ir L1C – žr. RawPick
                val m = M(sys.first, sv, r.first, cn, st,
                    if (iMp >= 0) p.getOrNull(iMp)?.toIntOrNull() ?: 0 else 0,
                    if (iAdr >= 0) p.getOrNull(iAdr)?.toDoubleOrNull() else null,
                    if (iAs >= 0) p.getOrNull(iAs)?.toIntOrNull() ?: 0 else 0,
                    if (iPrr >= 0) p.getOrNull(iPrr)?.toDoubleOrNull() else null).also { x -> if (iUnc >= 0) x.uncNs = p.getOrNull(iUnc)?.toDoubleOrNull() ?: Double.NaN }
                if (dup >= 0) { list[dup] = m; codes[dup] = code } else { list.add(m); codes.add(code) }
            }
            flush()
        }
    }

    fun accept(m: M) = (if (m.sys == 'R') m.state and STATE_GLO_TOD_DECODED != 0 else m.state and STATE_TOW_DECODED != 0) && m.mp != 1 && m.cn0 >= 20.0

    /** Glodinimas: ADR (fazė), kitaip integruotas Doppler; tas pats Hatch langas ir paleidimo iš naujo taisyklės. */
    class Smoother(val doppler: Boolean, val useAdr: Boolean = true, dopWindow: Int = 100, val adrEpoch: Boolean = false) {
        val adrHatch = Sp3V4.Hatch(); val dopHatch = Sp3V4.Hatch(window = dopWindow, innov = doppler && !useAdr)
        /** Visos epochos glodinimas pagal fazę (ADR), kai ji tvarkinga (VALID, be RESET / CYCLE_SLIP) – bandymui (adrEpoch). */
        val adrHatchE = Sp3V4.Hatch(window = dopWindow, innov = true)
        var nAdrE = 0
        private val last = HashMap<Int, DoubleArray>()        // [kodas, Doppler, t] – ankstesnė epocha

        /**
         * Visa epocha iš karto (be fazės): prie integruoto Doplerio pridedamas bendras visiems palydovams kodo ir Doplerio
         * greičių skirtumas (imtuvo laikrodžio dreifas ir šuoliai – mediana). Telefonuose jis ~1 m/s ir, kaupiantis skirtingai
         * kiekvienam palydovui (jų glodinimas prasideda skirtingu metu), ilgas glodinimas padėtį ne gerino, o blogino.
         */
        /** driftCtl – atotrūkio kontrolė (Sp3V4.DRIFT_N): tik judant – važiuojant padeda (GSDC), stovint kabinoje kenkia. */
        fun applyEpoch(ms: List<M>, t: Double, driftCtl: Boolean = true): Map<Int, Double> {
            val rates = ArrayList<Double>()
            for (m in ms) {
                val p = last[m.key] ?: continue; val prr = m.prr ?: continue
                val dt = t - p[2]; if (dt in 0.5..1.5) rates.add((m.pr - p[0]) / dt - 0.5 * (prr + p[1]))
            }
            val common = if (rates.size >= 4) rates.sorted()[rates.size / 2] else 0.0
            val out = HashMap<Int, Double>()
            val integ = HashMap<Int, Double>()
            for (m in ms) {
                val prr = m.prr
                // fazė (ADR) tvarkinga – glodinama pagal ją (tikslesnė už Doplerį); šuolis / atstatymas – fazės būsena išvaloma, lieka Dopleris
                val adrOk = adrEpoch && m.adr != null && (m.adrState and Sp3V4.ADR_VALID) != 0 &&
                    (m.adrState and (Sp3V4.ADR_RESET or Sp3V4.ADR_CYCLE_SLIP)) == 0
                if (adrEpoch && !adrOk) adrHatchE.update(m.key, m.pr, null, 0, t)
                if (adrOk) {
                    nAdrE++
                    out[m.key] = adrHatchE.update(m.key, m.pr, m.adr, m.adrState, t)
                    // Doplerio integralas tęsiamas, kad fazei nutrūkus jis būtų paruoštas
                    if (doppler && prr != null) { val a = acc[m.key]
                        val v = if (a != null && t - a[2] in 0.0..1.5) a[0] + (0.5 * (prr + a[1]) + common) * (t - a[2]) else 0.0
                        acc[m.key] = doubleArrayOf(v, prr, t); dopHatch.update(m.key, m.pr, v, Sp3V4.ADR_VALID, t) }
                } else if (doppler && prr != null) {
                    val a = acc[m.key]
                    val v = if (a != null && t - a[2] in 0.0..1.5) a[0] + (0.5 * (prr + a[1]) + common) * (t - a[2]) else 0.0
                    acc[m.key] = doubleArrayOf(v, prr, t)
                    nDop++
                    out[m.key] = dopHatch.update(m.key, m.pr, v, Sp3V4.ADR_VALID, t)
                    integ[m.key] = v
                } else { nNone++; out[m.key] = m.pr }
                last[m.key] = doubleArrayOf(m.pr, prr ?: 0.0, t)
            }
            // atotrūkio kontrolė (žr. Sp3V4.DRIFT_N): palydovas, kurio glodinta reikšmė nutolo nuo kodo labiau nei kiti, – pastumiamas iki kitų
            if (doppler && driftCtl) {
                val ds = ms.mapNotNull { m -> if (m.key in integ) dopHatch.drift(m.key)?.let { m to it } else null }
                if (ds.size >= 4) {
                    val med = ds.map { it.second }.sorted()[ds.size / 2]
                    for ((m, d) in ds) if (kotlin.math.abs(d - med) > Sp3V4.DRIFT_M) dopHatch.shift(m.key, d - med, med)?.let { out[m.key] = it }
                }
            }
            return out
        }
        private val acc = HashMap<Int, DoubleArray>()        // [integralas, paskutinis prr, paskutinis t]
        var nAdr = 0; var nDop = 0; var nNone = 0

        fun apply(m: M, t: Double): Double {
            val adrOk = useAdr && m.adr != null && (m.adrState and Sp3V4.ADR_VALID) != 0 &&
                (m.adrState and (Sp3V4.ADR_RESET or Sp3V4.ADR_CYCLE_SLIP)) == 0
            if (adrOk) { nAdr++; return adrHatch.update(m.key, m.pr, m.adr, m.adrState, t) }
            if (doppler && m.prr != null) {
                val a = acc[m.key]
                val v = if (a != null && t - a[2] in 0.0..1.5) a[0] + 0.5 * (m.prr + a[1]) * (t - a[2]) else 0.0
                acc[m.key] = doubleArrayOf(v, m.prr, t)
                nDop++
                return dopHatch.update(m.key, m.pr, v, Sp3V4.ADR_VALID, t)
            }
            nNone++
            return m.pr
        }
    }

    /** Palydovo duomenys epochai: nepasukta padėtis, greitis, pataisytas pseudoatstumas, laikrodžio dreifas (m/s). */
    class SatEp(val sys: Char, val svid: Int, val pos: DoubleArray, val vel: DoubleArray, val prc: Double, val tau0: Double,
                val cn0: Double, val clkDrift: Double, val prr: Double?) {
        /** Jonosfera jau pašalinta pagal L1+L5 – Klobuchar netaikomas, savas imtuvo laikrodis (kitas dažnių poslinkis). */
        var ifree = false
        /** DGNSS: bazės pataisa jau atimta – atmosferos modeliai netaikomi, savas laikrodis (bazės laikrodis). */
        var dgnss = false
        /** Matavimas L5 / E5a / B2a dažniu (jonosfera ×γ = (f1/f5)², savas laikrodis). */
        var l5 = false
        /** BeiDou B1C matavimas (kitas signalas nei B1I – savas laikrodis, jonosfera kaip L1). */
        var b1c = false
        /** Papildomas svorio daugiklis (1 – įprastai): bandymams – lusto paklaidos įvertis, palydovo liekanų istorija. */
        var wMul = 1.0
        /** Tiesioginį signalą užstoja pastatas (BuildingShadow). */
        var shadow = false
        /** Papildoma matavimo dispersija (m²) prie modelio σ² (pvz., lusto nurodyta neapibrėžtis): svoris = w / (1 + w·extraVar / 9). */
        var extraVar = 0.0
        val rp = DoubleArray(3)
        fun rotate(rx: DoubleArray) {
            val dx = rx[0] - rp[0]; val dy = rx[1] - rp[1]; val dz = rx[2] - pos[2]
            val tg = if (rp[0] == 0.0 && rp[1] == 0.0) 0.0 else sqrt(dx * dx + dy * dy + dz * dz) / C
            val tau = if (tg in 0.05..0.13) tg else tau0
            val th = PositionSolver.OMEGA_E * tau
            rp[0] = cos(th) * pos[0] + sin(th) * pos[1]; rp[1] = -sin(th) * pos[0] + cos(th) * pos[1]; rp[2] = pos[2]
        }
    }

    /** l5 – pseudoatstumas iš L5 / E5a / B2a (ne L1): savas laikrodis, jonosfera ×γ. */
    class Ob(val sys: Char, val svid: Int, val pr: Double, val cn0: Double, val prr: Double? = null, val ifree: Boolean = false, val l5: Boolean = false,
             val dgnss: Boolean = false, val b1c: Boolean = false)

    fun prepare(t: Double, obs: List<Ob>, sp3: Sp3Reader): List<SatEp> {
        val out = ArrayList<SatEp>()
        for (o in obs) {
            val id = "%c%02d".format(Locale.US, o.sys, o.svid)
            val tSv = t - o.pr / C
            var st = Sp3Solver.satState(sp3, id, tSv) ?: continue
            val tTx = tSv - st.dts
            st = Sp3Solver.satState(sp3, id, tTx) ?: continue
            val w = Math.floorDiv(tTx.toLong(), W.toLong()).toInt(); val sow = tTx - w * W
            val a = sp3.positionXyz(id, w, sow - 0.5) ?: continue; val b = sp3.positionXyz(id, w, sow + 0.5) ?: continue
            val ca = sp3.clock(id, w, sow - 0.5); val cb = sp3.clock(id, w, sow + 0.5)
            val drift = if (ca != null && cb != null && !ca.isNaN() && !cb.isNaN()) (cb - ca) * 1e-6 * C else 0.0
            out.add(SatEp(o.sys, o.svid, st.pos, DoubleArray(3) { (b[it] - a[it]) * 1000.0 }, o.pr + C * st.dts, t - tTx, o.cn0, drift, o.prr).also { it.ifree = o.ifree; it.l5 = o.l5; it.dgnss = o.dgnss; it.b1c = o.b1c })
        }
        return out
    }

    fun weight(el: Double, cn0: Double) = sin(el).pow(2) * 10.0.pow((cn0 - 45.0) / 10.0)

    /** GLONASS svoris (FDMA: kiekvienas dažnis turi savo imtuvo poslinkį): GSDC 2023 važiavimuose geriausia /4. */
    const val GLO_W = 0.25
    /** GLONASS svoris (bandymams keičiamas; įprastai GLO_W). */
    @Volatile var gloW = GLO_W
    /** Patikimas (Huber) svėrimas: didelės liekanos mažinamos iš naujo svėrimo iteracijomis (0 – išjungta; k – riba σ vienetais). */
    @Volatile var huberK = 0.0
    private val ONE_SIDED = System.getProperty("huber.one") == "true"
    private val K_POS = System.getProperty("huber.kpos")?.toDoubleOrNull() ?: 1.0
    private val K_NEG = System.getProperty("huber.kneg")?.toDoubleOrNull() ?: 0.0     // 0 – neigiamos liekanos nemažinamos
    private val HUBER_IT = System.getProperty("huber.it")?.toIntOrNull() ?: 4

    /** res – naudotų palydovų („G05“) liekanos po sprendimo (m); palydovai, kurių nėra res, nenaudoti (žemiau 10°). */
    class Fit(val sol: PositionSolver.Solution, val clocks: Map<Char, Double>, val x: DoubleArray, val dropped: List<String>, val sats: List<SatEp>,
              val res: Map<String, Double> = emptyMap())

    /**
     * Svertiniai MKM su atmosferos pataisomis ir 10° kauke; isb – atskiras laikrodis kiekvienai konsteliacijai;
     * raim – jei didžiausia normuota liekana > 3σ ir lieka ≥ 5 palydovai, palydovas atmetamas ir sprendžiama iš naujo.
     */
    fun solve(week: Int, tow: Double, obs: List<Ob>, sp3: Sp3Reader, isb: Boolean, raim: Boolean, weighted: Boolean = true, hCon: HCon? = null): Fit? =
        solveSats(tow, prepare(week * W + tow, obs, sp3), isb, raim, weighted, hCon)

    /**
     * Žinomas elipsoidinis aukštis h0 (σ, m) kaip papildomas matavimas: vienu nežinomuoju mažiau – padėtis stabilesnė
     * prastos geometrijos vietoje ir randama jau iš 3 palydovų. x0 – pradinis spėjimas (ECEF, netoli tikrosios vietos).
     */
    class HCon(val h0: Double, val sigma: Double, val x0: DoubleArray) {
        /** Krano apribojimas: horizontalus atstumas nuo bokšto ašies (axis – ašies taškas ECEF, up – zenitas ten) = r (σ, m). */
        var axis: DoubleArray? = null; var up: DoubleArray? = null; var r = 0.0; var rSigma = 1.0
        /** Žinoma vieta (ECEF) su σ (m): dvi eilutės – rytai ir šiaurė (vienetiniai vektoriai ECEF). */
        var pos: DoubleArray? = null; var east: DoubleArray? = null; var north: DoubleArray? = null; var pSigma = 10.0
        val n get() = (if (h0.isNaN()) 0 else 1) + (if (axis != null) 1 else 0) + (if (pos != null) 2 else 0)
    }

    /** Tas pats sprendinys iš jau paruoštų palydovų (pvz. iš transliuojamų efemeridžių, kai SP3 nėra). */
    fun solveSats(tow: Double, sats0: List<SatEp>, isb: Boolean, raim: Boolean, weighted: Boolean = true, hCon: HCon? = null, huber: Double = huberK): Fit? {
        var sats = sats0
        val dropped = ArrayList<String>()
        while (true) {
            var f = lsq(sats, tow, isb, weighted, hCon) ?: return null
            // patikimas svėrimas (IRLS, Huber): normuota liekana a = √w·|v| / σ̂ (σ̂ = 1,4826·mediana, ne mažiau 1 – kaip RAIM); a > k – svoris × k/a
            if (huber > 0.0 && weighted && f.res.size >= 8) repeat(HUBER_IT) {
                val ids = sats.associateBy { "%c%02d".format(Locale.US, it.sys, it.svid) }
                val sgn = HashMap<SatEp, Double>()
                val u = f.res.mapNotNull { (id, v) -> ids[id]?.let { s -> f.wBase[s]?.let { w -> sgn[s] = v; s to sqrt(w) * abs(v) } } }
                if (u.size < 8) return@repeat
                val sig = (1.4826 * u.map { it.second }.sorted()[u.size / 2]).coerceAtLeast(1.0)
                val e = HashMap<SatEp, Double>()
                // vienpusis variantas (bandymas, prop „huber.one“): atspindys atstumą tik pailgina, todėl mažinamos tik teigiamos liekanos
                // (išmatuota ilgiau nei tikėtasi) – tai kvadratinio programavimo su riba „atspindžio klaida ≥ 0“ sprendinys
                for ((s, a0) in u) { val a = a0 / sig
                    if (ONE_SIDED) { if ((sgn[s] ?: 0.0) > 0 && a > K_POS) e[s] = K_POS / a else if ((sgn[s] ?: 0.0) <= 0 && K_NEG > 0 && a > K_NEG) e[s] = K_NEG / a }
                    else if (a > huber) e[s] = huber / a }
                if (e.isEmpty()) return@repeat
                f = lsq(sats, tow, isb, weighted, hCon, e) ?: return@repeat
            }
            if (!raim) return Fit(f.sol, f.clocks, f.x, dropped, sats, f.res)
            val (worst, nr) = f.worst
            if (worst == null || nr <= 3.0 || f.used - 1 < 5) return Fit(f.sol, f.clocks, f.x, dropped, sats, f.res)
            dropped.add("%c%02d".format(Locale.US, worst.sys, worst.svid))
            sats = sats.filter { it !== worst }
        }
    }

    private class Lsq(val sol: PositionSolver.Solution, val clocks: Map<Char, Double>, val x: DoubleArray, val worst: Pair<SatEp?, Double>, val used: Int,
                      val res: Map<String, Double>, val wBase: Map<SatEp, Double> = emptyMap())

    private fun lsq(sats: List<SatEp>, tow: Double, isb: Boolean, weighted: Boolean, hCon: HCon? = null, extra: Map<SatEp, Double>? = null): Lsq? {
        val nc = hCon?.n ?: 0
        if (sats.size + nc < 4) return null
        // L1+L5 pataisyti palydovai – atskiras laikrodis (mažoji raidė): imtuvo L1/L5 poslinkis kitoks nei vien L1
        // BeiDou B1C – savas laikrodis (B1C ir B1I imtuvo / palydovo vėlinimai skiriasi keliais metrais)
        fun ck(s: SatEp) = if (s.b1c) s.sys + 200 else if (s.dgnss) (if (s.l5) s.sys.lowercaseChar() + 100 else s.sys + 100) else if (s.ifree || s.l5) s.sys.lowercaseChar() else s.sys
        val systems = if (isb) sats.map { ck(it) }.distinct().sorted() else listOf('*')
        val np = 3 + systems.size
        val x = DoubleArray(np); x[2] = 6_378_137.0
        if (hCon != null) for (k in 0..2) x[k] = hCon.x0[k]
        // aukščio eilutė: H = vietinis zenitas, svoris (σ0/σh)², σ0 = 3 m – vienetinio svorio pseudoatstumo paklaida
        fun conRows(): List<Triple<DoubleArray, Double, Double>> {
            val c = hCon ?: return emptyList()
            val out = ArrayList<Triple<DoubleArray, Double, Double>>(4)
            if (!c.h0.isNaN()) {
                val llh = PositionSolver.ecefToLlh(x[0], x[1], x[2])
                val h = DoubleArray(np)
                h[0] = cos(llh[0]) * cos(llh[1]); h[1] = cos(llh[0]) * sin(llh[1]); h[2] = sin(llh[0])
                val s = c.sigma.coerceAtLeast(0.1)
                out.add(Triple(h, c.h0 - llh[2], 9.0 / (s * s)))
            }
            // krano eilutė: H = horizontali kryptis nuo ašies, liekana r − atstumas
            val a = c.axis; val u = c.up
            if (a != null && u != null) {
                val d = DoubleArray(3) { x[it] - a[it] }
                val du = d[0] * u[0] + d[1] * u[1] + d[2] * u[2]
                val hz = DoubleArray(3) { d[it] - du * u[it] }
                val rh = sqrt(hz[0] * hz[0] + hz[1] * hz[1] + hz[2] * hz[2])
                if (rh > 0.05) {
                    val h = DoubleArray(np); for (k in 0..2) h[k] = hz[k] / rh
                    val s = c.rSigma.coerceAtLeast(0.1)
                    out.add(Triple(h, c.r - rh, 9.0 / (s * s)))
                }
            }
            // žinomos vietos eilutės: H = rytų / šiaurės kryptis, liekana – atstumas ta kryptimi iki žinomos vietos
            val p = c.pos; val ee = c.east; val nn = c.north
            if (p != null && ee != null && nn != null) {
                val s = c.pSigma.coerceAtLeast(0.5)
                for (dir in arrayOf(ee, nn)) {
                    val h = DoubleArray(np); for (k in 0..2) h[k] = dir[k]
                    out.add(Triple(h, (p[0] - x[0]) * dir[0] + (p[1] - x[1]) * dir[1] + (p[2] - x[2]) * dir[2], 9.0 / (s * s)))
                }
            }
            return out
        }
        sats.forEach { it.rp.fill(0.0) }
        val wb = HashMap<SatEp, Double>()
        var lastStep = Double.MAX_VALUE
        for (iter in 0 until 40) {
            val near = lastStep < 1000.0
            val rows = ArrayList<Triple<SatEp, DoubleArray, Double>>(); val res = ArrayList<Double>()
            for (s in sats) {
                s.rotate(x)
                val dx = x[0] - s.rp[0]; val dy = x[1] - s.rp[1]; val dz = x[2] - s.rp[2]
                val rho = sqrt(dx * dx + dy * dy + dz * dz)
                var corr = 0.0; var w = 1.0
                if (near) {
                    val l = Sp3Solver.look(x, s.rp, rho)
                    if (!elevOk(l[4], s.cn0)) continue
                    corr = if (s.dgnss) 0.0 else Sp3Solver.saastamoinen(l[0], l[2], l[4]) + (if (s.ifree) 0.0 else Sp3Solver.klobuchar(l[0], l[1], l[3], l[4], tow) * (if (s.l5) DualFreq.GAMMA else 1.0))
                    if (weighted) {
                        w = weight(l[4], s.cn0) * (if (s.sys == 'R') gloW else 1.0) * s.wMul
                        if (s.extraVar > 0.0) w /= (1.0 + w * s.extraVar / 9.0)
                        wb[s] = w
                        extra?.get(s)?.let { w *= it }
                    }
                }
                val h = DoubleArray(np); h[0] = dx / rho; h[1] = dy / rho; h[2] = dz / rho
                val ci = if (isb) systems.indexOf(ck(s)) else 0
                h[3 + ci] = 1.0
                rows.add(Triple(s, h, w)); res.add(s.prc - (rho + x[3 + ci] + corr))
            }
            // kiekvienam laikrodžiui reikia bent vieno palydovo; nenaudojamas laikrodis neįvertinamas
            val usedSys = rows.map { ck(it.first) }.toSet()
            if (isb && systems.any { it !in usedSys }) return lsq(sats.filter { ck(it) in usedSys }, tow, isb, weighted, hCon, extra)
            if (rows.size + nc < np) return null
            val con = conRows()
            val hs = rows.map { it.second } + con.map { it.first }
            val ws = rows.map { it.third } + con.map { it.third }
            val rs = res + con.map { it.second }
            val d = solveNormal(hs, rs, ws, craneCurv(hCon, x)) ?: return null
            for (k in 0 until np) x[k] += d[k]
            val step = sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2])
            if (near && step < 1e-3) {
                var ss = 0.0
                val post = hs.indices.map { i ->
                    var r = rs[i]; for (k in 0 until np) r -= hs[i][k] * d[k]
                    ss += ws[i] * r * r; r
                }
                val nObs = hs.size
                val dof = (nObs - np).coerceAtLeast(1)
                // be pertekliaus (pvz. 3 palydovai + aukštis) liekanos ≈ 0 – tikslumas nežinomas, laikomas 10 m
                val s0 = if (hCon != null && nObs <= np) 5.0 else sqrt(ss / dof)
                // Normuota liekana: |v|·√w / (σ̂ · √r_ii), r_ii = 1 − w·hᵀ(HᵀWH)⁻¹h (perteklius);
                // σ̂ – be tikrinamo palydovo (kad klaida nepadidintų savo pačios slenksčio)
                var worst: SatEp? = null; var nrMax = 0.0
                val ninv = if (nObs >= np + 2) invertNormal(hs, ws) else null
                if (ninv != null) rows.indices.forEach { i ->
                    val h = rows[i].second; val wi = rows[i].third
                    var q = 0.0; for (a in 0 until np) for (b in 0 until np) q += h[a] * ninv[a][b] * h[b]
                    val rii = (1.0 - wi * q).coerceAtLeast(1e-6)
                    val ssi = ss - wi * post[i] * post[i] / rii
                    // apatinė riba 1 m: be triukšmo likusios liekanos ~0 ir būtų atmetami geri palydovai
                    val si = sqrt(ssi.coerceAtLeast(0.0) / (nObs - np - 1)).coerceAtLeast(1.0)
                    val nr = abs(post[i]) * sqrt(wi) / (si * sqrt(rii))
                    if (nr > nrMax) { nrMax = nr; worst = rows[i].first }
                }
                val llh = PositionSolver.ecefToLlh(x[0], x[1], x[2])
                val clocks = if (isb) systems.indices.associate { systems[it] to x[3 + it] } else mapOf('*' to x[3])
                return Lsq(PositionSolver.Solution(Math.toDegrees(llh[0]), Math.toDegrees(llh[1]), llh[2], rows.size, s0 * 2, doubleArrayOf(x[0], x[1], x[2])),
                    clocks, x.copyOf(), worst to nrMax, rows.size,
                    rows.indices.associate { "%c%02d".format(Locale.US, rows[it].first.sys, rows[it].first.svid) to post[it] }, HashMap(wb))
            }
            lastStep = step
        }
        return null
    }

    private fun invertNormal(h: List<DoubleArray>, w: List<Double>): Array<DoubleArray>? {
        val n = h[0].size
        val a = Array(n) { DoubleArray(2 * n) }
        for (i in h.indices) for (j in 0 until n) for (k in 0 until n) a[j][k] += w[i] * h[i][j] * h[i][k]
        for (j in 0 until n) a[j][n + j] = 1.0
        for (c in 0 until n) {
            var p = c
            for (k in c + 1 until n) if (abs(a[k][c]) > abs(a[p][c])) p = k
            if (abs(a[p][c]) < 1e-18) return null
            val t = a[c]; a[c] = a[p]; a[p] = t
            val d = a[c][c]; for (j in 0 until 2 * n) a[c][j] /= d
            for (k in 0 until n) if (k != c) { val f = a[k][c]; if (f != 0.0) for (j in 0 until 2 * n) a[k][j] -= f * a[c][j] }
        }
        return Array(n) { i -> DoubleArray(n) { j -> a[i][n + j] } }
    }

    /**
     * Krano apskritimo kreivumo narys (antros eilės): kai matavimai rodo toliau nuo ašies nei r, Gauss–Newton be jo konverguoja labai
     * lėtai (palei apskritimą) ir per 40 iteracijų nepasiekia 1 mm – kabinoje 2026-12-02 Vault padėtis su krano apribojimu dingdavo.
     * w·(rh − r)/rh · (P − n·nᵀ), P – horizontali projekcija, n – kryptis nuo ašies; tik kai rh > r (teigiamai apibrėžtas).
     */
    private fun craneCurv(c: HCon?, x: DoubleArray): Array<DoubleArray>? {
        val a = c?.axis ?: return null; val u = c.up ?: return null
        val d = DoubleArray(3) { x[it] - a[it] }
        val du = d[0] * u[0] + d[1] * u[1] + d[2] * u[2]
        val hz = DoubleArray(3) { d[it] - du * u[it] }
        val rh = sqrt(hz[0] * hz[0] + hz[1] * hz[1] + hz[2] * hz[2])
        if (rh < 0.05 || rh <= c.r) return null
        val s = c.rSigma.coerceAtLeast(0.1)
        val k = 9.0 / (s * s) * (rh - c.r) / rh
        return Array(3) { i -> DoubleArray(3) { j -> k * ((if (i == j) 1.0 else 0.0) - u[i] * u[j] - hz[i] * hz[j] / (rh * rh)) } }
    }

    private fun solveNormal(h: List<DoubleArray>, r: List<Double>, w: List<Double>, extra: Array<DoubleArray>? = null): DoubleArray? {
        val n = h[0].size
        val a = Array(n) { DoubleArray(n + 1) }
        for (i in h.indices) for (j in 0 until n) {
            for (k in 0 until n) a[j][k] += w[i] * h[i][j] * h[i][k]
            a[j][n] += w[i] * h[i][j] * r[i]
        }
        if (extra != null) for (j in 0..2) for (k in 0..2) a[j][k] += extra[j][k]
        for (c in 0 until n) {
            var p = c
            for (k in c + 1 until n) if (abs(a[k][c]) > abs(a[p][c])) p = k
            if (abs(a[p][c]) < 1e-18) return null
            val t = a[c]; a[c] = a[p]; a[p] = t
            for (k in 0 until n) if (k != c) { val f = a[k][c] / a[c][c]; for (j in c..n) a[k][j] -= f * a[c][j] }
        }
        return DoubleArray(n) { a[it][n] / a[it][it] }
    }

    /**
     * Kalmano filtras: būsena [x, y, z, vx, vy, vz, dreifas d, laikrodis kiekvienai konsteliacijai].
     * Matavimai – glodinti pseudoatstumai (ρ + b_s + T + I) ir Doppler (u·(v_sat − v) + d − ċ_sat).
     * Beveik nejudantis imtuvas: maža greičio proceso triukšmo spektrinė galia. Didelės inovacijos – paleidimas iš naujo.
     */
    class Kalman(val systems: List<Char>, val qVel: Double = 1e-4, val qDrift: Double = 0.01, val qClock: Double = 0.01,
                 val codeBase: Double = 7.0, val elevWeight: Boolean = false,
                 /** Kodo inovacijos riba (σ): v5 – 6, v6 – 4. */
                 val codeGate: Double = 6.0,
                 /** v6: bendras kodo laikrodžio šuolis (mediana > realignM) perkeliamas į laikrodžio būseną prieš atnaujinimą. */
                 val realignM: Double = Double.NaN) {
        val n = 7 + systems.size
        var x = DoubleArray(n); var p = Array(n) { DoubleArray(n) }
        var t = Double.NaN
        var resets = 0
        val ready get() = !t.isNaN()

        fun init(fit: Fit, time: Double) {
            x = DoubleArray(n); p = Array(n) { DoubleArray(n) }
            for (k in 0..2) { x[k] = fit.x[k]; p[k][k] = 100.0 }
            for (k in 3..5) p[k][k] = 1.0
            p[6][6] = 1e4
            val shared = fit.clocks['*']
            systems.forEachIndexed { i, s -> x[7 + i] = fit.clocks[s] ?: shared ?: fit.clocks.values.first(); p[7 + i][7 + i] = 1e4 }
            t = time
        }

        private fun predict(dt: Double) {
            val f = Array(n) { i -> DoubleArray(n).also { it[i] = 1.0 } }
            for (k in 0..2) f[k][3 + k] = dt
            for (i in systems.indices) f[7 + i][6] = dt
            val nx = DoubleArray(n) { i -> (0 until n).sumOf { f[i][it] * x[it] } }
            val fp = Array(n) { i -> DoubleArray(n) { j -> (0 until n).sumOf { f[i][it] * p[it][j] } } }
            val np2 = Array(n) { i -> DoubleArray(n) { j -> (0 until n).sumOf { fp[i][it] * f[j][it] } } }
            for (k in 3..5) np2[k][k] += qVel * dt
            for (k in 0..2) np2[k][k] += qVel * dt * dt * dt / 3
            np2[6][6] += qDrift * dt
            for (i in systems.indices) np2[7 + i][7 + i] += qClock * dt
            x = nx; p = np2
        }

        /** Skaliarinis atnaujinimas; grąžina normuotą inovaciją. */
        private fun update(h: DoubleArray, nu: Double, r: Double, gate: Double): Double {
            val ph = DoubleArray(n) { i -> (0 until n).sumOf { p[i][it] * h[it] } }
            val s = (0 until n).sumOf { h[it] * ph[it] } + r
            val z = nu / sqrt(s)
            if (abs(z) > gate) return z
            val k = DoubleArray(n) { ph[it] / s }
            for (i in 0 until n) x[i] += k[i] * nu
            for (i in 0 until n) for (j in 0 until n) p[i][j] -= k[i] * ph[j]
            return z
        }

        /** Kodo inovacijų mediana kiekvienai sistemai; jei > realignM – laikrodžio būsena pastumiama (kodo ir Doppler laikrodžio nesutapimas). */
        private fun realign(tow: Double, sats: List<SatEp>) {
            for ((si, sys) in systems.withIndex()) {
                val nu = ArrayList<Double>()
                for (s in sats) {
                    if (s.sys != sys) continue
                    s.rotate(x)
                    val dx = x[0] - s.rp[0]; val dy = x[1] - s.rp[1]; val dz = x[2] - s.rp[2]
                    val rho = sqrt(dx * dx + dy * dy + dz * dz)
                    val l = Sp3Solver.look(x, s.rp, rho)
                    if (l[4] < MASK) continue
                    val corr = Sp3Solver.saastamoinen(l[0], l[2], l[4]) + Sp3Solver.klobuchar(l[0], l[1], l[3], l[4], tow)
                    nu.add(s.prc - (rho + x[7 + si] + corr))
                }
                if (nu.size < 3) continue
                nu.sort()
                val med = nu[nu.size / 2]
                if (abs(med) > realignM) { x[7 + si] += med; realigned++ }
            }
        }
        var realigned = 0

        /** Vienos epochos žingsnis; lsqFit – tos epochos MKM sprendinys (pradžiai / paleidimui iš naujo). */
        fun step(time: Double, tow: Double, sats: List<SatEp>, lsqFit: Fit?): PositionSolver.Solution? {
            if (!ready || time - t <= 0.0 || time - t > 30.0) {
                if (lsqFit == null) return null
                init(lsqFit, time); return lsqFit.sol
            }
            predict(time - t); t = time
            if (!realignM.isNaN()) realign(tow, sats)
            var big = 0; var total = 0
            for (s in sats) {
                val si = systems.indexOf(s.sys); if (si < 0) continue
                s.rotate(x)
                val dx = x[0] - s.rp[0]; val dy = x[1] - s.rp[1]; val dz = x[2] - s.rp[2]
                val rho = sqrt(dx * dx + dy * dy + dz * dz)
                val l = Sp3Solver.look(x, s.rp, rho)
                if (l[4] < MASK) continue
                val w = if (elevWeight) weight(l[4], s.cn0) else 1.0
                val corr = Sp3Solver.saastamoinen(l[0], l[2], l[4]) + Sp3Solver.klobuchar(l[0], l[1], l[3], l[4], tow)
                val h = DoubleArray(n); h[0] = dx / rho; h[1] = dy / rho; h[2] = dz / rho; h[7 + si] = 1.0
                // Kodo σ pagal C/N0 (σ ∝ 10^(−C/N0/20)); elevWeight – papildomai σ² = a² + (b / sin el)²
                val cnF = 10.0.pow((45.0 - s.cn0) / 20.0)
                val sig = (if (!elevWeight) codeBase * cnF else codeBase * sqrt(1.0 + 1.0 / sin(l[4]).pow(2)) * cnF).coerceIn(3.0, 80.0)
                val z = update(h, s.prc - (rho + x[7 + si] + corr), sig * sig, codeGate)
                total++; if (abs(z) > codeGate) big++
                if (s.prr != null) {
                    val ux = -dx / rho; val uy = -dy / rho; val uz = -dz / rho
                    val pred = ux * (s.vel[0] - x[3]) + uy * (s.vel[1] - x[4]) + uz * (s.vel[2] - x[5]) + x[6] - s.clkDrift
                    val hd = DoubleArray(n); hd[3] = -ux; hd[4] = -uy; hd[5] = -uz; hd[6] = 1.0
                    val sd = (0.3 / sqrt(w)).coerceIn(0.1, 5.0)
                    update(hd, s.prr - pred, sd * sd, 8.0)
                }
            }
            if (total >= 4 && big * 2 > total) {                     // dauguma atmesta – paleidžiama iš naujo
                resets++
                if (lsqFit == null) { t = Double.NaN; return null }
                init(lsqFit, time); return lsqFit.sol
            }
            val llh = PositionSolver.ecefToLlh(x[0], x[1], x[2])
            return PositionSolver.Solution(Math.toDegrees(llh[0]), Math.toDegrees(llh[1]), llh[2], total, 0.0, doubleArrayOf(x[0], x[1], x[2]))
        }
    }

    class Run(val name: String, val sols: List<Pair<Long, PositionSolver.Solution>>, val note: String = "")

    /** Vienas žingsnis per įrašą. */
    fun run(raw: File, sp3: Sp3Reader, name: String, isb: Boolean, doppler: Boolean, raim: Boolean, kalman: Boolean, out: File? = null,
            usage: HashMap<Char, Int>? = null, clockSum: HashMap<Char, ArrayList<Double>>? = null, sm: Smoother? = null,
            drops: HashMap<String, Int>? = null, tgd: Map<Int, Double> = emptyMap()): Run {
        val sols = ArrayList<Pair<Long, PositionSolver.Solution>>()
        val smoother = sm ?: Smoother(doppler)
        var kf: Kalman? = null
        val w = out?.bufferedWriter()
        try {
            w?.write(PositionSolver.SOLVER_HEADER)
            readRaw(raw) { ep ->
                val t = ep.t
                val obs = ep.meas.filter { accept(it) }.map { m ->
                    // L1 vartotojui palydovo laikrodis = SP3 (L1/L2 kombinacija) − TGD: P − c·TGD = ρ + c·dtr − c·dts
                    // Galileo E1: BGD(E1,E5b) tuo pačiu ženklu (raktas 1000 + svid)
                    val tg = when (m.sys) { 'G' -> tgd[m.svid] ?: 0.0; 'E' -> tgd[1000 + m.svid] ?: 0.0; else -> 0.0 }
                    Ob(m.sys, m.svid, smoother.apply(m, t) - C * tg, m.cn0, m.prr)
                }.filter { isb || it.sys == 'G' }
                if (!Sp3Solver.inRange(sp3, t)) return@readRaw
                val fit = solve(ep.week, ep.tow, obs, sp3, isb, raim)
                fit?.dropped?.forEach { d -> drops?.let { it[d] = (it[d] ?: 0) + 1 } }
                val sol = if (!kalman) fit?.sol else {
                    if (kf == null) kf = Kalman(listOf('C', 'E', 'G'))   // nenaudojamas laikrodis tiesiog neatnaujinamas
                    val sats = prepare(t, obs.filter { o -> fit == null || fit.dropped.none { it == "%c%02d".format(Locale.US, o.sys, o.svid) } }, sp3)
                    kf!!.step(t, ep.tow, sats, fit)
                } ?: return@readRaw
                fit?.let { f ->
                    usage?.let { u -> f.sats.forEach { s -> u[s.sys] = (u[s.sys] ?: 0) + 1 } }
                    clockSum?.let { cs -> f.clocks.forEach { (k, v) -> cs.getOrPut(k) { ArrayList() }.add(v) } }
                }
                sols.add(ep.timeMs to sol)
                w?.write(String.format(Locale.US, "%d,%.8f,%.8f,%.2f,%d,%.2f\n", ep.timeMs, sol.lat, sol.lon, sol.h, sol.sats, sol.hacc))
            }
        } finally { w?.close() }
        return Run(name, sols)
    }

    private fun line(r: Run, ref: Pair<Double, Double>?, fixH: Double?): String {
        if (r.sols.isEmpty()) return "${r.name}: nėra sprendinių${r.note}"
        val sb = StringBuilder("${r.name}: ")
        if (ref != null) {
            val o = Sp3Solver.offsets(r.sols, ref)!!
            val mPerDeg = Math.toRadians(1.0) * 6_371_000.0; val cl = cos(Math.toRadians(ref.first))
            val d = r.sols.map { val e = (it.second.lon - ref.second) * mPerDeg * cl; val n = (it.second.lat - ref.first) * mPerDeg; sqrt(e * e + n * n) }.sorted()
            sb.append("vid. rytai %+.2f m, vid. šiaurė %+.2f m, atstumo mediana %.2f m, 90 %% %.2f m, sklaida %.2f m".format(Locale.US,
                o[0], o[1], o[2], PositionSolver.percentile(d, 0.9), o[3]))
        } else sb.append("atstumų nėra (nėra atskaitos taško)")
        val h = PositionSolver.percentile(r.sols.map { it.second.h }.sorted(), 0.5)
        sb.append("; aukščio skirtumas nuo fikso ").append(fixH?.let { "%+.2f m".format(Locale.US, h - it) } ?: "nėra")
        sb.append("; palydovų mediana %.0f; sprendinių %d".format(Locale.US, PositionSolver.percentile(r.sols.map { it.second.sats.toDouble() }.sorted(), 0.5), r.sols.size))
        return sb.append(r.note).toString()
    }

    /** „SP3 TESTAS v5“: v4 → +ISB → +TGD → +Doppler → +RAIM → +Kalman; paskutinis – gnss_solver_sp3_test_v5.csv. */
    fun v5Block(raw: File, sp3: Sp3Reader, outV5: File, ref: Pair<Double, Double>?, fixH: Double?,
                tgd: Map<Int, Double> = emptyMap()): String = buildString {
        appendLine()
        appendLine("--- SP3 TESTAS v5 ---")
        val v4 = Sp3V4.run(raw, sp3, "v4 bazė", Sp3V4.Opts(true, true, true, true), true, true)
        val usage = HashMap<Char, Int>(); val clocks = HashMap<Char, ArrayList<Double>>()
        val isbRun = run(raw, sp3, "+ atskiri laikrodžiai (ISB)", true, false, false, false, usage = usage, clockSum = clocks)
        val tgdRun = if (tgd.isEmpty()) null else run(raw, sp3, "+ TGD/BGD (iš navigacijos pranešimų)", true, false, false, false, tgd = tgd)
        val dSm = Smoother(true)
        val dop = run(raw, sp3, "+ Doppler glodinimas", true, true, false, false, sm = dSm, tgd = tgd)
        val drops = HashMap<String, Int>()
        val raimRun = run(raw, sp3, "+ RAIM", true, true, true, false, drops = drops, tgd = tgd)
        val kal = run(raw, sp3, "+ Kalmano filtras", true, true, true, true, outV5, tgd = tgd)
        val names = mapOf('G' to "GPS", 'E' to "Galileo", 'C' to "BeiDou")
        appendLine("Konsteliacijos (palydovų-epochų sprendiniuose): " +
            (if (usage.isEmpty()) "nėra" else usage.entries.sortedBy { it.key }.joinToString(", ") { "${names[it.key] ?: it.key} ${it.value}" }) +
            "; GLONASS nenaudojamas (kitas laiko pagrindas, FDMA)")
        appendLine("Imtuvo laikrodžio poslinkiai (mediana, m): " + clocks.entries.sortedBy { it.key }.joinToString(", ") {
            "${names[it.key] ?: it.key} %.1f".format(Locale.US, PositionSolver.percentile(it.value.sorted(), 0.5)) } +
            (clocks['G']?.let { g -> clocks['E']?.let { e ->
                val isb = g.indices.filter { it < e.size }.map { e[it] - g[it] }.sorted()
                if (isb.isEmpty()) "" else "; Galileo−GPS (ISB) mediana %.2f m".format(Locale.US, PositionSolver.percentile(isb, 0.5)) } } ?: ""))
        appendLine(line(v4.let { Run(it.name, it.sols) }, ref, fixH))
        appendLine(line(isbRun, ref, fixH))
        if (tgdRun == null) appendLine("+ TGD: nepritaikyta – navigacijos pranešimuose neiššifruota nė vienos GPS efemeridės; eilutė lygi ankstesnei")
        else {
            appendLine(line(tgdRun, ref, fixH))
            appendLine("  TGD/BGD (ns): " + tgd.entries.sortedBy { it.key }.joinToString(", ") {
                if (it.key >= 1000) "E%02d %+.2f".format(Locale.US, it.key - 1000, it.value * 1e9) else "G%02d %+.1f".format(Locale.US, it.key, it.value * 1e9) })
        }
        appendLine(line(dop, ref, fixH))
        appendLine(line(raimRun, ref, fixH))
        appendLine(line(kal, ref, fixH))
        appendLine("Glodinimas (palydovų-epochų): ADR ${dSm.nAdr}, Doppler ${dSm.nDop}, be glodinimo ${dSm.nNone}")
        appendLine("RAIM atmetimai pagal palydovą: " + if (drops.isEmpty()) "nėra" else drops.entries.sortedByDescending { it.value }.joinToString(", ") { "${it.key} ${it.value}" })
        appendLine("Failas $OUT_FILE_V5")
    }
}
