package lt.example.gnss

import java.util.Locale
import kotlin.math.abs

/**
 * Lauko bandymų diagnostika ataskaitai (ZIP ir Claude): kaip per paskutines 30 min. veikė programos padėtis,
 * automatinis signalo slenkstis, žinomas aukštis ir NLO ryšio spalva. Tik atmintyje, kas sekundę po eilutę.
 */
object AppDiag {
    private class E(val ms: Long, val thr: Double, val auto: Boolean, val heard: Int, val used: Int, val hCon: Boolean,
                    val hacc: Double, val jump: Double, val freeDh: Double, val outJump: Double = Double.NaN, val smN: Double = Double.NaN)
    private class T(val ms: Long, val from: Double, val to: Double, val sats: Int)
    private class L(val ms: Long, val q: Float, val lost: Double)

    private const val KEEP_MS = 30 * 60_000L
    private val eps = ArrayDeque<E>()
    private val thrs = ArrayDeque<T>()
    private val links = ArrayDeque<L>()
    private var prevLat = Double.NaN; private var prevLon = Double.NaN
    private var oLat = Double.NaN; private var oLon = Double.NaN

    private fun <X> trim(q: ArrayDeque<X>, ms: (X) -> Long, now: Long) { while (q.isNotEmpty() && now - ms(q.first()) > KEEP_MS) q.removeFirst() }

    /** Programos padėtis apskaičiuota. */
    /** sol – sprendinys, out – išlyginta padėtis (tokia perduodama kitoms programoms). */
    private var restarts0 = -1; private var restartsN = 0
    @Synchronized fun pos(heard: Int, sol: PositionSolver.Solution, hCon: Boolean, out: PositionSolver.Solution, smN: Double = Double.NaN, restarts: Int = 0) {
        if (restarts0 < 0) restarts0 = restarts
        restartsN = restarts - restarts0
        val now = System.currentTimeMillis()
        val jump = if (prevLat.isNaN()) 0.0 else PositionSolver.horizDist(prevLat, prevLon, sol.lat, sol.lon)
        prevLat = sol.lat; prevLon = sol.lon
        val oj = if (oLat.isNaN()) 0.0 else PositionSolver.horizDist(oLat, oLon, out.lat, out.lon)
        oLat = out.lat; oLon = out.lon
        eps.addLast(E(now, CnoMask.min, CnoMask.auto, heard, sol.sats, hCon, sol.hacc, jump, KnownHeight.freeDh, oj, smN))
        trim(eps, { it.ms }, now)
    }

    /** Padėties nėra (per mažai palydovų virš slenksčio arba sprendinys nepavyko). */
    /** Programos padėties orbitų šaltinis kiekvienai epochai: SP3 ar transliuojamos efemeridės, ir persijungimai. */
    private var orbSp3 = 0; private var orbBr = 0; private var orbSw = 0; private var orbLast: Boolean? = null
    @Synchronized fun orbit(sp3: Boolean) {
        if (sp3) orbSp3++ else orbBr++
        if (orbLast != null && orbLast != sp3) orbSw++
        orbLast = sp3
    }

    @Synchronized fun noPos(heard: Int) {
        val now = System.currentTimeMillis()
        eps.addLast(E(now, CnoMask.min, CnoMask.auto, heard, 0, false, Double.NaN, Double.NaN, Double.NaN))
        trim(eps, { it.ms }, now)
    }

    @Synchronized fun thr(from: Double, to: Double, sats: Int) {
        val now = System.currentTimeMillis()
        thrs.addLast(T(now, from, to, sats)); trim(thrs, { it.ms }, now)
    }

    @Synchronized fun link(q: Float?, lost: Double) {
        val now = System.currentTimeMillis()
        if (links.isNotEmpty() && now - links.last().ms < 900L) return
        links.addLast(L(now, q ?: Float.NaN, lost)); trim(links, { it.ms }, now)
    }

    private fun hms(ms: Long) = java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date(ms))
    private fun pct(a: Int, b: Int) = if (b == 0) "—" else "%.0f %%".format(Locale.US, 100.0 * a / b)
    private fun q(l: List<Double>, p: Double) = if (l.isEmpty()) Double.NaN else l.sorted()[((l.size - 1) * p).toInt()]

    @Synchronized fun text(): String = buildString {
        appendLine("=== PROGRAMOS PADĖTIS, SLENKSTIS, ŽINOMAS AUKŠTIS, NLO (paskutinės ${if (eps.isEmpty()) 0 else (eps.last().ms - eps.first().ms) / 60_000 + 1} min.) ===")
        if (eps.isEmpty()) { appendLine("Duomenų dar nėra"); return@buildString }
        val ok = eps.filter { it.used > 0 }
        appendLine("Epochų ${eps.size}: su padėtimi ${ok.size}, be padėties ${eps.size - ok.size} (${pct(eps.size - ok.size, eps.size)})")
        if (ok.isNotEmpty()) {
            val acc = ok.map { it.hacc }
            appendLine("Naudota palydovų: vid. %.1f, min %d, max %d; girdima virš slenksčio vid. %.1f".format(Locale.US,
                ok.map { it.used }.average(), ok.minOf { it.used }, ok.maxOf { it.used }, eps.map { it.heard }.average()))
            appendLine("Tikslumo įvertis: mediana %.1f m, 90 %% %.1f m; šuoliai tarp epochų: > 5 m – %d, > 20 m – %d, didžiausias %.0f m".format(Locale.US,
                q(acc, 0.5), q(acc, 0.9), ok.count { it.jump > 5.0 }, ok.count { it.jump > 20.0 }, ok.maxOf { it.jump }))
            val oj = ok.map { it.outJump }.filter { !it.isNaN() }
            if (oj.isNotEmpty()) appendLine("Išlyginta padėtis (kitoms programoms): šuoliai > 2 m – %d, > 5 m – %d, didžiausias %.1f m".format(Locale.US,
                oj.count { it > 2.0 }, oj.count { it > 5.0 }, oj.maxOrNull() ?: 0.0))
            val sn = ok.map { it.smN }.filter { !it.isNaN() }
            if (sn.isNotEmpty()) appendLine("Glodinimas pagal Doplerį: vidutinis glodinimo ilgis %.0f s (daugiausia 60), palydovų glodinimų pradėta iš naujo %d".format(Locale.US,
                sn.average(), restartsN) + " (nuo paleidimo: " + LiveRtk.smoothWhy() + ")")
            val hc = ok.filter { it.hCon }
            appendLine("Su žinomu aukščiu: ${hc.size} epochų (${pct(hc.size, ok.size)}), iš jų iš 3–4 palydovų ${hc.count { it.used <= 4 }}" +
                (if (hc.isNotEmpty()) "; tikslumas su aukščiu mediana %.1f m, be jo %.1f m".format(Locale.US,
                    q(hc.map { it.hacc }, 0.5), q(ok.filter { !it.hCon }.map { it.hacc }, 0.5)) else ""))
            val fd = eps.map { it.freeDh }.filter { !it.isNaN() }
            if (fd.isNotEmpty()) appendLine("Aukščio patikra (padėtis be aukščio – įvestas): vid. %+.1f m, didžiausias |%.0f| m; dabar %s".format(Locale.US,
                fd.average(), fd.maxOf { abs(it) }, if (KnownHeight.conflict) "NENAUDOJAMAS (nesutampa)" else "tinka"))
        }
        if (orbSp3 + orbBr > 0) appendLine("Orbitos programos padėtyje: SP3 %s, transliuojamos efemeridės %s; persijungimų %d (kiekvienas – kitas palydovų rinkinys, padėtis gali šokti). %s".format(Locale.US,
            pct(orbSp3, orbSp3 + orbBr), pct(orbBr, orbSp3 + orbBr), orbSw, Sp3Live.loadText()) +
            "; BeiDou iš BRDC (SP3 jų neturi) paskutinėje epochoje: ${LiveRtk.bdsFromBrdc}; GPS / Galileo, kurių nėra SP3, iš BRDC: ${LiveRtk.gpsGalFromBrdc}")
        appendLine("Silpni palydovai (iki %.0f dB-Hz žemiau slenksčio, svoris ×%.1f) paskutinėje epochoje: %d. %s".format(Locale.US,
            LiveRtk.SOFT_DB, LiveRtk.WEAK_W, LiveRtk.weakUsed, LiveRtk.GloBias.text()))
        LiveRtk.sppLast?.let { sp ->
            val sh = Etrs.shiftNE(Etrs.yearOf(System.currentTimeMillis()), sp.lat, sp.lon)
            appendLine(if (Etrs.enabled) "Koordinačių sistema: ETRS89 (LKS-94 pagrindas, kaip Lietuvos žemėlapiai ir LitPOS); Vault padėtis perskaičiuota iš ITRF (SP3 orbitos): poslinkis į šiaurę %+.2f m, į rytus %+.2f m. RTK – jau ETRS89 (bazės koordinatės)".format(Locale.US, sh[0], sh[1])
                else "Koordinačių sistema: ITRF / WGS84 (neperskaičiuota į ETRS89; skirtumas %.2f m)".format(Locale.US, kotlin.math.hypot(sh[0], sh[1])))
        }
        appendLine("Režimas: " + (if (NetLoc.on) "INTERNETO VIETA (Wi-Fi ir bokštai; žymeklis – " + (NetLoc.pos()?.let { "±%.0f m".format(java.util.Locale.US, it[2]) } ?: "vietos dar nėra") + ")" else if (ChipMode.on) "TIK LUSTAS (žymeklis – lusto vieta, Vault pataisymai ir bandomoji vieta išjungti)" else "Vault (žymeklis – Vault apskaičiuota vieta)"))
        appendLine(ChipFix.text())
        appendLine(TurnDir.text())
        appendLine(FrameProf.text)
        appendLine("BeiDou B1C (kai B1I nėra ar per silpnas, savas laikrodis, ≥ 3 palydovai): " + (if (LiveRtk.B1cUse.enabled) "įjungtas; paskutinėje epochoje B1C – ${LiveRtk.B1cUse.lastUsed} iš ${LiveRtk.B1cUse.lastOf} BeiDou palydovų" else "išjungtas"))
        appendLine("L5 pirmumas (L5 / E5a / B2a vietoj L1 – atsparesnis atspindžiams): " + (if (LiveRtk.L5Pref.enabled) "įjungtas; paskutinėje epochoje L5 – ${LiveRtk.L5Pref.lastUsed} iš ${LiveRtk.L5Pref.lastOf} palydovų" + (if (LiveRtk.L5Pref.lastUsed == 0) " (prietaisas L5 neteikia arba per silpnas)" else "") else "išjungtas"))
        appendLine("Sąžiningas tikslumas: formalus įvertis keliamas iki stebimos sklaidos stovint (2 min.); dabar sklaida neišlygintos %.1f m, išlygintos (žymeklio) %.1f m".format(Locale.US, LiveRtk.lastRawScatter, LiveRtk.lastOutScatter))
        appendLine("Išmoktas kabinos / aplinkos žemėlapis programos padėtyje: " + (if (CabinMap.useInSpp) "naudojamas (atspindžių kryptys ×0,15, užstotos ×0,4); paskutinėje epochoje sumažinta palydovų: ${LiveRtk.mapWeighted}" else "nenaudojamas"))
        appendLine("Pastovūs atspindžiai (liekana > %.0f m to paties ženklo ≥ %d epochų, C/N0 < %.0f): ".format(java.util.Locale.US, LiveRtk.NlosBias.NLOS_M, LiveRtk.NlosBias.NLOS_N, LiveRtk.NlosBias.NLOS_CN0) + if (LiveRtk.NlosBias.enabled) "svoris ×0,1; paskutinėje epochoje palydovų: ${LiveRtk.NlosBias.flagged}" else "išjungta")
        appendLine("Suliejimas su kitu prietaisu: " + PeerLink.text(LiveRtk.selfPos()))
        appendLine("Pastatų šešėlis: " + BuildingShadow.text())
        appendLine("Zenito taisyklė: palydovai ≥ %.0f° netildomi; paskutinėje epochoje tokių silpnų palikta %d".format(java.util.Locale.US, LiveRtk.ZEN_EL, LiveRtk.zenKept))
        append(AccRef.text())
        val th = eps.map { it.thr }
        appendLine("Slenkstis: %s, vid. %.0f, min %.0f, max %.0f dB-Hz; automatinių pakeitimų %d".format(Locale.US,
            if (CnoMask.auto) "automatinis" else "rankinis", th.average(), th.minOrNull() ?: 0.0, th.maxOrNull() ?: 0.0, thrs.size))
        thrs.toList().takeLast(12).forEach { appendLine("  ${hms(it.ms)} %.0f → %.0f (tinkamų palydovų %d)".format(Locale.US, it.from, it.to, it.sats)) }
        val lq = links.filter { !it.q.isNaN() }
        if (lq.isNotEmpty()) appendLine("NLO spalva: vid. %.0f; geltona (> 38) %s, žydra (31–38) %s, mėlyna (23–30) %s, juoda (≤ 22) %s; stiprių palydovų dingimų (svertinai) %.0f".format(Locale.US,
            lq.map { it.q.toDouble() }.average(), pct(lq.count { it.q > 38f }, lq.size), pct(lq.count { it.q > 30f && it.q <= 38f }, lq.size),
            pct(lq.count { it.q > 22f && it.q <= 30f }, lq.size), pct(lq.count { it.q <= 22f }, lq.size), links.sumOf { it.lost }))
    }
}
