package lt.example.gnss

/**
 * Tas pats palydovas tame pačiame dažnyje vienoje epochoje gali būti du kartus: GPS III siunčia L1 C/A ir L1C
 * (lustas pateikia abu, skiriasi tik kodo tipas). Kuris matavimas paliekamas:
 *  - GPS L1: C/A (kodas "C"), jei jis pakankamai stiprus (≥ CA_MIN_DBHZ) – transliuojamas laikrodis ir TGD skirti C/A;
 *  - kitais atvejais (ir senuose įrašuose be kodo stulpelio) – stipresnis C/N0.
 */
object RawPick {
    /** Stulpelis gnss_raw.csv pabaigoje (GnssMeasurement.getCodeType(); tuščias, jei lustas nepateikia). */
    const val CODE_COL = "kodas"
    const val CA_MIN_DBHZ = 20.0

    /** true – naujas matavimas (code, cn0) geresnis už jau turimą (oldCode, oldCn0). */
    fun better(code: String, cn0: Double, oldCode: String, oldCn0: Double): Boolean {
        val ca = code == "C" && cn0 >= CA_MIN_DBHZ
        val oldCa = oldCode == "C" && oldCn0 >= CA_MIN_DBHZ
        if (ca != oldCa) return ca
        return cn0 > oldCn0
    }
}
