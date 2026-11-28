package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.view.MotionEvent
import android.view.View

/**
 * Sienos žymėjimas žemėlapyje: du tempiami taškai A ir B ir linija tarp jų. Taškai prisegti prie žemės (g – platuma/ilguma),
 * todėl žemėlapį galima stumti ir didinti – taškai lieka ant tos pačios sienos. Tempiant tašką – padidinimo lupa
 * (žemėlapio gabalas nukopijuojamas PixelCopy, raudonas kryžius – taško vieta). Liečiant ne prie taško – valdomas žemėlapis.
 */
class WallEditView(
    ctx: Context, private val src: View,
    private val toScreen: (Double, Double, FloatArray) -> Boolean,
    private val toGeo: (Float, Float) -> DoubleArray?,
) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    val p = FloatArray(4)                               // ax, ay, bx, by – ekrano koordinatės
    val g = DoubleArray(4) { Double.NaN }               // A platuma, ilguma, B platuma, ilguma
    var onChange: (() -> Unit)? = null
    private var drag = -1
    private var offX = 0f; private var offY = 0f
    private var placed = false
    private val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); strokeWidth = 2.5f * dp; style = Paint.Style.STROKE }
    private val pShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); strokeWidth = 5f * dp; style = Paint.Style.STROKE }
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f * dp; style = Paint.Style.STROKE }
    private val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f * dp; isFakeBoldText = true; setShadowLayer(4f, 0f, 0f, Color.BLACK) }

    // lupa
    private val srcDp = 40f * dp                         // kiek ekrano (dp) aplink tašką rodoma lupoje
    private val magR = 70f * dp
    private var bmp: android.graphics.Bitmap? = null
    private var bmpOk = false
    private var copying = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clip = android.graphics.Path()
    private val pMag = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pCross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3030.toInt(); strokeWidth = 1.5f * dp; style = Paint.Style.STROKE }
    private val tmp = FloatArray(2)

    private fun grab() {
        val sv = src as? android.view.SurfaceView ?: return
        if (drag < 0 || copying || Build.VERSION.SDK_INT < 24 || sv.width == 0) return
        // paviršiaus (GL buferio) dydis gali skirtis nuo vaizdo dydžio – koordinatės perskaičiuojamos
        val fr = sv.holder.surfaceFrame
        val sx = fr.width().toFloat() / sv.width; val sy = fr.height().toFloat() / sv.height
        val half = srcDp / 2
        val x = p[drag * 2]; val y = p[drag * 2 + 1]
        val r = android.graphics.Rect(((x - half) * sx).toInt(), ((y - half) * sy).toInt(), ((x + half) * sx).toInt(), ((y + half) * sy).toInt())
        if (r.left < 0 || r.top < 0 || r.right > fr.width() || r.bottom > fr.height() || r.width() < 4 || r.height() < 4) { bmpOk = false; invalidate(); return }
        val b = bmp?.takeIf { it.width == r.width() && it.height == r.height() }
            ?: android.graphics.Bitmap.createBitmap(r.width(), r.height(), android.graphics.Bitmap.Config.ARGB_8888).also { bmp = it }
        copying = true
        try { android.view.PixelCopy.request(sv, r, b, { res -> copying = false; bmpOk = res == android.view.PixelCopy.SUCCESS; invalidate() }, handler) }
        catch (_: Exception) { copying = false; bmpOk = false }
    }

    private fun setGeo(i: Int) { toGeo(p[i * 2], p[i * 2 + 1])?.let { g[i * 2] = it[0]; g[i * 2 + 1] = it[1] } }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (!placed && w > 0) { placed = true; p[0] = w * 0.3f; p[1] = h * 0.35f; p[2] = w * 0.7f; p[3] = h * 0.6f; setGeo(0); setGeo(1); onChange?.invoke() }
    }

    override fun onDraw(c: Canvas) {
        // žemėlapis galėjo pasislinkti – taškai iš žemės koordinačių (tempiamas taškas – kur pirštas)
        for (i in 0..1) if (i != drag && !g[i * 2].isNaN() && toScreen(g[i * 2], g[i * 2 + 1], tmp)) { p[i * 2] = tmp[0]; p[i * 2 + 1] = tmp[1] }
        c.drawLine(p[0], p[1], p[2], p[3], pShadow); c.drawLine(p[0], p[1], p[2], p[3], pLine)
        val r = 22f * dp; val k = 7f * dp
        for (i in 0..1) {
            val x = p[i * 2]; val y = p[i * 2 + 1]
            c.drawCircle(x, y, r, pShadow); c.drawCircle(x, y, r, pRing)
            c.drawLine(x - k, y, x + k, y, pRing); c.drawLine(x, y - k, x, y + k, pRing)
            c.drawText(if (i == 0) "A" else "B", x + r + 4 * dp, y - r, pTxt)
        }
        val b = bmp
        if (drag >= 0 && bmpOk && b != null) {
            val x = p[drag * 2]; val y0 = p[drag * 2 + 1]
            val cy = if (y0 - 120f * dp - magR > 0) y0 - 120f * dp else y0 + 120f * dp
            val cx = x.coerceIn(magR, width - magR)
            c.save(); clip.reset(); clip.addCircle(cx, cy, magR, android.graphics.Path.Direction.CW); c.clipPath(clip)
            c.drawBitmap(b, null, android.graphics.RectF(cx - magR, cy - magR, cx + magR, cy + magR), pMag)
            c.restore()
            c.drawCircle(cx, cy, magR, pShadow); c.drawCircle(cx, cy, magR, pRing)
            val k2 = 12f * dp
            c.drawLine(cx - k2, cy, cx + k2, cy, pCross); c.drawLine(cx, cy - k2, cx, cy + k2, pCross)
        }
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val da = kotlin.math.hypot(e.x - p[0], e.y - p[1]); val db = kotlin.math.hypot(e.x - p[2], e.y - p[3])
                drag = if (minOf(da, db) > 40f * dp) -1 else if (da <= db) 0 else 1
                if (drag < 0) return false                  // ne prie taško – žemėlapis (stumti, didinti)
                offX = p[drag * 2] - e.x; offY = p[drag * 2 + 1] - e.y; grab()
            }
            MotionEvent.ACTION_MOVE -> if (drag >= 0) {
                p[drag * 2] = (e.x + offX).coerceIn(0f, width.toFloat()); p[drag * 2 + 1] = (e.y + offY).coerceIn(0f, height.toFloat())
                setGeo(drag); grab(); invalidate(); onChange?.invoke()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { if (drag >= 0) setGeo(drag); drag = -1; bmpOk = false; invalidate(); onChange?.invoke() }
        }
        return true
    }
}
