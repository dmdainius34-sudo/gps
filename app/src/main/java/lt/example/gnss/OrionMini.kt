package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Mažytė Oriono schema (kaip matosi danguje: rytai kairėje); [sel] – paryškinama žvaigždė. */
class OrionMini(ctx: Context, private val sel: String) : View(ctx) {
    // RA (h), Dec (°) – pagrindinės žvaigždės
    private val st = linkedMapOf(
        "betelgeuse" to (5.92 to 7.41), "bellatrix" to (5.42 to 6.35), "meissa" to (5.59 to 9.93),
        "mintaka" to (5.53 to -0.30), "alnilam" to (5.60 to -1.20), "alnitak" to (5.68 to -1.94),
        "saiph" to (5.80 to -9.67), "rigel" to (5.24 to -8.20))
    private val lines = listOf("meissa" to "betelgeuse", "meissa" to "bellatrix", "betelgeuse" to "bellatrix",
        "betelgeuse" to "alnitak", "bellatrix" to "mintaka", "mintaka" to "alnilam", "alnilam" to "alnitak",
        "alnitak" to "saiph", "mintaka" to "rigel")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    /** Regimieji ryškumai (mag). */
    private val mags = mapOf("rigel" to 0.13, "betelgeuse" to 0.5, "bellatrix" to 1.64, "alnilam" to 1.69, "alnitak" to 1.77,
        "saiph" to 2.06, "mintaka" to 2.23, "meissa" to 3.39)
    override fun onMeasure(w: Int, h: Int) { val d = (64 * resources.displayMetrics.density).toInt(); setMeasuredDimension(d, d) }
    override fun onDraw(c: Canvas) = draw(c, 0f, 0f, width.toFloat(), sel)

    /** Schema kvadrate (x0, y0, dydis); naudoja ir taikymo schema (AimView). */
    fun draw(c: Canvas, x0: Float, y0: Float, w: Float, sel: String) {
        val h = w; val m = w * 0.14f
        c.save(); c.translate(x0, y0)
        p.style = Paint.Style.FILL; p.color = 0xFF0B1020.toInt(); c.drawRoundRect(0f, 0f, w, h, w * 0.12f, w * 0.12f, p)
        val ra0 = 5.1; val ra1 = 6.05; val d0 = -11.0; val d1 = 11.0
        fun xy(k: String): Pair<Float, Float> { val (ra, de) = st.getValue(k)
            return (m + ((ra1 - ra) / (ra1 - ra0) * (w - 2 * m)).toFloat()) to (m + ((d1 - de) / (d1 - d0) * (h - 2 * m)).toFloat()) }
        p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.015f; p.color = 0x6694A3B8
        for ((a, b) in lines) { val (x0, y0) = xy(a); val (x1, y1) = xy(b); c.drawLine(x0, y0, x1, y1, p) }
        p.style = Paint.Style.FILL
        for (k in st.keys) { val (x, y) = xy(k)
            val mag = mags[k] ?: 2.0
            p.color = when (k) { "betelgeuse" -> 0xFFF97316.toInt(); "rigel" -> 0xFF93C5FD.toInt(); else -> 0xFFE5E7EB.toInt() }
            if (k == "meissa") p.alpha = 0x70                       // galva – silpna (3,4), mieste dažnai nematoma
            // dydis pagal ryškumą: kuo ryškesnė (mažesnis dydis), tuo didesnis taškas
            val r = (w * (0.05f - 0.009f * mag.toFloat())).coerceAtLeast(w * 0.014f)
            c.drawCircle(x, y, if (k == sel) maxOf(r, w * 0.05f) else r, p); p.alpha = 0xFF }
        st[sel]?.let { val (x, y) = xy(sel)
            p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.03f; p.color = 0xFFFACC15.toInt(); c.drawCircle(x, y, w * 0.11f, p) }
        c.restore()
    }
}
