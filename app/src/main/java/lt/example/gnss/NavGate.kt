package lt.example.gnss


/**
 * Navigaciniai pranešimai (efemeridės) priimami tik iš palydovų, kurie šiuo metu nėra tildomi:
 * rankinis tildymas arba silpnas signalas žemiau tos sistemos automatinio slenksčio ([CnoMask.minFor]).
 * Tas pats sprendimas kaip palydovo tildymas – ne atskiras jungiklis. Jei palydovo signalo dar nežinome – priimama.
 */
object NavGate {
    @Volatile private var cn0: Map<String, Float> = emptyMap()

    /** Atnaujinama kiekvieną epochą iš palydovų sąrašo (raktas – sistema + SV, pvz. „GPS22“). */
    fun update(sats: List<Pair<String, Float>>) {
        cn0 = sats.associate { it.first to it.second }
    }

    /** Sistemos pavadinimas pagal GnssNavigationMessage tipą (aukštesnis baitas). */
    fun constOfType(type: Int): String? = when (type shr 8) {
        1 -> "GPS"; 2 -> "QZS"; 3 -> "GLO"; 5 -> "BDS"; 6 -> "GAL"; else -> null
    }

    fun accept(type: Int, svid: Int): Boolean {
        val const = constOfType(type) ?: return true
        val key = const + svid
        if (ManualMute.has(key)) return false
        val c = cn0[key] ?: return true
        return c >= CnoMask.minFor(const)
    }
}
