package lt.example.projektai

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

/**
 * PGD plano peržiūra plokščiai (kaip AlpineQuest): vilkimas, žiupsnelis, priartinus – ryškūs taškai (be glotninimo),
 * mastelio liniuotė ir dabartinė padėtis (raudonas taškas su tikslumo apskritimu).
 */
/** Plano vaizdo ir vietovės ryšys: PGD (kalibruotas brėžinys) arba plano nuotrauka (vietinė erdvė metrais). */
interface PlanGeo {
    fun uvOf(lat: Double, lon: Double): DoubleArray?
    fun latLonOf(u: Double, v: Double): DoubleArray?
    /** Plano plotis metrais arba null. */
    fun widthM(): Double?
    /** PGD kalibravimo taškai ir tamsus režimas – tik PGD. */
    val isPgd: Boolean
}

@SuppressLint("ViewConstructor")
class PlanView(ctx: Context, private val bmp: Bitmap, private val posProvider: () -> DoubleArray?, private val geo: PlanGeo) : View(ctx) {
    private val m = Matrix()
    private val inv = Matrix()
    private var fitted = false
    private val dp = ctx.resources.displayMetrics.density
    private val pSharp = Paint().apply { isFilterBitmap = false }
    private val pSmooth = Paint().apply { isFilterBitmap = true }
    private val pDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED }
    private val pDotOk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD600.toInt() }   // nusistovėjusi vieta
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FF0000; style = Paint.Style.FILL }
    private val pRingE = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED; style = Paint.Style.STROKE; strokeWidth = 1.5f * dp }
    private val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13f * dp; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private val pBar = Paint().apply { color = Color.WHITE; strokeWidth = 3f * dp; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    /** Metrų viename vaizdo taške. */
    private val mPerPx: Double get() = geo.widthM()?.let { it / bmp.width } ?: Double.NaN
    /** Pažymėti taškai (vaizdo px) – ištiesinimui / masteliui; rodomi žydrais ratais su numeriais. */
    var marks: List<FloatArray> = emptyList()
        set(v) { field = v; invalidate() }
    /** Pritaikytas apskritimas (vaizdo px: x, y, r) – rodomas žymint mastelį. */
    var circle: DoubleArray? = null
        set(v) { field = v; invalidate() }
    private val pCirc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD600.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f * ctx.resources.displayMetrics.density
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 10f), 0f) }
    /** Ekrano centro (kryželio) taškas vaizdo px. */
    /** OSM pastatų kontūrai (lat, lon poros) – piešiami žydrai (šiaurės nustatymas pagal sieną). */
    var osmWalls: List<DoubleArray> = emptyList()
    private val pOsm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00E5FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.5f * ctx.resources.displayMetrics.density }
    /** Sienos linija plane ties ekrano centru: [u1, v1, u2, v2] plano pikseliais arba null. */
    var tapHook: ((Float, Float) -> Boolean)? = null   // bakstelėjimas pirštu (ekrano px); true – sunaudotas
    /** Dvi rodyklės nuo sienos vidurio (plano px: x, y vidurio; x, y sienos 2 galo) – parenkama, į kurią pusę žiūri telefonas. */
    var wallArrows: FloatArray? = null
    private val pArrO = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 7f * ctx.resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    private val pArrY = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9800.toInt(); style = Paint.Style.STROKE; strokeWidth = 3.5f * ctx.resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    private val pHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00E5FF.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f * ctx.resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    private val pHeadT = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00E5FF.toInt(); textSize = 13f * ctx.resources.displayMetrics.density; isFakeBoldText = true; setShadowLayer(3f * ctx.resources.displayMetrics.density, 0f, 0f, Color.BLACK) }
    /** Pažymėta siena (plano px: x1, y1, x2, y2) – geltona linija kaip Vault. */
    var wallLine: FloatArray? = null
    private val pWallO = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 9f * ctx.resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    private val pWallY = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD54F.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f * ctx.resources.displayMetrics.density; strokeCap = Paint.Cap.ROUND }
    /** Bakstelėjimas: 0 – rodyklė link sienos 2 galo, 1 – link 1 galo (pagal tai, kurioje sienos vidurio pusėje paliesta). */
    fun pickWallArrow(sx: Float, sy: Float): Int? {
        val w = wallArrows ?: return null
        val a = floatArrayOf(w[0], w[1], w[2], w[3]); if (!mapP(a)) return null
        return if ((sx - a[0]) * (a[2] - a[0]) + (sy - a[1]) * (a[3] - a[1]) >= 0f) 0 else 1
    }
    /** Ekrano taškas → plano pikseliai (vaizdas iš viršaus). */
    fun planPxAt(sx: Float, sy: Float): FloatArray? { if (!m.invert(inv)) return null; val p = floatArrayOf(sx, sy); inv.mapPoints(p); return p }
    fun detectWallAtCentre(): DoubleArray? = detectWallAt(width / 2f, height / 2f)
    fun detectWallAt(sx: Float, sy: Float): DoubleArray? {
        if (!m.invert(inv)) return null
        val p = floatArrayOf(sx, sy); inv.mapPoints(p)
        val a = floatArrayOf(sx, sy, sx + 28f * dp, sy); inv.mapPoints(a)   // paieškos spindulys ~ piršto dydžio, bet ≤ 40 plano px (didesniame lange tankiame brėžinyje kryptis neaiški)
        val rMax = kotlin.math.hypot((a[2] - a[0]).toDouble(), (a[3] - a[1]).toDouble()).coerceIn(8.0, 40.0).toInt()
        // 800×800 langas aplink tašką (kaip Vault) – siena sekama iki galo, linija tiesi pagal sienos kampą
        val ww = minOf(bmp.width, 800); val wh = minOf(bmp.height, 800)
        if (ww < 16 || wh < 16 || p[0] < 0f || p[1] < 0f || p[0] >= bmp.width || p[1] >= bmp.height) return null
        val x0 = (p[0].toInt() - ww / 2).coerceIn(0, bmp.width - ww); val y0 = (p[1].toInt() - wh / 2).coerceIn(0, bmp.height - wh)
        val px = IntArray(ww * wh)
        try { bmp.getPixels(px, 0, ww, x0, y0, ww, wh) } catch (_: Throwable) { return null }
        // spinduliai nuo didžiausio: didesnis – tikslesnė kryptis, bet prie sankryžų nepavyksta (tada bandomas mažesnis)
        var r = rMax
        while (true) {
            val ln = PgdEdge.detect(px, ww, wh, p[0] - x0.toDouble(), p[1] - y0.toDouble(), r)
            if (ln != null) return doubleArrayOf(ln.u1 + x0, ln.v1 + y0, ln.u2 + x0, ln.v2 + y0)
            if (r <= 6) break
            r = maxOf(6, r * 6 / 10)
        }
        // kampas / sankryža: viena sėkla nepavyko – sėklos ratais aplink tašką, renkama arčiausiai bakstelėjimo einanti ilga siena
        return cornerLine(px, ww, wh, p[0] - x0.toDouble(), p[1] - y0.toDouble())?.let { doubleArrayOf(it[0] + x0, it[1] + y0, it[2] + x0, it[3] + y0) }
    }

    /** Pastato kampas prie ekrano taško: stipriausias kampas (Shi–Tomasi – mažesnioji struktūros tenzoriaus tikrinė reikšmė) ~piršto spinduliu; silpno nėra – grąžinamas pats taškas (plano px). */
    fun snapCorner(sx: Float, sy: Float): FloatArray? {
        if (!m.invert(inv)) return null
        val p = floatArrayOf(sx, sy); inv.mapPoints(p)
        val a = floatArrayOf(sx, sy, sx + 28f * dp, sy); inv.mapPoints(a)
        val r = kotlin.math.hypot((a[2] - a[0]).toDouble(), (a[3] - a[1]).toDouble()).coerceIn(6.0, 40.0).toInt()
        val cx = p[0].toInt(); val cy = p[1].toInt(); val mg = r + 5
        val x0 = maxOf(0, cx - mg); val y0 = maxOf(0, cy - mg); val x1 = minOf(bmp.width, cx + mg + 1); val y1 = minOf(bmp.height, cy + mg + 1)
        if (x1 - x0 < 12 || y1 - y0 < 12) return p
        val w = x1 - x0; val h = y1 - y0; val px = IntArray(w * h)
        try { bmp.getPixels(px, 0, w, x0, y0, w, h) } catch (_: Throwable) { return p }
        val lum = DoubleArray(w * h) { i -> val c = px[i]; val al = (c ushr 24) / 255.0
            ((c shr 16 and 255) * 0.299 + (c shr 8 and 255) * 0.587 + (c and 255) * 0.114) * al + 255.0 * (1 - al) }
        val gx = DoubleArray(w * h); val gy = DoubleArray(w * h)
        for (y in 1 until h - 1) for (x in 1 until w - 1) { val i = y * w + x
            gx[i] = (lum[i - w + 1] + 2 * lum[i + 1] + lum[i + w + 1]) - (lum[i - w - 1] + 2 * lum[i - 1] + lum[i + w - 1])
            gy[i] = (lum[i + w - 1] + 2 * lum[i + w] + lum[i + w + 1]) - (lum[i - w - 1] + 2 * lum[i - w] + lum[i - w + 1]) }
        val ux = cx - x0; val uy = cy - y0
        var best = -1.0; var bx = ux; var by = uy
        for (y in 3 until h - 3) for (x in 3 until w - 3) {
            val d = kotlin.math.hypot((x - ux).toDouble(), (y - uy).toDouble()); if (d > r) continue
            var A = 0.0; var B = 0.0; var C = 0.0
            for (dy in -2..2) for (dx in -2..2) { val i = (y + dy) * w + x + dx; A += gx[i] * gx[i]; B += gx[i] * gy[i]; C += gy[i] * gy[i] }
            val lmin = (A + C) / 2 - kotlin.math.sqrt((A - C) * (A - C) / 4 + B * B)
            val sc = lmin * (1.0 - 0.3 * d / r)
            if (sc > best) { best = sc; bx = x; by = y }
        }
        return if (best < 5e5) p else floatArrayOf(bx + x0 + 0.5f, by + y0 + 0.5f)
    }
    /** Atstumas nuo (u, v) iki atkarpos (x1, y1)–(x2, y2). */
    private fun segDist(u: Double, v: Double, x1: Double, y1: Double, x2: Double, y2: Double): Double {
        val dx = x2 - x1; val dy = y2 - y1; val l2 = dx * dx + dy * dy
        val t = if (l2 < 1e-9) 0.0 else (((u - x1) * dx + (v - y1) * dy) / l2).coerceIn(0.0, 1.0)
        return kotlin.math.hypot(u - (x1 + t * dx), v - (y1 + t * dy))
    }

    /** Siena prie bakstelėto kampo: aplink tašką 3 žiedai sėklų (sienos ieškoma nuo kiekvienos); iš rastų linijų, einančių ≤ 24 px nuo taško – ilgiausia iš ≤ 6 px, kitaip artimiausia. */
    private fun cornerLine(px: IntArray, w: Int, h: Int, u: Double, v: Double): DoubleArray? {
        val cands = ArrayList<DoubleArray>()   // u1, v1, u2, v2, ilgis, atstumas iki taško, kampas (0–180)
        val seeds = ArrayList<DoubleArray>(); seeds.add(doubleArrayOf(u, v))
        for (rad in doubleArrayOf(10.0, 20.0, 30.0)) for (k in 0 until 12) { val a = 2 * Math.PI * k / 12; seeds.add(doubleArrayOf(u + rad * kotlin.math.cos(a), v + rad * kotlin.math.sin(a))) }
        for (sd in seeds) {
            val ln = PgdEdge.detect(px, w, h, sd[0], sd[1], 6) ?: continue
            val len = kotlin.math.hypot(ln.u2 - ln.u1, ln.v2 - ln.v1); if (len < 20.0) continue
            val d = segDist(u, v, ln.u1, ln.v1, ln.u2, ln.v2); if (d > 24.0) continue
            val ang = (Math.toDegrees(kotlin.math.atan2(ln.u2 - ln.u1, -(ln.v2 - ln.v1))) % 180 + 180) % 180
            val mx = (ln.u1 + ln.u2) / 2; val my = (ln.v1 + ln.v2) / 2
            if (cands.any { c -> kotlin.math.abs((c[6] - ang + 90 + 180) % 180 - 90) < 3.0 && segDist(mx, my, c[0], c[1], c[2], c[3]) < 5.0 }) continue
            cands.add(doubleArrayOf(ln.u1, ln.v1, ln.u2, ln.v2, len, d, ang))
        }
        if (cands.isEmpty()) return null
        val near = cands.filter { it[5] <= 6.0 }
        val best = if (near.isNotEmpty()) near.maxByOrNull { it[4] }!! else cands.minByOrNull { it[5] }!!
        return doubleArrayOf(best[0], best[1], best[2], best[3])
    }
    fun centrePx(): FloatArray? { if (!m.invert(inv)) return null; val pt = floatArrayOf(width / 2f, height / 2f); inv.mapPoints(pt); return pt }

    private fun scale(): Float { val v = FloatArray(9); m.getValues(v); return kotlin.math.hypot(v[0], v[3]) }

    // ---- pasvirimas dviem pirštais (abu kartu aukštyn / žemyn): planas – žemės plokštuma, kamera sukasi apie ekrano centrą ----
    /** Pasvirimas, °: 0 – iš viršaus. */
    var tilt = 0f
        private set
    private var tS = 0.0; private var tC = 1.0
    private var tiltAnim: android.animation.ValueAnimator? = null
    /** Sklandžiai nuverčia lapą į pasvirusią padėtį (≈ 58°) arba grąžina iš viršaus. Grąžina true, jei dabar pasvirs. */
    fun toggleTilt(): Boolean { val to = if (tilt > 5f) 0f else 74f; tiltTo(to); return to > 0f }
    /** Sklandžiai pakreipti iki `to`° (0 – iš viršaus). */
    fun tiltTo(to: Float) {
        tiltAnim?.cancel()
        val from = tilt; if (kotlin.math.abs(to - from) < 0.01f) return
        tiltAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700; interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { a -> tilt = from + (to - from) * (a.animatedValue as Float)
                val r = Math.toRadians(tilt.toDouble()); tS = kotlin.math.sin(r); tC = kotlin.math.cos(r); invalidate() }
            start() }
    }
    private fun focal() = 1.4 * maxOf(width, height).toDouble()
    /** Ekrano taškas → plokščio vaizdo (iš viršaus) taškas, kuriam tame pačiame ekrane dabar yra pasvirusi žemė: pirštas ir žemė juda kartu. */
    private fun unp(x: Float, y: Float): FloatArray {
        if (tilt <= 0.01f) return floatArrayOf(x, y)
        val cx = width / 2.0; val cy = height / 2.0; val F = focal()
        val v = y - cy; val den = maxOf(tC * F + v * tS, 0.15 * F)
        val dy = v * F / den; val d = F - dy * tS
        val dx = (x - cx) * d / F
        return floatArrayOf((cx + dx).toFloat(), (cy + dy).toFloat())
    }
    /** Kranai: GL → bitmap tame pačiame kadre (be vėlavimo); nepavykus – piešiama drobėje kaip anksčiau. */
    private val craneR = CraneBitmapRenderer()
    private var craneBmp: android.graphics.Bitmap? = null
    override fun onDetachedFromWindow() { craneR.release(); super.onDetachedFromWindow() }
    /** Planšetės kryptis (kranui, kuris sukasi su planšete). */
    var headProvider: () -> Double = { Double.NaN }
    /** Ilgai palaikytas krano bokštas. */
    var onCraneLong: ((Int) -> Unit)? = null
    /** Bakstelėtas krano bokštas – valdymo pultas. */
    var onCraneTap: ((Int) -> Unit)? = null
    private var craneScr: Crane3D.Scr? = null
    /** Vaizdas iš viršaus (x, y ekrane) + aukštis hp (px) → pasvirusio vaizdo ekranas; false – už kameros. */
    private fun tp(x: Double, y: Double, hp: Double, out: FloatArray, o: Int): Boolean {
        val cx = width / 2.0; val cy = height / 2.0; val F = focal()
        val dx = x - cx; val dy = y - cy
        val yy = dy * tC - hp * tS; val d = F - dy * tS - hp * tC
        if (d < 0.05 * F) return false
        out[o] = (cx + dx * F / d).toFloat(); out[o + 1] = (cy + yy * F / d).toFloat(); return true
    }
    /** Vaizdo taškai (bitmap px poros) → ekranas (su pasvirimu); false – bent vienas už kameros. */
    private fun mapP(a: FloatArray): Boolean {
        m.mapPoints(a); if (tilt <= 0.01f) return true
        var ok = true
        for (i in 0 until a.size / 2) if (!tp(a[2 * i].toDouble(), a[2 * i + 1].toDouble(), 0.0, a, 2 * i)) ok = false
        return ok
    }
    private val clipP = android.graphics.Path(); private val mq = Matrix()
    private fun drawTilted(c: Canvas, p: Paint, u0: Float, v0: Float, u1: Float, v1: Float, depth: Int) {
        val q = floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1)
        if (mapP(q)) {
            if (maxOf(q[0], q[2], q[4], q[6]) < 0 || minOf(q[0], q[2], q[4], q[6]) > width || maxOf(q[1], q[3], q[5], q[7]) < 0 || minOf(q[1], q[3], q[5], q[7]) > height) return
            if (!mq.setPolyToPoly(floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1), 0, q, 0, 4)) return
            clipP.reset(); clipP.moveTo(q[0], q[1]); clipP.lineTo(q[2], q[3]); clipP.lineTo(q[4], q[5]); clipP.lineTo(q[6], q[7]); clipP.close()
            c.save(); c.clipPath(clipP); c.drawBitmap(bmp, mq, p); c.restore(); return
        }
        if (depth >= 5) return
        val um = (u0 + u1) / 2; val vm = (v0 + v1) / 2
        drawTilted(c, p, u0, v0, um, vm, depth + 1); drawTilted(c, p, um, v0, u1, vm, depth + 1)
        drawTilted(c, p, um, vm, u1, v1, depth + 1); drawTilted(c, p, u0, vm, um, v1, depth + 1)
    }
    private var tiltMode = false; private var tAcc = 0f; private var tY0 = 0f; private var tY1 = 0f; private var tD0 = 0f
    private fun pd(e: MotionEvent) = kotlin.math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))

    private val sg = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val s = scale(); val f = d.scaleFactor.coerceIn(0.5f, 2f)
            val nf = (s * f).coerceIn(0.05f, 200f) / s
            val fp = unp(d.focusX, d.focusY); m.postScale(nf, nf, fp[0], fp[1]); invalidate(); return true
        }
    })
    private var lx = 0f; private var ly = 0f; private var pid = -1
    private var lastAng = Float.NaN
    /** Ekrano centro koordinatės (ETRS89, kaip plano kampai) – ilgai palaikius nukopijuojamos. */
    @Volatile var centreText = ""
    /** Kryželis su koordinatėmis supakuotas į šoną (ilgai palaikius); kalibruojant (yra žymių) – rodomas visada. */
    private var crossHidden = ctx.getSharedPreferences("plan_view", Context.MODE_PRIVATE).getBoolean("cross_hidden", false)
    private val gd = android.view.GestureDetector(ctx, object : android.view.GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            tapHook?.let { if (it(e.x, e.y)) return true }
            craneScr?.let { k -> Crane3D.hit(e.x, e.y, 40f * dp, k.hl + k.ht)?.let { id -> onCraneTap?.invoke(id); return true } }
            if (crossHidden && kotlin.math.hypot(e.x - (width - 26f * dp), e.y - (height - 300f * dp)) < 30f * dp) {
                crossHidden = false; context.getSharedPreferences("plan_view", Context.MODE_PRIVATE).edit().putBoolean("cross_hidden", false).apply()
                invalidate(); return true
            }
            return false
        }
        override fun onLongPress(e: MotionEvent) {
            craneScr?.let { k -> Crane3D.hit(e.x, e.y, 40f * dp, k.hl + k.ht)?.let { id -> performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); onCraneLong?.invoke(id); return } }
            // ilgai palaikius prie kryželio – jis supakuojamas į šoną (mažas ženklas kairėje; paspaudus – grąžinamas)
            if (!crossHidden && kotlin.math.hypot(e.x - width / 2f, e.y - height / 2f) < 40f * dp) {
                crossHidden = true; context.getSharedPreferences("plan_view", Context.MODE_PRIVATE).edit().putBoolean("cross_hidden", true).apply()
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); invalidate(); return
            }
            if (centreText.isEmpty() || crossHidden) return
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("koordinatės", centreText))
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        }
    })
    private val pCraneP = Paint().apply { isAntiAlias = false }
    private val pPack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
    private val pCross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f * dp; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private val pNorth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF5A4E.toInt(); textSize = 16f * dp; isFakeBoldText = true; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private fun ang(e: MotionEvent) = Math.toDegrees(kotlin.math.atan2((e.getY(1) - e.getY(0)).toDouble(), (e.getX(1) - e.getX(0)).toDouble())).toFloat()

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (alignMode && tilt <= 0.5f && alignTouch(e)) return true
        if (e.actionMasked == MotionEvent.ACTION_POINTER_DOWN && e.pointerCount == 2) { tiltMode = false; tAcc = 0f; tY0 = e.getY(0); tY1 = e.getY(1); tD0 = pd(e) }
        if (e.pointerCount >= 2 && e.actionMasked == MotionEvent.ACTION_MOVE) {
            val y0 = e.getY(0); val y1 = e.getY(1); val d0 = y0 - tY0; val d1 = y1 - tY1; tY0 = y0; tY1 = y1
            if (!tiltMode && !alignMode) { if (d0 * d1 > 0f) tAcc += (d0 + d1) / 2
                if (kotlin.math.abs(tAcc) > 24f * dp && kotlin.math.abs(pd(e) - tD0) < 0.5f * kotlin.math.abs(tAcc)) tiltMode = true }
            if (tiltMode) {
                if (d0 * d1 > 0f) { tilt = (tilt - (d0 + d1) / 2 / height.coerceAtLeast(1) * 110f).coerceIn(0f, 82f)
                    val r = Math.toRadians(tilt.toDouble()); tS = kotlin.math.sin(r); tC = kotlin.math.cos(r); invalidate() }
                lastAng = Float.NaN; return true
            }
        }
        if (e.actionMasked == MotionEvent.ACTION_UP) tiltMode = false
        if (tiltMode && e.actionMasked == MotionEvent.ACTION_POINTER_UP) return true
        sg.onTouchEvent(e); gd.onTouchEvent(e)
        // sukimas dviem pirštais
        if (e.pointerCount >= 2 && e.actionMasked == MotionEvent.ACTION_MOVE) {
            val q0 = unp(e.getX(0), e.getY(0)); val q1 = unp(e.getX(1), e.getY(1))
            val a = Math.toDegrees(kotlin.math.atan2((q1[1] - q0[1]).toDouble(), (q1[0] - q0[0]).toDouble())).toFloat()
            if (!lastAng.isNaN()) {
                var d = a - lastAng; if (d > 180) d -= 360f; if (d < -180) d += 360f
                m.postRotate(d, (q0[0] + q1[0]) / 2, (q0[1] + q1[1]) / 2)
            }
            lastAng = a
        } else if (e.pointerCount < 2) lastAng = Float.NaN
        if (e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) lastAng = Float.NaN
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pid = e.getPointerId(0); lx = e.x; ly = e.y }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                val i = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP && e.actionIndex == 0) 1 else 0
                if (i < e.pointerCount) { pid = e.getPointerId(i); lx = e.getX(i); ly = e.getY(i) }
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(pid); if (i < 0) return true
                // pirštas – žemėje: stumiama tiek, kad žemės taškas po pirštu liktų po pirštu (ir pasvirus)
                val u0 = unp(lx, ly); val u1 = unp(e.getX(i), e.getY(i))
                m.postTranslate(u1[0] - u0[0], u1[1] - u0[1])
                lx = e.getX(i); ly = e.getY(i); invalidate()
            }
        }
        return true
    }

    /** Brėžinio taškas (u, v; 0..1) ekrano centre (kryželis) – kalibravimo taškui; null – už plano. */
    fun centreUv(): DoubleArray? {
        if (!m.invert(inv)) return null
        val pt = floatArrayOf(width / 2f, height / 2f); inv.mapPoints(pt)
        val u = pt[0].toDouble() / bmp.width; val v = pt[1].toDouble() / bmp.height
        return if (u in 0.0..1.0 && v in 0.0..1.0) doubleArrayOf(u, v) else null
    }
    private val pCal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22D3EE.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.5f * dp }
    private val pCalT = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22D3EE.toInt(); textSize = 14f * dp; isFakeBoldText = true; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private val pCalM = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFACC15.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f * dp }

    /** Ekrano centro (kryželio) koordinatės arba null (už plano ribų – tada pagal plano kampus vis tiek skaičiuojama). */
    fun centreLatLon(): DoubleArray? {
        if (!m.invert(inv)) return null
        val pt = floatArrayOf(width / 2f, height / 2f); inv.mapPoints(pt)
        return geo.latLonOf(pt[0].toDouble() / bmp.width, pt[1].toDouble() / bmp.height)
    }

    /** Centruoti ties padėtimi (jei ji plane), kitaip – visas planas. */
    fun centreOnMe() {
        val p = posProvider()?.let { geo.uvOf(it[0], it[1]) }
        if (p == null || p[0] !in 0.0..1.0 || p[1] !in 0.0..1.0) { fit(); return }
        val s = scale().coerceAtLeast(2f)
        m.setScale(s, s)
        m.postTranslate(width / 2f - (p[0] * bmp.width).toFloat() * s, height / 2f - (p[1] * bmp.height).toFloat() * s)
        invalidate()
    }

    private fun fit() {
        val s = minOf(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        m.setScale(s, s); m.postTranslate((width - bmp.width * s) / 2f, (height - bmp.height * s) / 2f)
        invalidate()
    }

    /** Žymeklio sluoksnis virš kranų GL vaizdo (kitaip strėlė / bokštas uždengia); null – žymeklis piešiamas čia. */
    var meView: View? = null
    private val pArrowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt() }
    private val pArrowPB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f * dp }
    private val pDotPE = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f * dp }
    private val mePath = android.graphics.Path(); private val meTmp = FloatArray(2)
    /**
     * Mano padėtis: tikslumo ratas, taškas ir krypties rodyklė guli ant plano (žemės) plokštumos – pasvirus matyti perspektyvoje.
     * Taškai skaičiuojami metrais aplink vietą (per geo) ir projektuojami kaip planas.
     */
    fun drawMe(c: Canvas) {
        val pos = posProvider() ?: return
        val s = scale(); val mE = 111_320.0 * kotlin.math.cos(Math.toRadians(pos[0])); val mN = 111_320.0
        fun en(de: Double, dn: Double): Boolean {
            val uv = geo.uvOf(pos[0] + dn / mN, pos[1] + de / mE) ?: return false
            meTmp[0] = (uv[0] * bmp.width).toFloat(); meTmp[1] = (uv[1] * bmp.height).toFloat(); return mapP(meTmp)
        }
        fun path(pts: List<DoubleArray>): android.graphics.Path? {
            mePath.reset(); var f = true
            for (p in pts) { if (!en(p[0], p[1])) return null; if (f) mePath.moveTo(meTmp[0], meTmp[1]) else mePath.lineTo(meTmp[0], meTmp[1]); f = false }
            mePath.close(); return mePath
        }
        val dok = if (PosFilter.settled) pDotOk else pDot
        if (mPerPx.isNaN()) {   // be mastelio – paprastas taškas
            val uv = geo.uvOf(pos[0], pos[1]) ?: return
            val pt = floatArrayOf((uv[0] * bmp.width).toFloat(), (uv[1] * bmp.height).toFloat()); if (!mapP(pt)) return
            c.drawCircle(pt[0], pt[1], 5f * dp, dok); return
        }
        val pxm = s / mPerPx   // ekrano px viename metre (iš viršaus)
        val acc = if (pos.size > 2 && !pos[2].isNaN()) pos[2] else 0.0
        if (acc > 0.0) path(List(48) { i -> val a = 2 * Math.PI * i / 48; doubleArrayOf(acc * kotlin.math.sin(a), acc * kotlin.math.cos(a)) })?.let { c.drawPath(it, pRing); c.drawPath(it, pRingE) }
        val hd = headProvider()
        if (!hd.isNaN()) {
            val a = Math.toRadians(hd); val fx = kotlin.math.sin(a); val fy = kotlin.math.cos(a)
            val q = arrayOf(doubleArrayOf(46.0, 0.0), doubleArrayOf(10.0, -9.0), doubleArrayOf(18.0, 0.0), doubleArrayOf(10.0, 9.0))
            path(q.map { v -> val fw = v[0] * dp / pxm; val sd = v[1] * dp / pxm; doubleArrayOf(fx * fw + fy * sd, fy * fw - fx * sd) })?.let { c.drawPath(it, pArrowPB); c.drawPath(it, pArrowP) }
        }
        val rm = 6.0 * dp / pxm
        path(List(20) { i -> val a = 2 * Math.PI * i / 20; doubleArrayOf(rm * kotlin.math.sin(a), rm * kotlin.math.cos(a)) })?.let { c.drawPath(it, dok); c.drawPath(it, pDotPE) }
    }

    // ---- kranų suderinimas ant plano vilkimu (tik vaizdas iš viršaus) ----
    // geltonas taškas – krano vieta, mėlynas – strėlės kryptis, žalias – bokšto kvadrato pasukimas
    /** Suderinimo režimas: kranai pusiau permatomi, ant jų – vilkimo taškai; kiti lietimai – stumdo / didina planą. */
    var alignMode = false
        set(v) { field = v; dragC = null; if (v) tiltTo(0f); invalidate() }
    /** Kranas pakeistas vilkimu (išsaugota). */
    var onCraneChanged: (() -> Unit)? = null
    private class Hd(val c: Crane3D.C, val kind: Int, val x: Float, val y: Float)
    private var dragC: Crane3D.C? = null; private var dragKind = 0
    private var dragLat0 = 0.0; private var dragLon0 = 0.0; private var dragLl0 = doubleArrayOf(0.0, 0.0)
    private val pHand = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * dp }
    private val pHandF = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pHandL = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13f * dp; isFakeBoldText = true; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private val pGhost = Paint().apply { alpha = 150 }
    private val tmpP = FloatArray(2)

    private fun llToScr(la: Double, lo: Double, out: FloatArray): Boolean {
        val uv = geo.uvOf(la, lo) ?: return false
        out[0] = (uv[0] * bmp.width).toFloat(); out[1] = (uv[1] * bmp.height).toFloat(); m.mapPoints(out); return true
    }
    private fun scrToLl(x: Float, y: Float): DoubleArray? {
        if (!m.invert(inv)) return null
        val pt = floatArrayOf(x, y); inv.mapPoints(pt)
        return geo.latLonOf(pt[0].toDouble() / bmp.width, pt[1].toDouble() / bmp.height)
    }
    /** Taškas metrais nuo (la, lo) azimutu az° (nuo šiaurės) → ekranas. */
    private fun offScr(la: Double, lo: Double, az: Double, d: Double, out: FloatArray): Boolean {
        val a = Math.toRadians(az)
        return llToScr(la + d * kotlin.math.cos(a) / 111_320.0, lo + d * kotlin.math.sin(a) / (111_320.0 * kotlin.math.cos(Math.toRadians(la))), out)
    }
    private fun handles(): List<Hd> {
        val out = ArrayList<Hd>(); val b = FloatArray(2); val t = FloatArray(2)
        for (c in Crane3D.list) {
            val pos = Crane3D.posOf(c)
            if (!llToScr(pos[0], pos[1], b)) continue
            if (b[0] < -60 * dp || b[0] > width + 60 * dp || b[1] < -60 * dp || b[1] > height + 60 * dp) continue
            out.add(Hd(c, 1, b[0], b[1]))
            // strėlė: tikrame gale arba bent 64 dp nuo bokšto (mažame mastelyje) – svarbi tik kryptis
            val az = Crane3D.azOf(c, headProvider())
            if (offScr(pos[0], pos[1], az, c.jib, t)) {
                var dx = t[0] - b[0]; var dy = t[1] - b[1]; val l = kotlin.math.hypot(dx, dy)
                if (l < 64f * dp && l > 1e-3f) { dx *= 64f * dp / l; dy *= 64f * dp / l }
                out.add(Hd(c, 2, b[0] + dx, b[1] + dy))
            }
            // bokšto kvadrato kampas: 40 dp nuo centro kampo kryptimi (pasukimas + 45°)
            if (offScr(pos[0], pos[1], c.trot + 45.0, 10.0, t)) {
                var dx = t[0] - b[0]; var dy = t[1] - b[1]; val l = kotlin.math.hypot(dx, dy)
                if (l > 1e-3f) out.add(Hd(c, 3, b[0] + dx * 40f * dp / l, b[1] + dy * 40f * dp / l))
            }
        }
        return out
    }
    private fun alignTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                var best: Hd? = null; var bd = 30f * dp
                for (h in handles()) { val d = kotlin.math.hypot(e.x - h.x, e.y - h.y); if (d < bd) { bd = d; best = h } }
                val h = best ?: return false
                val ll = scrToLl(e.x, e.y) ?: return false
                dragC = h.c; dragKind = h.kind; dragLl0 = ll; dragLat0 = h.c.lat; dragLon0 = h.c.lon
                parent?.requestDisallowInterceptTouchEvent(true)
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> { val c = dragC ?: return false; alignDrag(c, e.x, e.y); return true }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragC ?: return false
                dragC = null; Crane3D.save(context); onCraneChanged?.invoke(); invalidate(); return true
            }
            else -> return dragC != null   // kiti pirštai vilkimo metu ignoruojami
        }
    }
    private fun alignDrag(c: Crane3D.C, x: Float, y: Float) {
        val ll = scrToLl(x, y) ?: return
        when (dragKind) {
            1 -> { c.lat = dragLat0 + (ll[0] - dragLl0[0]); c.lon = dragLon0 + (ll[1] - dragLl0[1]) }
            2, 3 -> {
                val p = Crane3D.posOf(c)
                val e = (ll[1] - p[1]) * 111_320.0 * kotlin.math.cos(Math.toRadians(p[0])); val n = (ll[0] - p[0]) * 111_320.0
                if (kotlin.math.hypot(e, n) > 0.3) {
                    val az = (Math.toDegrees(kotlin.math.atan2(e, n)) + 360.0) % 360.0
                    if (dragKind == 2) { if (Crane3D.spinning(c)) c.spinT0 = 0L; c.az = az }
                    else c.trot = (((az - 45.0) % 90.0) + 90.0) % 90.0
                }
            }
        }
        invalidate()
    }
    private fun drawHandles(c: Canvas) {
        val b = FloatArray(2); val q = FloatArray(2)
        for (h in handles()) {
            val cr = h.c
            when (h.kind) {
                1 -> {
                    val pos = Crane3D.posOf(cr)
                    // bokšto kvadratas (plotis pagal projektą, pasukimas) – turi sutapti su brėžinio kvadratu
                    val half = Crane3D.towerW(cr) / 2.0; val th = Math.toRadians(cr.trot)
                    val pth = android.graphics.Path(); var ok = true
                    for ((i, sg) in arrayOf(intArrayOf(-1, -1), intArrayOf(1, -1), intArrayOf(1, 1), intArrayOf(-1, 1)).withIndex()) {
                        val x = sg[0] * half; val y = sg[1] * half
                        val ee = x * kotlin.math.cos(th) + y * kotlin.math.sin(th); val nn = -x * kotlin.math.sin(th) + y * kotlin.math.cos(th)
                        if (!llToScr(pos[0] + nn / 111_320.0, pos[1] + ee / (111_320.0 * kotlin.math.cos(Math.toRadians(pos[0]))), q)) { ok = false; break }
                        if (i == 0) pth.moveTo(q[0], q[1]) else pth.lineTo(q[0], q[1])
                    }
                    if (ok) { pth.close(); pHand.color = 0xFFFFD600.toInt(); c.drawPath(pth, pHand) }
                    pHand.color = 0xFFFFD600.toInt(); pHandF.color = 0x55FFD600
                    c.drawCircle(h.x, h.y, 15f * dp, pHandF); c.drawCircle(h.x, h.y, 15f * dp, pHand)
                    c.drawLine(h.x - 9 * dp, h.y, h.x + 9 * dp, h.y, pHand); c.drawLine(h.x, h.y - 9 * dp, h.x, h.y + 9 * dp, pHand)
                    c.drawText("" + cr.id, h.x + 17 * dp, h.y - 12 * dp, pHandL)
                }
                2 -> {
                    // linija nuo bokšto iki strėlės galo ir mėlynas taškas
                    val pos = Crane3D.posOf(cr)
                    if (llToScr(pos[0], pos[1], b)) { pHand.color = 0xFF22D3EE.toInt(); c.drawLine(b[0], b[1], h.x, h.y, pHand) }
                    pHandF.color = 0x8822D3EE.toInt(); pHand.color = 0xFF22D3EE.toInt()
                    c.drawCircle(h.x, h.y, 13f * dp, pHandF); c.drawCircle(h.x, h.y, 13f * dp, pHand)
                }
                3 -> {
                    pHandF.color = 0x8866FF66.toInt(); pHand.color = 0xFF66FF66.toInt()
                    c.drawCircle(h.x, h.y, 10f * dp, pHandF); c.drawCircle(h.x, h.y, 10f * dp, pHand)
                }
            }
        }
    }

    private val frTmp = FloatArray(6)
    /** Krano pagrindo akies taškas ir ENU ašys (akies vienetai viename metre) – kranų piešimui ir 📏 matavimui (ta pati projekcija). */
    private fun craneFrame(pxm: Double): (Double, Double, DoubleArray) -> Boolean = { la, lo, fr ->
        val tmp = frTmp
        val a = geo.uvOf(la, lo); val b = geo.uvOf(la, lo + 1e-4); val n = geo.uvOf(la + 1e-4, lo)
        if (a == null || b == null || n == null) false else {
            tmp[0] = (a[0] * bmp.width).toFloat(); tmp[1] = (a[1] * bmp.height).toFloat()
            tmp[2] = (b[0] * bmp.width).toFloat(); tmp[3] = (b[1] * bmp.height).toFloat()
            tmp[4] = (n[0] * bmp.width).toFloat(); tmp[5] = (n[1] * bmp.height).toFloat(); m.mapPoints(tmp)
            val mE = 1e-4 * 111_320.0 * kotlin.math.cos(Math.toRadians(la)); val mN = 1e-4 * 111_320.0
            val ex = (tmp[2] - tmp[0]) / mE; val ey = (tmp[3] - tmp[1]) / mE; val nx = (tmp[4] - tmp[0]) / mN; val ny = (tmp[5] - tmp[1]) / mN
            val F = focal(); val dxx = tmp[0] - width / 2.0; val dyy = tmp[1] - height / 2.0
            // akies sistema: (x, y ekrane prieš dalybą, z = −gylis); aukštyn – link kameros ir ekrano viršaus
            fr[0] = dxx; fr[1] = dyy * tC; fr[2] = -F + dyy * tS
            fr[3] = ex; fr[4] = ey * tC; fr[5] = ey * tS
            fr[6] = nx; fr[7] = ny * tC; fr[8] = ny * tS
            fr[9] = 0.0; fr[10] = -pxm * tS; fr[11] = pxm * tC
            true
        }
    }
    private val craneToScr: (DoubleArray, FloatArray, Int) -> Boolean = { e, out, o ->
        val F = focal(); val d = -e[2]
        if (d < 0.05 * F) false else { out[o] = (width / 2.0 + e[0] * F / d).toFloat(); out[o + 1] = (height / 2.0 + e[1] * F / d).toFloat(); true }
    }

    // ---- 📏 matavimas ant kranų modelių: bakstelėjimai – taškai A ir B (prisikabina prie artimiausio detalės kampo), trečias – iš naujo ----
    var measureOn = false
        set(v) { field = v; mA = null; mB = null; mMiss = null; measureText = ""; invalidate() }
    private var mA: Crane3D.VRef? = null; private var mB: Crane3D.VRef? = null; private var mMiss: String? = null
    /** Matavimo tekstas skydeliui (atnaujinamas piešiant). */
    @Volatile var measureText = ""
    fun measureTap(x: Float, y: Float) {
        if (mPerPx.isNaN()) { mMiss = "Pirma nustatykite plano mastelį (◯ / 1:N)"; invalidate(); return }
        val r = Crane3D.pick(headProvider(), x, y, 28f * dp, craneFrame(scale() / mPerPx), craneToScr)
        if (r == null) { mMiss = "Ten nėra krano detalės – bakstelėkite ant krano"; invalidate(); return }
        mMiss = null
        if (mA == null || mB != null) { mA = r; mB = null } else mB = r
        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        invalidate()
    }
    private val pMl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD600.toInt(); strokeWidth = 2.5f * dp; style = Paint.Style.STROKE }
    private val pMo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; strokeWidth = 5f * dp; style = Paint.Style.STROKE }
    private val pMa = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD600.toInt() }
    private val pMb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00E5FF.toInt() }
    private val pMt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15f * dp; isFakeBoldText = true; setShadowLayer(3f * dp, 0f, 0f, Color.BLACK) }
    private val pMbg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt() }
    private fun f3(x: Double) = "%.3f".format(java.util.Locale.US, x).replace('.', ',')
    private fun drawMeasure(c: Canvas) {
        if (!measureOn) return
        val a = mA
        if (a == null || mPerPx.isNaN()) {
            measureText = mMiss ?: "📏 Bakstelėkite pirmą tašką (A) ant krano – prisikabins prie artimiausio detalės kampo.\nSmulkioms detalėms (skridiniams) priartinkite; iš šono – dviem pirštais aukštyn."
            return
        }
        val hd = headProvider(); val fr = craneFrame(scale() / mPerPx)
        val sa = FloatArray(2); val sb = FloatArray(2); val b = mB
        val okA = Crane3D.vertexScr(a, hd, fr, craneToScr, sa)
        val okB = b != null && Crane3D.vertexScr(b, hd, fr, craneToScr, sb)
        if (okA && okB) { c.drawLine(sa[0], sa[1], sb[0], sb[1], pMo); c.drawLine(sa[0], sa[1], sb[0], sb[1], pMl) }
        fun mark(p: FloatArray, paint: Paint, t: String) {
            c.drawCircle(p[0], p[1], 7f * dp, pMo); c.drawCircle(p[0], p[1], 6f * dp, paint)
            c.drawCircle(p[0], p[1], 1.2f * dp, pMo)   // centras – tikslus taškas
            c.drawText(t, p[0] + 9 * dp, p[1] - 9 * dp, pMt)
        }
        if (okA) mark(sa, pMa, "A"); if (okB) mark(sb, pMb, "B")
        if (b == null) { measureText = (mMiss?.let { "$it\n" } ?: "") + "A – ${Crane3D.partName(a)}. Bakstelėkite antrą tašką (B)"; return }
        val r = Crane3D.measure(a, b, hd)
        if (r == null) { measureText = "Taško nebeliko (pakeista strėlė?) – bakstelėkite iš naujo"; return }
        if (okA && okB) {
            val t = f3(r.d) + " m"; val tw = pMt.measureText(t)
            val mx = (sa[0] + sb[0]) / 2; val my = (sa[1] + sb[1]) / 2 - 14 * dp
            c.drawRoundRect(mx - tw / 2 - 6 * dp, my - 17 * dp, mx + tw / 2 + 6 * dp, my + 6 * dp, 6 * dp, 6 * dp, pMbg)
            c.drawText(t, mx - tw / 2, my, pMt)
        }
        measureText = buildString {
            append("A–B ").append(f3(r.d)).append(" m\n")
            append("išilgai strėlės ").append(f3(kotlin.math.abs(r.along))).append(" · skersai ").append(f3(kotlin.math.abs(r.across)))
            append(" · aukštis ").append(f3(kotlin.math.abs(r.up))).append('\n')
            append("A – ").append(r.a).append(" · B – ").append(r.b)
            if (!r.model.isNaN()) append("\nmodelyje ").append(f3(r.model)).append(" m (vaizde strėlė pritaikyta prie siekio)")
            mMiss?.let { append("\n").append(it) }
            append("\nBakstelėjus – naujas matavimas")
        }
    }

    override fun onDraw(c: Canvas) {
        if (!fitted && width > 0) { fitted = true; fit() }
        c.drawColor(Color.BLACK)
        val s = scale()
        val bp = if (s >= 2f) pSharp else pSmooth
        if (tilt <= 0.01f) c.drawBitmap(bmp, m, bp)
        else for (j in 0 until 8) for (i in 0 until 8) {
            val w8 = bmp.width / 8f; val h8 = bmp.height / 8f
            drawTilted(c, bp, i * w8, j * h8, (i + 1) * w8, (j + 1) * h8, 0)
        }
        circle?.let { cc ->
            val pa = android.graphics.Path(); var first = true; val q = FloatArray(2)
            for (k in 0..128) { val a = 2 * Math.PI * k / 128
                q[0] = (cc[0] + cc[2] * kotlin.math.cos(a)).toFloat(); q[1] = (cc[1] + cc[2] * kotlin.math.sin(a)).toFloat()
                if (!mapP(q)) { first = true; continue }
                if (first) pa.moveTo(q[0], q[1]) else pa.lineTo(q[0], q[1]); first = false }
            c.drawPath(pa, pCirc)
        }
        // pažymėti taškai (ištiesinimas / mastelis)
        for ((i, p) in marks.withIndex()) {
            val a = floatArrayOf(p[0], p[1]); if (!mapP(a)) continue
            c.drawCircle(a[0], a[1], 9f * dp, pCal); c.drawText("${i + 1}", a[0] + 11 * dp, a[1] - 11 * dp, pCalT)
        }
        if (meView == null) drawMe(c)   // be atskiro sluoksnio – tiesiai čia (po kranais)
        // kranai (3D modeliai): ta pati Crane3D projekcija – vaizdas iš viršaus, pasvirus – iš šono
        craneScr = null
        val useGl = !craneR.failed && android.os.Build.VERSION.SDK_INT >= 29
        craneBmp = null
        if (Crane3D.on && !mPerPx.isNaN()) try {
            val pxm = s / mPerPx   // ekrano px viename metre (iš viršaus)
            val k = Crane3D.project(headProvider(), width, height, craneFrame(pxm), craneToScr, publish = false, tiltDepth = false, clipW = { e -> -e[2] - 0.05 * focal() }, glOut = useGl, glSink = if (!useGl) null else { g -> craneBmp = craneR.frame(g, width, height) },
                // akies sistema – pikseliais (y žemyn), ekranas = centras + x·F/d → GL kirpimo erdvė (x, y, w = −z)
                glProj = FloatArray(16).also { q -> val F = focal().toFloat(); q[0] = 2f * F / width; q[5] = -2f * F / height; q[11] = -1f })
            craneScr = k
            pCraneP.alpha = if (alignMode) 150 else 255
            if (k != null && k.cnt >= 3) c.drawVertices(Canvas.VertexMode.TRIANGLES, k.cnt * 2, k.v, 0, null, 0, k.c, 0, null, 0, 0, pCraneP)
        } catch (_: Exception) {}
        craneBmp?.let { c.drawBitmap(it, 0f, 0f, if (alignMode) pGhost else null) }
        if (alignMode && tilt <= 0.01f) drawHandles(c)
        drawMeasure(c)
        // mastelio liniuotė ir užrašas („Projektai“: nereikia – užstoja apatinę juostą)
        wallLine?.let { w ->   // pažymėta siena (geltona)
            val q = floatArrayOf(w[0], w[1], w[2], w[3])
            if (mapP(q)) { c.drawLine(q[0], q[1], q[2], q[3], pWallO); c.drawLine(q[0], q[1], q[2], q[3], pWallY) }
        }
        wallArrows?.let { w ->   // dvi rodyklės nuo sienos vidurio išilgai sienos (ekrane pastovaus ilgio)
            val q = floatArrayOf(w[0], w[1], w[2], w[3])
            if (mapP(q)) {
                var ux = q[2] - q[0]; var uy = q[3] - q[1]; val ul = kotlin.math.hypot(ux.toDouble(), uy.toDouble()).toFloat()
                if (ul > 1e-3f) { ux /= ul; uy /= ul
                    val len = 90f * dp; val hl = 16f * dp
                    for (sg in intArrayOf(1, -1)) {
                        val dx = ux * sg; val dy = uy * sg; val ex = q[0] + dx * len; val ey = q[1] + dy * len
                        for (p in arrayOf(pArrO, pArrY)) {
                            c.drawLine(q[0], q[1], ex, ey, p)
                            for (ang in doubleArrayOf(0.5, -0.5)) {
                                val ca = kotlin.math.cos(ang).toFloat(); val sa = kotlin.math.sin(ang).toFloat()
                                c.drawLine(ex, ey, ex - (dx * ca - dy * sa) * hl, ey - (dx * sa + dy * ca) * hl, p)
                            }
                        }
                    }
                }
            }
        }
        for (ring in osmWalls) {   // OSM pastatų kontūrai (žydri)
            var prev: FloatArray? = null
            for (i in 0 until ring.size / 2) {
                val uv = geo.uvOf(ring[2 * i], ring[2 * i + 1]); if (uv == null) { prev = null; continue }
                val q = floatArrayOf((uv[0] * bmp.width).toFloat(), (uv[1] * bmp.height).toFloat())
                if (!mapP(q)) { prev = null; continue }
                prev?.let { c.drawLine(it[0], it[1], q[0], q[1], pOsm) }; prev = q
            }
        }
        // ekrano centro kryželis ir koordinatės (kaip gaublyje)
        val cx = width / 2f; val cy = height / 2f
        if (m.invert(inv)) {
            val pt = floatArrayOf(cx, cy); inv.mapPoints(pt)
            val ll = geo.latLonOf(pt[0].toDouble() / bmp.width, pt[1].toDouble() / bmp.height)
            if (ll != null && crossHidden && marks.isEmpty()) {
                // supakuotas: mažas kryželis dešinėje, žemiau (virš valdymo kortelės) (paspaudus – grąžinamas)
                val r = 9f * dp; val qx = width - 26f * dp; val qy = height - 300f * dp
                c.drawCircle(qx, qy, 16f * dp, pPack)
                c.drawLine(qx - r, qy, qx + r, qy, pCross); c.drawLine(qx, qy - r, qx, qy + r, pCross)
            } else if (ll != null) {
                centreText = "%.7f, %.7f".format(java.util.Locale.US, ll[0], ll[1])
                val r = 14f * dp
                c.drawLine(cx - r, cy, cx - 4 * dp, cy, pCross); c.drawLine(cx + 4 * dp, cy, cx + r, cy, pCross)
                c.drawLine(cx, cy - r, cx, cy - 4 * dp, pCross); c.drawLine(cx, cy + 4 * dp, cx, cy + r, pCross)
                val tw = pTxt.measureText(centreText)
                if (geo.isPgd) c.drawText(centreText, cx - tw / 2, cy + r + 18 * dp, pTxt)   // planui iš PDF / nuotraukos koordinatės nerodomos (tik kryželis)
            }
            // šiaurės kryptis ekrane (planą pasukus) – tik kai planas pririštas dviem kranais
            // N ir planšetės kryptis – ir tada, kai kryželis supakuotas
            if (ll != null && PhotoPlan.anchored >= 2) geo.uvOf(ll[0] + 0.0005, ll[1])?.let { uv ->   // šiaurė žinoma tik pririšus dviem kranais
                val q = floatArrayOf((uv[0] * bmp.width).toFloat(), (uv[1] * bmp.height).toFloat()); if (!mapP(q)) return@let
                val dx = q[0] - cx; val dy = q[1] - cy; val dl = kotlin.math.hypot(dx, dy)
                if (dl > 1e-3f) {
                    val nx = 40f * dp; val ny = 90f * dp; val len = 22f * dp
                    c.drawLine(nx, ny, nx + dx / dl * len, ny + dy / dl * len, pNorth.apply { strokeWidth = 3f * dp })
                    c.drawText("N", nx + dx / dl * (len + 12 * dp) - 6 * dp, ny + dy / dl * (len + 12 * dp) + 6 * dp, pNorth)
                    // telefono / planšetės kryptis (po kalibravimo pagal sieną): ta pati pradžia, šiaurės rodyklė pasukta pagal laikrodį
                    Heading.trueHeading()?.let { hd ->
                        val ar = Math.toRadians(hd); val ca = kotlin.math.cos(ar).toFloat(); val sa = kotlin.math.sin(ar).toFloat()
                        val ux = dx / dl; val uy = dy / dl
                        val hx = ux * ca - uy * sa; val hy = ux * sa + uy * ca
                        val hl = 38f * dp; val tx = nx + hx * hl; val ty = ny + hy * hl
                        c.drawLine(nx, ny, tx, ty, pHead)
                        for (ang in doubleArrayOf(2.6, -2.6)) { val cb = kotlin.math.cos(ang).toFloat(); val sb = kotlin.math.sin(ang).toFloat()
                            c.drawLine(tx, ty, tx + (hx * cb - hy * sb) * 10 * dp, ty + (hx * sb + hy * cb) * 10 * dp, pHead) }
                        c.drawText("%.0f° %s".format(java.util.Locale.US, hd, Geo.compassName(hd)), nx + 8 * dp, ny + 58 * dp, pHeadT)
                    }
                }
            }
        }
        meView?.invalidate()
        if (Crane3D.on && Crane3D.list.isNotEmpty()) postInvalidateOnAnimation() else postInvalidateDelayed(1000)   // kranai juda – kas kadrą; kitaip padėtis kas sekundę
    }
}

/** Skaidrus sluoksnis virš kranų GL vaizdo PlanView peržiūroje: piešia mano žymeklį (lietimai pereina žemyn). */
class PlanMeView(ctx: Context, private val pv: PlanView) : View(ctx) {
    init { isClickable = false; isFocusable = false }
    override fun onDraw(c: Canvas) { pv.drawMe(c) }
}
