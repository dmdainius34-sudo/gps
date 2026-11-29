package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * Sienos parinkimas (kaip programoje „Šiaurė“): bakstelėta OSM pastato siena paryškinama geltonai (g – jos galai žemėje),
 * paskui – dvi oranžinės rodyklės pusei parinkti. Kitais atvejais lietimai perduodami žemėlapiui (stumti, didinti, bakstelėti).
 */
class WallEditView(
    ctx: Context,
    private val toScreen: (Double, Double, FloatArray) -> Boolean,
) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    val p = FloatArray(4)                               // sienos galai ekrane
    val g = DoubleArray(4) { Double.NaN }               // sienos galai: platuma, ilguma, platuma, ilguma
    var onChange: (() -> Unit)? = null
    /** Pusės parinkimas: kitas bakstelėjimas grąžinamas čia. */
    var sidePick: ((Float, Float) -> Unit)? = null
    /** Rodyklės pusei parinkti: 1 – statmenai sienai, 2 – išilgai (0 – nerodoma). */
    var arrows = 0
    val selected get() = !g[0].isNaN() && !g[2].isNaN()
    private val pArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1A.toInt(); strokeWidth = 4f * dp; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val pEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt(); strokeWidth = 6f * dp; strokeCap = Paint.Cap.ROUND }
    private val pShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); strokeWidth = 9f * dp; strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }
    private val arrLen get() = 110f * dp
    private val tmp = FloatArray(2)

    private fun arrowDir(sign: Int): FloatArray {
        val dx = p[2] - p[0]; val dy = p[3] - p[1]; val l = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / l; val uy = dy / l
        return if (arrows == 1) floatArrayOf(-uy * sign, ux * sign) else floatArrayOf(ux * sign, uy * sign)
    }

    override fun onDraw(c: Canvas) {
        if (selected && toScreen(g[0], g[1], tmp)) { p[0] = tmp[0]; p[1] = tmp[1]
            if (toScreen(g[2], g[3], tmp)) { p[2] = tmp[0]; p[3] = tmp[1]
                c.drawLine(p[0], p[1], p[2], p[3], pShadow); c.drawLine(p[0], p[1], p[2], p[3], pEdge)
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
            } }
        if (isAttachedToWindow) postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val cb = sidePick ?: return false                   // žemėlapiui (stumti, didinti, bakstelėti sieną)
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val mx = (p[0] + p[2]) / 2; val my = (p[1] + p[3]) / 2
            val d = arrowDir(1); val sg = if ((e.x - mx) * d[0] + (e.y - my) * d[1] >= 0) 1 else -1
            val dd = arrowDir(sg)
            sidePick = null; arrows = 0; invalidate()
            cb(mx + dd[0] * arrLen, my + dd[1] * arrLen)
        }
        return true
    }
}

/**
 * OSM pastatų kontūrai virš žemėlapio arti žemės (< 2 km): ortofoto pritemdomas, kontūrai ryškūs – iškart matyti, kurio namo
 * viduje esate (nuotraukoje aukštų namų stogai pasvirę ir nuslinkę, kontūras – tikroji vieta visuose aukštuose).
 */
class OsmOverlayView(ctx: Context, private val sky: () -> SkyDomeGL?) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    private val pOsm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF38BDF8.toInt(); strokeWidth = 2.2f * dp; style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val pHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt(); strokeWidth = 4.5f * dp; style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val path = android.graphics.Path()
    private val o = FloatArray(2)
    private var dlMs = 0L
    /** Atsisiuntimas, kai aplink nėra pastatų (ne dažniau kaip kas 2 min.). */
    var onNeedDownload: ((Double, Double) -> Unit)? = null

    init { isClickable = false; isFocusable = false }

    override fun onTouchEvent(e: MotionEvent) = false

    override fun onDraw(c: Canvas) { paint(c, width, height); if (isAttachedToWindow) postInvalidateOnAnimation() }

    /** Piešimas į svetimą drobę (PlanOverlayView – po planais, prieš žymeklį). */
    fun paint(c: Canvas, width: Int, height: Int) {
        val sc = OsmBuildings.screen
        if (sc == null) return
        if (sc.isEmpty()) {
            // aplink pastatų dar nėra – atsisiunčiama (arti žemės, ne dažniau kaip kas 2 min.)
            val s = sky() ?: return
            val ci = s.centreInfo(); val now = System.currentTimeMillis()
            if (!ci[0].isNaN() && ci[2] < 1.0 && !OsmBuildings.loading && now - dlMs > 120_000L) { dlMs = now; onNeedDownload?.invoke(ci[0], ci[1]) }
            return
        }
        c.drawColor(0x59000000)                             // ortofoto blankesnis
        for (f in sc) {
            path.reset()
            for (i in 0 until f.size / 2) if (i == 0) path.moveTo(f[0], f[1]) else path.lineTo(f[2 * i], f[2 * i + 1])
            c.drawPath(path, pHalo); c.drawPath(path, pOsm)
        }
    }

    @Suppress("unused") private val keep = Color.BLACK
}
