package lt.example.projektai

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
import java.util.Locale

/**
 * Krano valdymo pultas pagrindiniame lange (bakstelėjus krano bokštą): kairysis kryžiukas – karutis ▲▼ ir posūkis ◀▶,
 * dešinysis – krovinys ▲▼ ir važiavimas bėgiais ◀▶ (laikant pirštą – juda), ▶ 360°, ✕. Mažas – telpa telefone; matmenų
 * kortelė (ilgai palaikius) lieka atskirai.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class CraneControlBar(context: Context, private val c: Crane3D.C, private val head: () -> Double, private val onClose: () -> Unit) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density
    private val accent = 0xFFFFD600.toInt()
    private val info = TextView(context).apply { setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 12f); setTextColor(0xFFB8C0CC.toInt()); gravity = Gravity.CENTER; maxLines = 3; setSingleLine(false) }
    private fun infoText() { info.text = "Karutis %.0f m\nKrovinys %.1f m".format(Locale.US, Crane3D.trolleyY(c), Crane3D.loadAgl(c)) +
        (if (c.rail) "\nbėgiais %+.1f m".format(Locale.US, c.railPos) else "") }

    init {
        orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setPadding((8 * dp).toInt(), (6 * dp).toInt(), (8 * dp).toInt(), (6 * dp).toInt())
        background = GradientDrawable().apply { cornerRadius = 16 * dp; setColor(0xE01C2230.toInt()); setStroke((1 * dp).toInt(), 0x66FFD600) }
        elevation = 14 * dp
        addView(dpad("Karutis / posūkis") { dx, dy, dt ->
            if (dy != 0) Crane3D.moveTrolley(c, dy * 4.0 * dt)
            if (dx != 0) Crane3D.slew(c, dx * Crane3D.SPIN_DPS * dt, head())
        })
        val mid = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding((8 * dp).toInt(), 0, (8 * dp).toInt(), 0) }
        mid.addView(TextView(context).apply { text = "Kranas ${c.id}\n${Crane3D.md(c).name}"; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 12f); setTextColor(accent); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER })
        infoText(); mid.addView(info)
        val play = btn(if (Crane3D.spinning(c)) "⏸" else "▶ 360°")
        play.setOnClickListener { Crane3D.toggleSpin(c, head()); play.text = if (Crane3D.spinning(c)) "⏸" else "▶ 360°"; Crane3D.save(context) }
        mid.addView(play, LayoutParams(LayoutParams.WRAP_CONTENT, (32 * dp).toInt()).apply { topMargin = (4 * dp).toInt() })
        val x = btn("✕"); x.setOnClickListener { close() }
        mid.addView(x, LayoutParams((40 * dp).toInt(), (32 * dp).toInt()).apply { topMargin = (4 * dp).toInt() })
        addView(mid)
        addView(dpad("Krovinys / bėgiai") { dx, dy, dt ->
            if (dy != 0) Crane3D.moveHook(c, dy * Crane3D.HOOK_MPS * dt)
            if (dx != 0) Crane3D.moveRail(c, dx * 1.5 * dt)
        })
        isClickable = true   // lietimai pulte nepereina į žemėlapį
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 13f); gravity = Gravity.CENTER; setTextColor(0xFF1C2230.toInt()); typeface = Typeface.DEFAULT_BOLD
        setPadding((10 * dp).toInt(), 0, (10 * dp).toInt(), 0)
        background = GradientDrawable().apply { cornerRadius = 14 * dp; setColor(accent) }
    }

    private fun dpad(title: String, f: (Int, Int, Double) -> Unit): LinearLayout {
        val g = LinearLayout(context).apply { orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        // mygtuko dydis pagal ekrano plotį (telefone siauras): 2 kryžiukai × 3 + vidurys ~120 dp turi tilpti
        val wDp = resources.displayMetrics.widthPixels / dp
        val sz = (minOf(40f, maxOf(28f, (wDp - 24f - 125f) / 6.4f)) * dp).toInt()
        fun key(t: String, dx: Int, dy: Int) = TextView(context).apply {
            text = t; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16f); gravity = Gravity.CENTER; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply { cornerRadius = 10 * dp; setColor(0x26FFFFFF) }
            var last = 0L
            val rep = object : Runnable { override fun run() {
                val now = System.currentTimeMillis(); val dt = ((now - last) / 1000.0).coerceIn(0.0, 0.2); last = now
                f(dx, dy, dt); infoText(); this@CraneControlBar.postDelayed(this, 40L) } }
            setOnTouchListener { v, ev -> when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { v.alpha = 0.6f; last = System.currentTimeMillis(); f(dx, dy, 0.05); infoText(); this@CraneControlBar.postDelayed(rep, 40L); true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.alpha = 1f; this@CraneControlBar.removeCallbacks(rep); Crane3D.save(context); true }
                else -> true } }
        }
        fun rowOf(vararg v: View) = LinearLayout(context).apply { orientation = HORIZONTAL
            for (x in v) addView(x, LayoutParams(sz, sz).apply { setMargins((1 * dp).toInt(), (1 * dp).toInt(), (1 * dp).toInt(), (1 * dp).toInt()) }) }
        fun blank() = View(context)
        g.addView(TextView(context).apply { text = title; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 10f); setTextColor(0xFFDDE3EA.toInt()) })
        g.addView(rowOf(blank(), key("▲", 0, 1), blank()))
        g.addView(rowOf(key("◀", -1, 0), blank(), key("▶", 1, 0)))
        g.addView(rowOf(blank(), key("▼", 0, -1), blank()))
        return g
    }

    fun close() { (parent as? ViewGroup)?.removeView(this); onClose() }
}
