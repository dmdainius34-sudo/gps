package lt.example.gnss

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import java.util.Locale

/**
 * Krano matmenų langelis (ilgai palaikius bokštą): mažas, stumdomas už antraštės, su permatomumo šliaužikliu –
 * kad būtų matyti po juo esantys brėžinio duomenys, kuriuos reikia nurašyti. Pakeitimai pritaikomi iš karto (modelis matyti gyvai).
 * Vieta ekrane ir permatomumas išsaugomi.
 */
@SuppressLint("ViewConstructor")
class CraneEditPanel(
    context: Context,
    private val c: Crane3D.C,
    head: Double,
    /** „Daugiau…“ veiksmai (pavadinimas, pavojingas, veiksmas) – sudaromi paspaudus, kad atstumai būtų švieži. */
    private val onMore: (Crane3D.C) -> List<Triple<String, Boolean, () -> Unit>>,
    private val onClose: () -> Unit,
    /** Dabartinė planšetės kompaso kryptis (kalibravimui). */
    private val headNow: () -> Double = { head }
) : FrameLayout(context) {
    private val dp = resources.displayMetrics.density
    private val prefs = context.getSharedPreferences("crane3d", Context.MODE_PRIVATE)
    private val accent = 0xFFFFD600.toInt()
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding((12 * dp).toInt(), (6 * dp).toInt(), (12 * dp).toInt(), (10 * dp).toInt())
        background = GradientDrawable().apply { cornerRadius = 16 * dp; setColor(0xF01C2230.toInt()); setStroke((1 * dp).toInt(), 0x66FFD600) }
        elevation = 12 * dp
    }

    private fun lbl(t: String, size: Float = 12f, col: Int = 0xFFB8C0CC.toInt()) = TextView(context).apply { text = t; textSize = size; setTextColor(col) }

    private fun field(v: Double, unit: String): Pair<LinearLayout, EditText> {
        val e = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            setText("%.1f".format(Locale.US, v)); setSelectAllOnFocus(true); textSize = 15f; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.END or Gravity.CENTER_VERTICAL; isSingleLine = true
            setPadding((8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt())
            background = GradientDrawable().apply { cornerRadius = 8 * dp; setColor(0x33FFFFFF) }
        }
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(e, LinearLayout.LayoutParams((76 * dp).toInt(), (34 * dp).toInt()))
        row.addView(lbl(" $unit", 13f, 0xFFDDE3EA.toInt()), LinearLayout.LayoutParams((22 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
        return row to e
    }

    /** Pagrindinis puslapis (laukai) ir „Daugiau…“ puslapis keičiasi toje pačioje kortelėje. */
    private val page = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val morePage = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    private fun showMore() {
        morePage.removeAllViews()
        var armed: TextView? = null
        for ((t, danger, f) in onMore(c)) {
            val col = if (danger) 0xFFFF6B6B.toInt() else 0xFFDDE3EA.toInt()
            morePage.addView(TextView(context).apply {
                text = t; textSize = 14f; setTextColor(col); gravity = Gravity.CENTER_VERTICAL
                setPadding((10 * dp).toInt(), (9 * dp).toInt(), (10 * dp).toInt(), (9 * dp).toInt())
                background = GradientDrawable().apply { cornerRadius = 10 * dp; setColor(0x1FFFFFFF) }
                setOnClickListener {
                    if (danger && armed !== this) { armed = this; text = "Tikrai? Paspauskite dar kartą"; return@setOnClickListener }
                    f()
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = (5 * dp).toInt() })
        }
        morePage.addView(TextView(context).apply {
            text = "‹  Atgal"; textSize = 14f; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD
            setPadding((10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt())
            setOnClickListener { showMain() }
        })
        card.removeView(page); if (morePage.parent == null) card.addView(morePage)
    }
    fun showMain() { card.removeView(morePage); if (page.parent == null) card.addView(page) }

    private val eW: EditText
    private val eH: EditText; private val eJ: EditText; private val eT: EditText; private val eA: EditText
    private val own: CheckBox

    init {
        // antraštė – už jos stumdoma
        val title = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title.addView(TextView(context).apply { text = "⠿  Kranas ${c.id}"; textSize = 15f; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD },
            LinearLayout.LayoutParams(0, (36 * dp).toInt(), 1f).apply { }.also { })
        (title.getChildAt(0) as TextView).gravity = Gravity.CENTER_VERTICAL
        val x = TextView(context).apply { text = "✕"; textSize = 17f; setTextColor(0xFFDDE3EA.toInt()); gravity = Gravity.CENTER
            setOnClickListener { close() } }
        title.addView(x, LinearLayout.LayoutParams((36 * dp).toInt(), (36 * dp).toInt()))
        card.addView(title)
        card.addView(page)

        // laukai: etiketė kairėje, skaičius dešinėje
        val grid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        fun row(label: String, v: Double, unit: String): EditText {
            val (fr, e) = field(v, unit)
            val r = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (3 * dp).toInt(), 0, (3 * dp).toInt()) }
            r.addView(lbl(label, 13f, 0xFFDDE3EA.toInt()), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            r.addView(fr)
            grid.addView(r); return e
        }
        // modelis: bokštinis / bėginis (kiekvienam kranui atskirai)
        val chips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, (4 * dp).toInt()) }
        val chipViews = Crane3D.MODEL_ORDER.map { i -> val M = Crane3D.MODELS[i]; TextView(context).apply {
            text = M.name; textSize = 11f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            setPadding((8 * dp).toInt(), 0, (8 * dp).toInt(), 0); tag = i } }
        fun chipStyle() { for (v in chipViews) { val on = v.tag == c.model
            v.setTextColor(if (on) 0xFF1C2230.toInt() else accent)
            v.background = GradientDrawable().apply { cornerRadius = 14 * dp; if (on) setColor(accent) else setStroke((1 * dp).toInt(), accent) } } }
        chipStyle()
        for ((i, v) in chipViews.withIndex()) chips.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (28 * dp).toInt()).apply { if (i > 0) marginStart = (5 * dp).toInt() })
        chips.gravity = Gravity.CENTER_VERTICAL
        grid.addView(chips)
        eH = row("Krano aukštis Ho", c.h, "m")
        // Ho – nuo pagrindo iki sukimosi pradžios (projekto aukštis); kabina ir strėlė – virš jo
        val hInfo = lbl("", 11f, 0xFF8A93A0.toInt())
        fun hInfoText() { val ho = eH.text.toString().replace(',', '.').toDoubleOrNull() ?: c.h
            hInfo.text = "nuo pagrindo iki sukimosi pradžios · kabinos grindys ≈ %.1f m".format(Locale.US, ho + Crane3D.md(c).cab0) }
        hInfoText(); grid.addView(hInfo)
        eH.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
            override fun afterTextChanged(s: Editable?) { hInfoText() }
        })
        eJ = row("Strėlės siekis (Lstr)", c.jib, "m")
        eT = row("Uodega nuo ašies", c.tail, "m")
        grid.addView(lbl("nuo bokšto centro iki galinių turėklų (už spintų)", 11f, 0xFF8A93A0.toInt()))
        eW = row("Bokšto plotis", Crane3D.towerW(c), "m").apply { setText("%.2f".format(Locale.US, Crane3D.towerW(c))) }
        eA = row("Strėlės kryptis", Crane3D.azOf(c, head), "°")
        page.addView(grid)
        own = CheckBox(context).apply { text = "Sukasi su planšete, kai ji prie šio bokšto (≤ ${Crane3D.NEAR.toInt()} m)"; textSize = 12f; setTextColor(0xFFDDE3EA.toInt())
            buttonTintList = android.content.res.ColorStateList.valueOf(accent); isChecked = c.own }
        page.addView(own)
        page.addView(CheckBox(context).apply { text = "Kabina dešinėje (žiūrint išilgai strėlės)"; textSize = 12f; setTextColor(0xFFDDE3EA.toInt())
            buttonTintList = android.content.res.ColorStateList.valueOf(accent); isChecked = c.cabR
            setOnCheckedChangeListener { _, v -> c.cabR = v; Crane3D.save(context) } })
        val act = c.id == Crane3D.activeId
        page.addView(lbl(if (act) "● Dabar sukasi su planšete (planšetė ${"%.0f".format(Locale.US, Crane3D.activeDist)} m nuo bokšto)"
            else "Dabar nesisuka – planšetė ne prie šio bokšto", 11f, if (act) accent else 0xFF8A93A0.toInt()))
        eA.isEnabled = !act; eA.alpha = if (act) 0.45f else 1f

        // valdymas kryžiukais (laikant pirštą – juda): krovinys ▲▼, karutis ◀▶; ant bėgių – važiavimas ▲▼, sukimas ◀▶
        val info = lbl("", 11f, 0xFFB8C0CC.toInt())
        fun infoText() { info.text = "Krovinys %.1f m · karutis nuo bokšto centro %.0f m".format(Locale.US, Crane3D.loadAgl(c), Crane3D.trolleyY(c)) +
            (if (c.rail) " · bėgiais %+.1f m".format(Locale.US, c.railPos) else "") }
        infoText()
        fun dpad(title: String, sub: String, f: (Int, Int, Double) -> Unit): LinearLayout {
            val g = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            val sz = (34 * dp).toInt()
            fun key(t: String, dx: Int, dy: Int) = TextView(context).apply {
                text = t; textSize = 15f; gravity = Gravity.CENTER; setTextColor(accent); typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply { cornerRadius = 9 * dp; setColor(0x26FFFFFF) }
                var last = 0L
                val rep = object : Runnable { override fun run() {
                    val now = System.currentTimeMillis(); val dt = ((now - last) / 1000.0).coerceIn(0.0, 0.2); last = now
                    f(dx, dy, dt); infoText(); this@CraneEditPanel.postDelayed(this, 40L) } }
                setOnTouchListener { v, ev -> when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { v.alpha = 0.6f; last = System.currentTimeMillis(); f(dx, dy, 0.05); infoText(); this@CraneEditPanel.postDelayed(rep, 40L); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.alpha = 1f; this@CraneEditPanel.removeCallbacks(rep); Crane3D.save(context); true }
                    else -> true } }
            }
            fun rowOf(vararg v: android.view.View) = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL
                for (x in v) addView(x, LinearLayout.LayoutParams(sz, sz).apply { setMargins((1 * dp).toInt(), (1 * dp).toInt(), (1 * dp).toInt(), (1 * dp).toInt()) }) }
            fun blank() = android.view.View(context)
            g.addView(lbl(title, 11f, 0xFFDDE3EA.toInt()))
            g.addView(rowOf(blank(), key("▲", 0, 1), blank()))
            g.addView(rowOf(key("◀", -1, 0), TextView(context).apply { text = sub; textSize = 9f; gravity = Gravity.CENTER; setTextColor(0xFF8A93A0.toInt()) }, key("▶", 1, 0)))
            g.addView(rowOf(blank(), key("▼", 0, -1), blank()))
            return g
        }
        val pads = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_HORIZONTAL }
        // kairysis: ▲ karutis tolyn nuo kabinos, ▼ atgal; ◀ ▶ – posūkis į kairę / dešinę
        pads.addView(dpad("Karutis / posūkis", "") { dx, dy, dt ->
            if (dy != 0) Crane3D.moveTrolley(c, dy * 4.0 * dt)
            if (dx != 0) { Crane3D.slew(c, dx * Crane3D.SPIN_DPS * dt, head)
                // laukas „Strėlės kryptis“ – kartu (kitaip „Gerai“ įrašydavo seną kryptį ir strėlė grįždavo)
                if (c.id != Crane3D.activeId && !Crane3D.spinning(c)) eA.setText("%.1f".format(Locale.US, c.az)) } })
        // dešinysis: ▲ kelti, ▼ nuleisti; ◀ ▶ – važiuoti bėgiais (tik bėginis)
        val rightPad = dpad("Krovinys / važiavimas", "") { dx, dy, dt ->
            if (dy != 0) Crane3D.moveHook(c, dy * Crane3D.HOOK_MPS * dt)
            if (dx != 0) Crane3D.moveRail(c, dx * 1.5 * dt) }
        pads.addView(rightPad, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = (14 * dp).toInt() })
        // kryžiukai – pagrindiniame lange (CraneControlBar, bakstelėjus bokštą); kortelėje – tik matmenys ir nustatymai
        page.addView(info)
        val railAzE = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("%.0f".format(Locale.US, c.railAz)); setSelectAllOnFocus(true); textSize = 13f; setTextColor(Color.WHITE); isSingleLine = true
            gravity = Gravity.END or Gravity.CENTER_VERTICAL; setPadding((6 * dp).toInt(), 0, (6 * dp).toInt(), 0)
            background = GradientDrawable().apply { cornerRadius = 8 * dp; setColor(0x33FFFFFF) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun afterTextChanged(s: Editable?) { s.toString().replace(',', '.').toDoubleOrNull()?.let { c.railAz = ((it % 360) + 360) % 360 } }
            })
        }
        val railRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        railRow.addView(lbl("Bėgių kryptis", 13f, 0xFFDDE3EA.toInt()), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        railRow.addView(railAzE, LinearLayout.LayoutParams((76 * dp).toInt(), (30 * dp).toInt())); railRow.addView(lbl(" °", 13f, 0xFFDDE3EA.toInt()), LinearLayout.LayoutParams((22 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT))
        fun railVis() { railRow.visibility = if (c.rail) VISIBLE else GONE }
        railVis()
        page.addView(railRow)
        for (v in chipViews) v.setOnClickListener {
            Crane3D.setModel(c, v.tag as Int); chipStyle()
            listOf(eH to c.h, eJ to c.jib, eT to c.tail).forEach { (e, x) -> e.setText("%.1f".format(Locale.US, x)) }
            eW.setText("%.2f".format(Locale.US, Crane3D.towerW(c)))
            railVis(); infoText(); Crane3D.save(context)
        }

        // permatomumas
        val aRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        aRow.addView(lbl("◐", 15f, 0xFFDDE3EA.toInt()))
        val seek = SeekBar(context).apply { max = 85; progress = prefs.getInt("edit_alpha", 85)
            progressTintList = android.content.res.ColorStateList.valueOf(accent); thumbTintList = android.content.res.ColorStateList.valueOf(accent) }
        aRow.addView(seek, LinearLayout.LayoutParams(0, (32 * dp).toInt(), 1f))
        page.addView(aRow)
        fun setA(p: Int) { card.alpha = (15 + p) / 100f }
        setA(seek.progress)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) = setA(p)
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { prefs.edit().putInt("edit_alpha", seek.progress).apply() }
        })

        // mygtukai
        val btns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        fun btn(t: String, fill: Boolean, f: () -> Unit) = TextView(context).apply {
            text = t; textSize = 13f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (fill) 0xFF1C2230.toInt() else accent)
            setPadding((11 * dp).toInt(), 0, (11 * dp).toInt(), 0)
            background = GradientDrawable().apply { cornerRadius = 18 * dp; if (fill) setColor(accent) else setStroke((1 * dp).toInt(), accent) }
            setOnClickListener { f() }
        }
        // ▶ 360° – kranas sukasi ratu (kiekvienas atskirai): keli kartu – matyti, kur strėlės susikerta
        val play = btn(if (Crane3D.spinning(c)) "⏸" else "▶ 360°", false) {}
        play.setOnClickListener { Crane3D.toggleSpin(c, head); play.text = if (Crane3D.spinning(c)) "⏸" else "▶ 360°"
            if (!Crane3D.spinning(c)) { eA.setText("%.1f".format(Locale.US, c.az)); Crane3D.save(context) } }
        btns.addView(play, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * dp).toInt()))
        btns.addView(android.view.View(context), LinearLayout.LayoutParams(0, 1, 1f))
        // Kalibruoti strėlę: planšetės kryptis → tikra strėlės kryptis (poslinkis įrašomas; planšetę galima laikyti bet kaip)
        btns.addView(btn("Kalibruoti", false) {
            val h = headNow()
            if (h.isNaN()) { android.widget.Toast.makeText(context, "Nėra planšetės krypties (kompaso)", android.widget.Toast.LENGTH_LONG).show(); return@btn }
            val e = EditText(context).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
                setText("%.0f".format(Locale.US, h)); setSelectAllOnFocus(true) }
            android.app.AlertDialog.Builder(context).setTitle("Kalibruoti strėlę")
                .setMessage("Strėlė dabar rodo į azimutą (°, 0 = N, 90 = R). Pagal numatytą – planšetės kryptis ${"%.0f".format(Locale.US, h)}° (planšetė išilgai strėlės).")
                .setView(e).setPositiveButton("Kalibruoti") { _, _ ->
                    val az = e.text.toString().replace(',', '.').toDoubleOrNull() ?: return@setPositiveButton
                    val hh = headNow().takeUnless { it.isNaN() } ?: h
                    val off = (((az - hh) % 360) + 360) % 360
                    c.off = off; Crane3D.offset = off; Crane3D.calibrated = true
                    c.az = ((az % 360) + 360) % 360; if (c.id == Crane3D.activeId) Crane3D.lastAz = c.az
                    eA.setText("%.1f".format(Locale.US, c.az)); Crane3D.save(context)
                    android.widget.Toast.makeText(context, "Kalibruota: poslinkis %.0f°".format(Locale.US, off), android.widget.Toast.LENGTH_LONG).show() }
                .setNegativeButton("Atšaukti", null).show()
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * dp).toInt()).apply { marginEnd = (8 * dp).toInt() })
        btns.addView(btn("Daugiau…", false) { apply(); showMore() }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * dp).toInt()))
        btns.addView(btn("Gerai", true) { apply(); close() }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (34 * dp).toInt()).apply { marginStart = (8 * dp).toInt() })
        page.addView(btns, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = (4 * dp).toInt() })

        addView(card, LayoutParams((272 * dp).toInt(), LayoutParams.WRAP_CONTENT))

        // gyvas pritaikymas
        val tw = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
            override fun afterTextChanged(s: Editable?) = apply(false)
        }
        listOf(eH, eJ, eT, eW, eA).forEach { it.addTextChangedListener(tw) }
        own.setOnCheckedChangeListener { _, _ -> apply(false) }

        // stumdymas už antraštės
        var dx = 0f; var dy = 0f
        title.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = card.x - ev.rawX; dy = card.y - ev.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    card.x = (ev.rawX + dx).coerceIn(0f, maxOf(0f, width - card.width.toFloat()))
                    card.y = (ev.rawY + dy).coerceIn(0f, maxOf(0f, height - card.height.toFloat())); true
                }
                MotionEvent.ACTION_UP -> { prefs.edit().putFloat("edit_x", card.x).putFloat("edit_y", card.y).apply(); true }
                else -> false
            }
        }
        // pradinė vieta – paskutinė (numatytai viršuje dešinėje)
        post {
            val px = prefs.getFloat("edit_x", width - card.width - 16 * dp); val py = prefs.getFloat("edit_y", 80 * dp)
            card.x = px.coerceIn(0f, maxOf(0f, width - card.width.toFloat())); card.y = py.coerceIn(0f, maxOf(0f, height - card.height.toFloat()))
        }
    }

    private fun num(e: EditText, lo: Double, hi: Double) = e.text.toString().replace(',', '.').toDoubleOrNull()?.takeIf { it in lo..hi }

    private fun apply(save: Boolean = true) {
        num(eH, 2.0, 120.0)?.let { c.h = it }; num(eJ, 5.0, 90.0)?.let { c.jib = it }; num(eT, 3.0, 40.0)?.let { c.tail = it }
        num(eW, 0.8, 6.0)?.let { c.tw = if (kotlin.math.abs(it - Crane3D.md(c).defTw) < 0.005) Double.NaN else it }
        c.own = own.isChecked
        if (c.id != Crane3D.activeId) num(eA, -360.0, 720.0)?.let { c.az = (it % 360 + 360) % 360 }
        if (save) Crane3D.save(context)
    }

    // langelis neužima viso ekrano: lietimai už kortelės ribų pereina žemėlapiui
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = false
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean = false
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val inside = ev.x >= card.x && ev.x <= card.x + card.width && ev.y >= card.y && ev.y <= card.y + card.height
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && !inside) return false
        return super.dispatchTouchEvent(ev)
    }

    fun close() { apply(); (parent as? ViewGroup)?.removeView(this); onClose() }
}
