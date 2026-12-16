package lt.example.craneplan

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** Krano tinklas: n trikampių; pos – po 9 float (x, y, z ×3), col – ARGB, kind – detalės rūšis (žr. Vault Crane3D). */
class Mesh(val n: Int, val pos: FloatArray, val col: IntArray, val kind: ByteArray)

/** Apskaičiuotas vaizdas iš viršaus: v – po 6 float trikampiui (x, −y metrais), c – po 3 spalvas, trikampiai surūšiuoti (apatiniai pirmiau). */
class Built(val v: FloatArray, val c: IntArray, val tris: Int)

object Topdown {
    const val CORE = 1.0

    /** Tinklo skaitymas: "CRN2", tada du tinklai (detalus, grubus) – imamas detalus. */
    fun parse(b: ByteArray): Mesh? {
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val mg = ByteArray(4)
        bb.get(mg)
        if (String(mg) != "CRN2") return null
        val k = bb.int
        val ps = FloatArray(9 * k)
        val cs = IntArray(k)
        val rs = ByteArray(k)
        for (i in 0 until k) {
            for (j in 0 until 9) ps[9 * i + j] = bb.float
            val r = bb.get().toInt() and 255
            val g = bb.get().toInt() and 255
            val bl = bb.get().toInt() and 255
            cs[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
            rs[i] = bb.get()
        }
        return Mesh(k, ps, cs, rs)
    }

    private val cache = HashMap<String, Mesh?>()
    @Synchronized
    fun mesh(ctx: Context, file: String): Mesh? =
        cache.getOrPut(file) { ctx.assets.open(file).use { parse(it.readBytes()) } }

    fun stretch(y: Double, kj: Double, kt: Double): Double =
        if (y > CORE) CORE + (y - CORE) * kj else if (y < -CORE) -CORE + (y + CORE) * kt else y

    /** Kiek papildomų strėlės sekcijų rodoma pagal siekį. */
    fun nOpt(m: CModel, jib: Double): Int =
        if (m.jibOpt.isEmpty()) 0 else Math.round((jib - m.jibBase) / 5.0).toInt().coerceIn(0, m.jibOpt.size)

    fun optShift(m: CModel, n: Int): Double {
        var s = 0.0
        for (i in 0 until n) s += m.jibOpt[i]
        return s
    }

    /**
     * Vaizdas iš viršaus (ortografinis): tas pats tempimas kaip Vault (strėlė – kj, uodega – kt, atsvarai – 1:1), apatinės dalys piešiamos pirmiau.
     * jib – siekis (m), tail – uodegos ilgis, h – aukštis Ho (tik gyliui), cabR – kabina dešinėje (mesh pusė −x).
     */
    fun build(me: Mesh, m: CModel, jib: Double, tail: Double, h: Double, cabR: Boolean): Built {
        val nO = nOpt(m, jib)
        val oSh = optShift(m, nO)
        val kj = (jib + m.tipOff - CORE) / (m.jib0 + oSh - CORE)
        val kt = (tail - CORE) / (m.tail0 - CORE)
        val twk = m.defTw / m.mastW
        val mx = if (cabR) -1.0 else 1.0
        val k = me.n
        val p = me.pos
        val px = FloatArray(6 * k)
        val pz = FloatArray(k)
        val sh = FloatArray(k)
        val ok = BooleanArray(k)
        var cnt = 0
        val ex = DoubleArray(3)
        val ey = DoubleArray(3)
        val ez = DoubleArray(3)
        // šviesa iš viršaus, truputį iš kairės-priekio – reljefui
        val ll = sqrt(0.35 * 0.35 + 0.45 * 0.45 + 0.82 * 0.82)
        val lx = -0.35 / ll
        val ly = 0.45 / ll
        val lz = 0.82 / ll
        for (i in 0 until k) {
            val kd = me.kind[i].toInt()
            if (kd in 21..29 && kd - 21 >= nO) continue
            if ((kd == 30 && nO >= m.tipSwitch) || (kd == 31 && nO < m.tipSwitch)) continue
            val moving = kd != 0 && kd != 6
            for (v in 0 until 3) {
                val x0 = p[9 * i + 3 * v].toDouble()
                val y0 = p[9 * i + 3 * v + 1].toDouble()
                val z0 = p[9 * i + 3 * v + 2].toDouble()
                val xe: Double
                val yn: Double
                val z: Double
                if (moving) {
                    xe = x0 * mx
                    yn = when (kd) {
                        4 -> y0 - m.cwOut - tail
                        9 -> if (m.drumTail) y0 - m.cwOut - tail else stretch(y0, kj, kt)
                        8 -> if (y0 <= m.cwOut + 3.5) y0 - m.cwOut - tail else stretch(y0, kj, kt)
                        30, 31 -> stretch(y0 + oSh, kj, kt)
                        else -> stretch(y0, kj, kt)
                    }
                    z = h + z0
                } else {
                    val sx = if (m.norm || z0 > m.base) twk else 1.0
                    xe = x0 * sx
                    yn = y0 * sx
                    z = if (kd == 6) h + z0
                    else if (m.norm) z0 * (h - m.mastTop)
                    else if (z0 <= m.base) z0
                    else m.base + (z0 - m.base) * (h - m.base) / (m.slew0 - m.base)
                }
                ex[v] = xe; ey[v] = yn; ez[v] = z
            }
            for (v in 0 until 3) {
                px[6 * i + 2 * v] = ex[v].toFloat()
                px[6 * i + 2 * v + 1] = (-ey[v]).toFloat()
            }
            pz[i] = ((ez[0] + ez[1] + ez[2]) / 3.0).toFloat()
            val ux = ex[1] - ex[0]; val uy = ey[1] - ey[0]; val uz = ez[1] - ez[0]
            val vx = ex[2] - ex[0]; val vy = ey[2] - ey[0]; val vz = ez[2] - ez[0]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            sh[i] = if (nl < 1e-12) 0.8f else (0.5 + 0.5 * abs((nx * lx + ny * ly + nz * lz) / nl)).toFloat()
            ok[i] = true
            cnt++
        }
        val order = ArrayList<Int>(cnt)
        for (i in 0 until k) if (ok[i]) order.add(i)
        order.sortBy { pz[it] }
        val v = FloatArray(6 * cnt)
        val c = IntArray(3 * cnt)
        for ((o, i) in order.withIndex()) {
            for (j in 0 until 6) v[6 * o + j] = px[6 * i + j]
            val cc = me.col[i]
            val s = sh[i]
            val r = ((cc shr 16 and 255) * s).toInt().coerceIn(0, 255)
            val g = ((cc shr 8 and 255) * s).toInt().coerceIn(0, 255)
            val b = ((cc and 255) * s).toInt().coerceIn(0, 255)
            val col = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            c[3 * o] = col; c[3 * o + 1] = col; c[3 * o + 2] = col
        }
        return Built(v, c, cnt)
    }
}
