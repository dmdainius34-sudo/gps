package lt.example.craneplan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class Mode { NAV, ADD, SCALE }

/** Plano peržiūra: PDF puslapis ar nuotrauka, ant jos – kranai (vaizdas iš viršaus). Pirštai: vienas – stumti, du – didinti; kranas – tempti; apskritimas gale – pasukti. */
class PlanView(ctx: Context) : View(ctx) {
    var bmp: Bitmap? = null
    var mpp = Double.NaN
    val cranes = ArrayList<Crane>()
    var nextId = 1
    var sel: Crane? = null
    var mode = Mode.NAV
        set(v) { field = v; scalePts.clear(); invalidate() }
    var addModel = 0
    var onChange: (() -> Unit)? = null
    var onSelect: ((Crane?) -> Unit)? = null
    /** Pasirinkti du mastelio taškai: atstumas paveikslo taškais. */
    var onScaleTaps: ((Double) -> Unit)? = null

    var zoom = 1f
    var tx = 0f
    var ty = 0f
    private val dp = ctx.resources.displayMetrics.density
    private val scalePts = ArrayList<FloatArray>()

    private val pBmp = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pVert = Paint()
    private val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val pHud = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); typeface = Typeface.DEFAULT_BOLD }

    fun mppOr(): Double = if (mpp.isNaN() || mpp <= 0.0) 0.05 else mpp

    fun setPlan(b: Bitmap?) {
        bmp = b
        sel = null
        scalePts.clear()
        fit()
        invalidate()
    }

    fun fit() {
        val b = bmp ?: return
        if (width == 0 || height == 0) return
        zoom = min(width.toFloat() / b.width, height.toFloat() / b.height)
        tx = (width - b.width * zoom) / 2f
        ty = (height - b.height * zoom) / 2f
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (ow == 0 && oh == 0) fit()
    }

    // ---- kranai ----
    fun addCrane(model: Int, ix: Double, iy: Double): Crane {
        val m = Models.all[model]
        val k = Crane(nextId++, ix, iy, model, m.defJib, m.defTail, 0.0, m.defH, true)
        cranes.add(k)
        sel = k
        onSelect?.invoke(k)
        onChange?.invoke()
        invalidate()
        return k
    }

    fun setModel(k: Crane, model: Int) {
        val m = Models.all[model]
        k.model = model; k.jib = m.defJib; k.tail = m.defTail; k.h = m.defH
        changed(k)
    }

    fun changed(k: Crane?) {
        if (k != null && sel === k) onSelect?.invoke(k)
        onChange?.invoke()
        invalidate()
    }

    fun deleteSel() {
        val k = sel ?: return
        cranes.remove(k)
        sel = null
        onSelect?.invoke(null)
        onChange?.invoke()
        invalidate()
    }

    fun duplicateSel() {
        val k = sel ?: return
        val off = 12.0 / mppOr()
        val n = Crane(nextId++, k.x + off, k.y + off, k.model, k.jib, k.tail, k.az, k.h, k.cabR)
        cranes.add(n)
        sel = n
        onSelect?.invoke(n)
        onChange?.invoke()
        invalidate()
    }

    private fun built(k: Crane): Built? {
        val key = "${k.model}|${k.jib}|${k.tail}|${k.h}|${k.cabR}"
        if (k.built != null && k.key == key) return k.built
        val m = Models.all[k.model]
        val me = Topdown.mesh(context, m.file) ?: return null
        k.built = Topdown.build(me, m, k.jib, k.tail, k.h, k.cabR)
        k.key = key
        return k.built
    }

    private fun conflict(k: Crane): Boolean {
        for (o in cranes) {
            if (o === k) continue
            if (hypot(o.x - k.x, o.y - k.y) * mppOr() < o.jib + k.jib) return true
        }
        return false
    }

    // ---- piešimas ----
    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF2B2B2B.toInt())
        val b = bmp
        if (b == null) {
            pHud.textSize = 18f * dp
            pHud.textAlign = Paint.Align.CENTER
            c.drawText("Atidarykite PDF ar nuotrauką", width / 2f, height / 2f, pHud)
            return
        }
        c.save()
        c.translate(tx, ty)
        c.scale(zoom, zoom)
        drawContent(c, dp / zoom, false)
        c.restore()
        drawScaleBar(c)
    }

    /** ui – vieno dp dydis paveikslo taškais (peržiūroje dp/zoom, eksporte – pagal paveikslo dydį). */
    private fun drawContent(c: Canvas, ui: Float, export: Boolean) {
        val b = bmp ?: return
        c.drawBitmap(b, 0f, 0f, pBmp)
        val s = (1.0 / mppOr()).toFloat()   // paveikslo taškų viename metre
        val conf = HashSet<Int>()
        for (k in cranes) if (conflict(k)) conf.add(k.id)
        for (k in cranes) {
            val bad = k.id in conf
            val col = if (bad) 0xFFE53935.toInt() else 0xFFFF9100.toInt()
            // siekio apskritimas ir uodegos apskritimas
            pFill.color = (col and 0x00FFFFFF) or 0x1E000000
            c.drawCircle(k.x.toFloat(), k.y.toFloat(), (k.jib * s).toFloat(), pFill)
            pStroke.pathEffect = null
            pStroke.color = 0xCC000000.toInt(); pStroke.strokeWidth = 3.5f * ui
            c.drawCircle(k.x.toFloat(), k.y.toFloat(), (k.jib * s).toFloat(), pStroke)
            pStroke.color = col; pStroke.strokeWidth = 2f * ui
            pStroke.pathEffect = DashPathEffect(floatArrayOf(10f * ui, 6f * ui), 0f)
            c.drawCircle(k.x.toFloat(), k.y.toFloat(), (k.jib * s).toFloat(), pStroke)
            pStroke.pathEffect = null
            pStroke.color = (col and 0x00FFFFFF) or 0x99000000.toInt(); pStroke.strokeWidth = 1.2f * ui
            c.drawCircle(k.x.toFloat(), k.y.toFloat(), (k.tail * s).toFloat(), pStroke)
        }
        for (k in cranes) {
            val bt = built(k) ?: continue
            c.save()
            c.translate(k.x.toFloat(), k.y.toFloat())
            c.rotate(k.az.toFloat())
            c.scale(s, s)
            c.drawVertices(Canvas.VertexMode.TRIANGLES, bt.tris * 6, bt.v, 0, null, 0, bt.c, 0, null, 0, 0, pVert)
            c.restore()
            // užrašas
            val m = Models.all[k.model]
            val txt = "${m.name} · ${fmt(k.jib)} m"
            pText.textSize = 13f * ui
            pText.color = 0xFFFFFFFF.toInt()
            pText.setShadowLayer(3f * ui, 0f, 0f, 0xFF000000.toInt())
            pText.textAlign = Paint.Align.LEFT
            c.drawText(txt, k.x.toFloat() + 10f * ui, k.y.toFloat() - 10f * ui, pText)
            pText.clearShadowLayer()
        }
        if (export) return
        sel?.let { k ->
            val m = Models.all[k.model]
            val a = Math.toRadians(k.az)
            val len = ((k.jib + m.tipOff + 3.0) * s).toFloat()
            val hx = k.x.toFloat() + sin(a).toFloat() * len
            val hy = k.y.toFloat() - cos(a).toFloat() * len
            pStroke.pathEffect = null
            pStroke.color = 0xFFFFFFFF.toInt(); pStroke.strokeWidth = 2f * ui
            c.drawCircle(k.x.toFloat(), k.y.toFloat(), 7f * ui, pStroke)
            c.drawCircle(hx, hy, 11f * ui, pStroke)
            pFill.color = 0xFFFF9100.toInt()
            c.drawCircle(hx, hy, 8f * ui, pFill)
        }
        if (mode == Mode.SCALE) {
            pStroke.pathEffect = null
            pStroke.color = 0xFF00E5FF.toInt(); pStroke.strokeWidth = 2f * ui
            pFill.color = 0xFF00E5FF.toInt()
            for (p in scalePts) c.drawCircle(p[0], p[1], 6f * ui, pFill)
            if (scalePts.size == 2) c.drawLine(scalePts[0][0], scalePts[0][1], scalePts[1][0], scalePts[1][1], pStroke)
        }
    }

    private fun fmt(v: Double): String = if (v == Math.rint(v)) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun drawScaleBar(c: Canvas) {
        if (mpp.isNaN() || mpp <= 0.0) return
        val pxPerM = zoom / mpp
        val nice = doubleArrayOf(1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0, 1000.0)
        var l = nice[0]
        for (n in nice) if (n * pxPerM <= 150 * dp) l = n
        val w = (l * pxPerM).toFloat()
        val x0 = 16f * dp
        val y0 = height - 16f * dp
        pStroke.pathEffect = null
        pStroke.color = 0xFF000000.toInt(); pStroke.strokeWidth = 6f * dp
        c.drawLine(x0, y0, x0 + w, y0, pStroke)
        pStroke.color = 0xFFFFFFFF.toInt(); pStroke.strokeWidth = 3f * dp
        c.drawLine(x0, y0, x0 + w, y0, pStroke)
        pHud.textSize = 13f * dp
        pHud.textAlign = Paint.Align.LEFT
        pHud.setShadowLayer(3f * dp, 0f, 0f, 0xFF000000.toInt())
        c.drawText("${fmt(l)} m", x0, y0 - 8f * dp, pHud)
        pHud.clearShadowLayer()
    }

    /** Eksportas: paveikslas su kranais, pilna plano raiška. */
    fun render(): Bitmap? {
        val b = bmp ?: return null
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        drawContent(c, dp * max(1f, max(b.width, b.height) / 1400f), true)
        return out
    }

    // ---- lietimas ----
    private fun toImg(sx: Float, sy: Float) = doubleArrayOf(((sx - tx) / zoom).toDouble(), ((sy - ty) / zoom).toDouble())

    private fun hitHandle(k: Crane, sx: Float, sy: Float): Boolean {
        val m = Models.all[k.model]
        val a = Math.toRadians(k.az)
        val len = (k.jib + m.tipOff + 3.0) / mppOr()
        val hx = (k.x + sin(a) * len) * zoom + tx
        val hy = (k.y - cos(a) * len) * zoom + ty
        return hypot(hx - sx, hy - sy) < 28 * dp
    }

    private fun hits(k: Crane, ip: DoubleArray): Boolean {
        val mp = mppOr()
        val dx = (ip[0] - k.x) * mp
        val dy = (ip[1] - k.y) * mp
        val a = Math.toRadians(k.az)
        val along = dx * sin(a) - dy * cos(a)
        val across = dx * cos(a) + dy * sin(a)
        val tol = max(3.0, 22.0 * dp * mp / zoom)
        return kotlin.math.abs(across) < tol && along > -(k.tail + 2.0) && along < k.jib + 4.0
    }

    private fun hitCrane(sx: Float, sy: Float): Crane? {
        val ip = toImg(sx, sy)
        sel?.let { if (hits(it, ip)) return it }
        for (i in cranes.indices.reversed()) if (hits(cranes[i], ip)) return cranes[i]
        return null
    }

    private var dragMode = 0   // 0 –, 1 stumti, 2 kranas, 3 apskritimas (sukti)
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var dragged = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private val scaleDet = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val nz = (zoom * d.scaleFactor).coerceIn(0.02f, 80f)
            val f = nz / zoom
            tx = d.focusX - (d.focusX - tx) * f
            ty = d.focusY - (d.focusY - ty) * f
            zoom = nz
            invalidate()
            return true
        }
    })

    private fun focusOf(e: MotionEvent, skip: Int) {
        var sx = 0f
        var sy = 0f
        var n = 0
        for (i in 0 until e.pointerCount) {
            if (i == skip) continue
            sx += e.getX(i); sy += e.getY(i); n++
        }
        if (n > 0) { lastX = sx / n; lastY = sy / n }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDet.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                moved = false; dragged = false
                dragMode = 1
                if (mode == Mode.NAV && bmp != null) {
                    val s0 = sel
                    if (s0 != null && hitHandle(s0, e.x, e.y)) dragMode = 3
                    else {
                        val k = hitCrane(e.x, e.y)
                        if (k != null) {
                            if (sel !== k) { sel = k; onSelect?.invoke(k); invalidate() }
                            dragMode = 2
                        }
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                dragMode = 1; moved = true
                focusOf(e, -1)
            }
            MotionEvent.ACTION_POINTER_UP -> focusOf(e, e.actionIndex)
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount >= 2) {
                    val ox = lastX; val oy = lastY
                    focusOf(e, -1)
                    tx += lastX - ox; ty += lastY - oy
                    invalidate()
                } else {
                    if (!moved && hypot(e.x - downX, e.y - downY) > slop) moved = true
                    if (moved) {
                        val dx = e.x - lastX
                        val dy = e.y - lastY
                        lastX = e.x; lastY = e.y
                        when (dragMode) {
                            1 -> { tx += dx; ty += dy }
                            2 -> sel?.let { it.x += dx / zoom; it.y += dy / zoom; dragged = true }
                            3 -> sel?.let {
                                val ip = toImg(e.x, e.y)
                                var az = Math.toDegrees(atan2(ip[0] - it.x, -(ip[1] - it.y)))
                                if (az < 0) az += 360.0
                                it.az = Math.rint(az); dragged = true
                                onSelect?.invoke(it)
                            }
                        }
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!moved) tap(e.x, e.y)
                if (dragged) onChange?.invoke()
                dragMode = 0
            }
            MotionEvent.ACTION_CANCEL -> dragMode = 0
        }
        return true
    }

    private fun tap(sx: Float, sy: Float) {
        val b = bmp ?: return
        val ip = toImg(sx, sy)
        if (ip[0] < 0 || ip[1] < 0 || ip[0] > b.width || ip[1] > b.height) return
        when (mode) {
            Mode.ADD -> {
                mode = Mode.NAV
                addCrane(addModel, ip[0], ip[1])
            }
            Mode.SCALE -> {
                scalePts.add(floatArrayOf(ip[0].toFloat(), ip[1].toFloat()))
                if (scalePts.size == 2) {
                    val d = hypot((scalePts[1][0] - scalePts[0][0]).toDouble(), (scalePts[1][1] - scalePts[0][1]).toDouble())
                    onScaleTaps?.invoke(d)
                }
                invalidate()
            }
            Mode.NAV -> {
                val k = hitCrane(sx, sy)
                if (k == null && sel != null) { sel = null; onSelect?.invoke(null); invalidate() }
            }
        }
    }

    fun clearScalePoints() { scalePts.clear(); invalidate() }
}
