package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.view.MotionEvent
import android.view.View

/**
 * Lupa rodo žemėlapį (src – GL vaizdas po šiuo sluoksniu; jo centras = taškas).
 * Sienos žymėjimas žemėlapyje: du tempiami taškai A ir B ir linija tarp jų. Tempiant – padidinimo lupa (×3, raudonas kryžius – taškas),
 * taškas juda kartu su pirštu, bet jo neuždengia (tempiama nuo ten, kur paliesta). Žemėlapis šiuo metu nejuda.
 */
class WallEditView(ctx: Context, private val src: View) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    val p = FloatArray(4)               // ax, ay, bx, by (ekrano koordinatės, tos pačios kaip žemėlapio)
    var onChange: (() -> Unit)? = null
    private var drag = -1
    private var offX = 0f; private var offY = 0f
    private var placed = false
    private val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); strokeWidth = 2.5f * dp; style = Paint.Style.STROKE }
    private val pShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); strokeWidth = 5f * dp; style = Paint.Style.STROKE }
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f * dp; style = Paint.Style.STROKE }
    private val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f * dp; isFakeBoldText = true; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    // savo lupa: žemėlapio (SurfaceView) gabalas nukopijuojamas PixelCopy ir piešiamas padidintas virš taško
    private val srcPx = (44 * dp).toInt()
    private val magR = 70f * dp
    private val bmp = android.graphics.Bitmap.createBitmap(srcPx, srcPx, android.graphics.Bitmap.Config.ARGB_8888)
    private var bmpOk = false
    private var copying = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clip = android.graphics.Path()
    private val pMag = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pCross = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF3030.toInt(); strokeWidth = 1.5f * dp; style = Paint.Style.STROKE }

    private fun grab() {
        val sv = src as? android.view.SurfaceView ?: return
        if (drag < 0 || copying || Build.VERSION.SDK_INT < 24) return
        val x = p[drag * 2].toInt(); val y = p[drag * 2 + 1].toInt()
        val r = android.graphics.Rect(x - srcPx / 2, y - srcPx / 2, x + srcPx / 2, y + srcPx / 2)
        if (r.left < 0 || r.top < 0 || r.right > sv.width || r.bottom > sv.height) { bmpOk = false; invalidate(); return }
        copying = true
        try { android.view.PixelCopy.request(sv, r, bmp, { res -> copying = false; bmpOk = res == android.view.PixelCopy.SUCCESS; invalidate() }, handler) }
        catch (_: Exception) { copying = false; bmpOk = false }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (!placed && w > 0) { placed = true; p[0] = w * 0.3f; p[1] = h * 0.35f; p[2] = w * 0.7f; p[3] = h * 0.6f; onChange?.invoke() }
    }

    override fun onDraw(c: Canvas) {
        c.drawLine(p[0], p[1], p[2], p[3], pShadow); c.drawLine(p[0], p[1], p[2], p[3], pLine)
        val r = 22f * dp; val k = 7f * dp
        for (i in 0..1) {
            val x = p[i * 2]; val y = p[i * 2 + 1]
            c.drawCircle(x, y, r, pShadow); c.drawCircle(x, y, r, pRing)
            c.drawLine(x - k, y, x + k, y, pRing); c.drawLine(x, y - k, x, y + k, pRing)
            c.drawText(if (i == 0) "A" else "B", x + r + 4 * dp, y - r, pTxt)
        }
        if (drag >= 0 && bmpOk) {
            val x = p[drag * 2]; val y0 = p[drag * 2 + 1]
            // lupa virš taško (prie viršaus – po juo)
            val cy = if (y0 - 120f * dp - magR > 0) y0 - 120f * dp else y0 + 120f * dp
            val cx = x.coerceIn(magR, width - magR)
            c.save(); clip.reset(); clip.addCircle(cx, cy, magR, android.graphics.Path.Direction.CW); c.clipPath(clip)
            c.drawBitmap(bmp, null, android.graphics.RectF(cx - magR, cy - magR, cx + magR, cy + magR), pMag)
            c.restore()
            c.drawCircle(cx, cy, magR, pShadow); c.drawCircle(cx, cy, magR, pRing)
            val k2 = 12f * dp
            c.drawLine(cx - k2, cy, cx + k2, cy, pCross); c.drawLine(cx, cy - k2, cx, cy + k2, pCross)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val da = kotlin.math.hypot(e.x - p[0], e.y - p[1]); val db = kotlin.math.hypot(e.x - p[2], e.y - p[3])
                drag = if (minOf(da, db) > 60f * dp) -1 else if (da <= db) 0 else 1
                if (drag >= 0) { offX = p[drag * 2] - e.x; offY = p[drag * 2 + 1] - e.y; grab() }
            }
            MotionEvent.ACTION_MOVE -> if (drag >= 0) {
                p[drag * 2] = (e.x + offX).coerceIn(0f, width.toFloat()); p[drag * 2 + 1] = (e.y + offY).coerceIn(0f, height.toFloat())
                grab(); invalidate(); onChange?.invoke()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { drag = -1; bmpOk = false; invalidate() }
        }
        return true                                   // žemėlapis žymint nejuda
    }

}
