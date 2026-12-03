package lt.example.gnss

import java.util.Locale

/**
 * „Ar čia yra sąlygos centimetrams (RTK FIX)?“ – gyvas rodiklis iš lusto fazės (ADR). Būtina, bet nepakankama sąlyga.
 * Sveikiesiems ciklams nustatyti reikia ≥ [NEED] palydovų, kurie vienu metu turi:
 * stiprų signalą (≥ [CN0] dB-Hz – silpnesnio fazė trūkinėja: kabinos įraše 2026-12-03 < 25 dB-Hz be šuolių 0–2 %, ≥ 30 dB-Hz ~80 %),
 * nenutrūkusią fazę ≥ [ARC_S] s, naudojami padėčiai (virš kaukės, praėjo RAIM) ir turi bazės pataisas.
 * GLONASS neskaičiuojamas (FDMA – sveikieji ciklai telefone nenustatomi).
 */
object CmReady {
    const val CN0 = 30.0
    const val ARC_S = 60.0
    const val NEED = 5

    private val start = HashMap<Int, Double>()     // palydovo nenutrūkusios stiprios fazės pradžia
    private val lastT = HashMap<Int, Double>()
    private val lastAdr = HashMap<Int, DoubleArray>()
    /** Lusto šuolio žymės, kurias Doppler parodė kaip netikras. */
    @Volatile var falseFlags = 0; private set
    @Volatile var strong = 0; private set           // naudojamų ne GLONASS palydovų su ≥ CN0
    @Volatile var phaseOk = 0; private set          // iš jų su nenutrūkusia faze ≥ ARC_S
    @Volatile var ready = 0; private set            // iš jų su bazės pataisomis
    @Volatile var base = false; private set
    @Volatile var used = 0; private set
    private val hist = ArrayDeque<Boolean>()        // paskutinės 10 min.
    @Volatile var ms = 0L; private set

    /** Viena epocha: t – GPS laikas (s), usedIds – padėčiai naudoti („G05“), baseIds – bazės pataisų palydovai (null – bazės nėra). */
    fun update(t: Double, meas: List<Sp3V5.M>, usedIds: Set<String>, baseIds: Set<String>?) {
        var st = 0; var ph = 0; var rd = 0
        for (m in meas) {
            val k = m.key
            val prev = lastT[k]
            // lusto šuolio žymė dažnai netikra (2026-12-03 kabinoje 461 iš ~800): jei fazės pokytis atitinka Doppler (±1 m) – fazė nenutrūko
            val slipFlag = (m.adrState and Sp3V4.ADR_CYCLE_SLIP) != 0
            val pa = lastAdr[k]
            val falseFlag = slipFlag && m.adr != null && m.prr != null && pa != null && prev != null && t - prev in 0.2..1.5 &&
                kotlin.math.abs(m.adr - pa[0] - 0.5 * (m.prr + pa[1]) * (t - prev)) < 1.0
            if (falseFlag) falseFlags++
            val ok = m.adr != null && (m.adrState and Sp3V4.ADR_VALID) != 0 && (m.adrState and Sp3V4.ADR_RESET) == 0 &&
                (!slipFlag || falseFlag) && m.cn0 >= CN0
            if (m.adr != null && m.prr != null) lastAdr[k] = doubleArrayOf(m.adr, m.prr) else lastAdr.remove(k)
            if (!ok) start.remove(k)
            else if (prev == null || t - prev > 1.5 || k !in start) start[k] = t
            lastT[k] = t
            if (m.sys == 'R' || m.id !in usedIds || m.cn0 < CN0) continue
            st++
            val s = start[k] ?: continue
            if (t - s < ARC_S) continue
            ph++
            if (baseIds != null && m.id in baseIds) rd++
        }
        if (lastT.size > 400) { val old = lastT.filterValues { t - it > 60.0 }.keys; old.forEach { lastT.remove(it); start.remove(it); lastAdr.remove(it) } }
        strong = st; phaseOk = ph; ready = rd; base = baseIds != null; used = usedIds.size
        hist.addLast(rd >= NEED); while (hist.size > 600) hist.removeFirst()
        ms = System.currentTimeMillis()
    }

    /** Dalis paskutinių epochų (iki 10 min.), kai centimetrai buvo galimi. */
    fun share(): Double = if (hist.isEmpty()) Double.NaN else hist.count { it }.toDouble() / hist.size

    fun verdict(): String = when {
        ms == 0L -> "nežinoma"
        ready >= NEED -> "YRA"
        ready == NEED - 1 -> "ribinės"
        else -> "NĖRA"
    }

    fun text(): String {
        if (ms == 0L) return "Sąlygos centimetrams (RTK FIX): dar nėra matavimų"
        val why = when {
            strong < NEED -> "per silpni signalai – planšetę guldyti ekranu į dangų, arčiau lango / lauke"
            phaseOk < NEED -> "fazė trūkinėja – laukti nejudinant arba atviresnė vieta"
            !base -> "nėra NTRIP bazės"
            ready < NEED -> "bazė neturi pataisų šiems palydovams (pvz. BeiDou)"
            else -> ""
        }
        return "Sąlygos centimetrams (RTK FIX): %s – palydovų su ≥ %.0f dB-Hz %d, iš jų fazė ≥ %.0f s %d, su bazės pataisomis %d (reikia ≥ %d; GLONASS neskaičiuojamas)%s%s".format(Locale.US,
            verdict(), CN0, strong, ARC_S, phaseOk, ready, NEED,
            share().let { if (it.isNaN()) "" else "; per 10 min. galimi %.0f %% laiko".format(Locale.US, 100 * it) },
            if (why.isEmpty()) "; tai būtina, bet nepakankama – FIX dar turi išlaikyti ratio ir patikrą su programos padėtimi (2026-12-03 kabinoje sąlygos buvo 63 % laiko, bet teisingo FIX nebuvo)" else "; trukdo: $why") +
            (if (falseFlags > 0) "; netikrų lusto šuolio žymių (Doppler) $falseFlags" else "")
    }
}
