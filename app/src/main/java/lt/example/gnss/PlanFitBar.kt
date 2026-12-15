package lt.example.gnss

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Plano (projekto) derinimas ant žemėlapio – paprastas būdas vietoj dviejų kranų koordinačių: planas matomas ant palydovinio vaizdo,
 * rodyklės jį stumia (laikant – greitėja), ⟲ ⟳ sukioja apie ekrano centrą (kryželį). Sulyginamas bokštas su tikru – gatava.
 * Kranai plane lieka savo vietose, todėl juda ir sukasi kartu su planu.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class PlanFitBar(context: Context, private val move: (Int, Int, Double) -> Unit, private val rotate: (Int, Double) -> Unit,
                 private val commit: () -> Unit, private val onClose: () -> Unit) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density
    private val accent = 0xFF4FC3F7.toInt()

    init {
        orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding((8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt())
        background = GradientDrawable().apply { cornerRadius = 16 * dp; setColor(0xE01C2230.toInt()); setStroke((1 * dp).toInt(), 0x664FC3F7) }
        elevation = 14 * dp
        // kairėje – plano stūmimas
        val pad = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        pad.addView(TextView(context).apply { text = "Stumti planą"; textSize = 10f; setTextColor(0xFFDDE3EA.toInt()) })
        fun row(vararg v: View) = LinearLayout(context).apply { orientation = HORIZONTAL
            for (x in v) addView(x, LayoutParams(sz(), sz()).apply { setMargins(m(), m(), m(), m()) }) }
        pad.addView(row(View(context), key("▲") { t, first -> move(0, 1, step(t, first, 0.05, 0.3, 1.7, 4.0)) }, View(context)))
        pad.addView(row(key("◀") { t, first -> move(-1, 0, step(t, first, 0.05, 0.3, 1.7, 4.0)) }, View(context), key("▶") { t, first -> move(1, 0, step(t, first, 0.05, 0.3, 1.7, 4.0)) }))
        pad.addView(row(View(context), key("▼") { t, first -> move(0, -1, step(t, first, 0.05, 0.3, 1.7, 4.0)) }, View(context)))
        addView(pad)
        val mid = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding((10 * dp).toInt(), 0, (10 * dp).toInt(), 0); minimumWidth = (150 * dp).toInt() }
        mid.addView(TextView(context).apply { text = "Plano derinimas"; textSize = 12f; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER })
        mid.addView(TextView(context).apply { text = "Sulygink bokštą su tikru\n(sukimo centras – ekrano kryželis)"; textSize = 10f; setTextColor(0xFFB8C0CC.toInt()); gravity = Gravity.CENTER })
        val x = TextView(context).apply { text = "Gatava ✓"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(0xFF1C2230.toInt()); typeface = Typeface.DEFAULT_BOLD
            setPadding((12 * dp).toInt(), 0, (12 * dp).toInt(), 0); background = GradientDrawable().apply { cornerRadius = 14 * dp; setColor(accent) }
            setOnClickListener { commit(); close() } }
        mid.addView(x, LayoutParams(LayoutParams.WRAP_CONTENT, (32 * dp).toInt()).apply { topMargin = (6 * dp).toInt() })
        addView(mid)
        // dešinėje – sukimas
        val rt = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        rt.addView(TextView(context).apply { text = "Sukti"; textSize = 10f; setTextColor(0xFFDDE3EA.toInt()) })
        val rr = LinearLayout(context).apply { orientation = HORIZONTAL }
        rr.addView(key("⟲") { t, first -> rotate(-1, step(t, first, 0.1, 0.3, 1.0, 4.0)) }, LayoutParams(sz(), sz()).apply { setMargins(m(), m(), m(), m()) })
        rr.addView(key("⟳") { t, first -> rotate(1, step(t, first, 0.1, 0.3, 1.0, 4.0)) }, LayoutParams(sz(), sz()).apply { setMargins(m(), m(), m(), m()) })
        rt.addView(rr)
        rt.addView(TextView(context).apply { text = "laikant – greitėja"; textSize = 9f; setTextColor(0xFF8A94A3.toInt()) })
        addView(rt)
        isClickable = true   // lietimai pulte nepereina į žemėlapį
    }

    private fun sz() = (40 * dp).toInt()
    private fun m() = (1 * dp).toInt()
    /** Žingsnis: bakstelėjus – tiksliai `tap`; laikant – greitis (v0 + a·t) (m/s arba °/s), ne daugiau vmax. */
    private fun step(t: Double, first: Boolean, tap: Double, v0: Double, a: Double, vmax: Double): Double =
        if (first) tap else minOf(v0 + a * t, vmax) * 0.04

    private fun key(t: String, f: (Double, Boolean) -> Unit) = TextView(context).apply {
        text = t; textSize = 18f; gravity = Gravity.CENTER; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply { cornerRadius = 10 * dp; setColor(0x26FFFFFF) }
        var t0 = 0L
        val rep = object : Runnable { override fun run() { f((System.currentTimeMillis() - t0) / 1000.0, false); this@PlanFitBar.postDelayed(this, 40L) } }
        setOnTouchListener { v, ev -> when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> { v.alpha = 0.6f; t0 = System.currentTimeMillis(); f(0.0, true); this@PlanFitBar.postDelayed(rep, 350L); true }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.alpha = 1f; this@PlanFitBar.removeCallbacks(rep); commit(); true }
            else -> true } }
    }

    fun close() { (parent as? ViewGroup)?.removeView(this); onClose() }
}
