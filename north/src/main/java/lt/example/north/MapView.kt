package lt.example.north

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Žemėlapis (šiaurė visada viršuje): pastatų kontūrai, geografinis tinklelis, mano vieta su telefono krypties rodykle,
 * parinkta siena ir pusės rodyklės. Vienu pirštu – stumti, dviem – didinti; bakstelėjimas ir ilgas paspaudimas – atgaliniai iškvietimai.
 */
class MapView(ctx: Context) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    var cLat = 54.6872; var cLon = 25.2797
    /** Metrai ekrano pikseliui. */
    var mpp = 0.5
    var meLat = Double.NaN; var meLon = Double.NaN; var meAcc = Double.NaN
    var edge: Buildings.Edge? = null
    /** Pusės rodyklės (azimutai, °) nuo sienos vidurio. */
    var arrows: DoubleArray? = null
    var onTap: ((Double, Double) -> Unit)? = null
    var onLong: ((Double, Double) -> Unit)? = null

    private val pBld = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB0B8C4.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.6f * dp }
    private val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2294A3B8; style = Paint.Style.FILL }
    private val pGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99D4FF1A.toInt(); strokeWidth = 1f * dp }
    private val pGridT = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); textSize = 11f * dp; setShadowLayer(3f, 0f, 0f, Color.BLACK) }
    private val pEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt(); strokeWidth = 6f * dp; strokeCap = Paint.Cap.ROUND }
    private val pArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1A.toInt(); strokeWidth = 5f * dp; strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }
    private val pArrowT = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9F1A.toInt(); textSize = 15f * dp; isFakeBoldText = true; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    private val pMe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3B82F6.toInt() }
    private val pAcc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x333B82F6; style = Paint.Style.FILL }
    private val pHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); style = Paint.Style.FILL; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    private val pN = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt(); textSize = 18f * dp; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
    private val path = Path()

    fun x(lon: Double) = (width / 2.0 + (lon - cLon) * 111_320.0 * cos(Math.toRadians(cLat)) / mpp).toFloat()
    fun y(lat: Double) = (height / 2.0 - (lat - cLat) * 111_320.0 / mpp).toFloat()
    fun lonAt(px: Float) = cLon + (px - width / 2.0) * mpp / (111_320.0 * cos(Math.toRadians(cLat)))
    fun latAt(py: Float) = cLat - (py - height / 2.0) * mpp / 111_320.0

    private val gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            cLon += dx * mpp / (111_320.0 * cos(Math.toRadians(cLat))); cLat -= dy * mpp / 111_320.0; invalidate(); return true
        }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { onTap?.invoke(latAt(e.y), lonAt(e.x)); return true }
        override fun onLongPress(e: MotionEvent) { onLong?.invoke(latAt(e.y), lonAt(e.x)) }
    })
    private val sd = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { mpp = (mpp / d.scaleFactor).coerceIn(0.02, 50.0); invalidate(); return true }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean { sd.onTouchEvent(e); if (!sd.isInProgress) gd.onTouchEvent(e); return true }

    fun zoom(f: Double) { mpp = (mpp / f).coerceIn(0.02, 50.0); invalidate() }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1E293B.toInt())
        // pastatai
        for (r in Buildings.list) {
            path.reset()
            for (i in 0 until r.size / 2) { val px = x(r[2 * i + 1]); val py = y(r[2 * i]); if (i == 0) path.moveTo(px, py) else path.lineTo(px, py) }
            c.drawPath(path, pFill); c.drawPath(path, pBld)
        }
        grid(c)
        // parinkta siena
        edge?.let { e -> c.drawLine(x(e.lon1), y(e.lat1), x(e.lon2), y(e.lat2), pEdge) }
        // pusės rodyklės
        val ed = edge; val ar = arrows
        if (ed != null && ar != null) {
            val mx = x(ed.midLon); val my = y(ed.midLat); val l = 90f * dp
            for ((k, az) in ar.withIndex()) {
                val a = Math.toRadians(az); val tx = mx + (sin(a) * l).toFloat(); val ty = my - (cos(a) * l).toFloat()
                c.drawLine(mx, my, tx, ty, pArrow)
                for (s in doubleArrayOf(0.45, -0.45)) {
                    val b = a + Math.PI + s
                    c.drawLine(tx, ty, tx + (sin(b) * 18 * dp).toFloat(), ty - (cos(b) * 18 * dp).toFloat(), pArrow)
                }
                c.drawText("${k + 1}: %.0f° %s".format(Locale.US, az, Geo.compassName(az)), tx + 6 * dp, ty - 6 * dp, pArrowT)
            }
        }
        // mano vieta ir kryptis
        if (!meLat.isNaN()) {
            val mx = x(meLon); val my = y(meLat)
            if (!meAcc.isNaN()) c.drawCircle(mx, my, (meAcc / mpp).toFloat().coerceAtMost(4000f), pAcc)
            c.drawCircle(mx, my, 7f * dp, pMe)
            Heading.trueHeading()?.let { h -> arrow(c, mx, my, h) }
        } else Heading.trueHeading()?.let { h -> arrow(c, width / 2f, height / 2f, h) }
        c.drawText("N", width - 28f * dp, 64f * dp, pN)
        c.drawLine(width - 28f * dp, 70f * dp, width - 28f * dp, 96f * dp, pN.apply { strokeWidth = 3f * dp })
        postInvalidateOnAnimation()
    }

    private fun arrow(c: Canvas, cx: Float, cy: Float, az: Double) {
        val a = Math.toRadians(az); val l = 46f * dp; val w = 14f * dp
        val tx = cx + (sin(a) * l).toFloat(); val ty = cy - (cos(a) * l).toFloat()
        val bx = cx + (sin(a) * l * 0.35).toFloat(); val by = cy - (cos(a) * l * 0.35).toFloat()
        path.reset(); path.moveTo(tx, ty)
        path.lineTo(bx + (cos(a) * w).toFloat(), by + (sin(a) * w).toFloat())
        path.lineTo(cx + (sin(a) * l * 0.5).toFloat(), cy - (cos(a) * l * 0.5).toFloat())
        path.lineTo(bx - (cos(a) * w).toFloat(), by - (sin(a) * w).toFloat()); path.close()
        c.drawPath(path, pHead)
    }

    /** Geografinis tinklelis: žingsnis toks, kad linijos būtų ≥ 70 dp viena nuo kitos. */
    private fun grid(c: Canvas) {
        val steps = doubleArrayOf(0.00001, 0.00002, 0.00005, 0.0001, 0.0002, 0.0005, 0.001, 0.002, 0.005, 0.01, 0.02, 0.05)
        val minPx = 70f * dp
        val st = steps.firstOrNull { it * 111_320.0 * cos(Math.toRadians(cLat)) / mpp >= minPx } ?: 0.1
        val dec = when { st < 0.0001 -> 5; st < 0.001 -> 4; st < 0.01 -> 3; else -> 2 }
        var lo = floor(lonAt(0f) / st) * st
        while (lo <= lonAt(width.toFloat())) { val px = x(lo); c.drawLine(px, 0f, px, height.toFloat(), pGrid)
            c.drawText("%.${dec}f°E".format(Locale.US, lo), px + 3 * dp, height - 8 * dp, pGridT); lo += st }
        var la = floor(latAt(height.toFloat()) / st) * st
        while (la <= latAt(0f)) { val py = y(la); c.drawLine(0f, py, width.toFloat(), py, pGrid)
            c.drawText("%.${dec}f°N".format(Locale.US, la), 6 * dp, py - 3 * dp, pGridT); la += st }
    }
}
