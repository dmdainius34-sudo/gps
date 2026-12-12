package lt.example.gnss

import android.content.Context
import android.location.GnssMeasurementsEvent
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import java.util.Locale

/**
 * Gyvas RTK: prietaiso matavimai (GnssMeasurementsEvent) + NTRIP bazė (1005, MSM GPS/Galileo).
 * Prietaiso epochos laukia, kol ateina vėlesnė bazės epocha (~1–2 s vėlavimas), tada Rtk.Engine žingsnis.
 * Palydovų padėtys: SP3 (jei apima), kitaip transliuojamos efemeridės (palydovų žinutės, BRDC) – dvigubuose
 * skirtumuose orbitų ir laikrodžių paklaidos išnyksta. Rezultatas gali būti perduotas kaip bandomoji vieta (MockLoc).
 */
object LiveRtk {
    private const val C = PositionSolver.C
    @Volatile var enabled = false
    /** Prietaisas juda (linijinis pagreitis) – tada padėties proceso triukšmas didelis, stovint – labai mažas. */
    @Volatile var moving = false
    /** Prietaiso kryptis (°) kabinos žemėlapiui. */
    @Volatile var heading: Double? = null
    /** Planšetės pasisukimas tik iš giroskopo (be šiaurės pataisų), ° – santykiniams posūkiams (kranas). */
    @Volatile var yawGyro: Double? = null
    private var yawRef = Double.NaN; private var yawRefMs = 0L; private var turnUntil = 0L
    /** Kranas dabar sukasi (pagal planšetės giroskopą). */
    @Volatile var craneTurning = false; private set
    private val TURN_MOVE = System.getProperty("turn.move") != "false"
    private var omYaw = Double.NaN; private var omMs = 0L; @Volatile private var omegaNow = 0.0
    /** Žymeklis = žinoma vieta, sukama kartu su kranu. */
    @Volatile var cabinFollow = false; private set
    private var movedMs = 0L
    private var engine = Rtk.Engine(1e-3, Rtk.Run("gyvas"))
    private val FLOAT_GUARD = System.getProperty("fguard")?.let { it == "true" } ?: true
    private var floatBadN = 0; private var quietN = 0
    private val G_LIM = System.getProperty("fguard.lim")?.toDoubleOrNull() ?: 30.0
    private val G_JUMP = System.getProperty("fguard.jump")?.toDoubleOrNull() ?: 100.0
    private val G_QUIET = System.getProperty("fguard.quiet")?.toIntOrNull() ?: 20
    @Volatile var floatResets = 0; private set
    private var basePos: DoubleArray? = null
    private val pending = java.util.TreeMap<Double, HashMap<String, Pair<Int, Rtcm3.Obs>>>()
    private val baseEps = ArrayDeque<Rtk.BEp>()
    /** Doplerio glodinimo paleidimų iš naujo priežastys (L1 ir L5 kartu). */
    fun smoothWhy(): String = "L1: " + sppSmooth.dopHatch.whyText() + "; L5: " + sppSmooth5.dopHatch.whyText()

    /**
     * A/B palyginimas tame pačiame įraše (gnss_ab.csv): programos sprendinys, tas pats be kabinos / aplinkos žemėlapio ir NLOS svorių,
     * o DGNSS režime – ir be DGNSS. Taip kabinos žemėlapio ir DGNSS poveikis vertinamas tais pačiais matavimais, ne pagal žymeklį.
     */
    const val AB_LOG = "gnss_ab.csv"
    private var abW: java.io.BufferedWriter? = null
    private var abN = 0
    @Synchronized private fun abLog(ms: Long, vararg v: Sp3V5.Fit?) {
        val d = logDir ?: return
        try {
            if (abW == null) {
                val f = java.io.File(d, AB_LOG); if (f.exists() && f.length() > 20_000_000L) f.delete()
                // senas failas be naujo stulpelio – perkeliamas (kitaip stulpeliai nesutaptų su antrašte)
                if (f.exists() && f.bufferedReader().use { it.readLine() }?.contains("svelnus_platuma") != true) f.renameTo(java.io.File(d, "gnss_ab_senas.csv"))
                val fresh = !f.exists()
                abW = java.io.BufferedWriter(java.io.FileWriter(f, true)).also { if (fresh) it.write(
                    "laikas_ms,app_platuma,app_ilguma,app_aukstis,app_liek_rms,app_pal,be_zemelapio_platuma,be_zemelapio_ilguma,be_zemelapio_aukstis,be_zemelapio_liek_rms,be_zemelapio_pal,be_dgnss_platuma,be_dgnss_ilguma,be_dgnss_aukstis,be_dgnss_liek_rms,be_dgnss_pal,patikimas_platuma,patikimas_ilguma,patikimas_aukstis,patikimas_liek_rms,patikimas_pal,svelnus_platuma,svelnus_ilguma,svelnus_aukstis,svelnus_liek_rms,svelnus_pal\n") }
            }
            val sb = StringBuilder().append(ms)
            for (f in v) {
                if (f == null) { sb.append(",,,,,"); continue }
                val r = f.res.values; val rms = if (r.isEmpty()) Double.NaN else kotlin.math.sqrt(r.sumOf { it * it } / r.size)
                sb.append(String.format(Locale.US, ",%.8f,%.8f,%.2f,%.2f,%d", f.sol.lat, f.sol.lon, f.sol.h, rms, r.size))
            }
            abW?.write(sb.append('\n').toString())
            if (++abN % 10 == 0) abW?.flush()
        } catch (_: Exception) {}
    }

    /** Paskutinė bazės epocha (DGNSS programos padėčiai – kita gija, todėl atskiras nuoroda). */
    @Volatile private var lastBase: Rtk.BEp? = null

    /**
     * Pastovus atspindys (NLOS): palydovo liekana daug epochų iš eilės to paties ženklo ir didelė (> [NLOS_M]), signalas silpnas –
     * atsitiktinis triukšmas svyruoja į abi puses, o atspindžio papildomas kelias pastovus. Tokiam palydovui svoris ×[NLOS_W].
     * (2026-12-06 bute: BDS14 −28 m, GAL8 +22 m, GPS5 −21 m nuolat, naudoti 100 %.)
     */
    object NlosBias {
        // griežta riba: tik akivaizdūs atspindžiai (replay 2026-12-06: 12 m / 22 dB-Hz – nevienareikšmiška)
        val NLOS_M = System.getProperty("nlos.m")?.toDoubleOrNull() ?: 20.0
        const val NLOS_N = 20
        val NLOS_CN0 = System.getProperty("nlos.cn0")?.toDoubleOrNull() ?: 20.0
        const val NLOS_W = 0.1
        /** Tik teigiama liekana (atspindys kelią tik pailgina) – bandymui (replay). */
        val POS_ONLY = System.getProperty("nlos.pos") == "true"
        @Volatile var enabled = System.getProperty("nlos")?.let { it == "true" } ?: true
        private val ema = HashMap<String, Double>(); private val run = HashMap<String, Int>()
        @Volatile var flagged = 0
        @Synchronized fun update(res: Map<String, Double>) {
            for ((k, r) in res) {
                val e = ema[k]?.let { it * 0.9 + r * 0.1 } ?: r; ema[k] = e
                val prev = run[k] ?: 0
                run[k] = if (POS_ONLY) (if (r > NLOS_M * 0.5) prev + 1 else 0)
                    else if (kotlin.math.abs(r) > NLOS_M * 0.5 && (prev == 0 || kotlin.math.sign(r) == kotlin.math.sign(e))) prev + 1 else 0
            }
            for (k in ema.keys.filter { it !in res }) { run[k] = 0 }
        }
        @Synchronized fun weight(key: String, cn0: Double): Double {
            if (!enabled || cn0 >= NLOS_CN0) return 1.0
            val e = ema[key] ?: return 1.0
            val big = if (POS_ONLY) e > NLOS_M else kotlin.math.abs(e) > NLOS_M
            return if ((run[key] ?: 0) >= NLOS_N && big) NLOS_W else 1.0
        }
    }

    /** Gyvas DGNSS programos padėtyje: būsena ataskaitai. */
    /**
     * Įprastai išjungtas: kabinoje (atspindžiai) nepagerino – 3 įrašuose 5–9 m vs 2–7 m tik su L5 (mažiau palydovų: tik GPS / Galileo su baze).
     * Įjungiamas taško matavimui (kita vieta, dažniausiai ant žemės) – ten orbitų / atmosferos klaidos sudaro didesnę dalį.
     */
    object DgnssLive { @Volatile var enabled = false; @Volatile var used = 0; @Volatile var usedL5 = 0; @Volatile var ageS = Double.NaN
        fun text() = "Gyvas DGNSS (bazės kodo pataisos programos padėčiai): " + if (used > 0) "naudojamas – %d palydovų (L5 / E5a: %d), bazės amžius %.0f s".format(Locale.US, used, usedL5, ageS)
            else if (!enabled) "išjungtas (kabinoje nepagerino; NTRIP pataisos naudojamos RTK)" else if (ageS.isNaN()) "nėra bazės (NTRIP)" else "per mažai pataisytų palydovų" }
    private val rover = ArrayDeque<Sp3V5.Ep>()
    private var lastClockNs = Long.MIN_VALUE
    @Volatile var last: PositionSolver.Solution? = null
        private set
    @Volatile var lastMs = 0L
        private set
    @Volatile var lastMeasMs = 0L
        private set
    @Volatile var source = ""
        private set
    @Volatile var epochs = 0
        private set
    val fix get() = engine.lastFix
    private var pushed: PositionSolver.Solution? = null
    // Paskutinis patvirtintas FIX (būsenai)
    private var lastFixSol: PositionSolver.Solution? = null
    private var lastFixMs = 0L
    private var held = 0
    @Volatile var pushedN = 0
        private set
    @Volatile var heldN = 0
        private set
    const val LOG = "gnss_rtk_live.csv"
    private var logW: java.io.BufferedWriter? = null
    @Volatile var logDir: java.io.File? = null

    private fun log(ms: Long, s: PositionSolver.Solution) {
        val d = logDir ?: return
        try {
            if (logW == null) {
                val f = java.io.File(d, LOG); val fresh = !f.exists()
                logW = java.io.BufferedWriter(java.io.FileWriter(f, true)).also { if (fresh) it.write("laikas_ms,platuma,ilguma,aukstis_m,fazes_palydovu,sigma_h_m,saltinis,fix,ratio\n") }
            }
            logW?.write(String.format(Locale.US, "%d,%.9f,%.9f,%.3f,%d,%.3f,%s,%d,%.2f\n", ms, s.lat, s.lon, s.h, s.sats, s.hacc, source, if (engine.lastFix) 1 else 0, engine.lastRatio))
            if (epochs % 10 == 0) logW?.flush()
        } catch (_: Exception) {}
    }
    @Synchronized fun flushLog() { try { logW?.flush() } catch (_: Exception) {}; try { vaultW?.flush() } catch (_: Exception) {}; try { abW?.flush() } catch (_: Exception) {} }

    /** Vault paties padėtis kas epochą (ZIP: gnss_vault.csv) – palyginimui su lustu ir krano ašimi. */
    const val VAULT_LOG = "gnss_vault.csv"
    private var vaultW: java.io.BufferedWriter? = null
    private var vaultN = 0
    @Synchronized private fun vaultLog(ms: Long, raw: PositionSolver.Solution, out: PositionSolver.Solution, used: Int, weak: Int, hCon: Boolean, crane: Boolean, thr: Double) {
        val d = logDir ?: return
        try {
            if (vaultW == null) {
                val f = java.io.File(d, VAULT_LOG)
                if (f.exists() && f.length() > 30_000_000L) f.delete()
                val fresh = !f.exists()
                vaultW = java.io.BufferedWriter(java.io.FileWriter(f, true)).also { if (fresh) it.write(
                    "laikas_ms,platuma,ilguma,aukstis_m,islyg_platuma,islyg_ilguma,islyg_aukstis_m,palydovu,silpnu,hacc_m,su_aukscio_riba,su_krano_riba,slenkstis_dbhz,orbitos,judama\n") }
            }
            vaultW?.write(String.format(Locale.US, "%d,%.8f,%.8f,%.2f,%.8f,%.8f,%.2f,%d,%d,%.2f,%d,%d,%.0f,%s,%d\n", ms, raw.lat, raw.lon, raw.h,
                out.lat, out.lon, out.h, used, weak, raw.hacc, if (hCon) 1 else 0, if (crane) 1 else 0, thr, sppSource.replace(',', ' '), if (moving) 1 else 0))
            if (++vaultN % 10 == 0) vaultW?.flush()
        } catch (_: Exception) {}
    }

    fun load(ctx: Context) {
        enabled = ctx.getSharedPreferences("ntrip", Context.MODE_PRIVATE).getBoolean("rtk_live", false)
        logDir = ctx.applicationContext.cacheDir
        TurnDir.store = java.io.File(ctx.applicationContext.filesDir, "krano_kryptis.txt")
        TdcpFilter.store = java.io.File(ctx.applicationContext.filesDir, "vietos_atmintis.csv")
        try { java.io.File(ctx.applicationContext.filesDir, "tdcp_taskas.txt").delete() } catch (_: Exception) {}
        importHistoryOnce(ctx)
    }

    private val histStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Vietos atmintis iš jau sukauptos istorijos (gnss_vault.csv): vieną kartą, fone – kad atmintis veiktų iš karto, ne po kelių dienų.
     * Žymė – failas vietos_atmintis_istorija.txt (kiek sesijų įkelta).
     */
    private fun importHistoryOnce(ctx: Context) {
        val app = ctx.applicationContext
        val mark = java.io.File(app.filesDir, "vietos_atmintis_istorija.txt")
        if (mark.exists() || !histStarted.compareAndSet(false, true)) return
        val vault = java.io.File(app.cacheDir, VAULT_LOG)
        val before = System.currentTimeMillis()
        Thread {
            try {
                flushLog()
                val hist = if (vault.exists()) vault.bufferedReader().useLines { SiteMemory.fromVault(it, before) } else emptyList()
                val n = TdcpFilter.importHistory(hist)
                mark.writeText("$n\n")
            } catch (_: Exception) { histStarted.set(false) }
        }.apply { isDaemon = true; name = "vietos-istorija" }.start()
    }

    @Synchronized fun reset() {
        engine = Rtk.Engine(1e-3, Rtk.Run("gyvas")); pending.clear(); baseEps.clear(); lastBase = null; rover.clear(); last = null; epochs = 0; baseSta = -1
    }

    private var baseSta = -1
    private var baseStaMs = 0L
    /** Kitos bazinės stoties žinutės tame pačiame sraute (nenaudotos). */
    @Volatile var otherStaMsgs = 0
        private set

    /** NTRIP: 1005/1006 ir MSM (GPS, Galileo, GLONASS, BeiDou) – tik vienos bazinės stoties. */
    @Synchronized
    fun onRtcm(type: Int, p: ByteArray) {
        if (!enabled) return
        val sys = Rtcm3.sysOf(type)
        if (type != 1005 && type != 1006 && sys != 'G' && sys != 'E' && sys != 'R' && sys != 'C') return
        // viena bazinė stotis: kitos stoties žinutės tame pačiame sraute nenaudojamos (2026-11 įrašuose kartais pakaitomis ateidavo
        // dviejų VRS duomenys – dvigubi skirtumai tada beprasmiai); pereinama, kai senoji nutyla > 5 s (VRS perkurta su nauju ID)
        val sta = try { Rtcm3.staId(p) } catch (_: Exception) { -1 }
        val nowMs = System.currentTimeMillis()
        if (baseSta < 0 || sta == baseSta || nowMs - baseStaMs > 5_000L) { baseSta = sta; baseStaMs = nowMs } else { otherStaMsgs++; return }
        if (type == 1005 || type == 1006) { Rtcm3.station(p)?.let { basePos = it }; return }
        val m = Rtcm3.msm(p) ?: return
        val now = Sp3Live.gpsNow()
        val w = Math.floorDiv(now.toLong(), 604_800L)
        // GLONASS epocha – savaitės diena ir paros laikas Maskvos laiku (UTC + 3 h) -> GPS savaitės sekundės
        // BeiDou – BDT savaitės sekundės (BDT = GPS − 14 s)
        val tow = when (sys) {
            'R' -> { if (m.dow > 6) return; ((m.dow * 86_400.0 + m.tow - 10_800.0 + 18.0) % 604_800.0 + 604_800.0) % 604_800.0 }
            'C' -> (m.tow + 14.0) % 604_800.0
            else -> m.tow
        }
        var t = w * 604_800.0 + tow
        if (t - now > 302_400) t -= 604_800.0; if (now - t > 302_400) t += 604_800.0
        val key = Math.round(t * 1000) / 1000.0
        Rtk.pickObs(m, pending.getOrPut(key) { HashMap() })
        // ankstesnės epochos baigtos (atėjo naujesnė)
        val bp = basePos ?: return
        while (pending.size > 1) {
            val (tb, map) = pending.pollFirstEntry() ?: break
            Rtk.baseEpoch(tb, map.values.map { it.second }, bp, ::prepare)?.let { baseEps.addLast(it); lastBase = it; if (baseEps.size > 20) baseEps.removeFirst() }
        }
        process()
    }

    // ---- Viena išvestis kitoms programoms ----
    // Pagrindas – programos padėtis be bazės (išlyginta); patvirtintas RTK FIX ją patikslina palaipsniui (τ 2 s), FIX dingus padėtis
    // grįžta palaipsniui (τ 30 s, iki 2 min.); tarp epochų ir trumpai nutrūkus skaičiavimui (iki 30 s) – tęsiama pagal Doplerio greitį.
    @Volatile private var fixOut: PositionSolver.Solution? = null
    @Volatile private var fixOutMs = 0L
    private var oLat = Double.NaN; private var oLon = Double.NaN; private var oH = Double.NaN
    private var oMs = 0L; private var oTargetMs = 0L; private var oFixMs = 0L; private var oFixAcc = 0.0; private var oAcc = 99.0
    @Volatile var outSource = ""
        private set
    private const val TAU_FIX = 2.0
    private const val TAU_RETURN = 30.0
    private const val RETURN_MS = 120_000L
    private const val COAST_MS = 30_000L

    /** Vault paties padėtis (lat, lon, tikslumas m): RTK FIX, kitaip programos padėtis; šviežia ≤ 2,5 s; lusto fiksai nenaudojami. */
    /** Sava (šio prietaiso) vieta – be suliejimo. */
    fun selfPos(now: Long = System.currentTimeMillis()): DoubleArray? {
        fixOut?.takeIf { now - fixOutMs < 2_500L }?.let { return doubleArrayOf(it.lat, it.lon, it.hacc) }
        sppLast?.takeIf { now - sppMs < 2_500L }?.let { return doubleArrayOf(it.lat, it.lon, it.hacc) }
        return null
    }
    fun ownPos(now: Long = System.currentTimeMillis()): DoubleArray? {
        // suliejimas: žymeklis pagal kitą prietaisą (pvz. telefoną su stipresniais signalais ir L5), kol jo vieta šviežia
        if (PeerLink.use) PeerLink.pos(now)?.let { return it }
        fixOut?.takeIf { now - fixOutMs < 2_500L }?.let { return doubleArrayOf(it.lat, it.lon, it.hacc) }
        sppLast?.takeIf { now - sppMs < 2_500L }?.let { return doubleArrayOf(it.lat, it.lon, it.hacc) }
        return null
    }

    private fun outTick(now: Long) {
        if (!MockLoc.armed) { oLat = Double.NaN; return }
        val dt = if (oMs == 0L) 1.0 else ((now - oMs) / 1000.0).coerceIn(0.0, 5.0)
        oMs = now
        // prognozė pagal Doplerio greitį (stovint – be dreifo)
        val v = velocity()
        if (!oLat.isNaN() && v != null && (v.speedH >= 0.3 || moving)) {
            val c = Math.toRadians(v.courseDeg)
            oLat += v.speedH * kotlin.math.cos(c) * dt / 111_320.0
            oLon += v.speedH * kotlin.math.sin(c) * dt / (111_320.0 * kotlin.math.cos(Math.toRadians(oLat)))
            oH += v.vUp * dt
        }
        val fix = fixOut?.takeIf { now - fixOutMs < 2_500L }
        val spp = sppLast?.takeIf { now - sppMs < 2_500L }
        val target: PositionSolver.Solution; val tau: Double; val tAcc: Double; val src: String
        when {
            fix != null -> { target = fix; tau = TAU_FIX; tAcc = fix.hacc; oFixMs = now; oFixAcc = fix.hacc; src = "RTK FIX" }
            spp != null && now - oFixMs < RETURN_MS -> {
                target = spp; tau = TAU_RETURN
                tAcc = minOf(spp.hacc, oFixAcc + 0.1 * (now - oFixMs) / 1000.0); src = "po RTK FIX (grįžtama palaipsniui)"
            }
            spp != null -> { target = spp; tau = 3.0; tAcc = spp.hacc; src = "programa ($sppSource)" }
            else -> {
                // nėra naujo sprendinio: tęsiama pagal greitį iki COAST_MS, toliau – vieta grąžinama lustui (sargas)
                if (oLat.isNaN() || now - oTargetMs > COAST_MS) return
                oAcc += 0.5 * dt
                MockLoc.push(PositionSolver.Solution(oLat, oLon, oH, 0, oAcc, DoubleArray(3)), "tęsiama pagal greitį")
                outSource = "tęsiama pagal greitį"; return
            }
        }
        oTargetMs = now
        val d = if (oLat.isNaN()) Double.MAX_VALUE else PositionSolver.horizDist(oLat, oLon, target.lat, target.lon)
        if (oLat.isNaN() || d > 100.0) { oLat = target.lat; oLon = target.lon; oH = target.h }     // pradžia arba didelis tikras pokytis
        else {
            val k = (dt / tau).coerceIn(0.0, 1.0)
            oLat += k * (target.lat - oLat); oLon += k * (target.lon - oLon); oH += k * (target.h - oH)
        }
        oAcc = maxOf(tAcc, PositionSolver.horizDist(oLat, oLon, target.lat, target.lon), 0.05)
        outSource = src
        MockLoc.push(PositionSolver.Solution(oLat, oLon, oH, target.sats, oAcc, target.ecef), src)
    }

    /** Prietaiso matavimai (veikla ir paslauga – pasikartojimai praleidžiami). */
    @Synchronized
    fun onMeasurements(event: GnssMeasurementsEvent) {
        lastMeasMs = System.currentTimeMillis()
        if (event.clock.timeNanos == lastClockNs) return
        lastClockNs = event.clock.timeNanos
        val text = SessionFiles.RAW_HEADER + RawRecorder.lines(event).joinToString("\n") + "\n"
        val eps = ArrayList<Sp3V5.Ep>()
        Sp3V5.readRaw(java.io.BufferedReader(java.io.StringReader(text)), glo = true) { eps.add(it) }
        eps.lastOrNull()?.let { spp(it) }
        if (enabled) {
            rover.addAll(eps)
            while (rover.size > 20) rover.removeFirst()
            process()
        }
        outTick(System.currentTimeMillis())
    }

    /** Programos sprendinys be bazės (SP3 orbitos, slenkstis CnoMask) – perduodamas kitoms programoms, kai nėra gero RTK. */
    @Volatile var sppLast: PositionSolver.Solution? = null
        private set
    @Volatile private var sppMs = 0L
    fun lastSppMs() = sppMs
    private var sppIn: Set<String> = emptySet()
    /** „Čia žemė“ matavimas ką tik baigtas (UI pasiima ir nuima). */
    @Volatile var groundDone = false
    /**
     * Pseudoatstumų glodinimas pagal Doplerį (Hatch, langas 20 s – telefonų Doppler ilgiau kaupia paklaidą): atstumo pokytis tarp epochų imamas iš Doplerio (tikslus,
     * mažai triukšmo), o pats atstumas – vis lėčiau vidurkinamas kodas. Fazė (ADR) nenaudojama – planšetėje ji kabinoje trūkinėja.
     * Šuolis (kodas − integruotas Doppler nesutampa) ar > 1,5 s pertrauka – palydovo glodinimas pradedamas iš naujo.
     */
    /** Kalmano filtras išlygintai padėčiai (VaultKf); kfRaw – nelyginti pseudoatstumai (Doppler jau filtre). */
    @Volatile var kfOn = true
    @Volatile var kfRaw = false
    private val kf = VaultKf()
    /** Ramus žymeklis stovint (ZUPT, „greitis = 0“ Kalmano filtre) – nustatymų varnelė. */
    var zupt: Boolean
        get() = kf.zupt
        set(v) { kf.zupt = v }
    fun kfResets() = kf.resets
    /** Glodinimas pagal fazę (ADR), kai ji tvarkinga – bandymui (prop „adr.spp“, numatyta išjungta). */
    private val ADR_SPP = System.getProperty("adr.spp") == "true"
    private val sppSmooth = Sp3V5.Smoother(doppler = true, useAdr = false, dopWindow = 60, adrEpoch = ADR_SPP)
    /** L5 / E5a / B2a kodo glodinimas (atskiras – kitas dažnis, kitas imtuvo poslinkis). */
    private val sppSmooth5 = Sp3V5.Smoother(doppler = true, useAdr = false, dopWindow = 60)
    /**
     * L5 pirmumas: palydovams su L5 / E5a / B2a signalu programos padėtis naudoja jį vietoj L1 – jo kodas 10× ilgesnis,
     * atspindžiai (kabina, pastatai) jį iškreipia daug mažiau. Planšetė (MT6686) L5 neteikia – jai nieko nekeičia.
     */
    object L5Pref { @Volatile var enabled = true; @Volatile var lastUsed = 0; @Volatile var lastOf = 0 }
    /** BeiDou B1C: palydovams, kurių B1I nėra ar per silpnas, naudojamas B1C su savu imtuvo laikrodžiu (ataskaitai – kiek panaudota). */
    object B1cUse { @Volatile var enabled = (System.getProperty("b1c") ?: "true") == "true"; @Volatile var lastUsed = 0; @Volatile var lastOf = 0 }
    private val sppSmoothC = Sp3V5.Smoother(doppler = true, useAdr = false, dopWindow = 60)
    /** C/N0 glodinimas: lusto C/N0 įverčio triukšmas nebetrukdo slenksčio ir svorių sprendimams. */
    private val cnoS = CnoSmooth(CnoSmooth.SPP_TAU)
    /** Palydovai su faze RTK skaičiavime (šviežia – iki 5 s); tušti – RTK neveikia. */
    fun phaseIds(): Set<String> = if (enabled && System.currentTimeMillis() - lastMs < 5_000L) engine.lastPhaseIds else emptySet()
    /** Paskutinė programos padėtis skaičiuota su žinomu aukščiu. */
    @Volatile var sppHeightCon = false
    /** Kiek BeiDou palydovų paskutinėje epochoje pridėta iš BRDC (SP3 jų neturi). */
    @Volatile var bdsFromBrdc = 0
    /** Kiek GPS / Galileo palydovų paskutinėje epochoje pridėta iš BRDC, nes SP3 jų neturi. */
    @Volatile var gpsGalFromBrdc = 0
        private set

    /** Silpni palydovai (slenkstis − SOFT_DB … slenkstis) neišmetami, o naudojami su mažu svoriu (patalpoje kitaip lieka per mažai). */
    const val SOFT_DB = 6.0
    /** Silpnų (< slenksčio) palydovų svoris; prop „weak.w“ – tik pakartojimui. */
    val WEAK_W = System.getProperty("weak.w")?.toDoubleOrNull() ?: 0.3
    fun softMin() = maxOf(CnoMask.min - SOFT_DB, 12.0)
    /**
     * Zenito taisyklė: palydovai aukščiau ZEN_EL° (pagal lusto praneštą aukštį virš horizonto) signalo stiprumo slenksčiu netildomi ir
     * jų svoris nemažinamas – virš galvos esantis palydovas matomas virš pastatų, jo signalas tiesioginis net kai silpnas
     * (pastato kampo įrašas 2026-12-06: 70–74° palydovų klaida ±0–1,5 m, kai 22 dB-Hz). 0 – taisyklė išjungta.
     */
    val ZEN_EL = System.getProperty("zen.el")?.toDoubleOrNull() ?: 70.0
    /** Palydovų aukščiai virš horizonto iš GnssStatus (raktas „GPS12“), atnaujinami kas sekundę. */
    @Volatile var elevOf: Map<String, Float> = emptyMap()
    private fun zenith(key: String) = ZEN_EL > 0 && (elevOf[key] ?: 0f) >= ZEN_EL
    @Volatile var zenKept = 0
    @Volatile var weakUsed = 0
    /** Kiek palydovų paskutinėje epochoje sumažintas svoris pagal išmoktą kabinos / aplinkos žemėlapį. */
    @Volatile var mapWeighted = 0
    /** Stebima sklaida stovint (m): neišlygintos ir išlygintos padėties RMS apie medianą per 2 min. */
    private var dopMoveN = 0
    @Volatile var lastRawScatter = 0.0
    private var accPrev = 0.0; private var accPrevMs = 0L
    /** Kiek kartų per sekundę rodoma paklaida gali sumažėti (0 – be ribos). Prop „acc.decay“ – tik pakartojimui. */
    private val ACC_DECAY = System.getProperty("acc.decay")?.toDoubleOrNull() ?: 0.97
    @Volatile var lastOutScatter = 0.0
    private val rawWin = ArrayDeque<DoubleArray>(); private val outWin = ArrayDeque<DoubleArray>()
    /** Rodomo tikslumo apatinė riba: išlygintos padėties nuotolis nuo pastarųjų 30 s neišlygintų padėčių medianos (m). */
    @Volatile var lastOutDev = 0.0; private set
    private fun rawMedianDev(now: Long, lat: Double, lon: Double): Double {
        val r = rawWin.filter { now - it[0] <= 30_000.0 }
        if (r.size < 10) return 0.0
        val la = r.map { it[1] }.sorted()[r.size / 2]; val lo = r.map { it[2] }.sorted()[r.size / 2]
        return PositionSolver.horizDist(la, lo, lat, lon)
    }
    private fun scat(w: ArrayDeque<DoubleArray>, now: Long, lat: Double, lon: Double, moving: Boolean) {
        if (moving) { w.clear(); return }
        w.addLast(doubleArrayOf(now.toDouble(), lat, lon))
        while (w.isNotEmpty() && now - w.first()[0] > 120_000.0) w.removeFirst()
    }
    private fun scatter(w: ArrayDeque<DoubleArray>): Double {
        if (w.size < 20) return 0.0
        val la = w.map { it[1] }.sorted()[w.size / 2]; val lo = w.map { it[2] }.sorted()[w.size / 2]
        val k = 111_320.0 * kotlin.math.cos(Math.toRadians(la))
        return kotlin.math.sqrt(w.sumOf { ((it[1] - la) * 111_320.0).let { x -> x * x } + ((it[2] - lo) * k).let { x -> x * x } } / w.size)
    }

    /**
     * GLONASS (FDMA) – kiekvienas palydovas siunčia savo dažniu, o imtuvo vėlinimas kiekvienam dažnio kanalui kitoks (lusto
     * dažnių poslinkis, iki keliolikos ar keliasdešimt m). Poslinkis įvertinamas pagal palydovo liekanas (lėtas vidurkis,
     * τ ≈ 120 epochų, tik liekanos < 30 m, kai tokių GLONASS palydovų ≥ 4, riba ±15 m) ir atimamas iš pseudoatstumo. Vidurkis per palydovus – 0 (jį sugeria GLONASS laikrodis).
     */
    object GloBias {
        private val b = HashMap<Int, Double>(); private val n = HashMap<Int, Int>()
        @Synchronized fun of(svid: Int) = if ((n[svid] ?: 0) >= 10) b[svid] ?: 0.0 else 0.0
        @Synchronized fun update(res: Map<Int, Double>) {
            // tik nedidelės liekanos (< 30 m): didesnės – atspindžiai, ne lusto kanalo poslinkis
            val ok = res.filterValues { kotlin.math.abs(it) < 30.0 }
            if (ok.size < 4) return
            val m = ok.values.sorted()[ok.size / 2]
            for ((k, v) in ok) {
                val c = (n[k] ?: 0) + 1; n[k] = c
                val a = 1.0 / minOf(c, 120)
                b[k] = ((b[k] ?: 0.0) + a * (v - m)).coerceIn(-15.0, 15.0)
            }
        }
        @Synchronized fun text(): String {
            val l = b.keys.sorted().filter { (n[it] ?: 0) >= 10 }
            if (l.isEmpty()) return "GLONASS kanalų poslinkiai: dar neįvertinti"
            return "GLONASS kanalų poslinkiai (atimami, m): " + l.joinToString(", ") { "R%02d %+.1f".format(Locale.US, it, b[it]) }
        }
    }
    /** Kiek palydovų panaudojo programos padėtis (šviežia – iki 5 s); null – neskaičiuojama. */
    fun sppUsed(): Int? = sppLast?.takeIf { System.currentTimeMillis() - sppMs < 5_000L }?.sats
    /** Programos padėtyje panaudoti palydovai („GPS12“, „GAL7“…), paskutinio sprendinio. */
    @Volatile var sppUsedKeys: Set<String> = emptySet()
        private set
    /**
     * Kiekvienos palydovo juostos būsena paskutinėje epochoje (raktas „GPS12/L1“, „GPS12/L5“, „BDS37/B1C“ → SatStats priežastis;
     * USED – juosta naudota padėtyje, ALT_BAND – tinkama, bet naudota kita to palydovo juosta): C/N0 grafikui ir jungiklių langui.
     */
    @Volatile var bandStatus: Map<String, Int> = emptyMap()
        private set
    @Volatile var bandStatusMs = 0L
        private set
    private fun constOf(sys: Char) = when (sys) { 'G' -> "GPS"; 'E' -> "GAL"; 'C' -> "BDS"; 'R' -> "GLO"; 'J' -> "QZS"; else -> sys.toString() }

    /**
     * Palydovo aparatūros vėlinimas L1/E1 (s) ir šaltinis: GPS TGD, Galileo BGD(E1,E5b) – iš paties palydovo žinučių, kitaip iš BRDC.
     * SP3 laikrodžiai (kaip ir transliuojamas daugianaris) skirti dviejų dažnių kombinacijai – vieno dažnio vartotojas turi atimti TGD
     * (2026-11 BRDC: GPS −17,7…+6,5 ns, sklaida 6,8 ns ≈ 2 m kiekvienam palydovui; Galileo sklaida ≈ 1,4 m). null – nežinomas.
     */
    fun groupDelay(sys: Char, svid: Int): Pair<Double, String>? {
        val own = when (sys) { 'G' -> BroadcastEph.get(svid)?.tgd; 'E' -> BroadcastEph.galEph(svid)?.tgd; else -> null }
        if (own != null && own != 0.0) return own to "iš paties palydovo"
        if (sys != 'G' && sys != 'E') return null
        val k = Brdc.set?.kep?.get("%c%02d".format(Locale.US, sys, svid))?.firstOrNull { it.tgd != 0.0 } ?: return own?.let { it to "iš paties palydovo" }
        return k.tgd to "iš BRDC"
    }
    /** Ar programa šį palydovą „užtildė“ (neįtraukė į savo padėtį): pagal paskutinį sprendinį, kitaip – pagal signalo slenkstį. */
    fun isMuted(const: String, svid: Int, cn0: Float): Boolean =
        if (System.currentTimeMillis() - sppMs < 5_000L && sppUsedKeys.isNotEmpty()) (const + svid) !in sppUsedKeys else cn0 < CnoMask.min
    /** Greitis ir judėjimo kryptis iš Doplerio (programos sprendinys). */
    @Volatile var velLast: DopplerVel.Vel? = null
        private set
    @Volatile var velMs = 0L
        private set
    fun velocity(): DopplerVel.Vel? = velLast?.takeIf { System.currentTimeMillis() - velMs < 3_000L }

    /** FIX turi sutapti su programos padėtimi be bazės: horizontaliai ≤ max(3 m, 2,5 × jos tikslumo), aukštis ≤ 15 m (kai ji šviežia). */
    private fun sppCheck(x: DoubleArray): String? {
        val s = sppLast ?: return null
        if (System.currentTimeMillis() - sppMs > 15_000L) return null
        val llh = PositionSolver.ecefToLlh(x[0], x[1], x[2])
        val d = PositionSolver.horizDist(s.lat, s.lon, Math.toDegrees(llh[0]), Math.toDegrees(llh[1]))
        // riba – 3 m arba 2,5 × programos padėties tikslumo (KF + PosFilter kabinoje ~1–2 m): 2026-12-03 kabinoje klaidingas FIX (7,3 m nuo
        // krano ašies, kabina – 2 m) buvo 4–5 m nuo programos padėties ir praėjo anksčiau buvusią 10 m ribą
        val lim = maxOf(3.0, 2.5 * s.hacc).coerceAtMost(10.0)
        if (d > lim) return "%.1f m nuo programos padėties be bazės (riba %.1f m)".format(Locale.US, d, lim)
        val dh = llh[2] - s.h
        if (kotlin.math.abs(dh) > 15.0) return "aukštis %+.0f m nuo programos padėties be bazės".format(Locale.US, dh)
        return null
    }

    /** Trumpa RTK pastaba būsenos eilutei: kodėl nėra FIX, ar fazė nutrūksta per dažnai. */
    /** Lustas deklaruoja, kad fazės (ADR) neteikia (GnssCapabilities, Android 14+). */
    @Volatile var chipNoAdr = false
    fun note(): String {
        if (engine.lastFix) return ""
        if (chipNoAdr) return "FIX neįmanomas: šio prietaiso GNSS lustas fazės (ADR) neteikia – tik kodinis DGNSS"
        // kiek fazės matavimų ilgose (≥ 30 s) atkarpose – mediana klaidindavo (daug trumpai mirksinčių palydovų)
        val long = engine.phaseLongShare()
        if (!long.isNaN() && long < 0.3) return "RTK sunkus: tik %.0f %% fazės nenutrūksta ≥ 30 s".format(Locale.US, 100 * long)
        return engine.fixNote
    }

    /** Iš ko skaičiuota programos padėtis: „SP3“ arba „efemeridės iš palydovų“. */
    @Volatile var sppSource = ""
        private set

    /** Sprendinio VDOP pagal panaudotų palydovų kryptis (virš 10°). */
    private fun vdopOf(f: Sp3V5.Fit): Double {
        val x = f.x
        val s = f.sats.mapNotNull { st ->
            val dx = x[0] - st.rp[0]; val dy = x[1] - st.rp[1]; val dz = x[2] - st.rp[2]
            val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            val l = Sp3Solver.look(x, st.rp, rho)
            if (l[4] < Math.toRadians(10.0)) null else CnoMask.S("", 40.0, Math.toDegrees(l[4]), Math.toDegrees(l[3]))
        }
        return CnoMask.vdop(s).let { if (it.isInfinite() || it > 1e6) 30.0 else it }
    }

    /** Sprendinio PDOP pagal panaudotų palydovų kryptis (virš 10°) – geltono žymeklio sąlyga (PosFilter.settled). */
    private fun pdopOf(f: Sp3V5.Fit): Double {
        val x = f.x
        val s = f.sats.filter { f.res.isEmpty() || "%c%02d".format(Locale.US, it.sys, it.svid) in f.res }.mapNotNull { st ->
            val dx = x[0] - st.rp[0]; val dy = x[1] - st.rp[1]; val dz = x[2] - st.rp[2]
            val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            val l = Sp3Solver.look(x, st.rp, rho)
            if (l[4] < Math.toRadians(10.0)) null else CnoMask.S("", 40.0, Math.toDegrees(l[4]), Math.toDegrees(l[3]))
        }
        return CnoMask.pdop(s).let { if (it.isInfinite() || it > 1e6) 30.0 else it }
    }

    private const val MIN_DOF = 2
    private fun spp(ep: Sp3V5.Ep) {
        val now = System.currentTimeMillis()
        // SP3 (tiksliausia), o jei jo nėra ar nebeapima – efemeridės iš palydovų žinučių (ar BRDC): padėtis veikia ir be interneto
        val r = Sp3Live.reader?.takeIf { Sp3Solver.inRange(it, ep.t) }
        // slenkstis su 3 dB histereze kiekvienam palydovui: įeina nuo slenksčio, išeina tik nukritęs 3 dB žemiau –
        // ties slenksčiu mirgantys palydovai nekaitalioja rinkinio (kiekvienas pasikeitimas pastumia padėtį)
        val sm = HashMap<Int, Double>()
        sm.putAll(sppSmooth.applyEpoch(ep.meas.filter { (if (it.sys == 'R') (it.state and Sp3V5.STATE_GLO_TOD_DECODED) else (it.state and Sp3V5.STATE_TOW_DECODED)) != 0 }, ep.t, driftCtl = moving))
        fun pr(m: Sp3V5.M) = sm[m.key] ?: m.pr
        val tsOk = { m: Sp3V5.M -> (if (m.sys == 'R') (m.state and Sp3V5.STATE_GLO_TOD_DECODED) else (m.state and Sp3V5.STATE_TOW_DECODED)) != 0 }
        // tildymas pagal juostas (2026-12-09): kiekviena juosta (L1 ir L5 / E5a / B2a) tikrinama atskirai – silpna juosta
        // nebeužtildo stiprios. Anksčiau silpnas L1 užtildydavo visą palydovą, o palydovai tik su L5 nebuvo naudojami visai
        // (telefono naktinis įrašas namuose: 22 % palydovų-epochų tik su L5, C/N0 p50 23,7 dB-Hz)
        // C/N0 be lusto triukšmo (CnoSmooth, ~3 s) – slenksčiui, svoriams ir ataskaitai; kiekviena juosta atskirai
        fun c1(m: Sp3V5.M) = cnoS.of(m.key.toString() + "/1", m.cn0, ep.t)
        fun c5(m: Sp3V5.M) = cnoS.of(m.key.toString() + "/5", m.cn05, ep.t)
        fun cC(m: Sp3V5.M) = cnoS.of(m.key.toString() + "/C", m.cnC, ep.t)
        fun bandOk(k: String, cn: Double) = cn >= softMin() || (zenith(k) && cn >= 12.0)
        // rankinis tildymas taip pat pagal juostą (C/N0 grafiko jungikliai): užtildyta L1 nekeičia L5 ir atvirkščiai
        fun ok1(m: Sp3V5.M) = !m.only5 && !m.onlyC && tsOk(m) && bandOk(constOf(m.sys) + m.svid, c1(m)) && !ManualMute.hasBand(constOf(m.sys) + m.svid, "L1")
        fun ok5(m: Sp3V5.M) = L5Pref.enabled && m.pr5 != null && bandOk(constOf(m.sys) + m.svid, c5(m)) && !ManualMute.hasBand(constOf(m.sys) + m.svid, "L5")
        // BeiDou B1C (2026-12-09, planšetė kabinoje: 29 % BeiDou palydovų-epochų tik su B1C, C/N0 p50 26,8 dB-Hz) – naudojamas, kai B1I netinka
        fun okC(m: Sp3V5.M) = B1cUse.enabled && m.prC != null && bandOk(constOf(m.sys) + m.svid, cC(m)) && !ManualMute.hasBand(constOf(m.sys) + m.svid, "B1C")
        val cand = (if (L5Pref.enabled) ep.meas + ep.only5 else ep.meas) + (if (B1cUse.enabled) ep.onlyC else emptyList())
        val smC: Map<Int, Double> = if (!B1cUse.enabled) emptyMap() else sppSmoothC.applyEpoch(
            cand.filter { okC(it) && !ok1(it) }
                .map { m -> Sp3V5.M(m.sys, m.svid, m.prC!!, cC(m), m.state, m.mp, null, 0, m.prr) }, ep.t, driftCtl = moving)
        val sm5: Map<Int, Double> = if (!L5Pref.enabled) emptyMap() else sppSmooth5.applyEpoch(
            cand.filter { ok5(it) }
                .map { m -> Sp3V5.M(m.sys, m.svid, m.pr5!!, c5(m), m.state, m.mp, null, 0, m.prr) }, ep.t, driftCtl = moving)
        // GLONASS įtrauktas (GSDC 2023: Pixel 7 Pro p50 2,9 → 2,6 m, p95 8,8 → 5,9 m; S22 Ultra 5,2 → 5,0 m), svoris /4 (Sp3V5.GLO_W)
        // kodėl palydovas nenaudojamas (kortelei ir ataskaitai): pirmas atmetimo žingsnis; „silpnas“ – tik kai silpnos visos juostos
        val why = HashMap<String, Int>()
        val cn0s = HashMap<String, Double>()
        for (m in cand) {
            val k = constOf(m.sys) + m.svid
            cn0s[k] = maxOf(if (m.only5 || m.onlyC) 0.0 else c1(m), if (m.pr5 != null) c5(m) else 0.0, if (m.prC != null) cC(m) else 0.0)
            why[k] = when {
                (m.only5 || m.onlyC || !tsOk(m)) && !(L5Pref.enabled && m.pr5 != null) && !(B1cUse.enabled && m.prC != null) -> SatStats.NO_TIME
                SatHealth.bad(m.sys, m.svid) -> SatStats.UNHEALTHY
                ManualMute.has(k) -> SatStats.MANUAL
                !ok1(m) && !ok5(m) && !okC(m) -> if (ManualMute.BANDS.any { ManualMute.hasBand(k, it) }) SatStats.MANUAL else SatStats.WEAK
                else -> SatStats.NO_ORBIT   // patikslinama po sprendimo
            }
        }
        // kuri palydovo juosta (-os) pateko į galutinį stebėjimų rinkinį; užpildoma, kai jis sudarytas
        var chosen: Map<String, List<String>> = emptyMap()
        fun pubBands() {
            val out = HashMap<String, Int>()
            for (m in cand) {
                val k = constOf(m.sys) + m.svid
                val satWhy = why[k] ?: continue
                fun st(band: String, own: Int?): Int = when {
                    satWhy == SatStats.UNHEALTHY -> SatStats.UNHEALTHY
                    ManualMute.hasBand(k, band) -> SatStats.MANUAL
                    own != null -> own
                    band in (chosen[k] ?: emptyList()) -> satWhy
                    chosen[k]?.isNotEmpty() == true -> SatStats.ALT_BAND
                    else -> satWhy
                }
                if (!m.only5 && !m.onlyC) out["$k/L1"] = st("L1", if (!tsOk(m)) SatStats.NO_TIME else if (!bandOk(k, c1(m))) SatStats.WEAK else null)
                if (m.pr5 != null) out["$k/L5"] = st("L5", if (!L5Pref.enabled) SatStats.NOT_SYS else if (!bandOk(k, c5(m))) SatStats.WEAK else null)
                if (m.prC != null) out["$k/B1C"] = st("B1C", if (!B1cUse.enabled) SatStats.NOT_SYS else if (!bandOk(k, cC(m))) SatStats.WEAK else null)
            }
            bandStatus = out; bandStatusMs = now
        }
        fun flush(all: Int) {
            for (k in why.keys.toList()) if (why[k] == SatStats.NO_ORBIT) why[k] = all
            SatStats.epoch(now, CnoMask.min, why.map { Triple(it.key, it.value, Double.NaN) }, cn0s)
            pubBands()
        }
        fun l1Ob(m: Sp3V5.M) = Sp3V5.Ob(m.sys, m.svid, pr(m) - (if (m.sys == 'R') GloBias.of(m.svid) else 0.0), c1(m), m.prr)
        fun cOb(m: Sp3V5.M) = smC[m.key]?.let { pc -> Sp3V5.Ob(m.sys, m.svid, pc, cC(m), m.prr, b1c = true) }
        val obs0 = cand.filter { !SatHealth.bad(it.sys, it.svid) && !ManualMute.has(constOf(it.sys) + it.svid) && (ok1(it) || it.key in sm5 || it.key in smC) }
            .also { l -> sppIn = l.map { it.sys.toString() + it.svid }.toSet() }
            .mapNotNull { m -> (if (DualFreq.enabled && ok1(m)) DualFreq.iono(m, ep.t) else null)?.let { i -> Sp3V5.Ob(m.sys, m.svid, pr(m) - i, c1(m), m.prr, ifree = true) }
                ?: sm5[m.key]?.let { p5 -> Sp3V5.Ob(m.sys, m.svid, p5, c5(m), m.prr, l5 = true) }
                ?: (if (ok1(m)) l1Ob(m) else cOb(m)) }
            .let { l ->
                // L1+L5 palydovams reikia savo laikrodžio – verta tik kai sistemoje jų ≥ 3, kitaip lieka įprastas L1 su Klobuchar;
                // palydovas be tinkamo L1 (tik L5 arba L1 silpnas) tokiu atveju – B1C (BeiDou), kitaip nenaudojamas
                val few = l.filter { it.ifree || it.l5 }.groupingBy { it.sys }.eachCount().filterValues { it < 3 }.keys
                val l2 = l.mapNotNull { o -> if ((o.ifree || o.l5) && o.sys in few) cand.firstOrNull { it.sys == o.sys && it.svid == o.svid }?.let { m -> if (ok1(m)) l1Ob(m) else cOb(m) } else o }
                // B1C taip pat savas laikrodis – verta tik kai jų ≥ 3
                val fewC = l2.count { it.b1c } < 3
                if (fewC) l2.filter { !it.b1c } else l2
            }
        // praleisti dėl „< 3 juostos palydovų“ – ne „nėra orbitos“ (taip rodydavo kortelė ir ataskaita)
        for (m in cand) { val k = constOf(m.sys) + m.svid
            if (why[k] == SatStats.NO_ORBIT && obs0.none { it.sys == m.sys && it.svid == m.svid }) why[k] = SatStats.FEW_BAND }
        // gyvas DGNSS: bazės (NTRIP) kodo liekana kiekvienam GPS / Galileo palydovui, L1 ir L5 / E5a – orbitų, palydovų laikrodžių,
        // jonosferos ir troposferos klaidos (~1–3 m) išnyksta. Naudojama, kai pataisytų palydovų ≥ 6 (tada tik jie – savas laikrodis)
        val bE = lastBase?.takeIf { (DgnssLive.enabled || PointMeasure.active) && ep.t - it.t in -2.0..30.0 }
        val dObs = if (bE == null) emptyList() else ep.meas.filter { m -> (m.sys == 'G' || m.sys == 'E') && obs0.any { it.sys == m.sys && it.svid == m.svid } }.mapNotNull { m ->
            val b = bE.obs["%c%02d".format(Locale.US, m.sys, m.svid)] ?: return@mapNotNull null
            val p5 = sm5[m.key]
            if (p5 != null && !b.rc5.isNaN()) Sp3V5.Ob(m.sys, m.svid, p5 - b.rc5, c5(m), m.prr, l5 = true, dgnss = true)
            else if (!b.rc.isNaN() && ok1(m)) Sp3V5.Ob(m.sys, m.svid, pr(m) - b.rc, c1(m), m.prr, dgnss = true) else null
        }
        val obs = if (dObs.size >= 6) dObs else obs0
        // koordinačių sistema: DGNSS pataisos skaičiuojamos su bazės (NTRIP, ETRS89) koordinatėmis, todėl DGNSS sprendinys jau ETRS89;
        // be DGNSS (SP3 / efemeridės) – ITRF. Anksčiau DGNSS sprendinys buvo dar kartą perskaičiuojamas ITRF → ETRS89 (~1 m dvigubai, 2026-12-10)
        val inEtrs = obs === dObs
        chosen = obs.associate { o -> (constOf(o.sys) + o.svid) to (if (o.ifree) listOf("L1", "L5") else if (o.l5) listOf("L5") else if (o.b1c) listOf("B1C") else listOf("L1")) }
        // DGNSS režime neįtraukti palydovai – ne „nėra orbitos“ (2026-12-01 ataskaitoje BeiDou ~95 % taip klaidingai pažymėti)
        if (obs === dObs) for (o in obs0) if (dObs.none { it.sys == o.sys && it.svid == o.svid }) why[constOf(o.sys) + o.svid] = SatStats.NO_DGNSS
        DgnssLive.used = if (dObs.size >= 6) dObs.size else 0; DgnssLive.usedL5 = if (dObs.size >= 6) dObs.count { it.l5 } else 0
        DgnssLive.ageS = bE?.let { ep.t - it.t } ?: Double.NaN
        DualFreq.lastUsed = obs.count { it.ifree }; DualFreq.lastTotal = obs.size
        L5Pref.lastUsed = obs.count { it.l5 }; L5Pref.lastOf = obs.size
        B1cUse.lastUsed = obs.count { it.b1c }; B1cUse.lastOf = obs.count { it.sys == 'C' }
        // SP3 keliu – aparatūros vėlinimo pataisa (transliuojamų efemeridžių kelias ją jau turi laikrodyje)
        var tgdN = 0
        val obsSp3 = if (r == null) obs else obs.map { o ->
            if (o.ifree || o.dgnss) o
            // L5 / E5a: vėlinimas γ·TGD (TGD apibrėžtas L1; 2026-12-01 įraše liekanos 10,2 → 9,8 m, nuo lusto 8,5 → 7,5 m), ne L1 TGD ir ne be jo
            else if (o.l5) (if (o.sys == 'G' || o.sys == 'E') groupDelay(o.sys, o.svid)?.let { g -> tgdN++; Sp3V5.Ob(o.sys, o.svid, o.pr - C * DualFreq.GAMMA * g.first, o.cn0, o.prr, l5 = true) } else null) ?: o
            else groupDelay(o.sys, o.svid)?.let { g -> tgdN++; Sp3V5.Ob(o.sys, o.svid, o.pr - C * g.first, o.cn0, o.prr) } ?: o
        }
        SatStats.tgdN = tgdN; SatStats.tgdOf = obs.count { (it.sys == 'G' || it.sys == 'E') && !it.ifree }
        val rx = sppLast?.ecef
        val hd = heading?.takeIf { HeadingTrust.trusted }
        var mapW = 0; var nlosN = 0
        // pastatų šešėlis: užstoti palydovai (pagal OSM kontūrus nuo išlygintos vietos) – mažesnis svoris; ne daugiau kaip pusė palydovų
        val shadowOn = rx != null && BuildingShadow.enabled && sppLast?.let { BuildingShadow.prepare(it.lat, it.lon, KnownHeight.agl ?: 1.2); BuildingShadow.ready } == true
        fun shadowed(l: List<Sp3V5.SatEp>): Set<Sp3V5.SatEp> {
            if (!shadowOn || rx == null) return emptySet()
            val b = l.filter { s0 ->
                val dx = s0.pos[0] - rx[0]; val dy = s0.pos[1] - rx[1]; val dz = s0.pos[2] - rx[2]
                val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
                rho > 1e6 && Sp3Solver.look(rx, s0.pos, rho).let { lk -> BuildingShadow.blocked((Math.toDegrees(lk[3]) + 360.0) % 360.0, Math.toDegrees(lk[4])) }
            }.toSet()
            BuildingShadow.note(b.size, l.size)
            return if (b.size > l.size / 2) emptySet() else b
        }
        fun weak(l: List<Sp3V5.SatEp>) = l.also { all -> val sh = shadowed(all); all.forEach { if (it in sh) it.shadow = true }
            zenKept = all.count { it.cn0 < CnoMask.min && zenith(constOf(it.sys) + it.svid) } }.onEach {
            it.wMul = if (it.cn0 < CnoMask.min && !zenith(constOf(it.sys) + it.svid)) WEAK_W else 1.0
            // išmoktas kabinos / aplinkos žemėlapis: iš atspindžių krypčių – svoris ×0,15, iš užstotų – ×0,4
            if (rx != null && CabinMap.useInSpp) {
                val dx = it.pos[0] - rx[0]; val dy = it.pos[1] - rx[1]; val dz = it.pos[2] - rx[2]
                val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
                if (rho > 1e6) {
                    val lk = Sp3Solver.look(rx, it.pos, rho)
                    val k = CabinMap.sppWeight(Math.toDegrees(lk[3]).let { a -> (a + 360.0) % 360.0 }, Math.toDegrees(lk[4]), hd)
                    if (k < 1.0) { it.wMul *= k; mapW++ }
                }
            }
            // savaime besimokantis atspindžių klasifikatorius (kai išmokęs)
            it.wMul *= CabinLearn.weight(it.sys, it.svid)
            // pastovus didelis to paties ženklo nuokrypis silpnam palydovui – atspindys
            NlosBias.weight("%c%02d".format(Locale.US, it.sys, it.svid), it.cn0).let { w -> if (w < 1.0) { it.wMul *= w; nlosN++ } }
            if (it.shadow) it.wMul *= BuildingShadow.W
        }
        fun fit(hc: Sp3V5.HCon?) = try {
            if (r != null) {
                // SP3 (CODE) turi tik GPS, GLONASS ir Galileo – BeiDou palydovai pridedami iš transliuojamų efemeridžių (BRDC),
                // su savo laikrodžio poslinkiu (isb): daugiau palydovų ir geresnė geometrija
                val sp = Sp3V5.prepare(ep.week * 604_800.0 + ep.tow, obsSp3, r)
                val have = sp.map { it.sys to it.svid }.toSet()
                val bds = prepareBroadcast(ep.t, obs.filter { it.sys == 'C' && (it.sys to it.svid) !in have })
                bdsFromBrdc = bds.size
                // GPS / Galileo palydovai, kurių SP3 neturi (2026-12-09: CODE ultra be G32, o BRDC jis sveikas, 31,7 dB-Hz – 98 % „nėra orbitos“),
                // – iš transliuojamų efemeridžių; tas pats sistemos laikrodis (BRDC laikrodžio paklaida ~1–2 m, sveikata tikrinama anksčiau)
                val fill = prepareBroadcast(ep.t, obs.filter { (it.sys == 'G' || it.sys == 'E') && (it.sys to it.svid) !in have })
                gpsGalFromBrdc = fill.size
                Sp3V5.solveSats(ep.tow, weak(sp + bds + fill), isb = true, raim = true, hCon = hc)
            }
            else Sp3V5.solveSats(ep.tow, weak(prepareBroadcast(ep.t, obs)), isb = true, raim = true, hCon = hc)
        } catch (_: Exception) { null }
        // žinomas aukštis (įvestas ranka): kai palydovų pakanka – patikra, ar jis čia tinka (be barometro kitaip nežinoma)
        val free = if (obs.size >= 6 && (KnownHeight.deviceMsl() != null || (Crane.sppOn && Crane.geoValid) || KnownPos.valid)) fit(null)?.also {
            if (KnownHeight.deviceMsl() != null) KnownHeight.checkFree(it.sol.lat, it.sol.lon, it.sol.h, vdopOf(it))
            // ašis ir žinoma vieta – ETRS89, laisva padėtis – ITRF: lyginama perskaičiavus
            val fe = if (Etrs.enabled && !inEtrs) Etrs.llh(Etrs.yearOf(now), it.sol.lat, it.sol.lon, it.sol.h) else doubleArrayOf(it.sol.lat, it.sol.lon, it.sol.h)
            Crane.checkFree(fe[0], fe[1], it.sol.hacc)
            KnownPos.checkFree(fe[0], fe[1], now, Steps.walking(), Steps.count > 0)
        } else null
        // pradinis taškas apribojimams: paskutinė padėtis, laisva padėtis, RTK, žinomo aukščio vieta arba (tik krano apribojimas) šalia ašies –
        // kitaip po ilgesnės pertraukos be žinomos vietos kabinoje (< 5 palydovų) padėtis nebeatsirasdavo
        val ref = sppLast?.takeIf { now - sppMs < 60_000L }?.let { it.lat to it.lon } ?: free?.let { it.sol.lat to it.sol.lon }
            ?: last?.takeIf { now - lastMs < 60_000L }?.let { it.lat to it.lon } ?: KnownHeight.lastLatLon()
            ?: (if (Crane.sppOn && Crane.geoValid) (Crane.lat + 1e-5) to Crane.lon else null)
        // žinomas aukštis ir (jei nustatytas) krano apskritimas aplink bokšto ašį
        // taško matavimas (kita vieta) – be krano, žinomo aukščio ir žinomos vietos apribojimų
        // lusto padėtis (ChipFix) – papildomas matavimas, kai žinoma vieta neįvesta (lustas turi savo vidinį atspindžių mažinimą);
        // po judesio (kranas sukasi, planšetė nešama) – nenaudojama, kol lustas pats nepajuda
        ChipFix.noteMotion(System.currentTimeMillis(), moving, yawGyro)
        val hc = if (PointMeasure.active) null else ChipFix.sppConstraint(KnownPos.sppConstraint(Crane.sppConstraint(ref?.let { KnownHeight.constraint(it.first, it.second) }, ref?.first, ref?.second),
            sppLast?.h ?: KnownHeight.deviceMsl() ?: 0.0, itrf = !inEtrs), System.currentTimeMillis(), sppLast?.h ?: 0.0, etrs = inEtrs)
        if (obs.size < (if (hc != null) 3 else 5)) { AppDiag.noPos(obs.size); flush(SatStats.NO_FIX); sppUsedKeys = emptySet(); return }
        val f = (if (hc != null) fit(hc) else free ?: fit(null)) ?: run { AppDiag.noPos(obs.size); flush(SatStats.NO_FIX); sppUsedKeys = emptySet(); return }
        try { CmReady.update(ep.t, ep.meas, f.res.keys, lastBase?.takeIf { ep.t - it.t in -2.0..30.0 }?.obs?.keys) } catch (_: Exception) {}
        // A/B: be žemėlapio (tie patys palydovai, svoriai tik pagal signalo stiprumą) ir, DGNSS režime, be DGNSS (tik transliuojamų efemeridžių kelias)
        try {
            val noMap = f.sats.map { s -> Sp3V5.SatEp(s.sys, s.svid, s.pos, s.vel, s.prc, s.tau0, s.cn0, s.clkDrift, s.prr).also {
                it.ifree = s.ifree; it.l5 = s.l5; it.dgnss = s.dgnss; it.b1c = s.b1c; it.wMul = if (s.cn0 < CnoMask.min) WEAK_W else 1.0 } }
            val fNoMap = Sp3V5.solveSats(ep.tow, noMap, isb = true, raim = true, hCon = hc)
            val fNoDg = if (obs !== dObs || r != null) null else
                Sp3V5.solveSats(ep.tow, prepareBroadcast(ep.t, obs0).onEach { it.wMul = if (it.cn0 < CnoMask.min) WEAK_W else 1.0 }, isb = true, raim = true, hCon = hc)
            // patikimas variantas (be žemėlapio): Huber 1,0 + lusto neapibrėžtis kaip papildoma dispersija + GLONASS ×0,2 (liekanų RMS ~2,4× didesnis nei kitų sistemų)
            val unc = ep.meas.associateBy { it.key }
            val rob = f.sats.map { s -> Sp3V5.SatEp(s.sys, s.svid, s.pos, s.vel, s.prc, s.tau0, s.cn0, s.clkDrift, s.prr).also {
                it.ifree = s.ifree; it.l5 = s.l5; it.dgnss = s.dgnss; it.b1c = s.b1c
                it.wMul = (if (s.cn0 < CnoMask.min) WEAK_W else 1.0) * (if (s.sys == 'R') 0.2 else 1.0)
                unc[s.sys.code * 1000 + s.svid]?.uncNs?.takeIf { u -> !u.isNaN() }?.let { u -> it.extraVar = (0.3 * u) * (0.3 * u) } } }
            val fRob = Sp3V5.solveSats(ep.tow, rob, isb = true, raim = true, hCon = hc, huber = 1.0)
            // švelnus žemėlapis: žemėlapio / klasifikatoriaus svorio sumažinimas ×0,6 (atspindžiai ×0,15 → ×0,49), o jei sumažinta > 60 %
            // palydovų – tik ×0,3 (kabinoje beveik visas dangus „atspindžiai“, griežti svoriai sugriauna geometriją)
            val mf = f.sats.map { s -> val base = if (s.cn0 < CnoMask.min) WEAK_W else 1.0; (s.wMul / base).coerceIn(0.0, 1.0) }
            val sf = if (mf.count { it < 0.9 } > 0.6 * mf.size) 0.3 else 0.6
            val soft = f.sats.mapIndexed { i, s -> Sp3V5.SatEp(s.sys, s.svid, s.pos, s.vel, s.prc, s.tau0, s.cn0, s.clkDrift, s.prr).also {
                it.ifree = s.ifree; it.l5 = s.l5; it.dgnss = s.dgnss; it.b1c = s.b1c
                it.wMul = (if (s.cn0 < CnoMask.min) WEAK_W else 1.0) * (1.0 - (1.0 - mf[i]) * sf) } }
            val fSoft = Sp3V5.solveSats(ep.tow, soft, isb = true, raim = true, hCon = hc)
            abLog(ep.timeMs, f, fNoMap, fNoDg, fRob, fSoft)
        } catch (_: Exception) {}
        // kabinos mokymasis be RTK: laukiamas signalas, kodo–fazės (Doplerio) paklaida, klasifikatoriaus pavyzdžiai iš žinomos vietos
        try {
            val rx0 = f.sol.ecef
            val byKey = ep.meas.associateBy { it.key }
            val ls = f.sats.mapNotNull { s0 ->
                if (s0.b1c) return@mapNotNull null                       // B1C – ne B1I matavimas
                val m = byKey[s0.sys.code * 1000 + s0.svid] ?: return@mapNotNull null
                val dx = s0.pos[0] - rx0[0]; val dy = s0.pos[1] - rx0[1]; val dz = s0.pos[2] - rx0[2]
                val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz); if (rho < 1e6) return@mapNotNull null
                val lk = Sp3Solver.look(rx0, s0.pos, rho)
                val adrOk = m.adr != null && (m.adrState and Sp3V4.ADR_VALID) != 0 && (m.adrState and (Sp3V4.ADR_RESET or Sp3V4.ADR_CYCLE_SLIP)) == 0
                CabinLearn.Sat(m.sys, m.svid, (Math.toDegrees(lk[3]) + 360.0) % 360.0, Math.toDegrees(lk[4]), m.cn0, m.pr, if (adrOk) m.adr else null, m.prr,
                    f.res["%c%02d".format(java.util.Locale.US, m.sys, m.svid)])
            }
            CabinLearn.epoch(ep.t, ls, hc != null && (cabinFollow || KnownPos.active), hd)
        } catch (_: Exception) {}
        // „Čia žemė“: matuojama programos padėtimi be aukščio apribojimo
        if (KnownHeight.gMeasuring) (if (hc == null) f else free ?: fit(null))?.let {
            if (KnownHeight.groundSample(now, it.sol.lat, it.sol.lon, it.sol.h, false, Steps.walking())) groundDone = true
        }
        sppHeightCon = hc != null && !hc.h0.isNaN()
        sppSource = if (r != null) "SP3" else "efemeridės iš palydovų"
        AppDiag.orbit(r != null)
        // ITRF (SP3 / efemeridės) → ETRS89 (LKS-94 pagrindas: Lietuvos žemėlapiai, LitPOS, geodeziniai punktai), ~1 m Lietuvoje
        val tY = Etrs.yearOf(now)
        fun toE(x: PositionSolver.Solution) = if (!Etrs.enabled || inEtrs) x else Etrs.llh(tY, x.lat, x.lon, x.h).let { e -> PositionSolver.Solution(e[0], e[1], e[2], x.sats, x.hacc, x.ecef) }
        val fs = toE(f.sol)
        // perteklius = matavimai − nežinomieji (3 koordinatės + po laikrodį kiekvienai sistemai; žinomas aukštis – +1 matavimas).
        // Kai < MIN_DOF, klaidingo palydovo aptikti ir atmesti neįmanoma – epocha nenaudojama
        // (2026-12-05: 18:43 – 5 palydovai, 4,8 km; 19:55 – 5–7 palydovai iš 4 sistemų, 0,6–1 km, žymeklis 35 s už 600 m)
        val dof = f.res.size - 3 - f.clocks.size + (if (hc != null && !hc.h0.isNaN()) 1 else 0)
        if (dof < MIN_DOF) return
        val real = Readiness.realAcc().let { if (it.isNaN()) fs.hacc else maxOf(it, fs.hacc) }
        // greitis iš Doplerio – pirmiau, kad išlyginta vieta judant nevėluotų (Google GSDC važiavimai: p50 5,5 → 2,7 m)
        try { DopplerVel.solve(f.sats, f.x)?.let { velLast = it; velMs = now } } catch (_: Exception) {}
        val vNE = velocity()?.let { v -> doubleArrayOf(v.speedH * kotlin.math.cos(Math.toRadians(v.courseDeg)), v.speedH * kotlin.math.sin(Math.toRadians(v.courseDeg))) }
        // judama: jutikliai (žingsniai, judesys) arba Doplerio greitis > 1,5 m/s (sklandžiai važiuojant automobiliu jutikliai gali nieko nerodyti)
        // Doplerio greitis patalpoje kartais pavieniui „rodo“ > 1,5 m/s – judėjimu laikoma tik ≥ 3 s iš eilės
        // (kitaip stovint išjungdavo vidurkinimą ir sąžiningo tikslumo sklaidos langą)
        dopMoveN = if (velocity()?.let { it.speedH > 1.5 && it.sigma < 1.0 } == true) dopMoveN + 1 else 0
        // kranas sukasi (planšetė kabinoje pasisuko > 2° per 5 s): kabina juda ratu – vidurkinimas stovint žymeklį laikytų senoje vietoje
        // sukimosi greitis (°/s) iš giroskopo krypties tarp epochų – krypties šablonui (TurnDir)
        LiveRtk.yawGyro?.let { y ->
            if (!omYaw.isNaN() && now > omMs && now - omMs <= 3_000L) omegaNow = (((y - omYaw + 540.0) % 360.0) - 180.0) / ((now - omMs) / 1000.0)
            else omegaNow = 0.0
            omYaw = y; omMs = now
        } ?: run { omegaNow = 0.0 }
        LiveRtk.yawGyro?.let { y ->
            if (yawRef.isNaN()) { yawRef = y; yawRefMs = now }
            else if (now - yawRefMs >= 5_000L) {
                val d = ((y - yawRef + 540.0) % 360.0 + 360.0) % 360.0 - 180.0
                if (kotlin.math.abs(d) > 2.0) turnUntil = now + 10_000L
                yawRef = y; yawRefMs = now
            }
        }
        craneTurning = Crane.geoValid && now < turnUntil
        // sukimasis laikomas judesiu ir be krano geometrijos (anksčiau – tik su ja: 12-10 15:57–15:59 kranas pasisuko ~25°, neišlyginta
        // padėtis pasislinko ~2 m, o žymeklis 10 min. vidurkio lange stovėjo vietoje). Prop „turn.move=false“ – kaip anksčiau.
        val mv = moving || dopMoveN >= 3 || craneTurning || (TURN_MOVE && now < turnUntil)
        // Kalmano filtras (be apribojimų): kodas + Doppler kartu; jo padėtis – į PosFilter (stovint šis dar vidurkina)
        val kfPos: PositionSolver.Solution? = if (!kfOn || hc != null) null else try {
            val used = f.sats.filter { "%c%02d".format(Locale.US, it.sys, it.svid) in f.res }
            val raw = ep.meas.associateBy { it.key }
            val ks = if (!kfRaw) used else used.map { s0 ->
                val k0 = s0.sys.code * 1000 + s0.svid
                val d = if (s0.l5 || s0.b1c) 0.0 else raw[k0]?.let { m -> m.pr - (sm[k0] ?: m.pr) } ?: 0.0
                Sp3V5.SatEp(s0.sys, s0.svid, s0.pos, s0.vel, s0.prc + d, s0.tau0, s0.cn0, s0.clkDrift, s0.prr).also {
                    it.ifree = s0.ifree; it.l5 = s0.l5; it.dgnss = s0.dgnss; it.b1c = s0.b1c; it.wMul = s0.wMul; it.extraVar = s0.extraVar }
            }
            kf.step(ep.t, ep.tow, ks, f, mv)?.let { st ->
                val llh = PositionSolver.ecefToLlh(st[0], st[1], st[2])
                toE(PositionSolver.Solution(Math.toDegrees(llh[0]), Math.toDegrees(llh[1]), llh[2], fs.sats, fs.hacc, doubleArrayOf(st[0], st[1], st[2])))
            }
        } catch (_: Exception) { null }
        val pIn = kfPos ?: fs
        // lustas pašoko (užšalęs „atsibudo“) – stovėjimo vidurkis perstatomas, kitaip žymeklis vėluoja minutėmis (12-09 17:45: 14,5 m → teisingai 4,9 m)
        if (ChipFix.jumpPending(System.currentTimeMillis())) PosFilter.reset()
        PosFilter.pdop = try { pdopOf(f) } catch (_: Exception) { 30.0 }
        val q0 = PosFilter.step(now, pIn.lat, pIn.lon, pIn.h, real, mv, vNE, if (now < turnUntil) TurnDir.dir(yawGyro, omegaNow) else null)
        // TDCP: poslinkis tarp sekundžių iš fazės (ADR) – skaičiuojamas ataskaitai ir RTK, bet išlygintai padėčiai nebenaudojamas:
        // perleidimas per 9 versijas (GSDC 4 važiavimai su tiesa + kabina su žinoma vieta, 2026-12-02) – su TDCP vidurkinimu
        // GSDC (p50+p90)/2 6,12 → 5,07 m be jo, kabinoje p50 7,6 → 5,2 m, mažiau šuolių ir 2 min. poslinkių
        val q = try {
            val byKey = ep.meas.associateBy { it.key }
            val tob = f.sats.mapNotNull { s0 ->
                if (s0.b1c) return@mapNotNull null                       // B1C – ne B1I matavimas
                val m = byKey[s0.sys.code * 1000 + s0.svid] ?: return@mapNotNull null
                val a = m.adr ?: return@mapNotNull null
                if ((m.adrState and Sp3V4.ADR_VALID) == 0 || (m.adrState and (Sp3V4.ADR_RESET or Sp3V4.ADR_CYCLE_SLIP)) != 0) return@mapNotNull null
                if (m.sys == 'R') return@mapNotNull null                 // GLONASS – skirtingi dažniai, praleidžiama
                val sp = if (s0.rp[0] == 0.0 && s0.rp[1] == 0.0) s0.pos else s0.rp
                Tdcp.Ob(m.sys.code * 1000 + m.svid, a, sp.copyOf(), s0.clkDrift, (m.cn0 / 45.0).let { it * it })
            }
            Tdcp.step(ep.t, f.sol.ecef, tob)?.let { d ->   // ataskaita, RTK fazės šuolių patikra, sustingusio lusto vietos stūmimas
                val neu = Tdcp.toNeu(d.d, f.sol.lat, f.sol.lon); ChipFix.onDisp(now, neu[1], neu[0], d.n, d.sigma, Tdcp.lastDt)
                yawGyro?.let { y -> TurnDir.learn(now, neu[1], neu[0], d.n, d.sigma, y, omegaNow) }
            }
            q0
        } catch (_: Exception) { q0 }
        // sąžiningas tikslumas: formalus (iš kovariacijos) per optimistiškas – kabinoje / namie žada 0,5 m, o tikra sklaida ~7 m.
        // Stovint – ne mažesnis už stebimą sklaidą per paskutines 2 min. (neišlygintos ir išlygintos padėties RMS apie medianą)
        scat(rawWin, now, fs.lat, fs.lon, mv); val sRaw = scatter(rawWin)
        scat(outWin, now, q[0], q[1], mv); val sOut = scatter(outWin)
        // ...ir ne mažesnis už tai, kiek išlyginta padėtis nutolusi nuo pastarųjų 30 s neišlygintų padėčių medianos
        // (2026-12-04 11:55 žymeklis buvo ~25 m nuo jos, o rodytas tikslumas – 2 m)
        val dev = rawMedianDev(now, q[0], q[1])
        val accNow = maxOf(q[3], sOut, 0.5 * sRaw, dev)
        // sąžiningumo atmintis: paklaida negali staiga sumažėti – mažėja ne greičiau nei ×ACC_DECAY per s
        // (2026-12-06 16:23 balkone: planšetę kilnojant judėjimas išvalydavo sklaidos langus ir ±17,7 m per sekundę tapdavo ±1,65 m, nors vieta liko 17 m šalia)
        val accOut = if (ACC_DECAY > 0 && accPrevMs > 0 && now - accPrevMs < 30_000L)
            maxOf(accNow, accPrev * Math.pow(ACC_DECAY, (now - accPrevMs) / 1000.0)) else accNow
        accPrev = accOut; accPrevMs = now
        lastRawScatter = sRaw; lastOutScatter = sOut; lastOutDev = dev
        // kabinos sekimas: žinoma vieta naudojama ir sukama kartu su kranu (giroskopas) – žymeklis rodo kabiną tiesiogiai,
        // nes palydovų padėtis kabinoje (atspindžiai) krano posūkio nejaučia
        if (PointMeasure.active) PointMeasure.onSpp(q[0], q[1], q[2], fs.lat, fs.lon)
        if (PosFilter.settled && !mv) PosFilter.yellow(now, q[0], q[1])
        val cab = if (!PointMeasure.active && KnownPos.valid && !KnownPos.conflict && (KnownPos.use || Crane.sppActive)) KnownPos.pos().takeIf { !KnownPos.rotAz.isNaN() } else null
        if (cab == null && KnownPos.valid) KnownPos.pos()   // krypties būsena ataskaitai
        cabinFollow = cab != null
        // kabinos radaras / žemėlapis iš žinomos kabinos vietos: liekanos ties ja, kai Vault padėtis ≤ 2,5 m nuo kabinos
        if (cab != null) try {
            if (PositionSolver.horizDist(fs.lat, fs.lon, cab[0], cab[1]) <= 2.5) {
                val rx = f.sol.ecef
                val obsK = HashMap<String, DoubleArray>()
                for (s0 in f.sats) {
                    val id = "%c%02d".format(Locale.US, s0.sys, s0.svid)
                    val rv = f.res[id] ?: continue
                    val dx = s0.pos[0] - rx[0]; val dy = s0.pos[1] - rx[1]; val dz = s0.pos[2] - rx[2]
                    val rho = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz); if (rho < 1e6) continue
                    val lk = Sp3Solver.look(rx, s0.pos, rho)
                    obsK[id] = doubleArrayOf((Math.toDegrees(lk[3]) + 360.0) % 360.0, Math.toDegrees(lk[4]), s0.cn0, rv, 0.0, 0.0)
                }
                if (obsK.size >= 5) CabinMap.learnKnown(hd, obsK)
            }
        } catch (_: Exception) {}
        val sol = if (cab != null) PositionSolver.Solution(cab[0], cab[1], q[2], fs.sats, maxOf(1.0, minOf(KnownPos.sigma, accOut)), fs.ecef)
            else PositionSolver.Solution(q[0], q[1], q[2], fs.sats, accOut, fs.ecef)
        sppLast = sol; sppMs = now
        try { PeerLink.onOwn(now, sol.lat, sol.lon, sol.h, sol.hacc, sol.sats) } catch (_: Throwable) {}
        if (cab == null) AccRef.add("Vault (žymeklis, išlyginta)", sol.lat, sol.lon, sol.h)
        AccRef.add("Vault (neišlyginta)", fs.lat, fs.lon, fs.h)
        free?.let { toE(it.sol).let { e -> AccRef.add("Vault be apribojimų (aukščio, krano, vietos)", e.lat, e.lon, e.h) } }
        vaultLog(now, fs, sol, fs.sats, f.sats.count { it.cn0 < CnoMask.min }, hc != null && !hc.h0.isNaN(), Crane.sppActive, CnoMask.min)
        AppDiag.pos(obs.size, PositionSolver.Solution(fs.lat, fs.lon, fs.h, fs.sats, maxOf(fs.hacc, lastRawScatter), f.sol.ecef), hc != null && !hc.h0.isNaN(), sol,
            obs.map { sppSmooth.dopHatch.count(it.sys.code * 1000 + it.svid).toDouble() }.average(), sppSmooth.dopHatch.restarts)
        // naudoti – tik tie, kurių liekana yra (žemiau 10° palydovai lieka f.sats, bet sprendime nedalyvauja)
        val resK = HashMap<String, Double>()
        for (s in f.sats) {
            val k = constOf(s.sys) + s.svid
            val rv = f.res["%c%02d".format(Locale.US, s.sys, s.svid)]
            if (rv != null) { why[k] = SatStats.USED; resK[k] = rv } else why[k] = SatStats.LOW_EL
        }
        mapWeighted = mapW
        NlosBias.update(f.res); NlosBias.flagged = nlosN
        weakUsed = f.sats.count { it.cn0 < CnoMask.min && "%c%02d".format(Locale.US, it.sys, it.svid) in f.res }
        if (f.dropped.none { it[0] == 'R' }) GloBias.update(f.sats.filter { it.sys == 'R' && !it.ifree }
            .mapNotNull { s -> f.res["R%02d".format(Locale.US, s.svid)]?.let { s.svid to it } }.toMap())
        for (d in f.dropped) why[constOf(d[0]) + d.substring(1).toInt()] = SatStats.RAIM
        for (k in why.keys.toList()) if (why[k] == SatStats.NO_ORBIT && k.take(3) !in setOf("GPS", "GAL", "BDS", "GLO")) why[k] = SatStats.NOT_SYS
        SatStats.epoch(now, CnoMask.min, why.map { Triple(it.key, it.value, resK[it.key] ?: Double.NaN) }, cn0s)
        pubBands()
        sppUsedKeys = resK.keys.toSet()
    }

    private fun process() {
        val bp = basePos ?: return
        while (rover.isNotEmpty() && baseEps.size >= 2) {
            val ep = rover.first()
            val t = ep.t
            if (t > baseEps.last().t) return                      // laukiama naujesnės bazės epochos
            rover.removeFirst()
            var i = baseEps.indexOfFirst { it.t >= t }; if (i <= 0) continue
            val e0 = baseEps[i - 1]; val e1 = baseEps[i]
            if (e1.t - e0.t > 2.5) continue
            // judesys: jutikliai arba planšetė sukasi (giroskopas > 2° per 5 s – kranas sukasi tolygiai, akselerometras to nemato;
            // 2026-12-03 kabinoje kranas pasisuko 144° per ~65 s, o RTK filtras liko statinis ir 10 min. „stovėjo“ senoje vietoje)
            if (moving || System.currentTimeMillis() < turnUntil) movedMs = System.currentTimeMillis()
            // stovint (≥ 5 s be judesio) – statinis filtras, judant – kinematinis
            engine.qPos = if (System.currentTimeMillis() - movedMs < 5_000) 0.5 else 1e-5
            engine.mask = { az, el -> CabinMap.excluded(az, el, heading) }
            engine.useCrane = !PointMeasure.active; engine.useKnownH = !PointMeasure.active
            engine.extCheck = ::sppCheck
            engine.dispFor = { a, b -> Tdcp.between(a, b) }
            val sol = try { engine.step(ep, e0, e1, e1.bp ?: bp, ::prepare) } catch (e: Exception) { null } ?: continue
            // RTK float sveikumo patikra pagal programos (kodo) padėtį: 2026-12-06 prie pastato kampo, netekus fazės palydovų (8 → 2),
            // float nušoko 90 m ir 2 min. ten „stovėjo“ (σ tik 5–20 m), o paleidus iš naujo – 7,7 km šuolis. Toli nuo kodo padėties
            // (> max(15 m, 4σ) 3 epochas iš eilės arba > 50 m iškart) – filtras paleidžiamas iš naujo, klaidingas sprendinys neskelbiamas
            val sp = sppLast?.takeIf { System.currentTimeMillis() - sppMs < 15_000L }
            if (FLOAT_GUARD && !engine.lastFix && sp != null) {
                val d = PositionSolver.horizDist(sp.lat, sp.lon, sol.lat, sol.lon)
                if (d > maxOf(G_LIM, 6 * sp.hacc)) floatBadN++ else floatBadN = 0
                if (floatBadN >= 3 || d > G_JUMP) { engine = Rtk.Engine(1e-3, Rtk.Run("gyvas")); floatBadN = 0; floatResets++; quietN = G_QUIET; continue }
            }
            // po paleidimo iš naujo – kelios epochos neskelbiama (pradžioje float dar blaškosi)
            if (quietN > 0) { quietN--; continue }
            last = sol; lastMs = System.currentTimeMillis(); epochs++
            CabinMap.learnRtk(heading, engine.lastObs, sol.hacc)
            log(ep.timeMs, sol)
            // kitoms programoms – tik suartėjęs ir stabilus sprendinys
            val prev = pushed
            // kitoms programoms – tik sveikųjų dviprasmybių FIX (patalpoje FLOAT „±0,5 m“ klaidina ir kaitaliojasi su SP3 sprendiniu)
            val ok = engine.lastFix && sol.hacc < 0.5 && sol.sats >= 4 &&
                (prev == null || PositionSolver.horizDist(prev.lat, prev.lon, sol.lat, sol.lon) < maxOf(1.0, 4 * sol.hacc) || held >= 10)
            val nowMs = System.currentTimeMillis()
            if (engine.lastFix && sol.hacc < 0.5) { FixPoints.onFix(sol, nowMs); PointMeasure.onFix(sol.lat, sol.lon, sol.h, sol.hacc) }
            if (engine.lastFix && sol.hacc < 0.5 && KnownHeight.gMeasuring &&
                KnownHeight.groundSample(nowMs, sol.lat, sol.lon, sol.h, true, Steps.walking())) groundDone = true
            if (ok) { AccRef.add(if (engine.lastFix) "RTK FIX" else "RTK FLOAT", sol.lat, sol.lon, sol.h); pushed = sol; held = 0; pushedN++; lastFixSol = sol; lastFixMs = nowMs; fixOut = sol; fixOutMs = nowMs }
            else { held++; heldN++ }
            // kitoms programoms perduodama tik per bendrą išvestį (outTick)
        }
    }

    /** Palydovų būsena: SP3, jei apima; kitaip – transliuojamos efemeridės (GPS/Galileo žinutės, BRDC). */
    fun prepare(t: Double, obs0: List<Sp3V5.Ob>): List<Sp3V5.SatEp> {
        val obs = obs0.filter { it.cn0 >= CnoMask.min && !SatHealth.bad(it.sys, it.svid) }
        val r = Sp3Live.reader
        if (r != null && Sp3Solver.inRange(r, t)) { source = "SP3"; return Sp3V5.prepare(t, obs, r) }
        source = "transliuojamos efemeridės"
        return prepareBroadcast(t, obs)
    }

    /** Palydovų būsena iš transliuojamų efemeridžių (iš palydovų žinučių arba BRDC failo): padėtis, greitis (±0,5 s), laikrodis ir jo dreifas. */
    private fun prepareBroadcast(t: Double, obs: List<Sp3V5.Ob>): List<Sp3V5.SatEp> {
        val out = ArrayList<Sp3V5.SatEp>()
        for (o in obs) {
            val tSv = t - o.pr / C
            var st = state(o.sys, o.svid, tSv) ?: continue
            val tTx = tSv - st.second
            st = state(o.sys, o.svid, tTx) ?: continue
            val a = state(o.sys, o.svid, tTx - 0.5); val b = state(o.sys, o.svid, tTx + 0.5)
            val vel = if (a != null && b != null) DoubleArray(3) { b.first[it] - a.first[it] } else DoubleArray(3)
            val drift = if (a != null && b != null) (b.second - a.second) * C else 0.0
            // efemeridžių laikrodis turi −TGD (L1 vartotojui); L5 / E5a reikia −γ·TGD (BeiDou B2a – netaisoma: B1I TGD jam netinka)
            val g5 = if (o.l5 && !o.dgnss && !o.ifree && (o.sys == 'G' || o.sys == 'E')) (groupDelay(o.sys, o.svid)?.first ?: 0.0) * (1.0 - DualFreq.GAMMA) else 0.0
            out.add(Sp3V5.SatEp(o.sys, o.svid, st.first, vel, o.pr + C * (st.second + g5), t - tTx, o.cn0, drift, o.prr).also { it.ifree = o.ifree; it.l5 = o.l5; it.dgnss = o.dgnss; it.b1c = o.b1c })
        }
        return out
    }

    /** (ECEF m, laikrodžio pataisa s) arba null. */
    private fun state(sys: Char, svid: Int, t: Double): Pair<DoubleArray, Double>? {
        if (sys == 'R') {
            // GLONASS: iš palydovo eilučių arba BRDC; laikrodis −τn + γn·(t − tb)
            val id = "R%02d".format(Locale.US, svid)
            val e = BroadcastEph.gloEph(svid)?.takeIf { kotlin.math.abs(it.tbGps - t) < 1.5 * 3600 }
                ?: Brdc.set?.glo?.get(id)?.minByOrNull { kotlin.math.abs(it.tbGps - t) } ?: return null
            if (kotlin.math.abs(e.tbGps - t) > 1.5 * 3600) return null
            val pos = GloNav.position(e, t, 1.5 * 3600) ?: return null
            return pos to (-e.tauN + e.gammaN * (t - e.tbGps))
        }
        val e = when (sys) { 'G' -> BroadcastEph.get(svid); 'E' -> BroadcastEph.galEph(svid); else -> null }
        if (e != null && kotlin.math.abs(t - e.toeAbs) < 4 * 3600) {
            val s = PositionSolver.satState(e, t - e.week * 604_800.0)
            return doubleArrayOf(s[0], s[1], s[2]) to s[3]
        }
        val id = "%c%02d".format(Locale.US, sys, svid)
        val k = Brdc.set?.kep?.get(id)?.minByOrNull { kotlin.math.abs(it.toeAbs - t) } ?: return null
        if (kotlin.math.abs(k.toeAbs - t) > 4 * 3600) return null
        return Brdc.kepler(k, t) to Brdc.clock(k, t)
    }

    /** Sprendinio pavadinimas: be fazės tai kodinis DGNSS, ne RTK FLOAT. */
    fun modeName(): String = if (engine.lastFix) "FIX" else if (engine.lastPhase > 0) "FLOAT" else "kodinis DGNSS (be fazės, ne RTK)"

    fun text(): String {
        if (!enabled) return "Gyvas RTK: išjungtas\n" + CmReady.text()
        val s = last ?: return "Gyvas RTK: laukiama (bazė ${if (basePos != null) "yra" else "nėra"}, bazės epochų ${baseEps.size}, prietaiso epochų eilėje ${rover.size})\n" + CmReady.text()
        return "Gyvas RTK: %s %.7f, %.7f, h %.2f m, σh %.2f m (formali %.2f m, kodo nukrypimų lygis %.0f m), fazės palydovų %d, ratio %.1f, prieš %d s, epochų %d, FIX epochų %d (%s)".format(Locale.US,
            modeName(), s.lat, s.lon, s.h, s.hacc, engine.lastSigHFormal, engine.codeLevelM, s.sats, engine.lastRatio, (System.currentTimeMillis() - lastMs) / 1000, epochs, engine.run.fixEpochs, source) + (if (engine.qPos > 0.1) ", judant" else ", stovint") +
            ", TDCP prognozė %d epochų".format(Locale.US, engine.tdcpPredicts) +
            "; fazės šuolių patikra (TDCP): lusto žymės netikros %d, pataisyta ciklų %d, tikri šuoliai %d, nepažymėti %d, fazės tiltų (šuolio dydis iš kitų palydovų, dviprasmybė tęsiama) %d, fazių per tarpą patikrinta %d; filtro paleidimų iš naujo %d, bazės persikėlimų %d%s".format(Locale.US,
                engine.slipFalse, engine.slipRepaired, engine.slipReal, engine.slipMissed, engine.bridges, engine.gapBridges, engine.fullResets, engine.baseMoves,
                if (otherStaMsgs > 0) ", kitos stoties žinučių nenaudota $otherStaMsgs" else "") +
            (note().let { if (it.isEmpty()) "" else "; $it" }) +
            "; nepertraukta fazė (mediana) " + engine.phaseSegMedian().let { if (it.isNaN()) "nežinoma" else "%.0f s".format(Locale.US, it) } +
            engine.phaseLongShare().let { if (it.isNaN()) "" else ", ilgose (≥ 30 s) atkarpose %.0f %% fazės".format(Locale.US, 100 * it) } +
            "; kaukė praleido ${engine.masked} palydovų-epochų, Doppler aptiko ${engine.dopplerSlips} fazės trūkių; kitoms programoms perduota $pushedN, sulaikyta $heldN (nesuartėjęs ar šuolis); " + MockLoc.status + "\n" + CmReady.text()
    }
}

/**
 * Bandomoji vieta (mock location): gyvas RTK perduodamas sistemai kaip GPS teikėjo vieta, kad ją matytų kitos programos
 * (pvz. AlpineQuest). Reikia kūrėjo nustatymuose pasirinkti šią programą „Bandomosios vietos programa“.
 * Jei po įjungimo GNSS lustas nebeteikia matavimų (> 15 s), bandomoji vieta išjungiama.
 */
object MockLoc {
    @Volatile var on = false
        private set
    @Volatile var status = "bandomoji vieta išjungta"
        private set
    private var lm: LocationManager? = null
    private var since = 0L

    /** Įjungta vartotojo (net jei laikinai nuimta, kol RTK nesuartėjęs). */
    @Volatile var armed = false
        private set
    @Volatile var active = false
        private set
    private var ctxApp: Context? = null

    /** Vartotojas įjungia: patikrinama leidimas; teikėjas uždedamas tik kai RTK suartėjęs. */
    fun enable(ctx: Context): Boolean {
        ctxApp = ctx.applicationContext
        val ok = attach()
        if (ok) { armed = true; detach("laukiama suartėjusio RTK (tol rodomas lusto GPS)") }
        return ok
    }

    fun suspend() { if (active) detach("laikinai nuimta: RTK nesuartėjęs – rodomas lusto GPS") }

    private fun detach(why: String) {
        try { lm?.removeTestProvider(LocationManager.GPS_PROVIDER) } catch (_: Exception) {}
        active = false; on = armed; status = "bandomoji vieta: $why"
    }

    @Suppress("DEPRECATION")
    private fun attach(): Boolean {
        val ctx = ctxApp ?: return false
        val m = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return try {
            try { m.removeTestProvider(LocationManager.GPS_PROVIDER) } catch (_: Exception) {}
            m.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false, false, true, true, true,
                android.location.Criteria.POWER_LOW, android.location.Criteria.ACCURACY_FINE)
            m.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true)
            lm = m; on = true; active = true; since = System.currentTimeMillis()
            status = "bandomoji vieta: perduodamas RTK (GPS teikėjas)"
            true
        } catch (e: SecurityException) {
            status = "bandomoji vieta neleidžiama: kūrėjo nustatymuose pasirinkite šią programą „Bandomosios vietos programa“"
            false
        } catch (e: Exception) { status = "bandomoji vieta: klaida ${e.message}"; false }
    }

    fun disable(why: String = "išjungta") {
        try { lm?.removeTestProvider(LocationManager.GPS_PROVIDER) } catch (_: Exception) {}
        on = false; armed = false; active = false; lm = null; status = "bandomoji vieta $why"
    }

    @Volatile var lastPushMs = 0L
        private set
    /** Sargas: lustas nebeteikia matavimų – išjungti; > 5 s be jokio sprendinio – laikinai grąžinti lusto GPS. */
    fun watchdog() {
        if (active && System.currentTimeMillis() - since > 5_000 && System.currentTimeMillis() - lastPushMs > 5_000)
            detach("laikinai nuimta: nėra programos sprendinio (SP3 ar RTK) – rodomas lusto GPS")
        if (active && System.currentTimeMillis() - since > 15_000 && System.currentTimeMillis() - LiveRtk.lastMeasMs > 15_000)
            disable("išjungta: GNSS lustas su bandomąja vieta nebeteikė matavimų")
    }

    fun push(s: PositionSolver.Solution, src: String = "RTK") {
        if (!armed) return
        // lusto režimas – kitoms programoms paliekamas tikras lusto GPS
        if (ChipMode.on || NetLoc.on) { if (active) detach("lusto / interneto režimas: perduodamas tikras lusto GPS"); return }
        if (!active && !attach()) return
        val m = lm ?: return
        try {
            val l = Location(LocationManager.GPS_PROVIDER).apply {
                latitude = s.lat; longitude = s.lon; altitude = s.h
                accuracy = s.hacc.toFloat().coerceAtLeast(0.05f)
                time = System.currentTimeMillis(); elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                if (android.os.Build.VERSION.SDK_INT >= 26) verticalAccuracyMeters = (s.hacc * 2).toFloat().coerceAtLeast(0.1f)
                // greitis ir kryptis: judant (≥ 1 m/s) – judėjimo kryptis iš Doplerio; stovint – kalibruota planšetės kryptis (ne magnetinė)
                val v = LiveRtk.velocity()
                val hd = LiveRtk.heading?.takeIf { HeadingTrust.trusted }
                if (v != null) { speed = v.speedH.toFloat(); if (android.os.Build.VERSION.SDK_INT >= 26) speedAccuracyMetersPerSecond = (2 * v.sigma).toFloat().coerceIn(0.05f, 5f) }
                val moving = v != null && v.speedH >= 1.0
                val b = if (moving) v!!.courseDeg else hd
                if (b != null) {
                    bearing = b.toFloat()
                    if (android.os.Build.VERSION.SDK_INT >= 26) bearingAccuracyDegrees = if (moving) Math.toDegrees(2 * v!!.sigma / v.speedH).toFloat().coerceIn(1f, 45f) else 3f
                }
                extras = android.os.Bundle().apply {
                    putInt("satellites", s.sats); putString("source", src)
                    hd?.let { putDouble("heading", it) }
                    putString("bearing_source", if (moving) "doppler" else if (hd != null) "kalibruota planšetės kryptis" else "nėra")
                }
            }
            m.setTestProviderLocation(LocationManager.GPS_PROVIDER, l)
            lastPushMs = System.currentTimeMillis(); status = "bandomoji vieta: perduodama – $src, ±%.1f m".format(Locale.US, s.hacc)
        } catch (e: Exception) { disable("išjungta: ${e.message}") }
    }
}
