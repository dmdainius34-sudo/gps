package lt.example.craneplan

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * „Kranų planas“: atidaroma PDF ar nuotrauka (statybos planas), nustatomas mastelis ir ant jos statomi bokštiniai kranai
 * (vaizdas iš viršaus: siekio apskritimas, uodegos apskritimas, strėlės kryptis). Eksportas – PNG arba PDF.
 */
class MainActivity : Activity() {
    private lateinit var view: PlanView
    private lateinit var hint: TextView
    private lateinit var topBar: HorizontalScrollView
    private lateinit var panel: LinearLayout
    private lateinit var modelRow: LinearLayout
    private lateinit var jibLab: TextView
    private lateinit var tailLab: TextView
    private lateinit var azLab: TextView
    private lateinit var jibSeek: SeekBar
    private lateinit var tailSeek: SeekBar
    private lateinit var azSeek: SeekBar
    private val main = Handler(Looper.getMainLooper())
    private var planName = ""
    private var pdfMmPx = Double.NaN
    private var exportPdf = false
    private val dp get() = resources.displayMetrics.density

    private val saveRun = Runnable {
        Store.save(this, planName, view.mpp, pdfMmPx, view.cranes, view.nextId)
    }

    private fun scheduleSave() {
        main.removeCallbacks(saveRun)
        main.postDelayed(saveRun, 500)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        view = PlanView(this)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)
        root.addView(view, FrameLayout.LayoutParams(-1, -1))

        // viršutinė juosta
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setBackgroundColor(0xCC000000.toInt())
        bar.addView(btn("Atidaryti") { openDoc() })
        bar.addView(btn("Mastelis") { scaleMenu() })
        bar.addView(btn("+ Kranas") { addMenu() })
        bar.addView(btn("Priderinti") { view.fit(); view.invalidate() })
        bar.addView(btn("Eksportuoti") { exportMenu() })
        topBar = HorizontalScrollView(this)
        topBar.addView(bar)
        root.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        hint = TextView(this)
        hint.setTextColor(Color.WHITE)
        hint.textSize = 14f
        hint.setBackgroundColor(0xAA000000.toInt())
        hint.setPadding((10 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
        hint.visibility = View.GONE
        val hp = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        hp.topMargin = (64 * dp).toInt()
        root.addView(hint, hp)

        // apatinis skydelis (pasirinktam kranui)
        panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setBackgroundColor(0xE6000000.toInt())
        panel.setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
        modelRow = LinearLayout(this)
        modelRow.orientation = LinearLayout.HORIZONTAL
        for ((i, m) in Models.all.withIndex()) modelRow.addView(btn(m.name) { selModel(i) })
        val ms = HorizontalScrollView(this)
        ms.addView(modelRow)
        panel.addView(ms)
        jibLab = label(); tailLab = label(); azLab = label()
        jibSeek = SeekBar(this); tailSeek = SeekBar(this); azSeek = SeekBar(this)
        azSeek.max = 359
        panel.addView(jibLab); panel.addView(jibSeek)
        panel.addView(tailLab); panel.addView(tailSeek)
        panel.addView(azLab); panel.addView(azSeek)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(btn("Kabina ⇄") { view.sel?.let { it.cabR = !it.cabR; view.changed(it) } })
        row.addView(btn("Kopija") { view.duplicateSel() })
        row.addView(btn("Ištrinti") { view.deleteSel() })
        panel.addView(row)
        panel.visibility = View.GONE
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)

        @Suppress("DEPRECATION")
        root.setOnApplyWindowInsetsListener { _, ins ->
            topBar.setPadding(ins.systemWindowInsetLeft, ins.systemWindowInsetTop, ins.systemWindowInsetRight, 0)
            panel.setPadding(ins.systemWindowInsetLeft + (12 * dp).toInt(), (8 * dp).toInt(),
                ins.systemWindowInsetRight + (12 * dp).toInt(), ins.systemWindowInsetBottom + (8 * dp).toInt())
            ins
        }
        root.requestApplyInsets()

        seekListener(jibSeek) { p ->
            view.sel?.let { k -> val m = Models.all[k.model]; k.jib = m.minJib + p / 2.0; view.changed(k) }
        }
        seekListener(tailSeek) { p ->
            view.sel?.let { k -> val m = Models.all[k.model]; k.tail = m.minTail + p / 2.0; view.changed(k) }
        }
        seekListener(azSeek) { p -> view.sel?.let { k -> k.az = p.toDouble(); view.changed(k) } }

        view.onChange = { scheduleSave(); refreshHint() }
        view.onSelect = { k -> updatePanel(k) }
        view.onScaleTaps = { d -> askDistance(d) }

        Store.load(this)?.let { s ->
            planName = s.name; pdfMmPx = s.pdfMmPx
            view.mpp = s.mpp
            view.cranes.addAll(s.cranes)
            view.nextId = max(s.nextId, (s.cranes.maxOfOrNull { it.id } ?: 0) + 1)
            view.setPlan(s.bmp)
        }
        refreshHint()
        intent?.data?.let { loadUri(it) }
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        i.data?.let { loadUri(it) }
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(saveRun)
        if (view.bmp != null) Store.save(this, planName, view.mpp, pdfMmPx, view.cranes, view.nextId)
    }

    // ---- UI pagalbinės ----
    private fun btn(t: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.setOnClickListener { f() }
        return b
    }

    private fun label(): TextView {
        val t = TextView(this)
        t.setTextColor(Color.WHITE)
        t.textSize = 13f
        return t
    }

    private fun seekListener(s: SeekBar, f: (Int) -> Unit) {
        s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) f(p) }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun fmt(v: Double): String = if (v == Math.rint(v)) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun refreshHint() {
        val t = when {
            view.bmp == null -> ""
            view.mode == Mode.ADD -> "Bakstelėkite plane, kur statyti kraną"
            view.mode == Mode.SCALE -> "Bakstelėkite du plano taškus, tarp kurių žinomas atstumas"
            view.mpp.isNaN() -> "Mastelis nenustatytas – spauskite „Mastelis“"
            else -> ""
        }
        hint.text = t
        hint.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun updatePanel(k: Crane?) {
        if (k == null) { panel.visibility = View.GONE; return }
        panel.visibility = View.VISIBLE
        val m = Models.all[k.model]
        for (i in 0 until modelRow.childCount) modelRow.getChildAt(i).alpha = if (i == k.model) 1f else 0.5f
        jibSeek.max = ((m.maxJib - m.minJib) * 2).roundToInt()
        jibSeek.progress = ((k.jib - m.minJib) * 2).roundToInt().coerceIn(0, jibSeek.max)
        tailSeek.max = ((m.maxTail - m.minTail) * 2).roundToInt()
        tailSeek.progress = ((k.tail - m.minTail) * 2).roundToInt().coerceIn(0, tailSeek.max)
        azSeek.progress = k.az.roundToInt().coerceIn(0, 359)
        jibLab.text = "Strėlė (siekis): ${fmt(k.jib)} m"
        tailLab.text = "Uodega: ${fmt(k.tail)} m"
        azLab.text = "Strėlės kryptis: ${k.az.roundToInt()}° (0° – plano viršus, pagal laikrodžio rodyklę)"
    }

    private fun selModel(i: Int) {
        val k = view.sel ?: return
        view.setModel(k, i)
    }

    // ---- atidarymas ----
    private fun openDoc() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/pdf", "image/*"))
        startActivityForResult(i, 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri = data?.data ?: return
        when (req) {
            1 -> loadUri(uri)
            2 -> writeExport(uri)
        }
    }

    private fun loadUri(uri: Uri) {
        val type = contentResolver.getType(uri) ?: ""
        val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "planas"
        if (type == "application/pdf" || name.lowercase().endsWith(".pdf")) {
            thread {
                try {
                    val pages = contentResolver.openFileDescriptor(uri, "r")!!.use { pfd -> PdfRenderer(pfd).use { it.pageCount } }
                    runOnUiThread {
                        if (pages <= 1) loadPdf(uri, 0, name)
                        else AlertDialog.Builder(this).setTitle("Puslapis")
                            .setItems(Array(pages) { "${it + 1} puslapis" }) { _, w -> loadPdf(uri, w, name) }.show()
                    }
                } catch (e: Exception) {
                    runOnUiThread { toast("PDF neatsidarė: ${e.message}") }
                }
            }
        } else {
            thread {
                try {
                    val bmp = decodeImage(uri)
                    runOnUiThread { applyPlan(bmp, name, Double.NaN) }
                } catch (e: Exception) {
                    runOnUiThread { toast("Nuotrauka neatsidarė: ${e.message}") }
                }
            }
        }
    }

    private fun loadPdf(uri: Uri, page: Int, name: String) {
        toast("Atidaroma…")
        thread {
            try {
                var mm = 0.0
                var bmp: Bitmap? = null
                contentResolver.openFileDescriptor(uri, "r")!!.use { pfd ->
                    PdfRenderer(pfd).use { r ->
                        r.openPage(page).use { pg ->
                            val f = min(4096f / max(pg.width, pg.height), 8f)
                            val b = Bitmap.createBitmap((pg.width * f).toInt(), (pg.height * f).toInt(), Bitmap.Config.ARGB_8888)
                            b.eraseColor(Color.WHITE)
                            pg.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            mm = 25.4 / 72.0 / f
                            bmp = b
                        }
                    }
                }
                val out = bmp!!
                runOnUiThread {
                    applyPlan(out, name, mm)
                    askPdfScale()
                }
            } catch (e: Exception) {
                runOnUiThread { toast("PDF neatsidarė: ${e.message}") }
            }
        }
    }

    private fun decodeImage(uri: Uri): Bitmap {
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o) }
        var ss = 1
        while (max(o.outWidth, o.outHeight) / ss > 4096) ss *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = ss
        val bmp = contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o2) } ?: throw Exception("nepavyko")
        var rot = 0
        try {
            contentResolver.openInputStream(uri)!!.use {
                val ex = android.media.ExifInterface(it)
                rot = when (ex.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                    6 -> 90
                    3 -> 180
                    8 -> 270
                    else -> 0
                }
            }
        } catch (_: Exception) {
        }
        if (rot == 0) return bmp
        val m = Matrix()
        m.postRotate(rot.toFloat())
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    /** mm – PDF: popieriaus milimetrai viename taške (NaN – nuotrauka). */
    private fun applyPlan(bmp: Bitmap, name: String, mm: Double) {
        planName = name
        pdfMmPx = mm
        view.cranes.clear()
        view.mpp = Double.NaN
        view.setPlan(bmp)
        updatePanel(null)
        refreshHint()
        thread {
            Store.saveImage(this, bmp)
            runOnUiThread { Store.save(this, planName, view.mpp, pdfMmPx, view.cranes, view.nextId) }
        }
    }

    // ---- mastelis ----
    private fun scaleMenu() {
        if (view.bmp == null) { toast("Pirmiausia atidarykite planą"); return }
        if (pdfMmPx.isNaN()) { startTwoPoints(); return }
        AlertDialog.Builder(this).setTitle("Mastelis")
            .setItems(arrayOf("Pagal PDF mastelį (1:N)", "Pagal du plano taškus")) { _, w ->
                if (w == 0) askPdfScale() else startTwoPoints()
            }.show()
    }

    private fun askPdfScale() {
        val e = EditText(this)
        e.inputType = InputType.TYPE_CLASS_NUMBER
        e.setText(getPreferences(MODE_PRIVATE).getInt("scale_n", 500).toString())
        AlertDialog.Builder(this).setTitle("Brėžinio mastelis 1 : N")
            .setView(e)
            .setPositiveButton("Gerai") { _, _ ->
                val n = e.text.toString().toDoubleOrNull()
                if (n != null && n > 0 && !pdfMmPx.isNaN()) {
                    getPreferences(MODE_PRIVATE).edit().putInt("scale_n", n.toInt()).apply()
                    view.mpp = pdfMmPx * n / 1000.0
                    view.invalidate(); scheduleSave(); refreshHint()
                }
            }
            .setNegativeButton("Vėliau", null).show()
    }

    private fun startTwoPoints() {
        view.mode = Mode.SCALE
        refreshHint()
    }

    private fun askDistance(px: Double) {
        val e = EditText(this)
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        AlertDialog.Builder(this).setTitle("Tikras atstumas tarp taškų, m")
            .setView(e)
            .setPositiveButton("Gerai") { _, _ ->
                val m = e.text.toString().replace(',', '.').toDoubleOrNull()
                if (m != null && m > 0 && px > 0) {
                    view.mpp = m / px
                    scheduleSave()
                }
                view.mode = Mode.NAV
                refreshHint()
            }
            .setNegativeButton("Atšaukti") { _, _ -> view.mode = Mode.NAV; refreshHint() }
            .setOnCancelListener { view.mode = Mode.NAV; refreshHint() }
            .show()
    }

    // ---- kranai ----
    private fun addMenu() {
        if (view.bmp == null) { toast("Pirmiausia atidarykite planą"); return }
        AlertDialog.Builder(this).setTitle("Kranas")
            .setItems(Array(Models.all.size) { Models.all[it].name }) { _, w ->
                view.addModel = w
                view.mode = Mode.ADD
                refreshHint()
            }.show()
    }

    // ---- eksportas ----
    private fun exportMenu() {
        if (view.bmp == null) { toast("Pirmiausia atidarykite planą"); return }
        AlertDialog.Builder(this).setTitle("Eksportuoti")
            .setItems(arrayOf("PNG paveikslas", "PDF")) { _, w ->
                exportPdf = w == 1
                val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
                i.addCategory(Intent.CATEGORY_OPENABLE)
                i.type = if (exportPdf) "application/pdf" else "image/png"
                i.putExtra(Intent.EXTRA_TITLE, if (exportPdf) "kranu_planas.pdf" else "kranu_planas.png")
                startActivityForResult(i, 2)
            }.show()
    }

    private fun writeExport(uri: Uri) {
        val bmp = view.render() ?: return
        val pdf = exportPdf
        thread {
            try {
                contentResolver.openOutputStream(uri)!!.use { os ->
                    if (!pdf) bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                    else {
                        val sc = 1190f / max(bmp.width, bmp.height)
                        val pw = (bmp.width * sc).toInt()
                        val ph = (bmp.height * sc).toInt()
                        val doc = PdfDocument()
                        val pg = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, 1).create())
                        pg.canvas.drawBitmap(bmp, null, Rect(0, 0, pw, ph), null)
                        doc.finishPage(pg)
                        doc.writeTo(os)
                        doc.close()
                    }
                }
                runOnUiThread { toast("Išsaugota") }
            } catch (e: Exception) {
                runOnUiThread { toast("Nepavyko: ${e.message}") }
            }
        }
    }
}
