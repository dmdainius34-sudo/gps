package lt.example.gnss

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Laike skirta nešlio fazė (TDCP, time-differenced carrier phase): imtuvo poslinkis tarp dviejų gretimų epochų iš fazės (ADR)
 * pokyčio. Sveikųjų ciklų spręsti nereikia – tarp gretimų sekundžių jie nesikeičia, todėl poslinkis tikslus iki centimetrų
 * (Google GSDC 2022 nugalėtojų metodas). Modelis kiekvienam palydovui, matytam abiejose epochose be fazės trūkio:
 *   Δφ − (|s₂ − x₁| − |s₁ − x₁|) + ḋts·Δt = −e₂·d + Δb
 * d – poslinkis (ECEF, m), Δb – imtuvo laikrodžio pokytis (m). Mažiausių kvadratų sprendimas, blogiausios liekanos atmetamos.
 */
object Tdcp {
    /** Palydovo stebėjimas epochoje: raktas, fazė (m), palydovo padėtis (ECEF, m), palydovo laikrodžio dreifas (m/s), svoris. */
    class Ob(val key: Int, val adr: Double, val sat: DoubleArray, val clkDrift: Double, val w: Double)
    class Disp(val d: DoubleArray, val sigma: Double, val n: Int)

    private var prev: Map<Int, Ob>? = null
    private var prevT = Double.NaN
    @Volatile var epochs = 0; private set
    @Volatile var okEpochs = 0; private set
    @Volatile var lastN = 0; private set
    @Volatile var lastSigma = Double.NaN; private set
    /** Paskutinis poslinkis (ECEF, m), jo epochos laikas ir tarpas – tyrimams (šiaurė iš krano posūkio lanko). */
    @Volatile var last: Disp? = null; private set
    @Volatile var lastT = Double.NaN; private set
    @Volatile var lastDt = Double.NaN; private set

    /** Paskutiniai poslinkiai (ankstesnės epochos laikas, epochos laikas, ECEF poslinkis, σ) – RTK filtro prognozei (RTK vėluoja kelias s). */
    private class H(val t1: Double, val t2: Double, val d: DoubleArray, val sigma: Double)
    private val hist = ArrayDeque<H>()

    @Synchronized fun reset() { prev = null; prevT = Double.NaN; epochs = 0; okEpochs = 0; hist.clear() }

    /**
     * Sukauptas poslinkis tarp epochų t1 → t2 (ECEF, m) ir jo dispersija (m²) – tik jei grandinė ištisinė (kiekviena tarpinė epocha su TDCP).
     * Kitaip null.
     */
    @Synchronized fun between(t1: Double, t2: Double): Pair<DoubleArray, Double>? {
        if (t2 <= t1) return null
        val d = DoubleArray(3); var v = 0.0; var t = t1
        while (t < t2 - 1e-3) {
            val h = hist.firstOrNull { kotlin.math.abs(it.t1 - t) < 1e-3 } ?: return null
            for (i in 0..2) d[i] += h.d[i]; v += h.sigma * h.sigma; t = h.t2
        }
        return if (kotlin.math.abs(t - t2) < 1e-3) d to v else null
    }

    /**
     * Naujos epochos stebėjimai (t – laikas s, x – apytikslė imtuvo padėtis ECEF). Grąžina poslinkį nuo ankstesnės epochos
     * arba null (per mažai palydovų su nenutrūkusia faze, per didelis tarpas, nesutampa).
     */
    @Synchronized fun step(t: Double, x: DoubleArray, obs: List<Ob>): Disp? {
        val p = prev; val dt = t - prevT
        prev = obs.associateBy { it.key }; prevT = t
        epochs++
        if (p == null || dt.isNaN() || dt <= 0.0 || dt > 2.5) return null
        val r = solve(p, obs, x, dt) ?: return null
        okEpochs++; lastN = r.n; lastSigma = r.sigma; last = r; lastT = t; lastDt = dt
        hist.addLast(H(t - dt, t, r.d, r.sigma)); while (hist.size > 40) hist.removeFirst()
        return r
    }

    /** Grynas sprendimas (testams): ankstesnė epocha p, dabartinė obs, padėtis x, tarpas dt (s). */
    fun solve(p: Map<Int, Ob>, obs: List<Ob>, x: DoubleArray, dt: Double): Disp? =
        fit(rows(p, obs, x, dt))?.let { Disp(doubleArrayOf(it.x[0], it.x[1], it.x[2]), maxOf(0.01, it.rms * 2.0), it.n) }

    private class Row(val key: Int, val h: DoubleArray, val y: Double, val w: Double)
    private class Fit(val x: DoubleArray, val rms: Double, val n: Int)

    /** Eilutės palydovams, matytiems abiejose epochose: y = Δφ − (|s₂ − x| − |s₁ − x|) + ḋts·Δt, h = (−e₂, 1). */
    private fun rows(p: Map<Int, Ob>, obs: List<Ob>, x: DoubleArray, dt: Double): List<Row> {
        val rows = ArrayList<Row>()
        for (o in obs) {
            val q = p[o.key] ?: continue
            fun rng(s: DoubleArray) = sqrt((s[0] - x[0]).let { it * it } + (s[1] - x[1]).let { it * it } + (s[2] - x[2]).let { it * it })
            val r2 = rng(o.sat); val r1 = rng(q.sat); if (r2 < 1e6) continue
            val e = DoubleArray(3) { (o.sat[it] - x[it]) / r2 }
            val y = (o.adr - q.adr) - (r2 - r1) + 0.5 * (o.clkDrift + q.clkDrift) * dt
            rows.add(Row(o.key, doubleArrayOf(-e[0], -e[1], -e[2], 1.0), y, minOf(o.w, q.w)))
        }
        return rows
    }

    /** Mažiausi kvadratai su blogiausių liekanų atmetimu (fazės trūkis, kurio lustas nepažymėjo, ar atspindžio šuolis). */
    private fun fit(rows: List<Row>): Fit? {
        var use: List<Row> = rows
        repeat(4) { iter ->
            if (use.size < 5) return null
            val sol = lsq(use.map { it.h }, use.map { it.y }, use.map { it.w }) ?: return null
            val res = use.map { r -> r.y - (0..3).sumOf { k -> r.h[k] * sol[k] } }
            val worst = res.indices.maxByOrNull { abs(res[it]) }!!
            // fazės trūkis (lustas jo nepažymėjo) ar atspindžio šuolis – ciklo dalys, ne centimetrai
            if (abs(res[worst]) > 0.08 && use.size >= 6 && iter < 3) { use = use.filterIndexed { i, _ -> i != worst }; return@repeat }
            val sw = use.sumOf { it.w }
            val rms = sqrt(res.indices.sumOf { i -> use[i].w * res[i] * res[i] } / sw)
            if (rms > 0.05) return null
            return Fit(sol, rms, use.size)
        }
        return null
    }

    /**
     * Fazės šuolių patikra: poslinkis ir laikrodis sprendžiami iš palydovų be lusto šuolio žymės (flagged – su žyme), tada kiekvienam
     * palydovui liekana v (kiek jo fazė nukrypo nuo kitų). |v| mažas – šuolio nebuvo (žymė netikra); v ≈ n·λ – šuolis n ciklų (pataisomas);
     * kitaip – tikras šuolis (pažymėtam) ar nepažymėtas (> 10 cm). Kabinoje (2026-11-30) lustas žymėjo ~21 % fazės matavimų: ~29 % jų – netikri,
     * ~12 % – sveikas ciklų skaičius, likusieji – tikri (ne sveikų ciklų) šuoliai.
     */
    /** res – kiekvieno palydovo liekana v (m): tikro šuolio dydis, kai poslinkis ir laikrodis išspręsti iš kitų palydovų (fazės tiltui). */
    class Check(val disp: Disp, val clock: Double, val rms: Double, val jump: Map<Int, Double>, val bad: Set<Int>, val res: Map<Int, Double> = emptyMap())

    fun check(p: Map<Int, Ob>, obs: List<Ob>, x: DoubleArray, dt: Double, flagged: Set<Int>, lambda: Double): Check? {
        val all = rows(p, obs, x, dt)
        val s = fit(all.filter { it.key !in flagged }) ?: return null
        val tolOk = (3.0 * s.rms).coerceIn(0.02, 0.045)
        val tolFix = (2.5 * s.rms).coerceIn(0.015, 0.035)
        val jump = HashMap<Int, Double>(); val bad = HashSet<Int>(); val res = HashMap<Int, Double>()
        for (r in all) {
            val v = r.y - (0..3).sumOf { k -> r.h[k] * s.x[k] }
            res[r.key] = v
            if (abs(v) <= tolOk) { jump[r.key] = 0.0; continue }
            val n = Math.rint(v / lambda)
            if (n != 0.0 && abs(n) <= 1000 && s.rms <= 0.02 && abs(v - n * lambda) <= tolFix) jump[r.key] = n * lambda
            else if (r.key in flagged || abs(v) > 0.1) bad.add(r.key)
        }
        return Check(Disp(doubleArrayOf(s.x[0], s.x[1], s.x[2]), maxOf(0.01, s.rms * 2.0), s.n), s.x[3], s.rms, jump, bad, res)
    }

    private fun lsq(h: List<DoubleArray>, y: List<Double>, w: List<Double>): DoubleArray? {
        val n = 4; val a = Array(n) { DoubleArray(n) }; val b = DoubleArray(n)
        for (i in h.indices) for (r in 0 until n) { b[r] += w[i] * h[i][r] * y[i]; for (c in 0 until n) a[r][c] += w[i] * h[i][r] * h[i][c] }
        // Gauso eliminacija
        for (c in 0 until n) {
            var piv = c; for (r in c + 1 until n) if (abs(a[r][c]) > abs(a[piv][c])) piv = r
            if (abs(a[piv][c]) < 1e-12) return null
            val tr = a[c]; a[c] = a[piv]; a[piv] = tr; val tb = b[c]; b[c] = b[piv]; b[piv] = tb
            for (r in 0 until n) if (r != c) { val f = a[r][c] / a[c][c]; for (k in c until n) a[r][k] -= f * a[c][k]; b[r] -= f * b[c] }
        }
        return DoubleArray(n) { b[it] / a[it][it] }
    }

    /** ECEF poslinkis → (šiaurė, rytai, aukštyn), m. */
    fun toNeu(d: DoubleArray, latDeg: Double, lonDeg: Double): DoubleArray {
        val la = Math.toRadians(latDeg); val lo = Math.toRadians(lonDeg)
        val sl = kotlin.math.sin(la); val cl = kotlin.math.cos(la); val so = kotlin.math.sin(lo); val co = kotlin.math.cos(lo)
        val e = -so * d[0] + co * d[1]
        val n = -sl * co * d[0] - sl * so * d[1] + cl * d[2]
        val u = cl * co * d[0] + cl * so * d[1] + sl * d[2]
        return doubleArrayOf(n, e, u)
    }

    fun text(): String = if (epochs == 0) "TDCP (fazės poslinkis tarp sekundžių): duomenų dar nėra"
        else "TDCP (fazės poslinkis tarp sekundžių): %d %% epochų (%d iš %d), paskutinė – %d palydovų, σ %.0f cm".format(Locale.US,
            100 * okEpochs / epochs, okEpochs, epochs, lastN, if (lastSigma.isNaN()) 0.0 else lastSigma * 100)
}

/**
 * Padėties išlyginimas su TDCP poslinkiais: kiekvienos sekundės palydovų padėtis „atsukama“ į bendrą tašką sukauptu poslinkiu
 * (TDCP – centimetrai; be fazės: judant – Doplerio greitis, stovint – 0), tada vidurkinama su atspindžių atmetimu. Taip vidurkinti
 * galima ir judant (kranui sukantis): poslinkis žinomas tiksliai, o kodo (pseudoatstumų) triukšmas ir šuoliai susividurkina.
 * Mėginiai, kurių ryšys su dabartimi per netikslus (sukaupta poslinkio dispersija > (2 m)²), išmetami.
 */
object TdcpFilter {
    private class S(val n: Double, val e: Double, val h: Double, val cv: Double, val ms: Long)
    private val win = ArrayDeque<S>()
    private var lat0 = Double.NaN; private var lon0 = Double.NaN
    private var cn = 0.0; private var ce = 0.0; private var cu = 0.0; private var cvar = 0.0
    private var lastMs = 0L
    private val tdcpHist = ArrayDeque<Boolean>()
    private const val M = 111_320.0
    /** Paskutinio žingsnio būsena ataskaitai. */
    @Volatile var lastN = 0; private set
    @Volatile var used = false; private set

    /**
     * Vietos atmintis (SiteMemory, failas programos aplanke): paleidus toje pačioje vietoje vidurkis pradedamas nuo ankstesnių sesijų
     * taško, ne nuo pirmųjų sekundžių atspindžių, ir lieka su juo susietas – atspindžių poslinkis kiekvieną sesiją kitoks, todėl
     * kelių sesijų vidurkis tikslesnis už vienos. Įsimenamas savas sesijos taškas (be atminties įtakos), kad sesijos liktų nepriklausomos.
     */
    @Volatile var store: java.io.File? = null
    /** Taško matavimas (kita vieta, kitas kranas): atmintis nenaudojama ir nepildoma. */
    @Volatile var memoryOff = false
    /** Naujo kadro pradžioje atmintis ieškoma iki tiek metrų nuo pirmos padėties (pirmos epochos kabinoje nukrypsta iki ~50 m). */
    private const val START_R = 100.0
    private var site: SiteMemory.Site? = null
    private var siteN = 0.0; private var siteE = 0.0; private var siteSet = false
    private var siteTN = 0.0; private var siteTE = 0.0
    private var siteCheckMs = 0L
    @Volatile var siteUsed: SiteMemory.Site? = null; private set
    private var recs: MutableList<SiteMemory.Rec>? = null
    private var curKey = 0L
    private var savedMs = 0L

    private fun records(): MutableList<SiteMemory.Rec> = recs ?: (try { store?.takeIf { it.exists() }?.readLines()?.let { SiteMemory.parse(it) } } catch (_: Exception) { null }
        ?: emptyList()).toMutableList().also { recs = it }

    private fun findSite(lat: Double, lon: Double, radius: Double, now: Long): SiteMemory.Site? =
        if (store == null || memoryOff) null else SiteMemory.site(records(), lat, lon, radius, now, curKey)

    /** Savas sesijos taškas (be atminties): kas 30 s, kai langas ≥ 2 min.; nauja sesija – kas valandą (atspindžių poslinkis keičiasi). */
    private fun saveOwn(lat: Double, lon: Double, h: Double, n: Int, ms: Long) {
        val f = store ?: return
        if (memoryOff || ms - savedMs < 30_000L) return
        savedMs = ms
        if (curKey == 0L || ms - curKey > 3_600_000L) curKey = ms
        val all = records()
        all.removeAll { it.key == curKey || ms - it.last > SiteMemory.MAX_AGE_MS }
        all.add(SiteMemory.Rec(curKey, ms, lat, lon, h, n))
        while (all.size > 500) all.removeAt(0)
        try { f.writeText(all.joinToString("") { SiteMemory.format(it) + "\n" }) } catch (_: Exception) {}
    }

    @Synchronized fun reset() { win.clear(); lat0 = Double.NaN; cn = 0.0; ce = 0.0; cu = 0.0; cvar = 0.0; tdcpHist.clear(); used = false; site = null; siteCheckMs = 0L; siteUsed = null; siteSet = false }

    /** Iš istorijos įkelta sesijų (−1 – dar ne). */
    @Volatile var histImported = -1; private set

    /**
     * Istorijos įkėlimas (vieną kartą, gnss_vault.csv): pridedamos sesijos, kurios nepersidengia su jau įsimintomis
     * (kad ta pati sesija nebūtų skaičiuojama du kartus) ir ne senesnės nei 30 d.
     */
    @Synchronized fun importHistory(hist: List<SiteMemory.Rec>, now: Long = System.currentTimeMillis()): Int {
        val all = records()
        val have = all.toList()
        var n = 0
        for (r in hist) {
            if (now - r.last > SiteMemory.MAX_AGE_MS) continue
            if (have.any { e -> r.key <= e.last && r.last >= e.key }) continue
            all.add(r); n++
        }
        all.sortBy { it.key }
        while (all.size > 500) all.removeAt(0)
        store?.let { f -> try { f.writeText(all.joinToString("") { SiteMemory.format(it) + "\n" }) } catch (_: Exception) {} }
        histImported = n
        return n
    }

    /** Visiškas atstatymas (testams): ir atmintis, ir sesijos raktas. */
    @Synchronized fun resetAll() { reset(); recs = null; curKey = 0L; savedMs = 0L; histImported = -1 }

    /**
     * disp – TDCP poslinkis nuo ankstesnės epochos (šiaurė, rytai, aukštyn, m) arba null; vel – Doplerio greitis (š, r, m/s).
     * Grąžina (platuma, ilguma, aukštis, tikslumas) arba null, kai TDCP grandinė per silpna (naudoti įprastą filtrą).
     */
    @Synchronized fun step(ms: Long, lat: Double, lon: Double, h: Double, real: Double, disp: DoubleArray?, dispSigma: Double,
                           moving: Boolean, vel: DoubleArray?): DoubleArray? {
        val dt = ((ms - lastMs) / 1000.0)
        // naujas kadras: kol vidurkiui per mažai mėginių – artimiausia atmintis iki 60 m nuo pirmos padėties
        if (lat0.isNaN() || dt > 5.0 || dt <= 0.0) { reset(); lat0 = lat; lon0 = lon; site = findSite(lat, lon, START_R, ms) }
        lastMs = ms
        val k = M * kotlin.math.cos(Math.toRadians(lat0))
        val dts = dt.coerceIn(0.2, 5.0)
        when {
            disp != null -> { cn += disp[0]; ce += disp[1]; cu += disp[2]; cvar += dispSigma * dispSigma }
            !moving -> cvar += 0.02 * 0.02 * dts
            vel != null -> { cn += vel[0] * dts; ce += vel[1] * dts; cvar += (0.3 * dts).let { it * it } }
            else -> { reset(); lat0 = lat; lon0 = lon; lastMs = ms; site = findSite(lat, lon, START_R, ms) }
        }
        tdcpHist.addLast(disp != null); while (tdcpHist.size > 60) tdcpHist.removeFirst()
        win.addLast(S((lat - lat0) * M - cn, (lon - lon0) * k - ce, h - cu, cvar, ms))
        while (win.isNotEmpty() && (cvar - win.first().cv > 4.0 || ms - win.first().ms > 600_000L)) win.removeFirst()
        lastN = win.size
        // TDCP grandinė silpna (mažai epochų su fazės poslinkiu) – sprendžia įprastas filtras
        val share = tdcpHist.count { it }.toDouble() / tdcpHist.size
        // su vietos atmintimi – nuo pirmos sekundės (pirmųjų epochų padėtis kabinoje šokinėja ~50 m); be jos – kai ≥ 10 mėginių
        used = (win.size >= 10 || site != null) && (share >= 0.3 || tdcpHist.size < 10)
        if (!used) return null
        val ns = win.map { it.n }.sorted(); val es = win.map { it.e }.sorted()
        val mn = ns[ns.size / 2]; val me = es[es.size / 2]
        // ≥ 30 mėginių: atmintis kas minutę parenkama iš naujo aplink vidurkio medianą (≤ 30 m) – pirmųjų sekundžių mediana kabinoje
        // gali būti nuslinkusi ~30 m (2026-11-30 17 val.); nutolus > 30 m – nenaudojama (kita vieta)
        if (win.size >= 30 && ms - siteCheckMs >= 60_000L) { siteCheckMs = ms; site = findSite(lat0 + mn / M, lon0 + me / k, 30.0, ms) }
        // vietos taškas perrenkant keičiasi keliais metrais – slenkama ≤ 0,2 m per epochą (be šuolio)
        site?.let { val tn = (it.lat - lat0) * M; val te = (it.lon - lon0) * k; siteTN = tn; siteTE = te
            if (!siteSet) { siteN = tn; siteE = te; siteSet = true }
            else { siteN += (tn - siteN).coerceIn(-0.2, 0.2); siteE += (te - siteE).coerceIn(-0.2, 0.2) } }
        if (site != null && win.size >= 30 && kotlin.math.hypot(siteTN - mn, siteTE - me) > 30.0) site = null
        if (site == null) siteSet = false
        val d = win.map { kotlin.math.hypot(it.n - mn, it.e - me) }
        val mad = d.sorted()[d.size / 2].coerceAtLeast(0.5)
        var sw = 0.0; var an = 0.0; var ae = 0.0; var ah = 0.0; var cnt = 0
        for ((i, s) in win.withIndex()) {
            if (d[i] > 3 * mad) continue
            val w = 1.0 / (1.0 + (cvar - s.cv)); sw += w; an += w * s.n; ae += w * s.e; ah += w * s.h; cnt++
        }
        if (cnt < (if (site != null) 1 else 5)) return null
        // savas sesijos taškas (be atminties) – įsiminti
        val anO = an / sw; val aeO = ae / sw; val ahO = ah / sw
        // atmintis: kiekviena ankstesnė sesija ~ kaip 10 min. langas (600 mėginių), iki 5 sesijų; silpsta didėjant poslinkio neapibrėžčiai.
        // Tik horizontaliai: tame pačiame taške gali būti ir kabina, ir žemė prie bokšto (aukščiai skiriasi dešimtimis metrų)
        val st = site
        siteUsed = st
        if (st != null) {
            val w = 600.0 * minOf(st.sessions, 5.0) / (1.0 + cvar)
            sw += w; an += w * siteN; ae += w * siteE
        }
        an /= sw; ae /= sw; ah = ahO
        var rr = 0.0; for ((i, s) in win.withIndex()) if (d[i] <= 3 * mad) rr += (s.n - an).let { it * it } + (s.e - ae).let { it * it }
        val rms = sqrt(rr / cnt)
        val acc = maxOf(0.5 * real, rms / sqrt(maxOf(1.0, cnt / 30.0)), 0.5)
        val oLat = lat0 + (an + cn) / M; val oLon = lon0 + (ae + ce) / k
        if (cnt >= 120) saveOwn(lat0 + (anO + cn) / M, lon0 + (aeO + ce) / k, ahO + cu, minOf(cnt, 600), ms)
        return doubleArrayOf(oLat, oLon, ah + cu, acc)
    }

    fun text(): String = "TDCP išlyginimas: " + (if (used) "naudojamas (lange %d sek.)".format(Locale.US, lastN) else "nenaudojamas (per mažai fazės poslinkių – įprastas filtras)") +
        "; vietos atmintis: " + (siteUsed?.let { "naudojama – %d ankstesn. sesijų (svoris %.1f), seniausia prieš %.0f d.".format(Locale.US, it.count, it.sessions, it.oldestDays) }
            ?: if (store == null) "išjungta" else "šioje vietoje dar nėra") +
        (if (histImported >= 0) " (iš istorijos įkelta sesijų: $histImported)" else "")
}

/**
 * Vietos atmintis: sesijų taškai (raktas – sesijos pradžia, paskutinis atnaujinimas, platuma, ilguma, aukštis, mėginių skaičius).
 * Vietos taškas – ankstesnių sesijų aplink (≤ spindulys) svertinis vidurkis: svoris – mėginių dalis nuo 10 min. ir senumas (pusė per 14 d.),
 * sesijos, nutolusios nuo svertinės medianos daugiau nei max(10 m, 3 × medianinis nuokrypis), atmetamos.
 */
object SiteMemory {
    class Rec(val key: Long, val last: Long, val lat: Double, val lon: Double, val h: Double, val n: Int)
    /** sessions – efektyvus sesijų skaičius (svorių suma), count – kiek sesijų panaudota, oldestDays – seniausios amžius. */
    class Site(val lat: Double, val lon: Double, val h: Double, val sessions: Double, val count: Int, val oldestDays: Double)
    const val MAX_AGE_MS = 30L * 86_400_000L
    private const val M = 111_320.0

    fun format(r: Rec) = "%d,%d,%.8f,%.8f,%.2f,%d".format(Locale.US, r.key, r.last, r.lat, r.lon, r.h, r.n)

    fun parse(lines: List<String>): List<Rec> = lines.mapNotNull { l ->
        val v = l.trim().split(','); if (v.size < 6) null else try {
            Rec(v[0].toLong(), v[1].toLong(), v[2].toDouble(), v[3].toDouble(), v[4].toDouble(), v[5].toInt())
        } catch (_: Exception) { null }
    }

    /**
     * Istorija iš gnss_vault.csv (programos padėtis kas epochą): sesijos (tarpas > 30 s) dalijamos į iki valandos ilgio dalis,
     * kiekvienos – neišlygintos padėties vidurkis be atokių (> 3 × medianinio nuokrypio). Dalys trumpesnės nei 2 min., judant
     * (> 20 % epochų) ar labai išsibarsčiusios (medianinis nuokrypis > 25 m) – praleidžiamos. before – tik ankstesnės epochos.
     */
    fun fromVault(lines: Sequence<String>, before: Long): List<Rec> {
        val out = ArrayList<Rec>()
        var iMs = -1; var iLa = -1; var iLo = -1; var iH = -1; var iMv = -1
        val ms = ArrayList<Long>(); val la = ArrayList<Double>(); val lo = ArrayList<Double>(); val hh = ArrayList<Double>(); val mv = ArrayList<Boolean>()
        fun flush() {
            if (ms.size >= 120 && mv.count { it } <= ms.size / 5) {
                val idx = ms.indices.filter { !mv[it] }
                val mLa = idx.map { la[it] }.sorted()[idx.size / 2]; val mLo = idx.map { lo[it] }.sorted()[idx.size / 2]
                val k = M * kotlin.math.cos(Math.toRadians(mLa))
                val d = idx.map { kotlin.math.hypot((la[it] - mLa) * M, (lo[it] - mLo) * k) }
                val mad = d.sorted()[d.size / 2].coerceAtLeast(0.5)
                val ins = idx.filterIndexed { j, _ -> d[j] <= 3 * mad }
                if (mad <= 25.0 && ins.size >= 60)
                    out.add(Rec(ms.first(), ms.last(), ins.sumOf { la[it] } / ins.size, ins.sumOf { lo[it] } / ins.size, ins.sumOf { hh[it] } / ins.size, minOf(ins.size, 600)))
            }
            ms.clear(); la.clear(); lo.clear(); hh.clear(); mv.clear()
        }
        for (l in lines) {
            val v = l.split(',')
            if (iMs < 0) {
                iMs = v.indexOf("laikas_ms"); iLa = v.indexOf("platuma"); iLo = v.indexOf("ilguma"); iH = v.indexOf("aukstis_m"); iMv = v.indexOf("judama")
                if (iMs < 0 || iLa < 0 || iLo < 0 || iH < 0) return out
                continue
            }
            if (v.size <= maxOf(iMs, iLa, iLo, iH)) continue
            val t = v[iMs].toLongOrNull() ?: continue
            val a = v[iLa].toDoubleOrNull() ?: continue; val b = v[iLo].toDoubleOrNull() ?: continue; val c = v[iH].toDoubleOrNull() ?: continue
            if (t <= 0L || t >= before || (a == 0.0 && b == 0.0) || a.isNaN() || b.isNaN()) continue
            if (ms.isNotEmpty() && (t - ms.last() > 30_000L || t < ms.last() || t - ms.first() > 3_600_000L)) flush()
            ms.add(t); la.add(a); lo.add(b); hh.add(c); mv.add(iMv >= 0 && v.getOrNull(iMv)?.trim() == "1")
        }
        flush()
        return out
    }

    fun site(recs: List<Rec>, lat: Double, lon: Double, radius: Double, now: Long, exclude: Long): Site? {
        val k = M * kotlin.math.cos(Math.toRadians(lat))
        fun dist(r: Rec) = kotlin.math.hypot((r.lat - lat) * M, (r.lon - lon) * k)
        val c = recs.filter { it.key != exclude && now - it.last in 0..MAX_AGE_MS && it.n >= 60 && dist(it) <= radius }
        if (c.isEmpty()) return null
        fun w(r: Rec) = (minOf(r.n, 600) / 600.0) * Math.pow(0.5, (now - r.last) / (14.0 * 86_400_000.0))
        fun wmed(v: List<Pair<Double, Double>>): Double {
            val s = v.sortedBy { it.first }; val half = s.sumOf { it.second } / 2; var acc = 0.0
            for (p in s) { acc += p.second; if (acc >= half) return p.first }
            return s.last().first
        }
        val mLat = wmed(c.map { it.lat to w(it) }); val mLon = wmed(c.map { it.lon to w(it) })
        val d = c.map { kotlin.math.hypot((it.lat - mLat) * M, (it.lon - mLon) * k) }
        val lim = maxOf(10.0, 3.0 * d.sorted()[d.size / 2])
        val keep = c.filterIndexed { i, _ -> d[i] <= lim }
        val sw = keep.sumOf { w(it) }; if (sw <= 0.0) return null
        return Site(keep.sumOf { w(it) * it.lat } / sw, keep.sumOf { w(it) * it.lon } / sw, keep.sumOf { w(it) * it.h } / sw, sw, keep.size,
            keep.maxOf { (now - it.last) / 86_400_000.0 })
    }
}
