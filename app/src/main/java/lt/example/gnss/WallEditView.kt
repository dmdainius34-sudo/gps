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
    /** OSM pastatų kontūrai aplink tašką (piešiami plonomis linijomis). */
    var outlines: ((Double, Double) -> List<DoubleArray>)? = null
    private val pOsm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC38BDF8.toInt(); strokeWidth = 1.5f * dp; style = Paint.Style.STROKE }
    private val oPath = android.graphics.Path()
    private val o2 = FloatArray(2)
    /** Pusės parinkimas: kitas bakstelėjimas žemėlapyje grąžinamas čia (taškai tada nejuda). */
    var sidePick: ((Float, Float) -> Unit)? = null
    /** Rodyklės pusei parinkti: 1 – statmenai linijai, 2 – išilgai (0 – nerodoma). */
    var arrows = 0
    private val pArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1A.toInt(); strokeWidth = 4f * dp; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arrLen get() = 110f * dp
    /** Rodyklės kryptis ekrane (vienetinis vektorius), sign = ±1. */
    private fun arrowDir(sign: Int): FloatArray {
        val dx = p[2] - p[0]; val dy = p[3] - p[1]; val l = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / l; val uy = dy / l
        return if (arrows == 1) floatArrayOf(-uy * sign, ux * sign) else floatArrayOf(ux * sign, uy * sign)
    }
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
        outlines?.let { f -> toGeo(width / 2f, height / 2f)?.let { ctr ->
            for (r in f(ctr[0], ctr[1])) {
                oPath.reset(); var ok = false
                for (i in 0 until r.size / 2) if (toScreen(r[2 * i], r[2 * i + 1], o2)) {
                    if (!ok) { oPath.moveTo(o2[0], o2[1]); ok = true } else oPath.lineTo(o2[0], o2[1]) }
                if (ok) c.drawPath(oPath, pOsm)
            } } }
        // žemėlapis galėjo pasislinkti – taškai iš žemės koordinačių (tempiamas taškas – kur pirštas)
        for (i in 0..1) if (i != drag && !g[i * 2].isNaN() && toScreen(g[i * 2], g[i * 2 + 1], tmp)) { p[i * 2] = tmp[0]; p[i * 2 + 1] = tmp[1] }
        c.drawLine(p[0], p[1], p[2], p[3], pShadow); c.drawLine(p[0], p[1], p[2], p[3], pLine)
        if (arrows != 0) {
            val mx = (p[0] + p[2]) / 2; val my = (p[1] + p[3]) / 2
            for (sg in intArrayOf(1, -1)) {
                val d = arrowDir(sg); val tx = mx + d[0] * arrLen; val ty = my + d[1] * arrLen
                c.drawLine(mx, my, tx, ty, pShadow); c.drawLine(mx, my, tx, ty, pArrow)
                val hx = -d[0] * 18f * dp; val hy = -d[1] * 18f * dp
                for (a in doubleArrayOf(0.5, -0.5)) {
                    val ca = kotlin.math.cos(a).toFloat(); val sa = kotlin.math.sin(a).toFloat()
                    c.drawLine(tx, ty, tx + hx * ca - hy * sa, ty + hx * sa + hy * ca, pArrow)
                }
            }
        }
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
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                // pasirinkta rodyklė – ta, kurios pusėje bakstelėta; grąžinamas jos galas
                val mx = (p[0] + p[2]) / 2; val my = (p[1] + p[3]) / 2
                val d = arrowDir(1); val sg = if ((e.x - mx) * d[0] + (e.y - my) * d[1] >= 0) 1 else -1
                val dd = arrowDir(sg)
                sidePick = null; arrows = 0; invalidate()
                cb(mx + dd[0] * arrLen, my + dd[1] * arrLen)
            }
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
