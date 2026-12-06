package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Statinė schema: kaip laikyti planšetę – ekranas į save, nugarėlė į orientyrą. Nerodo judančio taikinio. */
class AimView(ctx: Context) : View(ctx) {
    var ok = false
    var label = ""
    /** Orientyras: "sun", "moon", "polaris", "orion" (žvaigždė) ir kt. – paveikslėlis pagal jį. */
    var target = "sun"
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orion by lazy { OrionMini(context, "") }

    override fun onMeasure(w: Int, h: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, (s * 0.6).toInt()) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.style = Paint.Style.FILL; p.color = 0xFF0B1020.toInt(); c.drawRoundRect(0f, 0f, w, h, 24f, 24f, p)
        val tw = w * 0.34f; val th = tw * 0.62f
        val tx = w * 0.3f; val ty = h * 0.55f
        p.color = 0xFF334155.toInt(); c.drawRoundRect(tx - tw / 2, ty - th / 2, tx + tw / 2, ty + th / 2, 18f, 18f, p)
        p.color = 0xFF1E293B.toInt(); c.drawRoundRect(tx - tw * 0.42f, ty - th * 0.42f, tx + tw * 0.42f, ty + th * 0.42f, 10f, 10f, p)
        p.color = 0xFF94A3B8.toInt(); p.textSize = h * 0.07f; p.textAlign = Paint.Align.CENTER
        c.drawText("ekranas į save", tx, ty + p.textSize / 3, p)
        val sx = w * 0.8f; val sy = h * 0.22f; val sr = h * 0.12f
        when (target) {
            "sun" -> { p.color = 0xFFFACC15.toInt(); c.drawCircle(sx, sy, sr, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 4f
                for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); c.drawLine(sx + (sr * 1.25f * Math.cos(a)).toFloat(), sy + (sr * 1.25f * Math.sin(a)).toFloat(),
                    sx + (sr * 1.6f * Math.cos(a)).toFloat(), sy + (sr * 1.6f * Math.sin(a)).toFloat(), p) }
                p.style = Paint.Style.FILL }
            "moon" -> { p.color = 0xFFE5E7EB.toInt(); c.drawCircle(sx, sy, sr, p)
                p.color = 0xFF0B1020.toInt(); c.drawCircle(sx + sr * 0.45f, sy - sr * 0.15f, sr * 0.9f, p) }   // pjautuvas
            "betelgeuse", "rigel", "bellatrix", "alnilam" -> {         // Oriono žvaigždė – schema su paryškinta, kad nepamirštumėte, į kurią
                val sz = sr * 4.2f
                orion.draw(c, sx - sz / 2, (sy - sz / 2).coerceAtLeast(4f), sz, target) }
            else -> {                                                   // žvaigždė (Šiaurinė)
                val path = android.graphics.Path()
                for (k in 0 until 10) { val r = if (k % 2 == 0) sr * 1.2f else sr * 0.45f; val a = Math.toRadians(-90.0 + k * 36.0)
                    val x = sx + (r * Math.cos(a)).toFloat(); val y = sy + (r * Math.sin(a)).toFloat(); if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                path.close(); p.color = 0xFFBFDBFE.toInt(); c.drawPath(path, p) }
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 5f
        p.color = if (ok) 0xFF22C55E.toInt() else 0xFFEF4444.toInt()
        c.drawLine(tx + tw * 0.25f, ty - th * 0.25f, sx - sr * 1.4f, sy + sr * 1.4f, p)
        p.style = Paint.Style.FILL; p.color = 0xCCFFFFFF.toInt(); p.textSize = h * 0.08f; p.textAlign = Paint.Align.CENTER
        c.drawText("nugarėlė → orientyras", w / 2, h * 0.92f, p)
        p.textSize = h * 0.07f
        c.drawText(label, w / 2, h * 0.92f - p.textSize * 1.4f, p)
    }
}
