package lt.example.gnss

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Mažiausias signalo stiprumas (dB-Hz) programos sprendiniuose (SP3, RTK, realus tikslumas); lusto padėties neveikia. */
object CnoMask {
    @Volatile var min = 20.0
    /** Automatinis slenkstis (NLO šliaužiklis juda pats); pajudinus ranka – išjungiamas. */
    @Volatile var auto = false
    const val LO = 15.0
    /** Automatinio slenksčio viršus: GSDC 2023 važiavimuose 15–30 dB-Hz – vienodai gerai, 35 – blogiau (p95 5,2 → 5,7 m), todėl ne aukščiau 30. */
    const val HI = 30.0

    class S(val sys: String, val cn0: Double, val elDeg: Double, val azDeg: Double)

    /** Slenksčio t tinkamumas: 2 – perteklius ≥ 3 ir PDOP ≤ 3; 1 – perteklius ≥ 1 ir PDOP ≤ 6 (padėtis dar gera); 0 – per mažai. */
    fun level(t: Double, sats: List<S>): Int {
        val s = sats.filter { it.cn0 >= t && it.elDeg >= 10.0 }
        val red = s.size - 3 - s.map { it.sys }.distinct().size
        if (red < 1) return 0
        val p = pdop(s)
        return if (red >= 3 && p <= 3.0) 2 else if (p <= 6.0) 1 else 0
    }

    /** Aukščiausias slenkstis su 2 lygiu; jei tokio nėra – su 1 lygiu; kitaip – žemiausias. */
    fun target(sats: List<S>): Double {
        for (need in intArrayOf(2, 1)) {
            var t = HI
            while (t >= LO) { if (level(t, sats) >= need) return t; t -= 1.0 }
        }
        return LO
    }

    /** PDOP su vienu bendru laikrodžiu (apytiksliai – geometrijai įvertinti). */
    fun pdop(s: List<S>): Double = dop(s)?.let { sqrt(it[0] + it[1] + it[2]) } ?: Double.MAX_VALUE

    /** VDOP (vietinis zenitas) su vienu bendru laikrodžiu. */
    fun vdop(s: List<S>): Double = dop(s)?.let { sqrt(it[2]) } ?: Double.MAX_VALUE

    /** (QEE, QNN, QUU) – kovariacijos įstrižainė ENU ašyse; null – geometrija išsigimusi. */
    private fun dop(s: List<S>): DoubleArray? {
        if (s.size < 4) return null
        val a = Array(4) { DoubleArray(8) }
        for (p in s) {
            val el = Math.toRadians(p.elDeg); val az = Math.toRadians(p.azDeg)
            val g = doubleArrayOf(-cos(el) * sin(az), -cos(el) * cos(az), -sin(el), 1.0)
            for (i in 0..3) for (j in 0..3) a[i][j] += g[i] * g[j]
        }
        for (i in 0..3) a[i][4 + i] = 1.0
        for (c in 0..3) {
            var p = c
            for (k in c + 1..3) if (abs(a[k][c]) > abs(a[p][c])) p = k
            if (abs(a[p][c]) < 1e-12) return null
            val t = a[c]; a[c] = a[p]; a[p] = t
            val d = a[c][c]; for (j in 0..7) a[c][j] /= d
            for (k in 0..3) if (k != c) { val f = a[k][c]; if (f != 0.0) for (j in 0..7) a[k][j] -= f * a[c][j] }
        }
        return doubleArrayOf(a[0][4].coerceAtLeast(0.0), a[1][5].coerceAtLeast(0.0), a[2][6].coerceAtLeast(0.0))
    }

    /** Atskiras slenkstis kiekvienai sistemai (GPS, GAL, GLO, BDS…); jei nėra – bendras [min]. Tik automatiniu režimu. */
    private val perSys = HashMap<String, Double>()

    /** Sistemos raidė (Sp3V5.M.sys) -> pavadinimas, kuriuo raktuojami slenksčiai. */
    fun constOfSys(sys: Char): String = when (sys) { 'G' -> "GPS"; 'E' -> "GAL"; 'C' -> "BDS"; 'R' -> "GLO"; 'J' -> "QZS"; else -> sys.toString() }

    /** Slenkstis konkrečiai sistemai (dB-Hz). */
    fun minFor(const: String): Double = perSys[const] ?: min

    private val upNs = HashMap<String, Int>()
    private val downNs = HashMap<String, Int>()

    /**
     * Kartą per sekundę, kai auto – kiekvienai sistemai atskirai: tikslas = jos palydovų C/N0 mediana − 2 dB (ribos LO..HI).
     * Keičiama lėtai, kaip ir bendras slenkstis: aukštyn po 1 dB, kai ≥ 20 s tikslas bent 2 dB aukščiau; žemyn po 1 dB, kai ≥ 30 s tikslas žemiau.
     * Mažiau kaip 3 palydovams sistemos slenkstis nekeičiamas. Grąžina true, jei bent vienos sistemos slenkstis pasikeitė.
     */
    @Synchronized fun autoStep(sats: List<S>): Boolean {
        if (!auto) { upNs.clear(); downNs.clear(); perSys.clear(); return false }
        var changed = false
        for (c in sats.map { it.sys }.distinct()) {
            val cn = sats.filter { it.sys == c && it.elDeg >= 10.0 }.map { it.cn0 }.sorted()
            if (cn.size < 3) continue
            val cur = minFor(c)
            val tgt = (cn[cn.size / 2] - 2.0).coerceIn(LO, HI)
            var up = upNs[c] ?: 0
            var down = downNs[c] ?: 0
            var nw = cur
            up = if (tgt >= cur + 2.0) up + 1 else 0
            down = if (tgt < cur) down + 1 else 0
            if (up >= 20) { nw = cur + 1.0; up = 15 }
            else if (down >= 30) { nw = cur - 1.0; down = 25 }
            upNs[c] = up; downNs[c] = down
            if (nw == cur) continue
            AppDiag.thr(cur, nw, cn.count { it >= nw })
            perSys[c] = nw
            changed = true
        }
        return changed
    }
}
