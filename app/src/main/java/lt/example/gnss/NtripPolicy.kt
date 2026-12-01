package lt.example.gnss

/**
 * NTRIP ryšio laikai (be Android priklausomybių, kad būtų galima tikrinti vienetų testais).
 *
 * Bazė siunčia pataisas kas sekundę, todėl tyla ilgiau nei STREAM_TIMEOUT_MS reiškia nutrūkusį ryšį. Anksčiau tyla buvo aptinkama po 30 s,
 * o persijungimo pauzė (kai ryšio dar nėra) augo iki 60 s – 2026-12 įrašuose pataisų nutrūkimai užtrukdavo 26–113 s (tikroji priežastis
 * nepatvirtinta; aptikimas ir pauzė prie to galėjo prisidėti). Pataisų amžiaus (AoD) ribos nekeičiamos: įprastai pataisos ~1 s senumo.
 */
object NtripPolicy {
    /** Atsakymo antraštės laukimas po prisijungimo. */
    const val HANDSHAKE_TIMEOUT_MS = 15_000
    /** Laukimas iki pirmos žinutės po GGA: VRS tinklas gali pradėti siųsti ne iš karto. */
    const val FIRST_DATA_TIMEOUT_MS = 20_000
    /** Tyla jau tekant duomenims (bazė siunčia kas 1 s). */
    const val STREAM_TIMEOUT_MS = 6_000
    const val START_WAIT_MS = 2_000L
    /** Didžiausia pauzė tarp prisijungimo bandymų (anksčiau 60 s). */
    const val MAX_WAIT_MS = 10_000L
    /** Konfigūracijos klaida (vartotojas / slaptažodis, nėra taško): kartoti dažnai beprasmiška ir gali užblokuoti paskyrą. */
    const val CONFIG_WAIT_MS = 30_000L
    /** Tyla ilgesnė nei tiek – laikoma nutrūkimu ataskaitoje. */
    const val OUTAGE_MIN_MS = 3_000L

    fun nextWait(w: Long): Long = minOf(w * 2, MAX_WAIT_MS)

    /**
     * Tylos riba pagal stebimą pataisų žinučių intervalą: 1 Hz bazei – STREAM_TIMEOUT_MS; lėtesniam srautui (pvz. kas 5 s) – 4 intervalai,
     * kad lėtas, bet gyvas srautas nebūtų nuolat nutraukinėjamas. Ne daugiau kaip 30 s (kaip anksčiau).
     */
    fun streamTimeoutMs(avgIntervalMs: Double): Int =
        if (avgIntervalMs.isNaN() || avgIntervalMs <= 0.0) STREAM_TIMEOUT_MS else (4.0 * avgIntervalMs).coerceIn(STREAM_TIMEOUT_MS.toDouble(), 30_000.0).toInt()

    /** Serveris atmetė prisijungimą (pirma atsakymo eilutė): konfigūracijos klaida – ilga pauzė, kitaip (5xx, nėra atsakymo) – trumpa su didėjimu. */
    fun rejectWait(first: String, backoff: Long): Long =
        if (first.contains("401") || first.contains("403") || first.contains("404") || first.startsWith("SOURCETABLE")) CONFIG_WAIT_MS else backoff
}
