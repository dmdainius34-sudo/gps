package lt.example.craneplan

/**
 * Bokštinių kranų modeliai (matmenys – kaip Vault `Crane3D.MODELS`; tinklai – assets kataloge crane_XXX.bin, generuoja tools/crane_models skriptai).
 * Vietinė sistema: x – skersai strėlės, y – išilgai (+ strėlė, − uodega), m.
 */
class CModel(
    val name: String, val file: String,
    /** Modelio strėlės ir uodegos ilgiai (tinklo), atsvarų išorinis kraštas. */
    val jib0: Double, val tail0: Double, val cwOut: Double,
    /** Numatyti matmenys: aukštis Ho (nuo pagrindo iki sukimosi lygio), strėlės siekis, uodegos ilgis (m). */
    val defH: Double, val defJib: Double, val defTail: Double,
    /** Leidžiami strėlės ir uodegos ilgiai (m). */
    val minJib: Double, val maxJib: Double, val minTail: Double, val maxTail: Double,
    val mastW: Double, val defTw: Double, val mastTop: Double,
    val norm: Boolean, val base: Double, val slew0: Double,
    val jibOpt: DoubleArray, val jibBase: Double, val tipSwitch: Int, val tipOff: Double, val drumTail: Boolean
)

object Models {
    private val OPT_331 = doubleArrayOf(5.28, 5.26, 5.23, 5.18, 5.16, 5.13, 5.11)
    private val OPT_181 = doubleArrayOf(5.22, 5.2, 5.2, 5.2, 5.2, 5.2)
    val all: Array<CModel> = arrayOf(
        CModel("CTT-331", "crane_ft.bin", 45.61, 17.0, -18.0, 39.45, 45.0, 19.9, 40.0, 75.0, 14.0, 24.0,
            2.44, 1.76, 0.85, true, 0.0, 1.0, OPT_331, 40.0, 2, 1.5, true),
        CModel("CTT-181", "crane_181.bin", 38.2, 15.4, -15.4, 32.9, 45.0, 15.4, 35.0, 65.0, 11.0, 19.0,
            2.10, 1.90, 0.6, true, 0.0, 1.0, OPT_181, 35.0, 3, 3.0, false),
        CModel("LH 290 HC", "crane_290.bin", 55.59, 22.7, -22.7, 30.0, 48.3, 22.7, 31.7, 70.0, 18.0, 27.0,
            2.30, 2.30, 1.9, true, 0.0, 1.0, DoubleArray(0), 40.0, 2, 0.0, true),
        CModel("Bėginis", "crane_rail.bin", 31.14, 18.28, -16.24, 14.5, 31.1, 18.3, 25.0, 35.0, 14.0, 22.0,
            2.99, 2.99, 0.0, false, 3.92, 14.5, DoubleArray(0), 40.0, 2, 1.5, true)
    )
}
