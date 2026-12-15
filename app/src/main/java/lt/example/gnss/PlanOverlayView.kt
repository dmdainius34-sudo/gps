package lt.example.gnss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.View

/** Geografinis tinklelis virš žemėlapio (ekrano taškai): linijų atkarpos (x0, y0, x1, y1…) ir užrašai. */
object OverlayGrid {
    @Volatile var seg: FloatArray? = null
    @Volatile var labels: List<Triple<String, Float, Float>> = emptyList()
}

/** PGD planas virš gaublio arti žemės: kampai – iš GlobeRenderer (PgdOverlay.screenCorners), vaizdas – pilnos raiškos. Lietimų nepriima. */
class PlanOverlayView(ctx: Context, private val meLayer: Boolean = false) : View(ctx) {
    private val m = Matrix()
    private val sharp = Paint().apply { isFilterBitmap = false }
    private val smooth = Paint().apply { isFilterBitmap = true }
    private val blendSharp = Paint().apply { isFilterBitmap = false; colorFilter = PgdOverlay.blendFilter }
    private val blendSmooth = Paint().apply { isFilterBitmap = true; colorFilter = PgdOverlay.blendFilter }
    @Volatile private var img: Bitmap? = null
    @Volatile private var loading = false
    private var ver = -1

    init { isClickable = false; isFocusable = false }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); postInvalidateOnAnimation() }

    private val dp = ctx.resources.displayMetrics.density
    private val pDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF2D2D.toInt() }
    private val pDotE = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f * dp }
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FF2D2D }
    private val pGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF0D4FF1A.toInt(); strokeWidth = 1.4f * dp }   // neoninė salotinė geltona
    private val pGridB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x88000000.toInt(); strokeWidth = 3f * dp }
    private val pLab = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); textSize = 12f * dp; setShadowLayer(3f * dp, 0f, 0f, 0xFF000000.toInt()) }
    private val arrow = android.graphics.Path()
    private val polyPath = android.graphics.Path()
    /** Uždaras daugiakampis iš ekrano x,y porų (žymeklis žemės plokštumoje). */
    private fun poly(f: FloatArray): android.graphics.Path {
        polyPath.reset(); polyPath.moveTo(f[0], f[1]); var i = 2
        while (i + 1 < f.size) { polyPath.lineTo(f[i], f[i + 1]); i += 2 }
        polyPath.close(); return polyPath
    }
    private val pGaugeB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); strokeWidth = 5f * dp }
    private val pGauge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); strokeWidth = 2.5f * dp }
    private val pDev = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); strokeWidth = 2f * dp }
    private val pGaugeT = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt(); textSize = 18f * dp; isFakeBoldText = true; setShadowLayer(4f * dp, 0f, 0f, 0xFF000000.toInt()) }
    private val pArrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4FF1A.toInt() }
    private val pArrowB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 3f * dp }
    private val pCrane = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pDotOk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD600.toInt() }   // nusistovėjusi vieta (PosFilter.settled)
    private val pRingOk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFD600 }
    private val pRingEOk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFD600.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f * dp }
    private val pDotDr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF9800.toInt() }
    private val pRingDr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FF9800 }
    private val pRingEDr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFF9800.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f * dp }
    private val pPinHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt() }
    private val pPinHole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val pPinStick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEEEEEE.toInt(); strokeWidth = 2.5f * dp }
    private val pPinStickB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt(); strokeWidth = 5f * dp }
    private val pPinText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 15f * dp; isFakeBoldText = true; setShadowLayer(4f * dp, 0f, 0f, 0xFF000000.toInt()) }
    private val pRingE = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFF2D2D.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f * dp }

    companion object {
        /** Papildomas piešimas po planais (OSM kontūrai). */
        @Volatile var afterPlans: ((Canvas, Int, Int) -> Unit)? = null
    }

    /** Kranai (GL → bitmap) piešiami tame pačiame kadre kaip planas – pagrindas nebėga nuo plano judinant žemėlapį. */
    private val craneR = CraneBitmapRenderer()
    override fun onDetachedFromWindow() { craneR.release(); super.onDetachedFromWindow() }
    override fun onDraw(c: Canvas) {
        postInvalidateOnAnimation()
        if (meLayer) { drawMe(c); return }
        drawPlans(c)
        afterPlans?.invoke(c, width, height)              // OSM pastatų kontūrai – virš ortofoto / plano, po tinkleliu ir žymekliu
        // krano 3D modelis (Crane3D): trikampiai jau surūšiuoti (tolimesni pirmiau)
        Crane3D.scr?.let { k -> if (k.cnt >= 3) c.drawVertices(Canvas.VertexMode.TRIANGLES, k.cnt * 2, k.v, 0, null, 0, k.c, 0, null, 0, 0, pCrane) }
        OverlayGrid.seg?.let { s ->
            c.drawLines(s, pGridB); c.drawLines(s, pGrid)
            for ((txt, x, y) in OverlayGrid.labels) {
                val tw = pLab.measureText(txt)
                val tx = x.coerceIn(4f * dp, width - tw - 4f * dp); val ty = y.coerceIn(16f * dp, height - 6f * dp)
                c.drawText(txt, tx + 3f * dp, ty - 3f * dp, pLab)
            }
        }
        // 🔍 paieškos smeigtukas: smaigalys – rastoje vietoje, virš jo galvutė ir pavadinimas
        SearchPin.screen?.let { p ->
            val x = p[0]; val y = p[1]; val hy = y - 34f * dp
            c.drawLine(x, y, x, hy, pPinStickB); c.drawLine(x, y, x, hy, pPinStick)
            c.drawCircle(x, hy, 11f * dp, pPinHead); c.drawCircle(x, hy, 11f * dp, pDotE); c.drawCircle(x, hy, 3.5f * dp, pPinHole)
            c.drawCircle(x, y, 3f * dp, pPinHead)
            val t = SearchPin.name; if (t.isNotEmpty()) c.drawText(t, x + 15f * dp, hy + 6f * dp, pPinText)
        }
        craneR.frame(Crane3D.gl, width, height)?.let { c.drawBitmap(it, 0f, 0f, null) }   // kranai – virš visko, išskyrus mano žymeklį
    }

    private val pMeStick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); strokeWidth = 2f * resources.displayMetrics.density; style = Paint.Style.FILL_AND_STROKE }

    /** Mano žymeklis ir kampamatis – atskirame sluoksnyje virš kranų (kitaip priartinus strėlė jį uždengia). */
    private fun drawMe(c: Canvas) {
        // mano padėtis (virš plano): tikslumo apskritimas ir taškas
        val ms = PgdOverlay.meScreen
        ms?.let { p ->
            // žymeklis žinomame aukštyje (kabinoje): linija iki žemės ir taškelis žemėje
            if (p.size >= 5) { c.drawLine(p[3], p[4], p[0], p[1], pPinStickB); c.drawLine(p[3], p[4], p[0], p[1], pMeStick); c.drawCircle(p[3], p[4], 3.5f * dp, pMeStick) }
            val dr = PgdOverlay.meDr                      // be palydovų – iš žingsnių: oranžinis
            val rp = PgdOverlay.meRingPoly
            if (p[2] > 3f) { val ok = !dr && PosFilter.settled
                if (rp != null) { val pth = poly(rp); c.drawPath(pth, if (dr) pRingDr else if (ok) pRingOk else pRing); c.drawPath(pth, if (dr) pRingEDr else if (ok) pRingEOk else pRingE) }
                else { c.drawCircle(p[0], p[1], p[2], if (dr) pRingDr else if (ok) pRingOk else pRing); c.drawCircle(p[0], p[1], p[2], if (dr) pRingEDr else if (ok) pRingEOk else pRingE) } }
        }
        // kampo matuoklis ekrano centre: artimiausia tinklelio linija (N, E, S, W), planšetės kryptis ir kampas tarp jų
        val ns = PgdOverlay.northScr; val hd = PgdOverlay.devHead
        if (!ns.isNaN() && !hd.isNaN() && !PgdOverlay.gaugeHidden) {
            val cx = width / 2f; val cy = height / 2f
            val cd = Math.round(hd / 90.0) * 90.0
            var dev = (hd - cd) % 360.0; if (dev > 180) dev -= 360.0; if (dev < -180) dev += 360.0
            fun ray(deg: Double, len: Float, p: Paint) { val a = Math.toRadians(deg); c.drawLine(cx, cy, cx + kotlin.math.sin(a).toFloat() * len, cy - kotlin.math.cos(a).toFloat() * len, p) }
            ray(ns + cd, 120f * dp, pGaugeB); ray(ns + cd, 120f * dp, pGauge)
            ray(ns + hd, 100f * dp, pGaugeB); ray(ns + hd, 100f * dp, pDev)
            val name = arrayOf("N", "E", "S", "W")[((cd / 90).toInt() % 4 + 4) % 4]
            val txt = "$name %+.1f°".format(java.util.Locale.US, dev)
            c.drawText(txt, cx + 14f * dp, cy - 14f * dp, pGaugeT)
        }
        // planšetės krypties rodyklė (kur atsukta nugarėlė, gulint – viršus) – prie žymeklio
        val dd = PgdOverlay.meDirDeg
        val ap = PgdOverlay.meArrowPoly
        if (ap != null && ms != null && !dd.isNaN()) { val pth = poly(ap); c.drawPath(pth, pArrowB); c.drawPath(pth, pArrow) }
        else if (!dd.isNaN() && ms != null) {
            val px = ms[0]; val py = ms[1]
            val a = Math.toRadians(dd); val sx = kotlin.math.sin(a).toFloat(); val sy = -kotlin.math.cos(a).toFloat()
            val l = 46f * dp; val w = 9f * dp
            arrow.reset(); arrow.moveTo(px + sx * l, py + sy * l)
            arrow.lineTo(px + sx * 10f * dp - sy * w, py + sy * 10f * dp + sx * w)
            arrow.lineTo(px + sx * 18f * dp, py + sy * 18f * dp)
            arrow.lineTo(px + sx * 10f * dp + sy * w, py + sy * 10f * dp - sx * w); arrow.close()
            c.drawPath(arrow, pArrowB); c.drawPath(arrow, pArrow)
        }
        ms?.let { p -> val dpo = PgdOverlay.meDotPoly; val pd = if (PgdOverlay.meDr) pDotDr else if (PosFilter.settled) pDotOk else pDot
            if (dpo != null) { val pth = poly(dpo); c.drawPath(pth, pd); c.drawPath(pth, pDotE) } else { c.drawCircle(p[0], p[1], 6f * dp, pd); c.drawCircle(p[0], p[1], 6f * dp, pDotE) } }
    }

    private fun drawPlans(c: Canvas) {
        // teritorijų planavimo plytelės (po PGD planu)
        for (L in arrayOf(EsriTiles, EsriRoads, EsriPlaces, OsmTiles, LtOrthoTiles, OrthoTiles, PlanningTiles)) drawLayer(c, L)
        drawPgd(c)
    }

    private fun drawLayer(c: Canvas, L: ArcLayer) {
        val tiles = L.shown
        if (tiles.isNotEmpty()) {
            for ((k, q) in tiles) {
                val b = L.get(k) ?: continue
                drawQuad(c, b, q, null)
            }
        }
    }

    private fun drawPgd(c: Canvas) {
        val sc = PgdOverlay.screenCorners
        if (ver != PgdOverlay.version) { ver = PgdOverlay.version; img = null }
        if (sc == null || PgdOverlay.corners == null) return
        val b = img
        if (b == null || b.isRecycled) {
            if (!loading) { loading = true; Thread { try { img = PgdOverlay.fullImage() } catch (_: Throwable) {} ; loading = false }.start() }
            return
        }
        val al = (PgdOverlay.alpha * 255).toInt().coerceIn(25, 255)
        for (q in PgdOverlay.screenQuads ?: listOf(sc + floatArrayOf(0f, 0f, 1f, 1f))) {
            // ekrane vienas plano taškas didesnis nei ~2 px – ryškūs kvadratėliai (kaip AlpineQuest)
            drawQuad(c, b, q, al)
        }
    }

    private val clipP = android.graphics.Path()
    /** Paveikslo dalis (u0, v0, u1, v1 – q[8..11]) į ekrano keturkampį q[0..7]; dalis – apkerpama keturkampiu. al != null – PGD planas. */
    private fun drawQuad(c: Canvas, b: android.graphics.Bitmap, q: FloatArray, al: Int?) {
        val w = b.width.toFloat(); val h = b.height.toFloat()
        val u0 = q[8] * w; val v0 = q[9] * h; val u1 = q[10] * w; val v1 = q[11] * h
        if (!m.setPolyToPoly(floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1), 0, q, 0, 4)) return
        val scale = kotlin.math.hypot(q[2] - q[0], q[3] - q[1]) / maxOf(1f, u1 - u0)
        val pnt = if (al == null) (if (scale > 2f) sharp else smooth)
            else if (PgdOverlay.blend) (if (scale > 2f) blendSharp else blendSmooth) else if (scale > 2f) sharp else smooth
        val part = q[8] > 0f || q[9] > 0f || q[10] < 1f || q[11] < 1f
        if (part) { clipP.reset(); clipP.moveTo(q[0], q[1]); clipP.lineTo(q[2], q[3]); clipP.lineTo(q[4], q[5]); clipP.lineTo(q[6], q[7]); clipP.close(); c.save(); c.clipPath(clipP) }
        if (al != null) pnt.alpha = al
        c.drawBitmap(b, m, pnt)
        if (al != null) pnt.alpha = 255
        if (part) c.restore()
    }
}
