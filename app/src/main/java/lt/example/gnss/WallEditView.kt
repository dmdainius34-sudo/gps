package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * Sienos žymėjimas žemėlapyje: du tempiami taškai A ir B ir linija tarp jų. Taškai prisegti prie žemės (g – platuma/ilguma),
 * todėl žemėlapį galima stumti ir didinti – taškai lieka ant tos pačios sienos. Liečiant ne prie taško – valdomas žemėlapis.
 */
class WallEditView(
    ctx: Context,
    private val toScreen: (Double, Double, FloatArray) -> Boolean,
    private val toGeo: (Float, Float) -> DoubleArray?,
) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    val p = FloatArray(4)                               // ax, ay, bx, by – ekrano koordinatės
    val g = DoubleArray(4) { Double.NaN }               // A platuma, ilguma, B platuma, ilguma
    var onChange: (() -> Unit)? = null
    /** Pusės parinkimas: kitas bakstelėjimas žemėlapyje grąžinamas čia (taškai tada nejuda). */
    var sidePick: ((Float, Float) -> Unit)? = null
    private var drag = -1
    private var offX = 0f; private var offY = 0f
    private var placed = false
    private val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); strokeWidth = 2.5f * dp; style = Paint.Style.STROKE }
    private val pShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); strokeWidth = 5f * dp; style = Paint.Style.STROKE }
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 2f * dp; style = Paint.Style.STROKE }
    private val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 16f * dp; isFakeBoldText = true; setShadowLayer(4f, 0f, 0f, Color.BLACK) }

    private val tmp = FloatArray(2)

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
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        sidePick?.let { cb ->
            if (e.actionMasked == MotionEvent.ACTION_UP) { sidePick = null; cb(e.x, e.y) }
            return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val da = kotlin.math.hypot(e.x - p[0], e.y - p[1]); val db = kotlin.math.hypot(e.x - p[2], e.y - p[3])
                drag = if (minOf(da, db) > 40f * dp) -1 else if (da <= db) 0 else 1
                if (drag < 0) return false                  // ne prie taško – žemėlapis (stumti, didinti)
                offX = p[drag * 2] - e.x; offY = p[drag * 2 + 1] - e.y
            }
            MotionEvent.ACTION_MOVE -> if (drag >= 0) {
                p[drag * 2] = (e.x + offX).coerceIn(0f, width.toFloat()); p[drag * 2 + 1] = (e.y + offY).coerceIn(0f, height.toFloat())
                setGeo(drag); invalidate(); onChange?.invoke()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { if (drag >= 0) setGeo(drag); drag = -1; invalidate(); onChange?.invoke() }
        }
        return true
    }
}
