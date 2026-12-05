package lt.example.gnss

import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Vieno dažnio RTK (plaukiojantis sprendinys) po įrašo: prietaiso (gnss_raw.csv) ir bazės (NTRIP MSM, gnss_rtcm.csv)
 * GPS L1 ir Galileo E1 kodo bei nešlio fazės dvigubi skirtumai, Kalmano filtras: padėtis + kiekvieno palydovo
 * vieno skirtumo fazės dviprasmybė (m). Palydovų padėtys – SP3. Fazės šuoliai: Android ADR būsena, bazės užrakto laikas,
 * tarpas > 2 s, inovacija > 5σ. Sveikųjų dviprasmybių sprendimas nedaromas (tik plaukiojantis sprendinys).
 */
object Rtk {
    /** BeiDou palydovai paskutinėje RTK epochoje (dvigubų skirtumų) ir epochų skaičius – ataskaitai. */
    @Volatile var bdsUsedNow: Set<String> = emptySet()
    @Volatile var bdsEpochs = 0
    @Volatile var allEpochs = 0
    const val OUT_FILE = "gnss_solver_rtk.csv"
    private const val C = PositionSolver.C
    private const val W = Sp3Reader.WEEK
    private const val ADR_VALID = 1
    private const val ADR_RESET = 2
    private const val ADR_SLIP = 4
    /** GPS L1 / Galileo E1 bangos ilgis, m. */
    const val LAMBDA_L1 = PositionSolver.C / 1575.42e6
    const val RATIO = 3.0
    /** Jau išlaikytam FIX su tais pačiais sveikaisiais – žemesnė riba. */
    const val HOLD_RATIO = 1.8
    /** Sveikųjų kandidatas tampa FIX tik po tiek epochų iš eilės su tais pačiais sveikaisiais ir ratio ≥ RATIO. */
    const val CONFIRM = 5
    /** Mažiausiai dvigubų skirtumų (porų) sveikųjų sprendimui: ≥ 5 – bent 6 palydovai su faze. */
    const val MIN_ND = 5
    /** Kodo inovacijų lygis (m), virš kurio FIX neleidžiamas (žr. Engine.fixGuard). */
    const val FIX_CODE_MAX = 10.0

    /** Bazės liekanos (m): kodas ir fazė be geometrijos ir palydovo laikrodžio; lock – užrakto indikatorius. */
    /** rc5 – L5 / E5a kodo liekana (DGNSS antru dažniu), NaN – nėra. */
    class BObs(val rc: Double, val rp: Double, val lock: Int, val half: Int = 0, val rc5: Double = Double.NaN)
    /** bp – bazės padėtis, kuriai skaičiuotos liekanos (VRS gali persikelti sesijos metu). */
    class BEp(val t: Double, val obs: Map<String, BObs>, val bp: DoubleArray? = null)

    private fun pick(sys: Char, sig: String): Int = when (sys) {
        'G' -> if (sig == "1C") 0 else -1
        'E' -> when (sig) { "1C" -> 0; "1X" -> 1; "1B" -> 2; else -> -1 }
        'R' -> if (sig == "1C") 0 else -1
        'C' -> if (sig == "2I") 0 else -1
        else -> -1
    }

    fun readBase(rtcm: File, sp3: Sp3Reader, refT: Double): Pair<DoubleArray?, List<BEp>> {
        if (!rtcm.exists()) return null to emptyList()
        var pos: DoubleArray? = null
        val byEpoch = java.util.TreeMap<Double, HashMap<String, Pair<Int, Rtcm3.Obs>>>()
        val bpOf = HashMap<Double, DoubleArray>()
        val refW = Math.floorDiv(refT.toLong(), W.toLong())
        // viena bazinė stotis (kaip gyvai): kitos stoties žinutės praleidžiamos, pereinama, kai senoji nutyla > 5 s
        var sta = -1; var staMs = 0L
        rtcm.bufferedReader().use { br ->
            br.readLine()
            br.forEachLine { l ->
                val p = l.split(','); if (p.size < 3) return@forEachLine
                val type = p[1].toIntOrNull() ?: return@forEachLine
                val sys = Rtcm3.sysOf(type)
                if (type != 1005 && type != 1006 && sys != 'G' && sys != 'E') return@forEachLine
                val b = try { Rtcm3.unhex(p[2].trim()) } catch (_: Exception) { return@forEachLine }
                val id = try { Rtcm3.staId(b) } catch (_: Exception) { -1 }; val ms = p[0].toLongOrNull() ?: 0L
                if (sta < 0 || id == sta || ms - staMs > 5_000L) { sta = id; staMs = ms } else return@forEachLine
                if (type == 1005 || type == 1006) { Rtcm3.station(b)?.let { pos = it }; return@forEachLine }
                val m = try { Rtcm3.msm(b) } catch (_: Exception) { null } ?: return@forEachLine
                var t = refW * W + m.tow
                if (t - refT > W / 2) t -= W; if (refT - t > W / 2) t += W
                val key = Math.round(t * 1000) / 1000.0
                pos?.let { bpOf.putIfAbsent(key, it) }
                pickObs(m, byEpoch.getOrPut(key) { HashMap() })
            }
        }
        val bp = pos ?: return null to emptyList()
        val eps = ArrayList<BEp>()
        for ((t, map) in byEpoch) {
            if (!Sp3Solver.inRange(sp3, t)) continue
            baseEpoch(t, map.values.map { it.second }, bpOf[t] ?: bp) { tt, ob -> Sp3V5.prepare(tt, ob, sp3) }?.let { eps.add(it) }
        }
        return bp to eps
    }

    /** Viena bazės epocha: liekanos be geometrijos ir palydovo laikrodžio (prepare – SP3 arba transliuojamos efemeridės). */
    fun baseEpoch(t: Double, obs0: Collection<Rtcm3.Obs>, bp: DoubleArray, prepare: (Double, List<Sp3V5.Ob>) -> List<Sp3V5.SatEp>): BEp? {
        val obs = obs0.filter { pick5(it.sys, it.sig) < 0 }
        val by5 = obs0.filter { pick5(it.sys, it.sig) >= 0 }.associateBy { "%c%02d".format(Locale.US, it.sys, it.prn) }
        val byId = obs.associateBy { "%c%02d".format(Locale.US, it.sys, it.prn) }
        val sats = prepare(t, obs.map { Sp3V5.Ob(it.sys, it.prn, it.pr, it.cn0) })
        val out = HashMap<String, BObs>()
        for (s in sats) {
            val id = "%c%02d".format(Locale.US, s.sys, s.svid)
            val o = byId[id] ?: continue
            s.rp.fill(0.0); s.rotate(bp); s.rotate(bp)
            val rho = dist(bp, s.rp)
            val cdts = s.prc - o.pr
            out[id] = BObs(s.prc - rho, if (o.phase.isNaN()) Double.NaN else o.phase + cdts - rho, o.lock, o.half,
                by5[id]?.let { o5 -> if (o5.pr.isNaN() || o5.pr <= 0.0) Double.NaN else o5.pr + cdts - rho } ?: Double.NaN)
        }
        return if (out.isEmpty()) null else BEp(t, out, bp.copyOf())
    }

    /** Bazės matavimų pasirinkimas (GPS 1C, Galileo 1C/1X/1B) iš vienos MSM žinutės. */
    fun pickObs(m: Rtcm3.Msm, into: HashMap<String, Pair<Int, Rtcm3.Obs>>) {
        for (o in m.obs) {
            val id = "%c%02d".format(Locale.US, o.sys, o.prn)
            val r5 = pick5(o.sys, o.sig)
            if (r5 >= 0) { val k5 = "$id#5"; val c5 = into[k5]; if (c5 == null || r5 < c5.first) into[k5] = r5 to o; continue }
            val r = pick(o.sys, o.sig); if (r < 0) continue
            val cur = into[id]; if (cur == null || r < cur.first) into[id] = r to o
        }
    }

    /** Bazės L5 / E5a signalų pirmenybė (DGNSS telefonams su L5). */
    private fun pick5(sys: Char, sig: String): Int = when (sys) {
        'G', 'E' -> when (sig) { "5X" -> 0; "5Q" -> 1; "5I" -> 2; else -> -1 }
        else -> -1
    }

    private fun dist(a: DoubleArray, b: DoubleArray): Double { val x = a[0] - b[0]; val y = a[1] - b[1]; val z = a[2] - b[2]; return sqrt(x * x + y * y + z * z) }

    // ---------------- Kalmano filtras ----------------
    /** noInt – dviprasmybės, pernešusios fazės tiltą (šuolio dydis įvertintas centimetrų tikslumu): float tęsiamas, sveikųjų nebandoma, kol lankas nepradėtas iš naujo. */
    private class Filter(var x: DoubleArray, var p: Array<DoubleArray>, val idx: HashMap<String, Int>, val noInt: HashSet<String> = HashSet())

    private fun mul(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val n = a.size; val m = b[0].size; val k = b.size
        return Array(n) { i -> DoubleArray(m) { j -> var s = 0.0; for (q in 0 until k) s += a[i][q] * b[q][j]; s } }
    }
    private fun tr(a: Array<DoubleArray>) = Array(a[0].size) { j -> DoubleArray(a.size) { i -> a[i][j] } }
    private fun inv(a0: Array<DoubleArray>): Array<DoubleArray>? {
        val n = a0.size; val a = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) a0[i][j] else if (j - n == i) 1.0 else 0.0 } }
        for (c in 0 until n) {
            val piv = (c until n).maxByOrNull { abs(a[it][c]) }!!
            if (abs(a[piv][c]) < 1e-15) return null
            val t = a[c]; a[c] = a[piv]; a[piv] = t
            val d = a[c][c]; for (j in 0 until 2 * n) a[c][j] /= d
            for (r in 0 until n) if (r != c) { val f = a[r][c]; if (f != 0.0) for (j in 0 until 2 * n) a[r][j] -= f * a[c][j] }
        }
        return Array(n) { i -> DoubleArray(n) { j -> a[i][j + n] } }
    }

    private fun addAmb(f: Filter, id: String, value: Double, sigma: Double) {
        f.noInt.remove(id)
        val n = f.x.size
        f.idx[id] = n
        f.x = f.x.copyOf(n + 1).also { it[n] = value }
        f.p = Array(n + 1) { i -> DoubleArray(n + 1) { j -> if (i < n && j < n) f.p[i][j] else if (i == n && j == n) sigma * sigma else 0.0 } }
    }
    private fun resetAmb(f: Filter, id: String, value: Double, sigma: Double) {
        val k = f.idx[id] ?: return addAmb(f, id, value, sigma)
        f.noInt.remove(id)
        f.x[k] = value
        for (i in f.p.indices) { f.p[i][k] = 0.0; f.p[k][i] = 0.0 }
        f.p[k][k] = sigma * sigma
    }

    class Run(val name: String, val sols: ArrayList<Pair<Long, PositionSolver.Solution>> = ArrayList(),
              var resets: Int = 0, var phaseObs: Int = 0, var codeRej: Int = 0, var convergedS: Double = Double.NaN, val sigH: ArrayList<Double> = ArrayList(),
              var fixEpochs: Int = 0, var firstFixS: Double = Double.NaN, val ratios: ArrayList<Double> = ArrayList(),
              val fixed: ArrayList<Boolean> = ArrayList())

    /** qPos – padėties proceso triukšmas (m²/s): statinis ~1e-4, kinematinis ~1. */
    /** Vieno epochos RTK žingsnis (po įrašo ir gyvai): e0, e1 – bazės epochos aplink prietaiso laiką. */
    class Engine(var qPos: Double, val run: Run) {
        private var f: Filter? = null
        private var lastT = Double.NaN; private var t0 = Double.NaN
        private val lastAdr = HashMap<String, DoubleArray>()          // id -> [ADR, Doppler, t]
        /** Paskutinio filtro paleidimo iš naujo laikas (nuklydus) – 10 s po jo sveikųjų nebandoma. */
        private var resetAtT = Double.NaN
        var lastSigH = Double.NaN
            private set
        /** Formali σh (iš filtro kovariacijos) – palyginimui su sąžinga lastSigH. */
        var lastSigHFormal = Double.NaN
            private set
        /** Kabinos kaukė: true – palydovą (azimutas, aukštis °) šioje epochoje nenaudoti. */
        var mask: ((Double, Double) -> Boolean)? = null
        /** Paskutinės epochos palydovai: id -> [azimutas °, aukštis °, C/N0, kodo DD liekana m (NaN), fazės šuolis 0/1, kaukė 0/1]. */
        @Volatile var lastObs: Map<String, DoubleArray> = emptyMap()
            private set
        /** Palydovai, kurių fazė naudota paskutinėje epochoje („G05“, „E11“…), įskaitant atskaitos palydovus. */
        @Volatile var lastPhaseIds: Set<String> = emptySet()
            private set
        var dopplerSlips = 0
            private set
        var masked = 0
            private set
        /** Krano apskritimo apribojimas (Crane) – gyvai ir po įrašo. */
        var useCrane = true
        /** Žinomo aukščio apribojimas (KnownHeight). */
        var useKnownH = true
        /** Sveikųjų dviprasmybių sprendimas (LAMBDA). */
        var ambRes = true
        /**
         * FIX tik ten, kur atspindžių mažai: kai kodo inovacijų lygis > [FIX_CODE_MAX] (kabinoje 15–27 m, atvirame danguje – keli m),
         * sveikųjų nebandoma, rodomas tik float. Patikra 2026-12-04: tas pats kabinos įrašas su skirtingomis orbitomis (ultra / BRDC / rapid)
         * davė FIX vietas, nutolusias 1,2–1,6 m viena nuo kitos (bazė 0 km – orbitų paklaidos turėtų išsiprastinti), t. y. FIX nepatikimas.
         */
        var fixGuard = true
        var lastFix = false
            private set
        var lastRatio = 0.0
            private set
        var lastNFix = 0
            private set
        private var fixRun = 0
        /** Paskutiniai priimti sveikieji (porai [ki, kr]) – FIX tęstinumui. */
        private val heldInts = HashMap<Pair<Int, Int>, Double>()
        /** Dar nepatvirtintas sveikųjų kandidatas ir kiek epochų iš eilės jis kartojasi. */
        private val candInts = HashMap<Pair<Int, Int>, Double>()
        var candRun = 0
            private set
        /** Kodėl šioje epochoje nėra FIX (būsenos eilutei). */
        @Volatile var fixNote = ""
            private set
        /**
         * Poslinkis tarp epochų iš fazės (TDCP, gyvai): (t1, t2) → (ECEF poslinkis m, dispersija m²) arba null. Jei yra – prognozė
         * pastumia padėtį tiksliai juo vietoj proceso triukšmo: kranui sukantis ar einant slankusis sprendinys neprarandamas.
         */
        var dispFor: ((Double, Double) -> Pair<DoubleArray, Double>?)? = null
        var tdcpPredicts = 0
            private set
        /** TDCP fazės šuolių patikrai: ankstesnės epochos fazės stebėjimai (ADR su pataisa), jų laikas ir sukaupta ADR pataisa (n·λ) palydovui. */
        private var tdPrev: Map<Int, Tdcp.Ob> = emptyMap()
        private var tdPrevT = Double.NaN
        private val adrCorr = HashMap<String, Double>()
        /** Lusto pažymėti šuoliai: netikri (fazė nenutrūko), pataisyti (n ciklų), tikri; nepažymėti, bet rasti TDCP. */
        var slipFalse = 0
            private set
        var slipRepaired = 0
            private set
        var slipReal = 0
            private set
        var slipMissed = 0
            private set
        /** Fazės šuolių patikra pagal TDCP (išjungus – kaip anksčiau: kiekviena lusto žymė – nauja dviprasmybė). */
        var slipCheck = true
        /**
         * Fazės tiltas: lusto RESET / tikras (ne sveikų ciklų) šuolis – jo dydis įvertinamas iš kitų palydovų TDCP (poslinkis ir laikrodis,
         * ~2–3 cm) ir pridedamas prie fazės pataisos, o dviprasmybė tęsiama (dispersija padidinama), ne pradedama iš kodo (σ 30 m).
         * Kabinoje 2026-12-03 per 13 min. ~420 dviprasmybių pradėta iš naujo dėl lusto žymių ir ~170 dėl TDCP „tikrų“ šuolių – float neišsilaikydavo.
         */
        var bridge = true
        var bridges = 0
            private set
        /**
         * Tiltas per tarpą: šis lustas (MT6686) kelioms sekundėms žymi ADR kaip negaliojantį, o grįžus – RESET, nors fazė per tą laiką
         * nenutrūksta (ADR toliau auga pagal Doppler). TDCP grandinė – kitų palydovų poslinkių ir laikrodžio pokyčių suma – leidžia
         * nuspėti grįžusio palydovo fazės pokytį per tarpą: sutampa – fazė tęsiama (sveikųjų savybė išlieka), sveikas ciklų skaičius – pataisoma,
         * kitaip – pertiltinama (kaip tiltas tarp gretimų epochų).
         */
        var gapBridges = 0
            private set
        private var chainId = 0
        private var chainX: DoubleArray? = null
        private var chainC = 0.0
        private var chainV = 0.0
        private var chainT = Double.NaN
        private class GapMem(val chain: Int, val adr: Double, val x: DoubleArray, val c: Double, val v: Double, val sat: DoubleArray, val clkDrift: Double, val t: Double)
        private val gapMem = HashMap<String, GapMem>()
        /**
         * Viso filtro paleidimai iš naujo. Anksčiau – kai kodo inovacijų mediana > 30 m; kabinoje (atspindžiai) ji tokia būna pusę laiko,
         * todėl filtras pasileisdavo kas ~30 s ir RTK FLOAT šokinėjo ~15 m (11 įrašų: šuolių > 2 m dažniausiai 50–180 per sesiją). Dabar riba santykinė
         * (3 × įprasto lygio, ne mažiau 30 m) ir tik 10 epochų iš eilės – tikras nuklydimas.
         */
        var fullResets = 0
            private set
        private var codeLevel = Double.NaN
        /** Kodo inovacijų lygis (slankioji mediana, m): kabinoje ~30 m, atviroje vietoje – keli metrai. */
        val codeLevelM get() = codeLevel
        private var bigRun = 0
        /** Bazės (VRS) persikėlimai – po jų visos dviprasmybės iš naujo. */
        var baseMoves = 0
            private set
        private var lastBp: DoubleArray? = null
        /** Išorinė patikra (gyvai – programos padėtis be bazės): grąžina priežastį, jei FIX su ja nesutampa. */
        var extCheck: ((DoubleArray) -> String?)? = null
        /** Nepertraukto fazės matavimo atkarpų ilgiai (epochomis) – rodo, ar RTK apskritai įmanomas. */
        private val segs = ArrayDeque<Int>()
        fun phaseSegMedian(): Double = synchronized(segs) { if (segs.size < 10) Double.NaN else segs.sorted()[segs.size / 2].toDouble() }
        /**
         * Kokia fazės matavimų dalis yra ilgose (≥ 30 s) nenutrūkusiose atkarpose – įskaitant dar tebesitęsiančias.
         * Mediana klaidina: kabinoje daug trumpai mirksinčių palydovų, nors dalis fazę laiko minutėmis (2026-11-18 kabinoje 56 %).
         */
        fun phaseLongShare(): Double = synchronized(segs) {
            // lockN keičia RTK gija – kopija gali nepavykti (tada tik užbaigtos atkarpos)
            val cur = try { ArrayList(lockN.values) } catch (_: Exception) { emptyList<Int>() }
            val all = segs.toList() + cur
            val tot = all.sum(); if (tot < 60) Double.NaN else all.filter { it >= 30 }.sum().toDouble() / tot
        }
        private val lockN = HashMap<String, Int>()
        var lastPhase = 0
            private set

        /**
         * Sveikųjų sprendinio patikra prieš priimant FIX: (1) suderinamas su slankiuoju sprendiniu (Mahalanobio atstumas, 3 laisvės laipsniai, 99,9 %);
         * (2) sutampa su žinomu aukščiu ir krano apribojimais, jei jie įvesti; (3) išorinė patikra (programos padėtis be bazės).
         * Grąžina priežastį arba null.
         */
        private fun fixCheck(xFix: DoubleArray, ff: Filter): String? {
            val d = DoubleArray(3) { xFix[it] - ff.x[it] }
            val p3 = Array(3) { i -> DoubleArray(3) { k -> ff.p[i][k] } }
            inv(p3)?.let { pi ->
                val m2 = (0..2).sumOf { i -> (0..2).sumOf { k -> d[i] * pi[i][k] * d[k] } }
                if (m2 > 16.27) return "nesutampa su slankiuoju sprendiniu"
            }
            val llh = PositionSolver.ecefToLlh(xFix[0], xFix[1], xFix[2])
            if (useKnownH && KnownHeight.active) KnownHeight.h0(Math.toDegrees(llh[0]), Math.toDegrees(llh[1]))?.let { h0 ->
                val dh = llh[2] - h0
                if (abs(dh) > maxOf(3.0, 4 * KnownHeight.sigma())) return "aukštis %+.1f m nuo žinomo".format(Locale.US, dh)
            }
            if (useCrane) for ((_, v, sg) in Crane.pseudo(xFix)) if (abs(v) > maxOf(2.0, 5 * sg)) return "nesutampa su krano apribojimu (%.1f m)".format(Locale.US, v)
            return extCheck?.invoke(xFix)
        }

        fun step(ep: Sp3V5.Ep, e0: BEp, e1: BEp, bp: DoubleArray, prepare: (Double, List<Sp3V5.Ob>) -> List<Sp3V5.SatEp>): PositionSolver.Solution? {
        val t = ep.t
        val a = (t - e0.t) / (e1.t - e0.t)
        val acc = ep.meas.filter { Sp3V5.accept(it) && (it.sys == 'G' || it.sys == 'E' || it.sys == 'R' || it.sys == 'C') }
        val sats = prepare(t, acc.map { Sp3V5.Ob(it.sys, it.svid, it.pr, it.cn0) })
        val byId = acc.associateBy { it.id }
        // ---- TDCP: poslinkis nuo ankstesnės epochos ir lusto pažymėtų fazės šuolių patikra (kitais palydovais) ----
        val xr = f?.let { doubleArrayOf(it.x[0], it.x[1], it.x[2]) } ?: bp
        val tdNow = HashMap<Int, Tdcp.Ob>(); val flagged = HashSet<Int>(); val keyId = HashMap<Int, String>()
        for (s in sats) {
            if (s.sys == 'R') continue                                   // GLONASS – skirtingi dažniai
            val id = "%c%02d".format(Locale.US, s.sys, s.svid)
            val m = byId[id] ?: continue; val adr = m.adr ?: continue
            if ((m.adrState and ADR_VALID) == 0 || (!bridge && (m.adrState and ADR_RESET) != 0)) continue
            val key = s.sys.code * 1000 + s.svid
            s.rp.fill(0.0); s.rotate(xr); s.rotate(xr)
            tdNow[key] = Tdcp.Ob(key, adr - (adrCorr[id] ?: 0.0), s.rp.copyOf(), s.clkDrift, (s.cn0 / 45.0).let { it * it })
            keyId[key] = id
            if ((m.adrState and (ADR_SLIP or ADR_RESET)) != 0) flagged.add(key)
        }
        val tdFrom = tdPrevT
        val chk = if (tdPrev.isNotEmpty() && t - tdFrom in 0.2..2.5)
            try { Tdcp.check(tdPrev, tdNow.values.toList(), xr, t - tdFrom, flagged, LAMBDA_L1) } catch (_: Exception) { null } else null
        val okIds = HashSet<String>(); val badIds = HashSet<String>()
        if (chk != null && slipCheck) {
            for ((key, j) in chk.jump) {
                val id = keyId[key] ?: continue
                if (j != 0.0 && id[0] == 'C') { badIds.add(id); continue }     // BeiDou – kitas bangos ilgis, netaisoma
                okIds.add(id)
                if (j != 0.0) {
                    // šuolis n ciklų: pataisa pridedama, kad dviprasmybė liktų ta pati
                    adrCorr[id] = (adrCorr[id] ?: 0.0) + j
                    tdNow[key]?.let { o -> tdNow[key] = Tdcp.Ob(key, o.adr - j, o.sat, o.clkDrift, o.w) }
                    slipRepaired++
                } else if (key in flagged) slipFalse++
            }
            for (key in chk.bad) { val id = keyId[key] ?: continue; badIds.add(id); if (key in flagged) slipReal++ else slipMissed++ }
        }
        val bridged = HashMap<String, Double>()                       // id -> pridėta dviprasmybės dispersija (m²)
        if (bridge && chk != null && slipCheck && chk.rms <= 0.03 && chk.disp.n >= 5) for (key in chk.bad) {
            val id = keyId[key] ?: continue
            if (id[0] == 'C') continue                                    // BeiDou RTK be bazės pataisų – netaikoma
            val v = chk.res[key] ?: continue
            adrCorr[id] = (adrCorr[id] ?: 0.0) + v
            tdNow[key]?.let { o -> tdNow[key] = Tdcp.Ob(key, o.adr - v, o.sat, o.clkDrift, o.w) }
            badIds.remove(id); okIds.add(id)
            val sb = maxOf(0.02, 3.0 * chk.rms); bridged[id] = sb * sb; bridges++
        }
        // TDCP grandinė: imtuvo poslinkių ir laikrodžio pokyčių suma (nutrūksta, jei kurioje epochoje TDCP nėra)
        val gapOk = HashSet<String>()
        if (bridge) {
            val cx = chainX
            if (chk != null && cx != null && abs(tdFrom - chainT) < 1e-3 && chk.rms <= 0.03) {
                chainX = DoubleArray(3) { cx[it] + chk.disp.d[it] }; chainC += chk.clock; chainV += chk.disp.sigma * chk.disp.sigma
            } else { chainId++; chainX = xr.copyOf(); chainC = 0.0; chainV = 0.0 }
            chainT = t
            val X = chainX!!
            fun rng(sp: DoubleArray, x: DoubleArray) = sqrt((sp[0] - x[0]) * (sp[0] - x[0]) + (sp[1] - x[1]) * (sp[1] - x[1]) + (sp[2] - x[2]) * (sp[2] - x[2]))
            for ((key, o) in tdNow.entries.toList()) {
                if (key in tdPrev) continue                                // tikrinta įprastu TDCP
                val id = keyId[key] ?: continue
                if (id[0] == 'C') continue
                val g = gapMem[id] ?: continue
                if (g.chain != chainId || t - g.t > 10.0 || t - g.t < 0.5) continue
                val pred = rng(o.sat, X) - rng(g.sat, g.x) + (chainC - g.c) - 0.5 * (o.clkDrift + g.clkDrift) * (t - g.t)
                val v = (o.adr - g.adr) - pred
                val sg = sqrt(maxOf(0.0, chainV - g.v)) + 0.01
                val n = Math.rint(v / LAMBDA_L1)
                val corr = when {
                    abs(v) <= maxOf(0.03, 3.0 * sg) -> 0.0                                          // fazė nenutrūko
                    sg <= 0.03 && abs(v - n * LAMBDA_L1) <= maxOf(0.02, 2.0 * sg) -> n * LAMBDA_L1    // sveikas ciklų skaičius
                    else -> { val sb = maxOf(0.02, 3.0 * sg); bridged[id] = sb * sb; bridges++; v }      // pertiltinama
                }
                if (corr != 0.0) { adrCorr[id] = (adrCorr[id] ?: 0.0) + corr; tdNow[key] = Tdcp.Ob(key, o.adr - corr, o.sat, o.clkDrift, o.w) }
                gapOk.add(id); okIds.add(id); badIds.remove(id); gapBridges++
            }
            // paskutinė gera kiekvieno palydovo fazė grandinėje
            for ((key, o) in tdNow) { val id = keyId[key] ?: continue
                if (id in badIds || (key in flagged && id !in okIds)) { gapMem.remove(id); continue }
                gapMem[id] = GapMem(chainId, o.adr, X.copyOf(), chainC, chainV, o.sat, o.clkDrift, t) }
            if (gapMem.size > 200) gapMem.entries.removeIf { t - it.value.t > 30.0 }
        }
        tdPrev = tdNow; tdPrevT = t
        // matavimai: yP = P + c·dts − bazės liekana, yL = Φ + c·dts − bazės fazės liekana
        class Ob(val id: String, val sys: Char, val s: Sp3V5.SatEp, val yP: Double, val yL: Double, val slip: Boolean, val arOk: Boolean = false, val bvar: Double = 0.0)
        val obs = ArrayList<Ob>()
        for (s in sats) {
            val id = "%c%02d".format(Locale.US, s.sys, s.svid)
            val m = byId[id] ?: continue
            val b0 = e0.obs[id] ?: continue; val b1 = e1.obs[id] ?: continue
            val cdts = s.prc - m.pr
            val rc = b0.rc + (b1.rc - b0.rc) * a
            val yP = s.prc - rc
            var yL = Double.NaN; var slip = false
            // lusto šuolio žymė: jei TDCP patikrino (šuolio nebuvo ar pataisytas) – fazė tęsiama; tikras šuolis – nauja dviprasmybė iš karto
            val slipFlag = (m.adrState and ADR_SLIP) != 0
            // RESET leidžiamas, jei TDCP patikrino (fazė nepasikeitė, pasikeitė sveiku ciklų skaičiumi arba pertiltinta)
            val adrOk = m.adr != null && (m.adrState and ADR_VALID) != 0 && ((m.adrState and ADR_RESET) == 0 || (bridge && id in okIds)) &&
                (!slipFlag || id in okIds || id in badIds)
            val adrE = (m.adr ?: 0.0) - (adrCorr[id] ?: 0.0)
            if (adrOk && !b0.rp.isNaN() && !b1.rp.isNaN() && b1.lock >= b0.lock) {
                yL = adrE + cdts - (b0.rp + (b1.rp - b0.rp) * a)
                val prev = lastAdr[id]
                if ((prev == null && id !in gapOk) || id in badIds) slip = true
                else if (prev != null && m.prr != null && !prev[1].isNaN() && t - prev[2] in 0.2..3.0) {
                    // fazės ir Doppler suderinamumas: ΔADR ≈ vidutinis ṙ · Δt (kitaip – nepranešta fazės trūkis)
                    val exp = 0.5 * (m.prr + prev[1]) * (t - prev[2])
                    if (abs(adrE - prev[0] - exp) > 1.0) { slip = true; dopplerSlips++ }
                }
            } else slip = true
            if (adrOk) lastAdr[id] = doubleArrayOf(adrE, m.prr ?: Double.NaN, t) else lastAdr.remove(id)
            // GLONASS (FDMA, kanalų poslinkiai) ir BeiDou (kitas bangos ilgis) – tik slankiosios dviprasmybės, be sveikųjų sprendimo
            val arOk = s.sys != 'R' && s.sys != 'C' && !yL.isNaN() && (m.adrState and 8) != 0 && b0.half == 0 && b1.half == 0
            obs.add(Ob(id, s.sys, s, yP, yL, slip, arOk, if (slip || yL.isNaN()) 0.0 else bridged[id] ?: 0.0))
        }
        if (obs.size < 5) return null
        // inicializacija: bazės vieta, σ 300 m – VRS kartais toli (2026-11 įraše ~100 m), pirmos epochos kodas padėtį perkelia iš karto
        if (f == null) {
            f = Filter(doubleArrayOf(bp[0], bp[1], bp[2]), Array(3) { i -> DoubleArray(3) { k -> if (i == k) 9e4 else 0.0 } }, HashMap())
            t0 = t
        }
        val ff = f!!
        // bazė (VRS) persikėlė – jos fazė su kitomis dviprasmybėmis: visos dviprasmybės iš naujo (padėtis lieka)
        lastBp?.let { lb -> if (dist(lb, bp) > 1.0) { for (id in ff.idx.keys.toList()) resetAmb(ff, id, 0.0, 1e4); run.resets++; baseMoves++ } }
        lastBp = bp.copyOf()
        // prognozė
        val dt = if (lastT.isNaN()) 1.0 else (t - lastT).coerceIn(0.0, 30.0)
        if (!lastT.isNaN() && t - lastT > 2.5) {
            for (id in ff.idx.keys.toList()) resetAmb(ff, id, 0.0, 1e4); run.resets++
        }
        // poslinkis nuo ankstesnės epochos: savas TDCP (tie patys palydovai, ką tik patikrinti), kitaip – išorinis (programos padėties TDCP).
        // Naudojamas judant (ar TDCP rodo judesį > 10 cm per epochą – kranas sukasi): stovint statinis modelis tikslesnis
        // (TDCP triukšmas ~2–4 cm per epochą kauptųsi; 9 įrašuose stovint 2 min. vidurkių poslinkis su juo 1,3–5,7 m, be jo 0,8–4,8 m).
        val disp0 = if (lastT.isNaN()) null
            else if (chk != null && abs(tdFrom - lastT) < 1e-3) chk.disp.d to maxOf(1e-4, chk.disp.sigma * chk.disp.sigma)
            else try { dispFor?.invoke(lastT, t) } catch (_: Exception) { null }
        val disp = disp0?.takeIf { d -> qPos > 0.1 || sqrt(d.first.sumOf { it * it }) > maxOf(0.1, 3 * sqrt(d.second)) }
        lastT = t
        if (disp != null) {
            for (i in 0..2) { ff.x[i] += disp.first[i]; ff.p[i][i] += disp.second + 1e-4 * dt }
            tdcpPredicts++
        } else for (i in 0..2) ff.p[i][i] += qPos * dt
        // aukščiai ir vienetiniai vektoriai
        val x = doubleArrayOf(ff.x[0], ff.x[1], ff.x[2])
        class G(val o: Ob, val rho: Double, val e: DoubleArray, val el: Double, val az: Double)
        val geo = obs.mapNotNull { o ->
            o.s.rp.fill(0.0); o.s.rotate(x); o.s.rotate(x)
            val r = dist(x, o.s.rp)
            val l = Sp3Solver.look(x, o.s.rp, r)
            if (l[4] < Math.toRadians(10.0)) null
            else G(o, r, DoubleArray(3) { (x[it] - o.s.rp[it]) / r }, l[4], (Math.toDegrees(l[3]) + 360) % 360)
        }
        // fazės dviprasmybės: nauji palydovai ir šuoliai
        for (g in geo) {
            if (g.o.yL.isNaN()) continue
            val init = g.o.yL - g.o.yP
            if (g.o.id !in ff.idx) addAmb(ff, g.o.id, init, 30.0)
            else if (g.o.slip) { resetAmb(ff, g.o.id, init, 30.0); run.resets++ }
            else if (g.o.bvar > 0.0) { val k = ff.idx[g.o.id]!!; ff.p[k][k] += g.o.bvar; ff.noInt.add(g.o.id) }
        }
        // dvigubi skirtumai kiekvienai sistemai
        // key = sistema·2 + tipas (0 kodas, 1 fazė) – kovariacijai (bendras atskaitos palydovas)
        class Dd(val h: DoubleArray, val v: Double, val sRef: Double, val sI: Double, val key: Int, val id: String)
        val dds = ArrayList<Dd>()
        val phaseRef = HashMap<Int, String>()
        val n = ff.x.size
        var masks = geo.associate { it.o.id to (mask?.invoke(it.az, Math.toDegrees(it.el)) == true) }
        // kaukė netaikoma, jei ji išmestų daugiau nei pusę palydovų arba liktų mažiau nei 6
        if (masks.count { it.value } * 2 > geo.size || geo.size - masks.count { it.value } < 6) masks = masks.mapValues { false }
        val maskedRes = HashMap<String, Double>()
        for ((si, sy) in listOf('G', 'E', 'R', 'C').withIndex()) {
            val gs = geo.filter { it.o.sys == sy && masks[it.o.id] != true }
            // užmaskuotų palydovų kodo liekana (tik žemėlapiui) – to paties atskaitos palydovo atžvilgiu
            gs.maxByOrNull { it.el }?.let { ref -> geo.filter { it.o.sys == sy && masks[it.o.id] == true }.forEach { g ->
                maskedRes[g.o.id] = (g.o.yP - ref.o.yP) - (g.rho - ref.rho) } }
            if (gs.size < 2) continue
            for (type in 0..1) {
                val cand = if (type == 0) gs else gs.filter { !it.o.yL.isNaN() && it.o.id in ff.idx }
                if (cand.size < 2) continue
                val ref = cand.maxByOrNull { it.el }!!
                if (type == 1) phaseRef[si] = ref.o.id
                // svoris pagal aukštį ir signalo stiprumą: silpnas signalas – didesnė σ. Kodo σ dar didinama pagal išmatuotą kodo
                // inovacijų lygį (kabinoje ~30 m → ×2): atspindžių paklaidos koreliuotos minutėmis, be to filtras būdavo per daug
                // užtikrintas (σh 0,7 m, nors 2 min. vidurkiai slenka metrais) ir LAMBDA galėdavo „pririšti“ klaidingus sveikuosius
                val codeMul = if (codeLevel.isNaN()) 1.0 else (codeLevel / 15.0).coerceIn(1.0, 3.0)
                fun sd(g: G): Double {
                    val k = Math.pow(10.0, (40.0 - g.o.s.cn0) / 20.0).coerceIn(0.7, 5.0)
                    return (if (type == 0) 3.0 * codeMul else 0.02) * k / sin(g.el)
                }
                for (g in cand) {
                    if (g === ref) continue
                    val h = DoubleArray(n)
                    for (k in 0..2) h[k] = g.e[k] - ref.e[k]
                    var pred = g.rho - ref.rho
                    val meas: Double
                    if (type == 0) meas = g.o.yP - ref.o.yP
                    else {
                        val ki = ff.idx[g.o.id]!!; val kr = ff.idx[ref.o.id]!!
                        h[ki] += 1.0; h[kr] -= 1.0
                        pred += ff.x[ki] - ff.x[kr]
                        meas = g.o.yL - ref.o.yL
                    }
                    dds.add(Dd(h, meas - pred, sd(ref), sd(g), si * 2 + type, g.o.id))
                }
            }
        }
        if (dds.isEmpty()) return null
        // kabinos kaukė ir paskutinės epochos palydovų informacija (žemėlapio mokymuisi – visi, ir užmaskuoti)
        masked += masks.count { it.value }
        val codeRes = dds.filter { it.key % 2 == 0 }.associate { it.id to it.v } + maskedRes
        // BeiDou ataskaitai (LitPOS: pataisos tik BeiDou-2)
        val bdsNow = dds.map { it.id }.filter { it.startsWith("C") }.toSet()
        bdsUsedNow = bdsNow; allEpochs++; if (bdsNow.isNotEmpty()) bdsEpochs++
        lastObs = geo.associate { g -> g.o.id to doubleArrayOf(g.az, Math.toDegrees(g.el), g.o.s.cn0, codeRes[g.o.id] ?: Double.NaN,
            if (g.o.slip) 1.0 else 0.0, if (masks[g.o.id] == true) 1.0 else 0.0) }
        // inovacijų patikra: kodo – atspindžiai (> 15 m, kai filtras jau suartėjęs); fazės – nepastebėti šuoliai
        val posSig = sqrt(ff.p[0][0] + ff.p[1][1] + ff.p[2][2])
        // filtras nuklydo (kodo inovacijų mediana 10 epochų iš eilės > 3 × įprasto lygio ir > 30 m, nors σ maža) – iš naujo
        val codeV = dds.filter { it.key % 2 == 0 }.map { abs(it.v) }.sorted()
        // Filtras paleidžiamas iš naujo, bet fazės tęstinumas (lastAdr, lockN) išsaugomas – pati fazė nenutrūko; kabinoje tokie
        // paleidimai (~50 per 16 min.) anksčiau nukirsdavo visų palydovų fazę vienu metu. Sveikųjų nebandoma 10 s po paleidimo.
        if (codeV.size >= 4) {
            val med = codeV[codeV.size / 2]
            codeLevel = if (codeLevel.isNaN()) minOf(med, 30.0) else codeLevel + 0.01 * (med - codeLevel)
            // ...bet tik jei ir fazė nesutampa: kabinoje 2026-12-03 abu viso filtro paleidimai įvyko, kai 11/11 ir 12/12 fazės DD sutapo
            // (< 0,3 m), o kodo mediana šoktelėjo iki 60–77 m (atspindys atraminiame palydove) – paleidimas išmesdavo jau suartėjusį float
            val phGood = dds.count { it.key % 2 == 1 && abs(it.v) < 0.3 }
            bigRun = if (posSig < 5.0 && med > maxOf(30.0, 3.0 * codeLevel) && phGood < 4) bigRun + 1 else 0
            if (bigRun >= 10) { f = null; resetAtT = t; run.resets++; fullResets++; bigRun = 0; return null }
        }
        // fazės inovacija: dviprasmybė pradedama iš naujo tik palydovui, kuris išsiskiria iš kitų tos sistemos (nepastebėtas šuolis);
        // jei pasislinko visi vienodai (> 1,5 m, sklaida < 0,3 m), o atraminio palydovo dviprasmybė jau buvo tiksliai žinoma (σ < 1 m) –
        // tai jo nepastebėtas šuolis: visi, kaip anksčiau. Jei atraminio dviprasmybė ką tik pradėta iš kodo (σ ~30 m), bendras poslinkis –
        // jos paklaida, kurią filtras pats pataiso (2026-12-03: 145 tokie atvejai išmesdavo jau suartėjusias dviprasmybes ir FIX neatsirasdavo).
        // Kai padėtis klysta dėl kodo atspindžių, fazės inovacijos skirtingos (pagal geometriją) – anksčiau jos visos būdavo išmetamos
        val phStat = dds.filter { it.key % 2 == 1 }.groupBy { it.key }.mapValues { (_, l) ->
            val m = l.map { it.v }.sorted()[l.size / 2]; m to l.map { abs(it.v - m) }.sorted()[l.size / 2] }
        val keep = dds.filter { d ->
            val isCode = d.key % 2 == 0
            val (med, mad) = phStat[d.key] ?: (0.0 to 0.0)
            val refKnown = phaseRef[d.key / 2]?.let { ff.idx[it] }?.let { ff.p[it][it] < 1.0 } ?: false
            if (isCode && posSig < 5.0 && abs(d.v) > maxOf(15.0, 4 * d.sI)) { run.codeRej++; false }
            else if (!isCode && posSig < 2.0 && (if (abs(med) > 1.5 && mad < 0.3 && refKnown) abs(d.v) > 1.5 else abs(d.v - med) > 1.5)) { resetAmb(ff, d.id, ff.x[ff.idx[d.id]!!] + d.v, 30.0); run.resets++; false }
            else true
        }
        if (keep.isEmpty()) return null
        val ph = keep.filter { it.key % 2 == 1 }
        lastPhaseIds = ph.map { it.id }.toSet() + ph.map { it.key / 2 }.toSet().mapNotNull { phaseRef[it] }
        // krano apribojimas: atstumas iki bokšto ašies ir aukštis (nepriklausomi pseudo-matavimai)
        val cr0 = if (useCrane) Crane.pseudo(doubleArrayOf(ff.x[0], ff.x[1], ff.x[2])) else emptyList()
        // žinomas prietaiso aukštis (jei krano aukštis neįvestas – kitaip dvigubintųsi)
        val khP = if (useKnownH && !(useCrane && Crane.valid && !Crane.height.isNaN())) KnownHeight.pseudo(doubleArrayOf(ff.x[0], ff.x[1], ff.x[2])) else null
        val cr = if (khP != null) cr0 + khP else cr0
        val m0 = keep.size; val m = m0 + cr.size
        val H = Array(m) { i -> if (i < m0) keep[i].h else DoubleArray(n).also { r -> for (k in 0..2) r[k] = cr[i - m0].first[k] } }
        val R = Array(m) { i -> DoubleArray(m) { k ->
            if (i < m0 && k < m0) (if (keep[i].key == keep[k].key) keep[i].sRef * keep[i].sRef else 0.0) + (if (i == k) keep[i].sI * keep[i].sI else 0.0)
            else if (i == k) cr[i - m0].third * cr[i - m0].third else 0.0 } }
        val v = Array(m) { i -> doubleArrayOf(if (i < m0) keep[i].v else cr[i - m0].second) }
        val pht = mul(ff.p, tr(H))
        val sMat = mul(H, pht).also { for (i in 0 until m) for (k in 0 until m) it[i][k] += R[i][k] }
        val sInv = inv(sMat) ?: return null
        val K = mul(pht, sInv)
        val dx = mul(K, v)
        for (i in 0 until n) ff.x[i] += dx[i][0]
        val kh = mul(K, H)
        val ikh = Array(n) { i -> DoubleArray(n) { k -> (if (i == k) 1.0 else 0.0) - kh[i][k] } }
        ff.p = mul(ikh, ff.p).let { p2 -> Array(n) { i -> DoubleArray(n) { k -> 0.5 * (p2[i][k] + p2[k][i]) } } }
        run.phaseObs += keep.count { it.key % 2 == 1 }
        // fazės tęstinumas (epochų be trūkio) – sveikųjų dviprasmybių kandidatams
        fun endSeg(len: Int?) { if (len != null && len > 0) synchronized(segs) { segs.addLast(len); while (segs.size > 200) segs.removeFirst() } }
        for (g in geo) { val id = g.o.id; if (g.o.yL.isNaN() || g.o.slip) endSeg(lockN.remove(id)) else lockN[id] = (lockN[id] ?: 0) + 1 }
        val seen = geo.map { it.o.id }.toSet()
        for (id in lockN.keys.filter { it !in seen }) endSeg(lockN.remove(id))
        // ---- sveikųjų dviprasmybių sprendimas (LAMBDA, dvigubi skirtumai, dalinis, ratio testas) ----
        var xOut = doubleArrayOf(ff.x[0], ff.x[1], ff.x[2]); var pOut: Array<DoubleArray>? = null
        lastFix = false; lastRatio = 0.0; lastNFix = 0
        val guarded = fixGuard && (codeLevel.isNaN() || codeLevel > FIX_CODE_MAX)
        if (guarded) { fixRun = 0; heldInts.clear(); candRun = 0; candInts.clear() }
        if (guarded) fixNote = "FIX neleidžiamas: stiprūs atspindžiai (kodo nukrypimų lygis %.0f m > %.0f m) – kabinoje FIX nepatikimas, rodomas float".format(Locale.US, codeLevel, FIX_CODE_MAX)
        if (ambRes && !guarded && (resetAtT.isNaN() || t - resetAtT > 10.0)) {
            val pairs = ArrayList<IntArray>()                         // [ki, kr]
            for (sy in listOf('G', 'E')) {
                val cand = geo.filter { it.o.sys == sy && it.o.arOk && (lockN[it.o.id] ?: 0) >= 5 && it.el >= Math.toRadians(15.0) && it.o.id in ff.idx && masks[it.o.id] != true && it.o.id !in ff.noInt }
                if (cand.size < 2) continue
                val ref = cand.maxByOrNull { it.el }!!
                for (g in cand) if (g !== ref) pairs.add(intArrayOf(ff.idx[g.o.id]!!, ff.idx[ref.o.id]!!))
            }
            val nd = pairs.size
            var accepted = false
            if (nd >= 4) {
                val am = DoubleArray(nd) { ff.x[pairs[it][0]] - ff.x[pairs[it][1]] }
                // Q = D P Dᵀ (m²), Pxd = P[0..2] Dᵀ
                fun pd(r: Int, i: Int) = ff.p[r][pairs[i][0]] - ff.p[r][pairs[i][1]]
                val qm = Array(nd) { i -> DoubleArray(nd) { j -> pd(pairs[i][0], j) - pd(pairs[i][1], j) } }
                val res = Lambda.solve(DoubleArray(nd) { am[it] / LAMBDA_L1 }, Array(nd) { i -> DoubleArray(nd) { j -> qm[i][j] / (LAMBDA_L1 * LAMBDA_L1) } })
                if (res != null) {
                    lastRatio = res.ratio; run.ratios.add(res.ratio)
                    val ids = pairs.map { it[0] to it[1] }
                    fun sameAs(m: Map<Pair<Int, Int>, Double>) = m.isNotEmpty() && ids.indices.all { i -> m[ids[i]]?.let { it == res.best[i] } ?: true } &&
                        ids.count { it in m } >= 4
                    // tęsiamas jau patvirtintas FIX (ir esant žemesniam ratio, jei sveikieji nepasikeitė)
                    val holdOk = fixRun >= 1 && res.ratio >= HOLD_RATIO && sameAs(heldInts)
                    val strong = res.ratio >= RATIO && nd >= MIN_ND
                    val qInv = if (holdOk || strong) inv(qm) else null
                    if (qInv != null) {
                        val db = DoubleArray(nd) { am[it] - res.best[it] * LAMBDA_L1 }
                        val pxd = Array(3) { r -> DoubleArray(nd) { j -> pd(r, j) } }
                        val k = mul(pxd, qInv)
                        val xFix = DoubleArray(3) { r -> ff.x[r] - (0 until nd).sumOf { j -> k[r][j] * db[j] } }
                        val kp = mul(k, tr(pxd))
                        val pFix = Array(3) { r -> DoubleArray(3) { c -> ff.p[r][c] - kp[r][c] } }
                        val bad = fixCheck(xFix, ff)
                        if (bad != null) { candRun = 0; candInts.clear(); fixNote = "FIX atmestas: $bad" }
                        else {
                            if (holdOk) accepted = true
                            else {
                                candRun = if (sameAs(candInts)) candRun + 1 else 1
                                candInts.clear(); for (i in ids.indices) candInts[ids[i]] = res.best[i]
                                accepted = candRun >= CONFIRM
                                if (!accepted) fixNote = "FIX tikrinamas %d/%d".format(Locale.US, candRun, CONFIRM)
                            }
                            if (accepted) {
                                heldInts.clear(); for (i in ids.indices) heldInts[ids[i]] = res.best[i]
                                xOut = xFix; pOut = pFix
                                lastFix = true; lastNFix = nd; fixRun++; fixNote = ""
                                // laikymas („fix-and-hold“): tik patvirtintam FIX, po 3 iš eilės – dviprasmybės pririšamos prie sveikųjų
                                if (fixRun >= 3) {
                                    val hH = Array(nd) { i -> DoubleArray(n).also { r -> r[pairs[i][0]] = 1.0; r[pairs[i][1]] = -1.0 } }
                                    val hv = Array(nd) { i -> doubleArrayOf(res.best[i] * LAMBDA_L1 - am[i]) }
                                    val hpht = mul(ff.p, tr(hH)); val hs = mul(hH, hpht).also { for (i in 0 until nd) it[i][i] += 1e-6 }
                                    inv(hs)?.let { si ->
                                        val kk = mul(hpht, si); val ddx = mul(kk, hv)
                                        for (i in 0 until n) ff.x[i] += ddx[i][0]
                                        val khh = mul(kk, hH)
                                        ff.p = mul(Array(n) { i -> DoubleArray(n) { c -> (if (i == c) 1.0 else 0.0) - khh[i][c] } }, ff.p)
                                            .let { p2 -> Array(n) { i -> DoubleArray(n) { c -> 0.5 * (p2[i][c] + p2[c][i]) } } }
                                    }
                                }
                            }
                        }
                    } else {
                        candRun = 0; candInts.clear()
                        fixNote = if (nd < MIN_ND) "per mažai palydovų su nenutrūkusia faze (${nd + 1})" else "ratio %.1f < %.0f".format(Locale.US, res.ratio, RATIO)
                    }
                } else { candRun = 0; candInts.clear(); fixNote = "sveikųjų sprendinys nerastas" }
            } else { candRun = 0; candInts.clear(); fixNote = "per mažai palydovų su nenutrūkusia faze (${nd + 1})" }
            if (!accepted) { fixRun = 0; heldInts.clear() }
        }
        if (lastFix) { run.fixEpochs++; if (run.firstFixS.isNaN()) run.firstFixS = t - t0 }
        run.fixed.add(lastFix)
        // rezultatas
        val llh = PositionSolver.ecefToLlh(xOut[0], xOut[1], xOut[2])
        val la = llh[0]; val lo = llh[1]
        val eN = doubleArrayOf(-sin(la) * cos(lo), -sin(la) * sin(lo), cos(la)); val eE = doubleArrayOf(-sin(lo), cos(lo), 0.0)
        val pp = pOut ?: ff.p
        fun q(a: DoubleArray) = (0..2).sumOf { i -> (0..2).sumOf { k -> a[i] * pp[i][k] * a[k] } }
        val shF = sqrt(q(eN) + q(eE))
        // sąžinga FLOAT σh: formali (iš kovariacijos) kabinoje ~1 m, nors tikroji 2 min. vidurkių paklaida 5–30 m (11 įrašų: ~0,2–1,3 ×
        // kodo inovacijų lygio, mediana ~0,45) – atspindžių paklaidos koreliuotos minutėmis. Todėl FLOAT – ne mažesnė už pusę to lygio;
        // FIX – formali (ją lemia fazė). Nuo jos priklauso ir kabinos žemėlapio mokymasis iš RTK liekanų (tik kai σh < 1 m).
        val sh = if (lastFix || codeLevel.isNaN()) shF else maxOf(shF, 0.5 * codeLevel)
        run.sigH.add(sh)
        if (run.convergedS.isNaN() && sh < 0.5) run.convergedS = t - t0
        val nPh = keep.count { it.key % 2 == 1 }
        val sol = PositionSolver.Solution(Math.toDegrees(la), Math.toDegrees(lo), llh[2], nPh, sh, xOut)
        lastSigH = sh; lastSigHFormal = shF; lastPhase = nPh
        return sol
        }
    }

    fun run(raw: File, sp3: Sp3Reader, base: Pair<DoubleArray?, List<BEp>>, qPos: Double, name: String, out: File? = null, crane: Boolean = false): Run {
        val run = Run(name)
        val bp = base.first ?: return run
        val eps = base.second; if (eps.size < 2) return run
        val ts = DoubleArray(eps.size) { eps[it].t }
        val eng = Engine(qPos, run).also { it.useCrane = crane }
        val w = out?.bufferedWriter()
        try {
            w?.write("laikas_ms,platuma,ilguma,aukstis_m,fazes_palydovu,sigma_h_m,fix,ratio\n")
            Sp3V5.readRaw(raw) { ep ->
                val t = ep.t
                if (!Sp3Solver.inRange(sp3, t)) return@readRaw
                var j = java.util.Arrays.binarySearch(ts, t); if (j < 0) j = -j - 1
                if (j <= 0 || j >= eps.size) return@readRaw
                val e0 = eps[j - 1]; val e1 = eps[j]
                if (e1.t - e0.t > 2.5) return@readRaw
                val sol = eng.step(ep, e0, e1, e1.bp ?: bp) { tt, ob -> Sp3V5.prepare(tt, ob, sp3) } ?: return@readRaw
                run.sols.add(ep.timeMs to sol)
                w?.write(String.format(Locale.US, "%d,%.9f,%.9f,%.3f,%d,%.3f,%d,%.2f\n", ep.timeMs, sol.lat, sol.lon, sol.h, sol.sats, sol.hacc, if (eng.lastFix) 1 else 0, eng.lastRatio))
            }
        } finally { w?.close() }
        return run
    }

    private fun line(r: Run, ref: Pair<Double, Double>?, fixH: Double?): String {
        if (r.sols.isEmpty()) return "${r.name}: nėra sprendinių"
        val mPerDeg = Math.toRadians(1.0) * 6_371_000.0
        val la0 = r.sols.map { it.second.lat }.sorted().let { it[it.size / 2] }; val lo0 = r.sols.map { it.second.lon }.sorted().let { it[it.size / 2] }
        val cl = cos(Math.toRadians(la0))
        val last = r.sols.takeLast(maxOf(1, r.sols.size / 3))
        val spread = last.map { sqrt(((it.second.lon - lo0) * mPerDeg * cl).let { e -> e * e } + ((it.second.lat - la0) * mPerDeg).let { nn -> nn * nn }) }.sorted()
        val sb = StringBuilder("${r.name}: ")
        if (ref != null) {
            val e = (lo0 - ref.second) * mPerDeg * cos(Math.toRadians(ref.first)); val nn = (la0 - ref.first) * mPerDeg
            sb.append("medianos poslinkis nuo atskaitos rytai %+.2f m, šiaurė %+.2f m (%.2f m)".format(Locale.US, e, nn, sqrt(e * e + nn * nn)))
        }
        sb.append("; paskutinio trečdalio sklaida aplink medianą: mediana %.2f m, 90 %% %.2f m".format(Locale.US,
            PositionSolver.percentile(spread, 0.5), PositionSolver.percentile(spread, 0.9)))
        val h = PositionSolver.percentile(r.sols.map { it.second.h }.sorted(), 0.5)
        sb.append("; aukščio skirtumas ").append(fixH?.let { "%+.2f m".format(Locale.US, h - it) } ?: "nėra")
        sb.append("; filtro σh (paskutinis) %.2f m".format(Locale.US, r.sigH.lastOrNull() ?: Double.NaN))
        sb.append("; suartėjo (σh < 0,5 m) po ").append(if (r.convergedS.isNaN()) "nesuartėjo" else "%.0f s".format(Locale.US, r.convergedS))
        sb.append("; sprendinių ${r.sols.size}, fazės DD ${r.phaseObs}, dviprasmybių paleidimų ${r.resets}, atmesta kodo (atspindžiai) ${r.codeRej}")
        // FIX (sveikosios dviprasmybės)
        val fixSols = r.sols.filterIndexed { i, _ -> r.fixed.getOrElse(i) { false } }
        sb.append("; FIX %d epochų (%.0f %%), pirmas po %s".format(Locale.US, r.fixEpochs, 100.0 * r.fixEpochs / maxOf(1, r.sols.size),
            if (r.firstFixS.isNaN()) "nebuvo" else "%.0f s".format(Locale.US, r.firstFixS)))
        if (r.ratios.isNotEmpty()) sb.append(", ratio mediana %.1f".format(Locale.US, PositionSolver.percentile(r.ratios.sorted(), 0.5)))
        if (fixSols.size >= 5) {
            val fl = fixSols.map { it.second.lat }.sorted()[fixSols.size / 2]; val fo = fixSols.map { it.second.lon }.sorted()[fixSols.size / 2]
            val fd = fixSols.map { sqrt(((it.second.lon - fo) * mPerDeg * cos(Math.toRadians(fl))).let { e -> e * e } + ((it.second.lat - fl) * mPerDeg).let { nn -> nn * nn }) }.sorted()
            sb.append("; FIX sprendinių sklaida: mediana %.3f m, 90 %% %.3f m".format(Locale.US, PositionSolver.percentile(fd, 0.5), PositionSolver.percentile(fd, 0.9)))
            if (ref != null) {
                val e = (fo - ref.second) * mPerDeg * cos(Math.toRadians(ref.first)); val nn = (fl - ref.first) * mPerDeg
                sb.append(", FIX medianos poslinkis nuo atskaitos %.2f m".format(Locale.US, sqrt(e * e + nn * nn)))
            }
        }
        return sb.toString()
    }

    /** ADR statistika: kiek GPS L1 / Galileo E1 matavimų turi galiojančią fazę. */
    fun adrShare(raw: File): Pair<Int, Int> {
        var ok = 0; var all = 0
        Sp3V5.readRaw(raw) { ep -> ep.meas.filter { it.sys == 'G' || it.sys == 'E' }.forEach { m ->
            all++; if (m.adr != null && (m.adrState and ADR_VALID) != 0) ok++ } }
        return ok to all
    }

    fun block(raw: File, rtcm: File, sp3: Sp3Reader, out: File, ref: Pair<Double, Double>?, fixH: Double?): String = buildString {
        appendLine()
        appendLine("--- RTK (nešlio fazė, vieno dažnio, plaukiojantis sprendinys) ---")
        if (!rtcm.exists() || rtcm.length() < 40) { appendLine("Neatlikta: nėra RTCM žinučių (gnss_rtcm.csv) – įjunkite NTRIP"); return@buildString }
        val (ok, all) = adrShare(raw)
        appendLine("Prietaiso fazė (ADR) galioja: $ok iš $all GPS L1 / Galileo E1 matavimų (%.0f %%)".format(Locale.US, if (all > 0) 100.0 * ok / all else 0.0))
        if (ok < 100) { appendLine("Neatlikta: prietaisas nepateikia nešlio fazės (ADR) – RTK neįmanomas, lieka DGNSS"); return@buildString }
        val t0 = run { var t = 0.0; Sp3V5.readRaw(raw) { if (t == 0.0) t = it.t }; t }
        val base = readBase(rtcm, sp3, t0)
        if (base.first == null) { appendLine("Neatlikta: nėra bazės koordinačių (1005)"); return@buildString }
        val bPh = base.second.sumOf { e -> e.obs.values.count { !it.rp.isNaN() } }; val bAll = base.second.sumOf { it.obs.size }
        appendLine("Bazės epochų ${base.second.size}; bazės fazė galioja $bPh iš $bAll")
        val st = run(raw, sp3, base, 1e-4, "RTK statinis", out)
        val kin = run(raw, sp3, base, 1.0, "RTK kinematinis")
        appendLine(line(st, ref, fixH))
        appendLine(line(kin, ref, fixH))
        if (Crane.valid) {
            val cr = run(raw, sp3, base, 0.05, "RTK su krano apribojimu", crane = true)
            appendLine(line(cr, ref, fixH))
            cr.sols.lastOrNull()?.let { appendLine("  Kampas aplink bokštą (paskutinis): %.1f°".format(Locale.US, Crane.slewDeg(it.second.lat, it.second.lon))) }
        }
        appendLine("Failas $OUT_FILE (statinis); σh – filtro įvertintas horizontalus neapibrėžtumas")
    }
}
