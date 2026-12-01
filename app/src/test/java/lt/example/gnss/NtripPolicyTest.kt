package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NtripPolicyTest {
    /** Pauzė tarp bandymų: 2 → 4 → 8 → 10 → 10 s (anksčiau iki 60 s). */
    @Test
    fun backoffIsCappedAt10Seconds() {
        var w = NtripPolicy.START_WAIT_MS; val seq = ArrayList<Long>()
        repeat(6) { seq.add(w); w = NtripPolicy.nextWait(w) }
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 10_000L, 10_000L, 10_000L), seq)
    }

    /** Tylos riba tekant duomenims trumpa (bazė siunčia kas 1 s), bet ilgesnė nei 1–2 praleistos sekundės; laukimas iki pirmos žinutės ilgesnis. */
    @Test
    fun timeoutsAreOrdered() {
        assertTrue(NtripPolicy.STREAM_TIMEOUT_MS in 4_000..10_000)
        assertTrue(NtripPolicy.FIRST_DATA_TIMEOUT_MS > NtripPolicy.STREAM_TIMEOUT_MS)
        assertTrue(NtripPolicy.HANDSHAKE_TIMEOUT_MS >= NtripPolicy.STREAM_TIMEOUT_MS)
        assertTrue(NtripPolicy.OUTAGE_MIN_MS < NtripPolicy.STREAM_TIMEOUT_MS)
    }

    /** Neteisingas vartotojas / slaptažodis ar taškas – ilga pauzė (ne dažnas kartojimas); serverio klaida ar nėra atsakymo – trumpa. */
    @Test
    fun rejectWaitDependsOnReason() {
        assertEquals(NtripPolicy.CONFIG_WAIT_MS, NtripPolicy.rejectWait("HTTP/1.1 401 Unauthorized", 2_000L))
        assertEquals(NtripPolicy.CONFIG_WAIT_MS, NtripPolicy.rejectWait("HTTP/1.0 403 Forbidden", 4_000L))
        assertEquals(NtripPolicy.CONFIG_WAIT_MS, NtripPolicy.rejectWait("SOURCETABLE 200 OK", 2_000L))
        assertEquals(NtripPolicy.CONFIG_WAIT_MS, NtripPolicy.rejectWait("ICY 404 Mount Point Not Found", 2_000L))
        assertEquals(4_000L, NtripPolicy.rejectWait("HTTP/1.1 503 Service Unavailable", 4_000L))
        assertEquals(8_000L, NtripPolicy.rejectWait("", 8_000L))
    }

    /** Tylos riba: 1 Hz srautui – 6 s; lėtesniam (kas 5 s) – 20 s; ne daugiau kaip 30 s; nežinomam intervalui – numatyta. */
    @Test
    fun streamTimeoutFollowsMessageInterval() {
        assertEquals(6_000L, NtripPolicy.streamTimeoutMs(1_000.0).toLong())
        assertEquals(6_000L, NtripPolicy.streamTimeoutMs(1_300.0).toLong())
        assertEquals(20_000L, NtripPolicy.streamTimeoutMs(5_000.0).toLong())
        assertEquals(30_000L, NtripPolicy.streamTimeoutMs(20_000.0).toLong())
        assertEquals(6_000L, NtripPolicy.streamTimeoutMs(Double.NaN).toLong())
    }
}
