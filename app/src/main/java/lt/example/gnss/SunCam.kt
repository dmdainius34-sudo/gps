package lt.example.gnss

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Galinė kamera kaip taikiklis: mažiausia ekspozicija; Saulė ar Mėnulis randami kaip kontrastingiausia dėmė tinkamame aukštyje (ir dieną tarp debesų),
 * jos kryptis kameros ašies atžvilgiu perskaičiuojama į prietaiso koordinates (natūralioje padėtyje: X dešinėn, Y aukštyn, nugarėlė = −Z).
 */
class SunCam(private val ctx: Context, private val onFrame: (Frame) -> Unit, private val onError: (String) -> Unit) {
    /** found – rasta ryški dėmė; nx, ny – padėtis kadre 0..1; vec – vienetinis vektorius prietaiso (natūraliame) kadre; sat – dėmės plotas, % kadro. */
    class Frame(val found: Boolean, val nx: Double, val ny: Double, val vec: DoubleArray?, val peak: Int, val areaPct: Double, val aspect: Double,
                /** Sumažintas pilkas kadras (neapdoroto jutiklio padėtis) ir jo dydis – kad vartotojas matytų, ką mato kamera. */
                val thumb: IntArray? = null, val tw: Int = 0, val th: Int = 0,
                /** Visi kontrastingi kandidatai ir padidinta (64×64) sritis aplink pasirinktą. */
                val cands: List<Cand> = emptyList(), val crop: IntArray? = null, val shape: MoonShape.Result? = null)
    /** Kontrastinga dėmė: padėtis kadre 0..1, kryptis prietaiso kadre, plotas (taškais), kontrasto suma, didžiausias ryškumas. */
    class Cand(val nx: Double, val ny: Double, val vec: DoubleArray, val n: Int, val strength: Double, val peak: Int) { var accepted = false }

    companion object { const val CROP = 128 }

    /** Kandidato atranka (pvz. pagal aukštį – Mėnulio/Saulės aukštis žinomas tiksliai); null – visi tinka. */
    @Volatile var accept: ((DoubleArray) -> Boolean)? = null

    private var thread: HandlerThread? = null
    private var camera: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    @Volatile private var closed = false
    var info = ""
        private set
    /** Jutiklio orientacija (°) – kadrui pasukti į ekrano padėtį. */
    var orient = 90
        private set
    private var lab: IntArray? = null
    private var bytes: ByteArray? = null
    /** Laukiamas Mėnulio vaizdas rastai krypčiai (prietaiso kadre): kampinis skersmuo (°), apšviesta dalis, Saulės kryptis dangaus plokštumoje (prietaiso vektorius). */
    @Volatile var expect: ((DoubleArray) -> Triple<Double, Double, DoubleArray?>?)? = null
    /** Refrakcijos suplojimas (vertikalus / horizontalus skersmuo) – Mėnulio ploto patikrai. */
    @Volatile var flattening = 1.0
    /** Mėnuliui – rankinė trumpa ekspozicija (kitaip naktį jis perdega į didelę švytinčią dėmę). */
    @Volatile var shortExposure = false
    private var expNs = 333_333L                 // ~1/3000 s
    /** Žvaigždei – ilga rankinė ekspozicija (~0,5–1 s) ir didelis jautrumas; taškinė žvaigždė neturi prapulti mažinant kadrą. */
    @Volatile var starMode = false
    private var starExpNs = 250_000_000L       // 0,25 s – 4 kadrai per s; paieška – iš kelių paskutinių kadrų sumos
    private val starStack = ArrayDeque<IntArray>()
    private var isoMax = 1600
    private var manualOk = false
    private var isoMin = 100
    private var expRange: android.util.Range<Long>? = null
    private var reqFn: (() -> Unit)? = null
    private var frameNo = 0
    private var queue: IntArray? = null

    @SuppressLint("MissingPermission")
    fun start() {
        try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK }
                ?: return onError("Galinės kameros nėra")
            val ch = cm.getCameraCharacteristics(id)
            val phys = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)!!
            val pix = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)!!
            val act = ch.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)!!
            val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: return onError("Nėra židinio nuotolio")
            val orient = (ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90).also { this.orient = it }
            val aeRange = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            manualOk = ch.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true
            isoMin = ch.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)?.lower ?: 100
            isoMax = minOf(3200, ch.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)?.upper ?: 1600)
            expRange = ch.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val effW = phys.width.toDouble() * act.width() / pix.width
            val map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
            val aspect = act.width().toDouble() / act.height()
            // didesnė raiška (~2000 px pločio): Mėnulis kadre ~15 taškų, kampas taškui ~0,03°; jei tokios nėra – iki 1100 px
            val all = map.getOutputSizes(ImageFormat.YUV_420_888)
            val sizes = all.filter { it.width in 1400..4100 }.ifEmpty { all.filter { it.width in 400..1100 } }
            val size = sizes.filter { abs(it.width.toDouble() / it.height - aspect) < 0.02 }.maxByOrNull { it.width }
                ?: sizes.maxByOrNull { it.width } ?: return onError("Nėra tinkamo kadro dydžio")
            val fpx = focal.toDouble() * size.width / effW
            // sensoriaus ašys prietaiso (natūralios padėties) koordinatėse: „dešinė“ ir „žemyn“ neapdorotame kadre
            val right: DoubleArray; val down: DoubleArray
            when (orient) {
                0 -> { right = doubleArrayOf(1.0, 0.0, 0.0); down = doubleArrayOf(0.0, -1.0, 0.0) }
                180 -> { right = doubleArrayOf(-1.0, 0.0, 0.0); down = doubleArrayOf(0.0, 1.0, 0.0) }
                270 -> { right = doubleArrayOf(0.0, 1.0, 0.0); down = doubleArrayOf(1.0, 0.0, 0.0) }
                else -> { right = doubleArrayOf(0.0, -1.0, 0.0); down = doubleArrayOf(-1.0, 0.0, 0.0) }
            }
            info = "kamera $id, ${size.width}×${size.height}, f=%.1f mm, regos laukas %.0f°, orientacija $orient°".format(
                java.util.Locale.US, focal, Math.toDegrees(2 * Math.atan(effW / (2.0 * focal)))) + (if (shortExposure || starMode) (if (manualOk) ", rankinė ekspozicija" else ", rankinė ekspozicija nepalaikoma") else "")
            val th = HandlerThread("suncam").also { it.start() }; thread = th
            val h = Handler(th.looper)
            val rd = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2); reader = rd
            rd.setOnImageAvailableListener({ r ->
                val img = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
                try {
                    val pl = img.planes[0]; val w = img.width; val hh = img.height; val rs = pl.rowStride
                    val buf = pl.buffer; val arr = bytes?.takeIf { it.size == buf.remaining() } ?: ByteArray(buf.remaining()).also { bytes = it }; buf.get(arr)
                    var max = 0
                    for (y in 0 until hh step 2) { val o = y * rs; for (x in 0 until w step 2) { val v = arr[o + x].toInt() and 0xFF; if (v > max) max = v } }
                    // sumažintas kadras rodymui (~640 px pločio)
                    val st = maxOf(1, w / 640); val tw = w / st; val tht = hh / st
                    val thumb = IntArray(tw * tht) { i -> val g = arr[(i / tw) * st * rs + (i % tw) * st].toInt() and 0xFF; (0xFF shl 24) or (g shl 16) or (g shl 8) or g }
                    val asp = size.width.toDouble() / size.height
                    // Kontrastas, ne absoliutus ryškumas: dieną Mėnulis ne šviesesnis už debesis, bet šviesesnis už aplinką.
                    // Pusinė raiška (2×2 vidurkis), fonas – 25×25 langas (integralinis vaizdas), kontrastas = taškas − fonas.
                    // paieškos tinklelis ~480 px pločio (ds× mažesnis), tikslus centras – pilna raiška
                    val ds = maxOf(2, w / 480)
                    val w2 = w / ds; val h2 = hh / ds
                    val y2raw = if (starMode) IntArray(w2 * h2) { i -> val x0 = (i % w2) * ds; val y0 = (i / w2) * ds; var m = 0
                            for (yy in y0 until minOf(hh, y0 + ds)) for (xx in x0 until minOf(w, x0 + ds)) { val g = arr[yy * rs + xx].toInt() and 0xFF; if (g > m) m = g }; m }
                        else IntArray(w2 * h2) { i -> val x = (i % w2) * ds; val y = (i / w2) * ds
                        ((arr[y * rs + x].toInt() and 0xFF) + (arr[y * rs + x + 1].toInt() and 0xFF) + (arr[(y + 1) * rs + x].toInt() and 0xFF) + (arr[(y + 1) * rs + x + 1].toInt() and 0xFF)) / 4 }
                    // žvaigždė: paskutinių kadrų vidurkis (~1 s šviesos iš viso) – triukšmas mažesnis, silpna žvaigždė išryškėja
                    val y2 = if (!starMode) y2raw else {
                        val nStack = (1_000_000_000L / starExpNs).toInt().coerceIn(1, 4)
                        if (starStack.isNotEmpty() && starStack.first().size != y2raw.size) starStack.clear()
                        starStack.addLast(y2raw); while (starStack.size > nStack) starStack.removeFirst()
                        if (starStack.size == 1) y2raw else IntArray(y2raw.size) { i -> var t = 0; for (a in starStack) t += a[i]; t / starStack.size }
                    }
                    val ii = LongArray((w2 + 1) * (h2 + 1))
                    for (y in 0 until h2) { var row = 0L; for (x in 0 until w2) { row += y2[y * w2 + x]; ii[(y + 1) * (w2 + 1) + x + 1] = ii[y * (w2 + 1) + x + 1] + row } }
                    val rad = maxOf(4, 24 / ds)
                    val con = IntArray(w2 * h2)
                    for (y in 0 until h2) for (x in 0 until w2) {
                        val xa = maxOf(0, x - rad); val xb = minOf(w2, x + rad + 1); val ya = maxOf(0, y - rad); val yb = minOf(h2, y + rad + 1)
                        val sum = ii[yb * (w2 + 1) + xb] - ii[ya * (w2 + 1) + xb] - ii[yb * (w2 + 1) + xa] + ii[ya * (w2 + 1) + xa]
                        con[y * w2 + x] = y2[y * w2 + x] - (sum / ((xb - xa) * (yb - ya))).toInt()
                    }
                    // triukšmo lygis: kontrasto modulio mediana (atsitiktinė 4000 taškų imtis)
                    val smp = IntArray(4000) { kotlin.math.abs(con[(it * 7919) % con.size]) }; smp.sort()
                    val thr = maxOf(10, 6 * maxOf(1, smp[smp.size / 2]))
                    val lb = lab?.takeIf { it.size == w2 * h2 } ?: IntArray(w2 * h2).also { lab = it }
                    val q = queue?.takeIf { it.size == w2 * h2 } ?: IntArray(w2 * h2).also { queue = it }
                    java.util.Arrays.fill(lb, 0)
                    var label = 0
                    val cands = ArrayList<Cand>()
                    for (i0 in 0 until w2 * h2) {
                        if (lb[i0] != 0 || con[i0] < thr) continue
                        label++; var head = 0; var tail = 0; q[tail++] = i0; lb[i0] = label
                        var n = 0; var sx = 0.0; var sy = 0.0; var str = 0L; var pk = 0
                        while (head < tail) {
                            val c = q[head++]; val cx = c % w2; val cy = c / w2
                            n++; sx += cx; sy += cy; str += con[c]; if (y2[c] > pk) pk = y2[c]
                            for (dy in -1..1) for (dx in -1..1) {
                                val nx = cx + dx; val ny = cy + dy
                                if (nx < 0 || ny < 0 || nx >= w2 || ny >= h2) continue
                                val j = ny * w2 + nx
                                if (lb[j] == 0 && con[j] >= thr) { lb[j] = label; if (tail < q.size) q[tail++] = j }
                            }
                        }
                        if (n < (if (starMode) 1 else 2) || n * ds * ds > (if (starMode) 2000 else 12000)) continue            // pavieniai karšti taškai ir dideli debesų kraštai – ne
                        var cx = (sx / n) * ds + ds / 2.0; var cy = (sy / n) * ds + ds / 2.0
                        // patikslinimas pilna raiška: šviesumo virš fono svoriais lange aplink dėmę (žvaigždei – ne: viename kadre ji per silpna)
                        if (!starMode) run {
                            val r = (ds * 3 + 2 * sqrt(n.toDouble()) * ds).toInt().coerceIn(6, 60)
                            val x0 = (cx - r).toInt().coerceAtLeast(0); val x1 = (cx + r).toInt().coerceAtMost(w - 1)
                            val yA = (cy - r).toInt().coerceAtLeast(0); val yB = (cy + r).toInt().coerceAtMost(hh - 1)
                            var bs = 0L; var bn = 0
                            for (x in x0..x1) { bs += (arr[yA * rs + x].toInt() and 0xFF) + (arr[yB * rs + x].toInt() and 0xFF); bn += 2 }
                            for (y in yA..yB) { bs += (arr[y * rs + x0].toInt() and 0xFF) + (arr[y * rs + x1].toInt() and 0xFF); bn += 2 }
                            val bg = bs.toDouble() / bn
                            var ws = 0.0; var wx = 0.0; var wy = 0.0
                            for (y in yA..yB) for (x in x0..x1) { val d = (arr[y * rs + x].toInt() and 0xFF) - bg - 2.0; if (d > 0) { ws += d; wx += d * x; wy += d * y } }
                            if (ws > 0) { cx = wx / ws + 0.5; cy = wy / ws + 0.5 }
                        }
                        val tu = (cx - w / 2.0) / fpx; val tv = (cy - hh / 2.0) / fpx
                        val v = DoubleArray(3) { tu * right[it] + tv * down[it] + (if (it == 2) -1.0 else 0.0) }
                        val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
                        cands.add(Cand(cx / w, cy / hh, DoubleArray(3) { v[it] / l }, n * ds * ds, str.toDouble(), pk))
                    }
                    // pasirinkimas: tinkamo aukščio (accept) ir stipriausio kontrasto dėmė
                    cands.forEach { c -> c.accepted = accept?.invoke(c.vec) ?: true }
                    val ok = cands.filter { it.accepted }.sortedByDescending { it.strength }
                    // Mėnulio atpažinimas: dydis, fazė ir pjautuvo kryptis į Saulę (tikrinami iki 4 stipriausių kandidatų)
                    fun shapeOf(c: Cand): MoonShape.Result? = expect?.invoke(c.vec)?.let { (dDeg, k, sunDev) ->
                        val diam = 2 * fpx * kotlin.math.tan(Math.toRadians(dDeg / 2))
                        // Saulės kryptis kadre: taško (b + ε·s) vaizdas minus b vaizdas
                        var sdx = 0.0; var sdy = 0.0
                        if (sunDev != null) {
                            fun pix(v: DoubleArray): Pair<Double, Double>? { val vz = -v[2]; if (vz <= 1e-6) return null
                                return (v[0] * right[0] + v[1] * right[1] + v[2] * right[2]) / vz * fpx to (v[0] * down[0] + v[1] * down[1] + v[2] * down[2]) / vz * fpx }
                            val p0 = pix(c.vec); val p1 = pix(DoubleArray(3) { c.vec[it] + 0.01 * sunDev[it] })
                            if (p0 != null && p1 != null) { val dx = p1.first - p0.first; val dy = p1.second - p0.second; val l = kotlin.math.hypot(dx, dy); if (l > 1e-9) { sdx = dx / l; sdy = dy / l } }
                        }
                        MoonShape.check({ x, y -> arr[y * rs + x].toInt() and 0xFF }, w, hh, c.nx * w, c.ny * hh, MoonShape.Expect(diam, k, sdx, sdy, flattening))
                    }
                    var best = ok.firstOrNull()
                    var shape = best?.let { shapeOf(it) }
                    if (shape != null && !shape.ok) for (c in ok.drop(1).take(3)) { val r = shapeOf(c); if (r?.ok == true) { best = c; shape = r; break } }
                    // padidinta sritis aplink pasirinktą dėmę (CROP×CROP pilnos raiškos taškų) – kad būtų matyti, kas rasta
                    var crop: IntArray? = null
                    if (best != null) {
                        val bx = (best.nx * w).toInt(); val by = (best.ny * hh).toInt()
                        crop = IntArray(CROP * CROP) { i -> val x = (bx - CROP / 2 + i % CROP).coerceIn(0, w - 1); val y = (by - CROP / 2 + i / CROP).coerceIn(0, hh - 1)
                            val g = arr[y * rs + x].toInt() and 0xFF; (0xFF shl 24) or (g shl 16) or (g shl 8) or g }
                    }
                    // Mėnulio ekspozicija: rastos dėmės smailė laikoma ~150–250 (perdegus – trumpiau, per blanku – ilgiau)
                    if (shortExposure && manualOk && ++frameNo % 5 == 0) {
                        val pk = best?.peak ?: 0
                        val old = expNs
                        if (best != null && pk >= 250) expNs = (expNs / 2).coerceAtLeast(10_000L)
                        else if (best == null || pk < 150) expNs = (expNs * 2).coerceAtMost(30_000_000L)
                        if (expNs != old) reqFn?.invoke()
                    }
                    if (starMode && manualOk && ++frameNo % 2 == 0) {
                        val bgMed = smp[smp.size / 2]; val old = starExpNs
                        val sky = y2.copyOf().also { it.sort() }[y2.size / 2]          // dangaus fono mediana
                        if (sky > 120) starExpNs = (starExpNs / 2).coerceAtLeast(50_000_000L)
                        else if (best == null && sky < 40 && frameNo % 8 == 0) starExpNs = (starExpNs * 2).coerceAtMost(1_000_000_000L)   // nerasta ~2 s – ilgesnis kadras
                        if (starExpNs != old && bgMed >= 0) reqFn?.invoke()
                    }
                    val f = if (best == null) Frame(false, 0.0, 0.0, null, max, 0.0, asp, thumb, tw, tht, cands)
                        else Frame(true, best.nx, best.ny, best.vec, best.peak, 100.0 * best.n / (w * hh), asp, thumb, tw, tht, cands, crop, shape)
                    if (!closed) onFrame(f)
                } finally { img.close() }
            }, h)
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(c: CameraDevice) {
                    camera = c
                    try {
                        @Suppress("DEPRECATION")
                        c.createCaptureSession(listOf(rd.surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(s: CameraCaptureSession) {
                                session = s
                                reqFn = {
                                    try {
                                        val rq = c.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(rd.surface)
                                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                            if (starMode && manualOk) {
                                                // žvaigždė: ilga ekspozicija, didelis jautrumas (kadras ~1 per s)
                                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                                                val e = expRange?.let { starExpNs.coerceIn(it.lower, it.upper) } ?: starExpNs
                                                set(CaptureRequest.SENSOR_EXPOSURE_TIME, e)
                                                set(CaptureRequest.SENSOR_SENSITIVITY, isoMax)
                                                set(CaptureRequest.SENSOR_FRAME_DURATION, e + 10_000_000L)
                                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                                                set(CaptureRequest.LENS_FOCUS_DISTANCE, 0f)          // begalybė
                                            } else if (shortExposure && manualOk) {
                                                // Mėnulis: rankinė ekspozicija, mažiausias ISO (fonas tamsus, diskas neperdega)
                                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                                                val e = expRange?.let { expNs.coerceIn(it.lower, it.upper) } ?: expNs
                                                set(CaptureRequest.SENSOR_EXPOSURE_TIME, e)
                                                set(CaptureRequest.SENSOR_SENSITIVITY, isoMin)
                                                set(CaptureRequest.SENSOR_FRAME_DURATION, 33_333_333L)
                                            } else {
                                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                                // tamsiausias vaizdas: Saulė išsiskiria, jutiklis neperkaista
                                                aeRange?.let { set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, it.lower) }
                                            }
                                        }
                                        s.setRepeatingRequest(rq.build(), null, h)
                                    } catch (e: Exception) { onError("Kameros užklausa: ${e.message}") }
                                }
                                reqFn?.invoke()
                            }
                            override fun onConfigureFailed(s: CameraCaptureSession) { onError("Kameros sesija nepavyko") }
                        }, h)
                    } catch (e: Exception) { onError("Kameros sesija: ${e.message}") }
                }
                override fun onDisconnected(c: CameraDevice) { c.close() }
                override fun onError(c: CameraDevice, error: Int) { c.close(); this@SunCam.onError("Kamera nepasiekiama (kodas $error)") }
            }, h)
        } catch (e: Exception) { onError("Kamera: ${e.message}") }
    }

    fun stop() {
        closed = true
        try { session?.close() } catch (_: Exception) {}
        try { camera?.close() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { thread?.quitSafely() } catch (_: Exception) {}
        session = null; camera = null; reader = null; thread = null
    }
}
