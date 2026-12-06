package lt.example.gnss

import java.util.Locale

/**
 * Lusto AGC (automatinio stiprinimo) ir „baseband“ C/N0 patikra. MediaTek MT6686 (SM-X926B) AGC visada pateikia pastovią reikšmę
 * (GnssMeasurement – 6 dB, kartais 4 dB; GnssLogger rodo 10 dB), o baseband C/N0 = C/N0 − 4,0 arba − 4,5 dB – ne atskiras matavimas.
 * Tokiu atveju trukdžių / apgaulės aptikimas pagal AGC (pvz. GnssLogger „Spoof/Jam“) neveikia – ataskaitoje tai parašoma.
 */
object AgcCheck {
    private const val MAX_KEYS = 50
    private val agc = HashMap<Long, Int>()
    private val bbDiff = HashMap<Long, Int>()
    @Volatile var n = 0L
        private set

    /** Paskutinė AGC reikšmė (dB) – pakrovėjo poveikiui (PowerWatch). */
    @Volatile var last = Double.NaN
    @Synchronized fun add(agcDb: Double?, cn0: Double, bbCn0: Double?) {
        n++
        if (agcDb != null && !agcDb.isNaN()) last = agcDb
        if (agcDb != null && !agcDb.isNaN()) { val k = Math.round(agcDb * 10); if (k in agc || agc.size < MAX_KEYS) agc[k] = (agc[k] ?: 0) + 1 }
        if (bbCn0 != null && !bbCn0.isNaN()) { val k = Math.round((cn0 - bbCn0) * 10); if (k in bbDiff || bbDiff.size < MAX_KEYS) bbDiff[k] = (bbDiff[k] ?: 0) + 1 }
    }

    @Synchronized fun reset() { agc.clear(); bbDiff.clear(); n = 0 }

    private fun vals(m: Map<Long, Int>) = m.entries.sortedByDescending { it.value }.take(3).joinToString(", ") { "%.1f dB".format(Locale.US, it.key / 10.0) }

    @Synchronized fun text(): String = buildString {
        val na = agc.values.sum()
        append("AGC (automatinis stiprinimas): ")
        when {
            na < 200 -> append("dar per mažai matavimų")
            agc.size <= 3 -> append("lustas pateikia pastovią reikšmę (${vals(agc)}, $na matavimų) – netikra; trukdžių / apgaulės aptikimas pagal AGC (pvz. GnssLogger „Spoof/Jam“) šiame prietaise neveikia – vertinti pagal C/N0 pasiskirstymą kryptimis, orbitų atitikimą ir laiką")
            else -> append("kinta (${agc.size} skirtingų reikšmių, $na matavimų) – tinka trukdžiams vertinti")
        }
        val nb = bbDiff.values.sum()
        if (nb >= 200) {
            append("\nBaseband C/N0: ")
            if (bbDiff.size <= 3) append("visada C/N0 − ${vals(bbDiff)} – lusto perskaičiuota, ne atskiras matavimas")
            else append("atskiras matavimas (${bbDiff.size} skirtingų skirtumų nuo C/N0)")
        }
    }
}
