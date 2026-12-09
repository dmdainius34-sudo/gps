package lt.example.gnss

import kotlin.math.exp

/**
 * C/N0 glodinimas (eksponentinis, laiko konstanta TAU s) kiekvienam signalui atskirai: lusto C/N0 įverčio triukšmas
 * (telefonas, ramiai gulint: ~0,6–0,75 dB-Hz kiekvienoje sekundėje, nepriklausomas) nebetrukdo slenksčio ir svorių sprendimams –
 * palydovai ties slenksčiu nebemirksi. Tikri pokyčiai (atspindžiai, ~0,5–2 min.) lieka.
 * C/N0 grafike ir programos padėtyje – išjungta (grafikas turi rodyti tai, ką naudoja padėtis). Padėtyje – išjungta (replay 2026-12-09: sąrašo keitimų −20…−50 %, bet D3 paklaida p50
 * 2,0 → 2,7 m, D2 / zip p90 blogiau); prop „cno.tau“ – tik pakartojimui.
 */
class CnoSmooth(private val tau: Double) {
    private val st = HashMap<String, DoubleArray>()          // [reikšmė, laikas s]

    /** t – laikas sekundėmis; tarpas > 2,5 s ar laiko šuolis atgal – pradedama iš naujo. */
    @Synchronized fun of(key: String, cn: Double, t: Double): Double {
        if (tau <= 0.0 || cn <= 0.0) return cn
        val s = st[key]
        if (s == null || t - s[1] > 2.5 || t < s[1]) { st[key] = doubleArrayOf(cn, t); return cn }
        if (t == s[1]) return s[0]
        s[0] += (1.0 - exp(-(t - s[1]) / tau)) * (cn - s[0]); s[1] = t
        return s[0]
    }

    @Synchronized fun clear() = st.clear()

    companion object {
        /** Programos padėčiai: numatyta išjungta (0). */
        val SPP_TAU = System.getProperty("cno.tau")?.toDoubleOrNull() ?: 0.0
        /**
         * C/N0 grafikui: išjungta (0) – grafikas rodo tą patį neglodintą C/N0, kurį naudoja programos padėtis
         * (vartotojas 2026-12-09: lygios linijos, kai skaičiavimui glodinimas nenaudojamas, klaidina).
         */
        const val CHART_TAU = 0.0
    }
}
