package lt.example.gnss

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Tamsi kortelė virš žemėlapio (kaip krano langelis): stumdoma už antraštės, galima nustumti iš dalies už ekrano krašto
 * (lieka ~56 dp užgriebti); lietimai už kortelės – žemėlapiui. Vieta įsimenama pagal [key].
 */
@SuppressLint("ViewConstructor")
class DraggableCard(context: Context, title: String, private val key: String, widthDp: Int = 340, private val onClose: () -> Unit = {}) : FrameLayout(context) {
    private val dp = resources.displayMetrics.density
    private val prefs = context.getSharedPreferences("cards", Context.MODE_PRIVATE)
    val accent = 0xFFFFD600.toInt()
    val textCol = 0xFFDDE3EA.toInt()
    val dimCol = 0xFF8A93A0.toInt()
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding((14 * dp).toInt(), (6 * dp).toInt(), (14 * dp).toInt(), (12 * dp).toInt())
        background = GradientDrawable().apply { cornerRadius = 16 * dp; setColor(0xF01C2230.toInt()); setStroke((1 * dp).toInt(), 0x66FFD600) }
        elevation = 12 * dp
    }
    /** Turinys (slenkamas). */
    val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        val head = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(context).apply { text = "⠿  $title"; textSize = 16f; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER_VERTICAL },
            LinearLayout.LayoutParams(0, (40 * dp).toInt(), 1f))
        head.addView(TextView(context).apply { text = "✕"; textSize = 18f; setTextColor(textCol); gravity = Gravity.CENTER; setOnClickListener { close() } },
            LinearLayout.LayoutParams((40 * dp).toInt(), (40 * dp).toInt()))
        card.addView(head)
        val sv = object : ScrollView(context) {
            override fun onMeasure(w: Int, h: Int) {
                val maxH = (resources.displayMetrics.heightPixels * 0.7).toInt()
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
            }
        }
        sv.addView(body)
        card.addView(sv)
        addView(card, LayoutParams((widthDp * dp).toInt(), LayoutParams.WRAP_CONTENT))
        var dx = 0f; var dy = 0f
        head.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = card.x - ev.rawX; dy = card.y - ev.rawY; true }
                MotionEvent.ACTION_MOVE -> { place(ev.rawX + dx, ev.rawY + dy); true }
                MotionEvent.ACTION_UP -> { prefs.edit().putFloat("${key}_x", card.x).putFloat("${key}_y", card.y).apply(); true }
                else -> false
            }
        }
        // atidarant – visa kortelė ekrane (įsiminta vieta galėjo būti už krašto ar kito lango pločio, pvz. padalytame ekrane)
        post { card.x = prefs.getFloat("${key}_x", (width - card.width) / 2f).coerceIn(0f, maxOf(0f, (width - card.width).toFloat()))
            card.y = prefs.getFloat("${key}_y", 60 * dp).coerceIn(0f, maxOf(0f, (height - card.height).toFloat())) }
    }

    /** Leidžiama už krašto, bet lieka ≥ 56 dp (antraštė – užgriebti). */
    private fun place(x: Float, y: Float) {
        val keep = 56 * dp
        card.x = x.coerceIn(-card.width + keep, width - keep)
        card.y = y.coerceIn(0f, height - keep)
    }

    // ---- stiliaus pagalbininkai ----
    fun section(t: String) = body.addView(TextView(context).apply {
        text = t.uppercase(); textSize = 11f; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.06f
        setPadding(0, (12 * dp).toInt(), 0, (4 * dp).toInt())
    })
    fun check(t: String, on: Boolean, f: (Boolean) -> Unit) = body.addView(CheckBox(context).apply {
        text = t; textSize = 14f; setTextColor(textCol); isChecked = on; buttonTintList = ColorStateList.valueOf(accent)
        minHeight = (40 * dp).toInt(); setOnCheckedChangeListener { _, v -> f(v) }
    })
    fun radio(t: String, idv: Int, on: Boolean) = RadioButton(context).apply {
        text = t; textSize = 14f; setTextColor(textCol); id = idv; isChecked = on; buttonTintList = ColorStateList.valueOf(accent); minHeight = (40 * dp).toInt()
    }
    fun label(t: String) = TextView(context).apply { text = t; textSize = 13f; setTextColor(textCol); setPadding(0, (8 * dp).toInt(), 0, 0) }.also { body.addView(it) }
    fun slider(max: Int, value: Int, f: (Int) -> Unit) = body.addView(SeekBar(context).apply {
        this.max = max; progress = value
        progressTintList = ColorStateList.valueOf(accent); thumbTintList = ColorStateList.valueOf(accent)
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) { if (u) f(p) }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (36 * dp).toInt()))

    // lietimai už kortelės – žemėlapiui
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = false
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean = false
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val inside = ev.x >= card.x && ev.x <= card.x + card.width && ev.y >= card.y && ev.y <= card.y + card.height
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && !inside) return false
        return super.dispatchTouchEvent(ev)
    }

    fun close() { (parent as? ViewGroup)?.removeView(this); onClose() }
    @Suppress("unused") private fun unused(v: View) = v
}
