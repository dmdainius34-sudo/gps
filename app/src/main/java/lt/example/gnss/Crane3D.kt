package lt.example.gnss

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Eksperimentas: bokštinio krano 3D modelis (vartotojo SketchUp → Collada, supaprastintas iki ~12 tūkst. trikampių, assets/crane.bin)
 * ant plano / žemėlapio. Pastatomas ties kryželiu (numatytai – išmatuotas bokšto centras), strėlė sukasi pagal planšetės kryptį
 * (planšetė kabinoje sukasi kartu su kranu): strėlės azimutas = planšetės kryptis + pastovus kampas (kalibruojamas kryželiu).
 * Piešia PlanOverlayView (Android sluoksnis, dvigubo tikslumo projekcija kaip plano), tolimesni trikampiai pirmiau.
 *
 * crane.bin: "CRN1", n; kiekvienam trikampiui 9 float (x, y, z) + RGB + požymis (1 – sukasi su strėle).
 * Vietinė sistema: x – skersai strėlės, y – išilgai strėlės (+ į strėlės galą), z – aukštyn, m; ašis (0, 0).
 * Besisukančios dalies z – santykinis su sukimosi lygiu (m); stiebo z – dalis 0..1 (tempiama iki sukimosi aukščio).
 */
object Crane3D {
    @Volatile var on = false
    @Volatile var lat = 54.7400170; @Volatile var lon = 25.2545162      // išmatuotas bokšto centras (ETRS89, 2026-12-10)
    /** Sukimosi lygio (strėlės apačios) aukštis virš žemės, m (CTT-181: kablio aukštis 21,1 m + ~1 m). */
    @Volatile var slewH = 22.0
    /** Strėlės azimutas = planšetės kryptis + offset (°). */
    @Volatile var offset = 0.0
    @Volatile var calibrated = false
    /** Paskutinis strėlės azimutas (°), NaN – kryptis nežinoma (tada rodoma pagal paskutinę). */
    @Volatile var lastAz = 0.0

    private var n = 0
    private var pos = FloatArray(0)      // 9 n
    private var col = IntArray(0)        // n (ARGB, be šešėliavimo)
    private var rot = BooleanArray(0)
    private var nrm = FloatArray(0)      // 3 n (vietinė normalė)

    /** Ekranui paruošta (PlanOverlayView): viršūnės (x, y) ir spalvos, cnt viršūnių. */
    class Scr(val v: FloatArray, val c: IntArray, val cnt: Int)
    @Volatile var scr: Scr? = null

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE)
        on = p.getBoolean("on", false)
        lat = p.getFloat("lat_hi", 0f).toDouble().let { if (it == 0.0) lat else it + p.getFloat("lat_lo", 0f) }
        lon = p.getFloat("lon_hi", 0f).toDouble().let { if (it == 0.0) lon else it + p.getFloat("lon_lo", 0f) }
        slewH = p.getFloat("slew_h", 22f).toDouble()
        offset = p.getFloat("offset", 0f).toDouble(); calibrated = p.getBoolean("cal", false)
        if (n == 0) try { parse(ctx.assets.open("crane.bin").use { it.readBytes() }) } catch (_: Exception) {}
    }

    fun save(ctx: Context) {
        // float neturi pakankamo tikslumo laipsniams (~1 m) – saugoma dviem dalimis
        val lh = lat.toFloat(); val oh = lon.toFloat()
        ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE).edit()
            .putBoolean("on", on).putFloat("lat_hi", lh).putFloat("lat_lo", (lat - lh).toFloat())
            .putFloat("lon_hi", oh).putFloat("lon_lo", (lon - oh).toFloat())
            .putFloat("slew_h", slewH.toFloat()).putFloat("offset", offset.toFloat()).putBoolean("cal", calibrated).apply()
    }

    private fun parse(b: ByteArray) {
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        val mg = ByteArray(4); bb.get(mg); if (String(mg) != "CRN1") return
        val k = bb.int
        val ps = FloatArray(9 * k); val cs = IntArray(k); val rs = BooleanArray(k); val ns = FloatArray(3 * k)
        for (i in 0 until k) {
            for (j in 0 until 9) ps[9 * i + j] = bb.float
            val r = bb.get().toInt() and 255; val g = bb.get().toInt() and 255; val bl = bb.get().toInt() and 255
            cs[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
            rs[i] = bb.get().toInt() != 0
        }
        pos = ps; col = cs; rot = rs; nrm = ns; n = k
    }

    /** Strėlės azimutas pagal planšetės kryptį (°), arba paskutinis žinomas. */
    fun jibAz(devHead: Double): Double {
        if (!devHead.isNaN()) lastAz = ((devHead + offset) % 360 + 360) % 360
        return lastAz
    }

    /** Kalibruoti: strėlė dabar rodo į tašką (la, lo). */
    fun calibrateTo(la: Double, lo: Double, devHead: Double): Boolean {
        if (devHead.isNaN()) return false
        val k = 111_320.0
        val e = (lo - lon) * k * cos(Math.toRadians(lat)); val nn = (la - lat) * k
        if (sqrt(e * e + nn * nn) < 2.0) return false
        val az = Math.toDegrees(kotlin.math.atan2(e, nn))
        offset = ((az - devHead) % 360 + 360) % 360; calibrated = true; lastAz = az
        return true
    }

    /**
     * Projekcija į ekraną (GL gija, kas kadrą). eye(e, n, u, out) – vietinis taškas (m nuo pagrindo rytų, šiaurės, aukštyn) → akies sistema;
     * toScr(eye, out) – akies taškas → ekranas. Akis žiūri į −z: tolimesnis – didesnis −z.
     */
    fun project(az: Double, e0: DoubleArray, eE: DoubleArray, eN: DoubleArray, eU: DoubleArray,
                toScr: (DoubleArray, FloatArray, Int) -> Boolean) {
        val k = n
        if (!on || k == 0) { scr = null; return }
        val a = Math.toRadians(az); val ca = cos(a); val sa = sin(a)
        val sv = FloatArray(6 * k); val depth = FloatArray(k); val shade = FloatArray(k); val ok = BooleanArray(k)
        val ey = DoubleArray(3); val tmp = FloatArray(2)
        // šviesa iš viršaus ir pietvakarių (vietinė ENU)
        val lx = -0.45; val ly = -0.55; val lz = 0.70
        val p = pos
        val wE = DoubleArray(3); val wN = DoubleArray(3); val wU = DoubleArray(3)
        for (i in 0 until k) {
            val r = rot[i]; var good = true; var dz = 0.0
            for (v in 0 until 3) {
                val x = p[9 * i + 3 * v].toDouble(); val y = p[9 * i + 3 * v + 1].toDouble(); val z0 = p[9 * i + 3 * v + 2].toDouble()
                val z = if (r) slewH + z0 else z0 * slewH
                // stiebas nesisuka (modelio y – šiaurė), besisukanti dalis – pagal strėlės azimutą
                val ee: Double; val nn: Double
                if (r) { ee = x * ca + y * sa; nn = -x * sa + y * ca } else { ee = x; nn = y }
                wE[v] = ee; wN[v] = nn; wU[v] = z
                for (j in 0 until 3) ey[j] = e0[j] + ee * eE[j] + nn * eN[j] + z * eU[j]
                dz += ey[2]
                if (!toScr(ey, tmp, 0)) { good = false; break }
                sv[6 * i + 2 * v] = tmp[0]; sv[6 * i + 2 * v + 1] = tmp[1]
            }
            if (!good) continue
            ok[i] = true; depth[i] = dz.toFloat()
            // normalė pasaulio ENU
            val ux = wE[1] - wE[0]; val uy = wN[1] - wN[0]; val uz = wU[1] - wU[0]
            val vx = wE[2] - wE[0]; val vy = wN[2] - wN[0]; val vz = wU[2] - wU[0]
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            shade[i] = if (nl < 1e-12) 0.8f else (0.55 + 0.45 * kotlin.math.abs((nx * lx + ny * ly + nz * lz) / nl)).toFloat()
        }
        // tolimesni (labiau neigiamas z) – pirmiau
        val idx = (0 until k).filter { ok[it] }.sortedBy { depth[it] }
        val outV = FloatArray(idx.size * 6); val outC = IntArray(idx.size * 3)
        var o = 0
        for (i in idx) {
            System.arraycopy(sv, 6 * i, outV, 6 * o, 6)
            val c = col[i]; val s = shade[i]
            val rr = ((c shr 16 and 255) * s).toInt().coerceIn(0, 255); val gg = ((c shr 8 and 255) * s).toInt().coerceIn(0, 255); val bb = ((c and 255) * s).toInt().coerceIn(0, 255)
            val cc = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
            outC[3 * o] = cc; outC[3 * o + 1] = cc; outC[3 * o + 2] = cc
            o++
        }
        scr = Scr(outV, outC, o * 3)
    }

    fun clear() { scr = null }
}
