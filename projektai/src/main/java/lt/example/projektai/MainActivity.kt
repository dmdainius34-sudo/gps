package lt.example.projektai

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

/**
 * „Projektai“: statybos planas (PDF / nuotrauka) + bokštiniai kranai – tas pats, kas Vault NLO „Projektai“, bet kaip atskira programa.
 * Plano peržiūra, ištiesinimas, mastelis, kranų statymas ir suderinimas, 3D vaizdas iš šono, pririšimas prie koordinačių.
 * Projektų ZIP suderinamas su Vault (perkėlimas abiem kryptimis).
 */
class MainActivity : ComponentActivity() {
    private lateinit var homeList: LinearLayout
    private lateinit var homeHead: LinearLayout
    private val dp get() = resources.displayMetrics.density

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        ObjectStore.migrate(this)
        Crane3D.load(this)
        Crane3D.on = true
        PhotoPlan.load(this)
        Crane3D.followMode = true   // kranas sukasi su planšete pagal varnelę (be GNSS vietos)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(0xFF101418.toInt())
        val pad = (16 * dp).toInt()
        root.setPadding(pad, pad, pad, pad)
        val title = TextView(this)
        title.text = "Projektai"
        title.textSize = 26f
        title.setTextColor(Color.WHITE)
        root.addView(title)
        val sub = TextView(this)
        sub.text = "Statybos planas (PDF ar nuotrauka) ir bokštiniai kranai"
        sub.textSize = 13f
        sub.setTextColor(0xFFAAB4BE.toInt())
        root.addView(sub)
        homeHead = LinearLayout(this)
        homeHead.orientation = LinearLayout.HORIZONTAL
        homeHead.setPadding(0, pad / 2, 0, pad / 2)
        homeHead.addView(homeBtn("+ Naujas projektas") { askNewObject() }.apply { textSize = 13f; maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
        homeHead.addView(homeBtn("Import zip") { pickObjectsZip() }.apply { textSize = 13f; maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
        homeHead.addView(homeBtn("Export zip") { shareObjectsZip() }.apply { textSize = 13f; maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(homeHead)
        homeList = LinearLayout(this)
        homeList.orientation = LinearLayout.VERTICAL
        val sv = ScrollView(this)
        sv.addView(homeList)
        root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        @Suppress("DEPRECATION")
        root.setOnApplyWindowInsetsListener { v, ins ->
            v.setPadding(ins.systemWindowInsetLeft + pad, ins.systemWindowInsetTop + pad, ins.systemWindowInsetRight + pad, ins.systemWindowInsetBottom + pad)
            ins
        }
        root.requestApplyInsets()
        refreshHome()
        handleViewIntent(intent)
    }

    override fun onDestroy() { Heading.stop(); super.onDestroy() }

    override fun onResume() {
        super.onResume()
        refreshHome()
    }

    private fun homeBtn(t: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.setOnClickListener { f() }
        return b
    }

    /** Projektų sąrašas pagrindiniame ekrane: bakstelėjus – atidaroma plano peržiūra; ilgai palaikius – pervadinti / ištrinti. */
    private fun refreshHome() {
        if (!::homeList.isInitialized) return
        homeList.removeAllViews()
        val l = ObjectStore.list(this)
        val act = ObjectStore.activeId(this)
        if (l.isEmpty()) {
            val t = TextView(this)
            t.text = "Projektų dar nėra.\n\n„+ Naujas projektas“ → pavadinimas → PDF ar nuotrauka. Galima ir tiesiog „Atidaryti naudojant“ PDF ar paveikslą iš kitos programos."
            t.setTextColor(0xFFAAB4BE.toInt())
            t.setPadding(0, (24 * dp).toInt(), 0, 0)
            homeList.addView(t)
            return
        }
        // paskutinis (aktyvus) projektas – didelė kortelė su plano miniatiūra viršuje
        l.firstOrNull { it.id == act }?.let { o ->
            val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
            box.background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 12 * dp; setColor(0xFF1E252C.toInt()); setStroke((2 * dp).toInt(), 0xFFFFD600.toInt()) }
            val plan = java.io.File(filesDir, "photoplan.png")
            if (plan.exists()) try {
                val bo = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(plan.path, bo)
                val ss = maxOf(1, maxOf(bo.outWidth, bo.outHeight) / 800)
                val bm = android.graphics.BitmapFactory.decodeFile(plan.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = ss })
                // visas planas pagal jo proporcijas (telefone nebeužima pusės ekrano tuščia vieta), ne aukščiau 170 dp
                if (bm != null) box.addView(android.widget.ImageView(this).apply { setImageBitmap(bm); scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = true; maxHeight = (170 * dp).toInt() },
                    LinearLayout.LayoutParams(-1, -2).apply { val m = (6 * dp).toInt(); setMargins(m, m, m, 0) })
            } catch (_: Throwable) {}
            val tt = TextView(this); tt.text = "▶ Tęsti: ${o.name}" + (if (o.anchored) "   📍" else "") + "\n${Crane3D.list.size} kr."
            tt.textSize = 18f; tt.setTextColor(0xFFFFD600.toInt()); tt.setTypeface(null, android.graphics.Typeface.BOLD); tt.setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
            box.addView(tt)
            box.setOnClickListener { openProject(o) }
            box.setOnLongClickListener { projectMenu(o); true }
            homeList.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (14 * dp).toInt() })
        }
        for (o in l.filter { it.id != act }) {
            val t = TextView(this)
            t.text = o.name + (if (o.anchored) "   📍" else "")
            t.textSize = 18f
            t.setTextColor(Color.WHITE)
            t.setBackgroundColor(0xFF1E252C.toInt())
            val p = (16 * dp).toInt()
            t.setPadding(p, p, p, p)
            t.setOnClickListener { openProject(o) }
            t.setOnLongClickListener { projectMenu(o); true }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.bottomMargin = (8 * dp).toInt()
            homeList.addView(t, lp)
        }
    }

    private fun openProject(o: ObjectStore.Obj) {
        if (ObjectStore.open(this, o.id)) {
            if (PhotoPlan.exists(this)) openPhotoPlan() else pickPhotoPlan()
        }
    }

    private fun projectMenu(o: ObjectStore.Obj) {
        AlertDialog.Builder(this).setTitle(o.name).setItems(arrayOf("Pervadinti", "Ištrinti")) { _, k ->
            if (k == 0) {
                val e = EditText(this)
                e.setText(o.name)
                AlertDialog.Builder(this).setTitle("Pervadinti").setView(e).setPositiveButton("Gerai") { _, _ ->
                    ObjectStore.rename(this, o.id, e.text.toString().trim().ifEmpty { o.name }); refreshHome()
                }.setNegativeButton("Atšaukti", null).show()
            } else AlertDialog.Builder(this).setTitle("Ištrinti „${o.name}“?").setMessage("Bus ištrintas projekto planas ir jo kranai.")
                .setPositiveButton("Ištrinti") { _, _ -> ObjectStore.delete(this, o.id); refreshHome() }.setNegativeButton("Atšaukti", null).show()
        }.show()
    }

    /** „Atidaryti naudojant“ / „Bendrinti“: PDF ar paveikslas – naujas projektas; ZIP – importuojamas. */
    private fun handleViewIntent(i: Intent?) {
        if (i == null) return
        val u: Uri = when (i.action) {
            Intent.ACTION_VIEW -> i.data
            Intent.ACTION_SEND -> @Suppress("DEPRECATION") (i.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
            else -> null
        } ?: return
        i.action = null
        val zip = try { contentResolver.openInputStream(u)?.use { s -> val b = ByteArray(2); s.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte() } ?: false } catch (_: Exception) { false }
        if (zip) {
            Thread {
                val n = try { contentResolver.openInputStream(u)?.use { ObjectStore.importZip(this, it) } ?: -1 } catch (_: Exception) { -1 }
                runOnUiThread {
                    if (n > 0) Toast.makeText(this, "Importuota projektų: $n", Toast.LENGTH_LONG).show()
                    else Toast.makeText(this, if (n == 0) "Šiame ZIP nėra projektų" else "ZIP neperskaitytas", Toast.LENGTH_LONG).show()
                    refreshHome()
                }
            }.start()
            return
        }
        val nm = try { contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } } catch (_: Exception) { null } ?: "planas"
        ObjectStore.create(this, nm.substringBeforeLast('.').ifBlank { "Projektas" })
        importPlan(u)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    private var planCentre: (() -> DoubleArray?)? = null
    private var craneParent: android.view.ViewGroup? = null

    private val photoPickLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        importPlan(uri)
    }
    private fun importPlan(uri: Uri) {
        val (ci, _) = run { planCentre = null; craneCtx() }
        // tariama plano vieta: pirmiausia dabartinė Vault vieta (statybvietė), tada žemėlapio kryželis
        val me = LiveRtk.ownPos()
        val la = me?.get(0) ?: ci?.get(0) ?: Crane3D.DEF_LAT; val lo = me?.get(1) ?: ci?.get(1) ?: Crane3D.DEF_LON
        Toast.makeText(this, "Įkeliamas planas…", Toast.LENGTH_SHORT).show()
        Thread {
            val nm = try { contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } } catch (_: Exception) { null } ?: "planas"
            val err = try { PhotoPlan.import(this, uri, la, lo, nm) } catch (e: Throwable) { e.message ?: "klaida" }
            runOnUiThread { if (err == null) { ObjectStore.saveCurrent(this); openPhotoPlan(hint = 1) } else Toast.makeText(this, "Planas neįkeltas: $err", Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun askNewObject() {
        val e = EditText(this).apply { setHint("pvz. Žirmūnų g. 1H sporto pastatas"); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES }
        android.app.AlertDialog.Builder(this).setTitle("Naujas projektas").setMessage("Objekto pavadinimas (po to – plano nuotrauka arba PDF):")
            .setView(e).setPositiveButton("Toliau") { _, _ ->
                val nm = e.text.toString().trim()
                if (nm.isEmpty()) { Toast.makeText(this, "Įveskite pavadinimą", Toast.LENGTH_SHORT).show(); askNewObject(); return@setPositiveButton }
                ObjectStore.create(this, nm)
                pickPhotoPlan()
            }.setNegativeButton("Atšaukti", null).show()
    }

    /** Objektų / projektų perkėlimas tarp įrenginių: eksportas į vieną ZIP (išsaugoti / į Drive) ir importas iš jo. */
    private fun askObjectsZip() {
        android.app.AlertDialog.Builder(this).setTitle("Perkelti objektus ir projektus")
            .setItems(arrayOf("Eksportuoti visus į ZIP", "Importuoti iš ZIP (pridedami prie esamų)")) { _, k ->
                if (k == 0) shareObjectsZip() else pickObjectsZip()
            }.setNegativeButton("Atšaukti", null).show()
    }
    private fun pickObjectsZip() {
        try { objZipOpenLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
        catch (e: Exception) { Toast.makeText(this, "Failo pasirinkimas nepasiekiamas", Toast.LENGTH_SHORT).show() }
    }
    /** Eksportas – ZIP podėlyje ir dalinimosi langas (Quick Share į netoliese esančius įrenginius, žinutės, Drive), kaip NLO duomenų ZIP. */
    private fun shareObjectsZip() {
        Thread {
            try {
                cacheDir.listFiles { f -> f.name.startsWith("Vault_objektai_") }?.forEach { it.delete() }
                val f = File(cacheDir, "Vault_objektai_" + java.text.SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(java.util.Date()) + ".zip")
                val n = f.outputStream().use { ObjectStore.exportZip(this, it) }
                val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
                runOnUiThread {
                    val it2 = Intent(Intent.ACTION_SEND).apply { type = "application/zip"; putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, f.name); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    startActivity(Intent.createChooser(it2, "Siųsti objektus ($n)"))
                }
            } catch (e: Exception) { runOnUiThread { Toast.makeText(this, "Eksportas nepavyko: ${e.message}", Toast.LENGTH_LONG).show() } }
        }.start()
    }
    private val objZipOpenLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        Thread {
            val n = try { contentResolver.openInputStream(uri)?.use { ObjectStore.importZip(this, it) } ?: -1 } catch (e: Exception) { -1 }
            runOnUiThread { Toast.makeText(this, if (n > 0) "Importuota objektų: $n (rasite „Projektai“ / „Objektai“)" else if (n == 0) "ZIP faile objektų nerasta" else "Importas nepavyko", Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun pickPhotoPlan() {
        try { photoPickLauncher.launch(arrayOf("image/*", "application/pdf")) } catch (e: Exception) { Toast.makeText(this, "Failo pasirinkimas nepasiekiamas", Toast.LENGTH_SHORT).show() }
    }

    /**
     * Plano nuotraukos peržiūra: tie patys kranai, pasvirimas ir gestai kaip PGD peržiūroje. Įrankiai: ⛶ ištiesinti (4 rėmelio kampai),
     * ◯ mastelis (3 taškai ant krano apskritimo + spindulys m), 🏗 kranai, 📂 kitas planas. Taškas žymimas kryželiu ir mygtuku „＋“.
     */
    private fun openPhotoPlan(hint: Int = 0) {
        PhotoPlan.load(this)
        Heading.start(this)   // giroskopo kryptis (kalibruojama 🧭)
        val img = PhotoPlan.bitmap(this) ?: run { pickPhotoPlan(); return }
        val dp = resources.displayMetrics.density
        val pv = PlanView(this, img, { LiveRtk.ownPos() }, PhotoPlan)
        val dlg = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val root = android.widget.FrameLayout(this)
        root.addView(pv, android.widget.FrameLayout.LayoutParams(-1, -1))
        // kranai plano peržiūroje – OpenGL sluoksnis virš plano (gylio buferis, Saulės šviesa, šešėlis)
        PlanMeView(this, pv).also { mv -> root.addView(mv, android.widget.FrameLayout.LayoutParams(-1, -1)); pv.meView = mv }   // žymeklis – virš kranų
        val info = TextView(this).apply { textSize = 14f; setTextColor(0xFFFFFFFF.toInt()); setShadowLayer(4f, 0f, 0f, 0xFF000000.toInt())
            setPadding((14 * dp).toInt(), (10 * dp).toInt(), (80 * dp).toInt(), 0) }
        info.visibility = View.GONE   // viršutinės informacijos nereikia
        root.addView(info, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        var mode = 0   // 0 – nieko, 1 – ištiesinimas (4 taškai), 2 – mastelis (3 taškai), 3 – du taškai ir atstumas
        val pts = ArrayList<FloatArray>()
        fun status() {
            info.text = when (mode) {
                1 -> "⛶ Ištiesinimas: nuveskite kryželį ant plano rėmelio kampo ir spauskite ＋ (${pts.size}/4)"
                2 -> PhotoPlan.circleLs(pts).let { cc -> if (cc == null) "◯ Apskritimas: kryželį ant linijos ir ＋ – taškai kuo toliau vienas nuo kito, bent 3 (${pts.size})"
                    else "◯ ${pts.size} taškai · lankas %.0f°%s · geltonas apskritimas turi sutapti su brėžinio – tada ✓ (dar taškų – tikslau)".format(Locale.US, cc[3],
                        if (cc[3] < 90) " – PER MAŽAS, žymėkite toliau vienas nuo kito" else "") }
                3 -> "⟷ Du taškai: pvz. krano ašis ir strėlės galas, mastelio liniuotės ar matmens galai (${pts.size}/2)"
                5 -> "🎯 Suderinimas: vilk GELTONĄ tašką – kranas juda · MĖLYNĄ – strėlė sukasi · ŽALIĄ – bokšto kvadratas sukasi (geltonas kvadratas turi sutapti su brėžinio) · ＋ – naujas kranas ties kryželiu · du pirštai – mastelis"
                else -> "${ObjectStore.activeName(this) ?: PhotoPlan.name} · " + (if (PhotoPlan.mpp.isNaN()) "mastelis nenustatytas (◯)" else "1 px = %.1f cm".format(Locale.US, PhotoPlan.mpp * 100)) +
                    (if (PhotoPlan.anchored > 0) " · pririšta prie ${PhotoPlan.anchored} kr." else " · koordinatės tariamos (nepririšta)") + " · dviem pirštais aukštyn – iš šono"
            }
        }
        val barItems = ArrayList<Pair<Int, View>>()
        fun btn(t: String, g: Int, dx: Int = 0, f: () -> Unit) = TextView(this).apply {
            text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(0xFFFFFFFF.toInt())
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x88000000.toInt()) }
            setOnClickListener { f() }
            val bottomStart = g == (Gravity.BOTTOM or Gravity.START)
            if (bottomStart) barItems.add(Pair(dx, this))   // apatinė juosta (slenkama, telefone netelpa visi) – be užrašų
            else root.addView(this, android.widget.FrameLayout.LayoutParams((52 * dp).toInt(), (52 * dp).toInt(), g).apply { val mg = (14 * dp).toInt()
                setMargins(mg + (dx * dp).toInt(), mg, mg, mg) })
        }
        lateinit var plus: TextView
        lateinit var okBtn: TextView
        // 📏 matavimas ant kranų modelių: skydelis viršuje (nurodymai ir rezultatas), bakstelėjimai – į PlanView.measureTap
        val mPanel = TextView(this).apply { textSize = 14f; setTextColor(0xFFFFFFFF.toInt()); setBackgroundColor(0xCC1C2230.toInt())
            setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt()); visibility = View.GONE }
        root.addView(mPanel, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { val mg = (10 * dp).toInt(); setMargins(mg, mg, (76 * dp).toInt(), 0) })
        val measureHook: (Float, Float) -> Boolean = { x, y -> pv.measureTap(x, y); true }
        fun setMode(m: Int) { mode = m; pts.clear(); pv.marks = emptyList(); pv.circle = null; plus.visibility = if (m == 0 || m == 6) View.GONE else View.VISIBLE; okBtn.visibility = View.GONE
            if ((m == 5 || m == 6) && !Crane3D.on) { Crane3D.on = true; Crane3D.save(this) }
            pv.alignMode = m == 5
            pv.measureOn = m == 6; mPanel.visibility = if (m == 6) View.VISIBLE else View.GONE
            if (m == 6) pv.tapHook = measureHook else if (pv.tapHook === measureHook) pv.tapHook = null
            status() }
        btn("\u2715", Gravity.TOP or Gravity.END) { dlg.dismiss() }
        val bFit = btn("\u26F6", Gravity.BOTTOM or Gravity.START) { if (pv.tilt > 0.5f) Toast.makeText(this, "Pirma grąžinkite vaizdą iš viršaus (dviem pirštais žemyn)", Toast.LENGTH_SHORT).show() else setMode(if (mode == 1) 0 else 1) }
        val undoRect = { if (PhotoPlan.undoRectify(this)) { Toast.makeText(this, "Ištiesinimas atšauktas", Toast.LENGTH_SHORT).show(); dlg.dismiss(); openPhotoPlan() }
            else Toast.makeText(this, "Nėra ką atšaukti", Toast.LENGTH_SHORT).show() }
        if (PhotoPlan.canUndo(this)) Toast.makeText(this, "⛶ ilgai palaikius – atšaukti paskutinį ištiesinimą", Toast.LENGTH_SHORT).show()
        val bCirc = btn("\u25EF", Gravity.BOTTOM or Gravity.START, 66) { if (pv.tilt > 0.5f) Toast.makeText(this, "Pirma grąžinkite vaizdą iš viršaus (dviem pirštais žemyn)", Toast.LENGTH_SHORT).show() else setMode(if (mode == 2) 0 else 2) }
        val bCrane = btn("\uD83C\uDFD7", Gravity.BOTTOM or Gravity.START, 198) {
            if (!Crane3D.on) { Crane3D.on = true; Crane3D.save(this) }
            if (PhotoPlan.mpp.isNaN()) Toast.makeText(this, "Mastelis dar nenustatytas (◯) – kranų dydis bus netikslus", Toast.LENGTH_LONG).show()
            showCrane3D() }
        val bFolder = btn("\uD83D\uDCC2", Gravity.BOTTOM or Gravity.START, 199) { dlg.dismiss(); askNewObject() }
        // 3D – lapas sklandžiai „nuverčiamas“ į pasvirusią padėtį su kranais (ir atgal); tas pats, kas dviem pirštais aukštyn
        // 🎯 – kranų suderinimas ant PDF vilkimu (nereikia palikti „Projektų“): kranas juda, strėlė ir bokšto kvadratas sukasi pirštu
        btn("\uD83C\uDFAF", Gravity.BOTTOM or Gravity.START, 528) {
            if (PhotoPlan.mpp.isNaN()) Toast.makeText(this, "Pirma nustatykite mastelį (◯ arba ⟷) – kranų dydis bus tikslus", Toast.LENGTH_LONG).show()
            setMode(if (mode == 5) 0 else 5) }
        val b3d = btn("3D", Gravity.BOTTOM or Gravity.START, 462) { if (mode != 0 && mode != 6) setMode(0); pv.toggleTilt() }
        // 📏 – matavimas ant krano modelio (sekcijos, karutis, skridiniai): du taškai, prisikabina prie detalių kampų
        btn("\uD83D\uDCCF", Gravity.BOTTOM or Gravity.START, 470) {
            if (PhotoPlan.mpp.isNaN()) Toast.makeText(this, "Pirma nustatykite mastelį (◯ arba 1:N) – kranų dydis bus tikslus", Toast.LENGTH_LONG).show()
            setMode(if (mode == 6) 0 else 6) }
        val bLine = btn("\u27F7", Gravity.BOTTOM or Gravity.START, 67) { if (pv.tilt > 0.5f) Toast.makeText(this, "Pirma grąžinkite vaizdą iš viršaus (dviem pirštais žemyn)", Toast.LENGTH_SHORT).show() else setMode(if (mode == 3) 0 else 3) }
        // PDF: mastelis iš brėžinio užrašo (1:N) – pagal tikrą lapo dydį
        val b1N = if (PhotoPlan.paperMmPx.isNaN()) null else btn("1:N", Gravity.BOTTOM or Gravity.START, 1) {
            val input = EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("500"); setSelectAllOnFocus(true) }
            android.app.AlertDialog.Builder(this).setTitle("Brėžinio mastelis 1 : N").setMessage("Įveskite N iš brėžinio užrašo (pvz. M 1:500 → 500). Tinka tik PDF, ne nuotraukai.")
                .setView(input).setPositiveButton("Gerai") { _, _ ->
                    input.text.toString().toDoubleOrNull()?.takeIf { it > 0 }?.let { n -> PhotoPlan.setScale(this, PhotoPlan.paperMmPx * n / 1000.0); status(); pv.invalidate() } }
                .setNegativeButton("Atšaukti", null).show()
        }.apply { textSize = 13f }
        // 🧭 krypties (N) kalibravimas pagal plano sieną – kaip Vault: siena (geltona) → „Palei sieną“ / „Statmenai“ → oranžinė rodyklė, į kurią pusę žiūri telefonas → „Kalibruoti“.
        // Plano siena turi tikrą azimutą (plano pasukimas + sienos kampas plane), todėl planas turi būti pririštas dviem kranais (📍). Prieiti prie sienos nereikia.
        var northStep = 0
        var calHow = "siena"   // žurnalui: palei sieną / statmenai / kampas–kampas
        var cornerMode = false; var cornerFirst: FloatArray? = null
        var nArrowMode = false; var nArrowFirst: FloatArray? = null   // plano šiaurė pagal brėžinio N rodyklę (uodega → smaigalys)   // „Kampas–kampas“: pirmas kampas (plano px)
        var northArrows: DoubleArray? = null   // plano kryptys (° nuo plano viršaus pagal laikrodį) rodyklėms: [pirmoji, priešinga]
        var northLn: DoubleArray? = null; var northTh = 0.0   // siena (u1, v1, u2, v2 plano px) ir jos kryptis plane (nuo 1 galo į 2)
        fun say(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()
        val northHint = TextView(this).apply { textSize = 14f; setTextColor(0xFFD4FF1A.toInt()); setShadowLayer(5f, 0f, 0f, Color.BLACK); gravity = Gravity.CENTER }
        fun nbtn(t: String, f: () -> Unit) = TextView(this).apply { text = t; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            val p = (10 * dp).toInt(); setPadding(p, p / 2, p, p / 2)
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 18 * dp; setColor(0xCC000000.toInt()) }; setOnClickListener { f() } }
        val northRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val northPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; visibility = View.GONE }
        northPanel.addView(northHint)
        northPanel.addView(northRow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = (6 * dp).toInt() })
        root.addView(northPanel, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = (74 * dp).toInt() })
        fun finishNorth(msg: String?) { northStep = 0; cornerMode = false; cornerFirst = null; nArrowMode = false; nArrowFirst = null; northArrows = null; northLn = null; pv.wallArrows = null; pv.wallLine = null; pv.tapHook = null; northPanel.visibility = View.GONE
            pv.marks = emptyList(); setMode(0); pv.invalidate(); status(); if (msg != null) say(msg) }
        fun confirmWall(planAng: Double) {
            val az = ((PhotoPlan.rot + planAng) % 360 + 360) % 360   // rodyklės tikrasis azimutas = plano viršaus azimutas + kryptis plane
            if (Heading.rel.isNaN()) { say("Krypties jutikliai dar neparuošti – palaukite akimirką ir bakstelėkite rodyklę dar kartą"); return }
            android.app.AlertDialog.Builder(this).setTitle("Telefonas žiūri %.0f° (%s)?".format(Locale.US, az, Geo.compassName(az)))
                .setMessage("Gulintis telefonas – ekrano viršus rodo kryptį, stačias – nugarėlė (kamera). Laikykite jį nukreiptą palei sieną, statmenai jai arba iš vieno kampo į kitą ir nejudinkite.")
                .setPositiveButton("Kalibruoti") { _, _ ->
                    val before = Heading.trueHeading()
                    Heading.calibrate(az, calHow)
                    NorthLog.add(this, "Planšetės kryptis kalibruota ($calHow): telefonas žiūri %.1f° (%s)".format(Locale.US, az, Geo.compassName(az)) + (if (before == null) "" else ", pataisa %+.1f°".format(Locale.US, Geo.wrap(az - before))))
                    finishNorth("Kryptis nustatyta: %.0f° (%s)".format(Locale.US, az, Geo.compassName(az)) + (if (before == null) "" else ", pataisa %+.1f°".format(Locale.US, Geo.wrap(az - before))))
                }.setNegativeButton("Atgal", null).show()
        }
        fun northLine(ln: DoubleArray) {
            northLn = ln
            northTh = (((Math.toDegrees(kotlin.math.atan2(ln[2] - ln[0], -(ln[3] - ln[1]))) % 360) + 360) % 360)
            northArrows = null; pv.wallArrows = null; pv.marks = emptyList()
            pv.wallLine = floatArrayOf(ln[0].toFloat(), ln[1].toFloat(), ln[2].toFloat(), ln[3].toFloat()); pv.invalidate()
            val len = kotlin.math.hypot(ln[2] - ln[0], ln[3] - ln[1]) * (if (PhotoPlan.mpp.isNaN()) 0.0 else PhotoPlan.mpp)
            val az = ((PhotoPlan.rot + northTh) % 180 + 180) % 180
            northHint.text = "Siena %.1f° / %.1f°%s – „Palei sieną“ arba „Statmenai“".format(Locale.US, az, az + 180.0, if (len > 0.5) " (%.0f m)".format(Locale.US, len) else "")
        }
        fun northSide(perp: Boolean) {
            calHow = if (perp) "statmenai sienai" else "palei sieną"
            val ln = northLn ?: run { say("Pirmiausia bakstelėkite sieną plane"); return }
            val dx = ln[2] - ln[0]; val dy = ln[3] - ln[1]; val dl = kotlin.math.hypot(dx, dy)
            if (dl < 1e-6) return
            val ux = (dx / dl).toFloat(); val uy = (dy / dl).toFloat()
            val vx = if (perp) -uy else ux; val vy = if (perp) ux else uy   // statmenai – pasukta 90° pagal laikrodį (plano px: x į dešinę, y žemyn)
            val a = (northTh + (if (perp) 90.0 else 0.0)) % 360
            northArrows = doubleArrayOf(a, (a + 180) % 360)
            val mx = ((ln[0] + ln[2]) / 2).toFloat(); val my = ((ln[1] + ln[3]) / 2).toFloat()
            pv.wallArrows = floatArrayOf(mx, my, mx + vx * 50f, my + vy * 50f); pv.invalidate()
            northHint.text = "Bakstelėkite oranžinę rodyklę, į kurią pusę žiūri telefono kamera (gulinčio – viršus)"
        }
        fun northTap(x: Float, y: Float) {
            if (nArrowMode) {   // brėžinio šiaurės rodyklė: 1 – uodega, 2 – smaigalys
                val q = pv.planPxAt(x, y) ?: return
                val f0 = nArrowFirst
                if (f0 == null) { nArrowFirst = q; pv.marks = listOf(q); pv.invalidate(); northHint.text = "Bakstelėkite rodyklės SMAIGALĮ (N galą)"; return }
                if (kotlin.math.hypot((q[0] - f0[0]).toDouble(), (q[1] - f0[1]).toDouble()) < 8.0) { say("Taškai per arti"); return }
                val th = Math.toDegrees(kotlin.math.atan2((q[0] - f0[0]).toDouble(), -(q[1] - f0[1]).toDouble()))   // rodyklės kryptis plane nuo viršaus pagal laikrodį
                val newRot = ((-th) % 360 + 360) % 360
                // sukama apie pririštą kraną (jei yra), kitaip – apie plano centrą
                val cs = PhotoPlan.cranesOnPlan()
                if (PhotoPlan.anchored >= 1 && cs.isNotEmpty()) { val (c, uv) = cs[0]; PhotoPlan.rotateAround(this, newRot, uv, c.lat, c.lon) }
                else { val ll = PhotoPlan.latLonOf(0.5, 0.5) ?: return; PhotoPlan.rotateAround(this, newRot, doubleArrayOf(0.5, 0.5), ll[0], ll[1]) }
                NorthLog.add(this, "Plano šiaurė pagal brėžinio N rodyklę – plano viršus %.1f° (%s)".format(Locale.US, PhotoPlan.rot, Geo.compassName(PhotoPlan.rot)))
                finishNorth("Plano šiaurė nustatyta pagal brėžinio rodyklę: plano viršus – %.1f° (%s). Dabar 🧭 – kalibruoti kryptį pagal sieną".format(Locale.US, PhotoPlan.rot, Geo.compassName(PhotoPlan.rot)))
                return
            }
            northArrows?.let { ar ->   // rodyklės parodytos – parenkama pusė (iki patvirtinimo rodyklės lieka)
                val i = pv.pickWallArrow(x, y) ?: return
                confirmWall(ar[i]); return
            }
            if (cornerMode) {   // „Kampas–kampas“: du pastato kampai (pvz. įstrižai per pastatą) – linija tarp jų
                val c = pv.snapCorner(x, y) ?: return
                val f0 = cornerFirst
                if (f0 == null) { cornerFirst = c; pv.marks = listOf(c); pv.wallLine = null; pv.invalidate()
                    northHint.text = "Bakstelėkite antrą kampą (pvz. priešingą per pastatą)"; return }
                if (kotlin.math.hypot((c[0] - f0[0]).toDouble(), (c[1] - f0[1]).toDouble()) < 10.0) { say("Kampai per arti – bakstelėkite kitą kampą"); return }
                cornerMode = false; cornerFirst = null
                northLine(doubleArrayOf(f0[0].toDouble(), f0[1].toDouble(), c[0].toDouble(), c[1].toDouble()))
                northSide(false); calHow = "kampas–kampas"
                pv.marks = listOf(f0, c); pv.invalidate()
                northHint.text = "Bakstelėkite oranžinę rodyklę – į kurį kampą nutaikytas telefonas (stovint prie kito kampo)"
                return
            }
            val ln = pv.detectWallAt(x, y)
            if (ln == null) { say("Sienos ar kampo čia nerasta – bakstelėkite tiesiai ant storos sienos linijos arba jos kampo (priartinus tiksliau)"); return }
            northLine(ln)
        }
        val bCompass = btn("\uD83E\uDDED", Gravity.BOTTOM or Gravity.START, 462) {
            if (northStep != 0) { finishNorth("Krypties kalibravimas atšauktas"); return@btn }   // 🧭 dar kartą – atšaukti
            if (PhotoPlan.anchored < 2) {   // plano šiaurė nežinoma – pirma ją nustatyti
                say("Plano šiaurė nežinoma: palaikykite 🧭 – atsiras brėžinio N rodyklės mygtukas; arba pririškite du kranus (krano kortelė → Daugiau… → Pririšti koordinatėmis)")
                return@btn
            }
            if (pv.tilt > 0.5f) { say("Pirma grąžinkite vaizdą iš viršaus"); return@btn }
            Heading.start(this)
            setMode(0); northStep = 1
            pv.tapHook = { x, y -> if (northStep == 1) { northTap(x, y); true } else false }
            northRow.removeAllViews()
            for ((i, v) in listOf(nbtn("Palei sieną") { northSide(false) }, nbtn("Statmenai") { northSide(true) }, nbtn("Kampas–kampas") { cornerMode = true; cornerFirst = null; northArrows = null; northLn = null; pv.wallArrows = null; pv.wallLine = null
                pv.marks = emptyList(); pv.invalidate(); northHint.text = "Bakstelėkite pirmą pastato kampą" }, nbtn("Žurnalas") { NorthLog.show(this) }, nbtn("✕") { finishNorth("Krypties kalibravimas atšauktas") }).withIndex())
                northRow.addView(v, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = (6 * dp).toInt() })
            northHint.text = "Bakstelėkite pirštu pastato sieną ar kampą plane (prieiti prie jos nereikia – tik atsukite telefoną palei sieną)"
            northPanel.visibility = View.VISIBLE
        }
        // brėžinio šiaurės rodyklė: bakstelėjus – uodega, smaigalys → plano šiaurė (poroje su 🧭: palaikius kompasą)
        val bNArrow = btn("N\u2191", Gravity.BOTTOM or Gravity.START, 463) {
            if (northStep != 0) { finishNorth("Atšaukta"); return@btn }
            if (pv.tilt > 0.5f) { say("Pirma grąžinkite vaizdą iš viršaus"); return@btn }
            setMode(0); northStep = 1; nArrowMode = true; nArrowFirst = null
            pv.tapHook = { x, y -> if (northStep == 1) { northTap(x, y); true } else false }
            northRow.removeAllViews()
            for ((i, v) in listOf(nbtn("Žurnalas") { NorthLog.show(this) }, nbtn("✕") { finishNorth("Atšaukta") }).withIndex())
                northRow.addView(v, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = (6 * dp).toInt() })
            northHint.text = "Brėžinio šiaurės rodyklė: bakstelėkite jos UODEGĄ"; northPanel.visibility = View.VISIBLE
        }.apply { textSize = 16f; setTypeface(null, android.graphics.Typeface.BOLD); setTextColor(0xFFFF5A4E.toInt()) }
        // mygtukas rodo, ką padarys: vaizdas iš viršaus – „3D“, pasuktas į 3D (mygtuku ar dviem pirštais) – „2D“
        val tick3d = object : Runnable { override fun run() {
            val t = if (pv.tilt > 5f) "2D" else "3D"
            if (b3d.text.toString() != t) b3d.text = t
            if (mode == 6 && mPanel.text.toString() != pv.measureText) mPanel.text = pv.measureText
            if (dlg.isShowing) pv.postDelayed(this, 200L)
        } }
        pv.post(tick3d)
        plus = btn("\uFF0B", Gravity.BOTTOM or Gravity.END) {
            if (mode == 5) {   // suderinimas: naujas kranas ties kryželiu (toliau – vilkti į vietą)
                val ll = pv.centreLatLon() ?: return@btn
                if (!Crane3D.on) { Crane3D.on = true }
                val nc = Crane3D.add(ll[0], ll[1]); Crane3D.save(this); pv.invalidate()
                Toast.makeText(this, "Kranas ${nc.id} pridėtas ties kryželiu – vilk geltoną tašką į vietą", Toast.LENGTH_LONG).show()
                return@btn
            }
            val p = pv.centrePx() ?: return@btn
            pts.add(p); pv.marks = pts.toList()
            if (mode == 2) { pv.circle = PhotoPlan.circleLs(pts); okBtn.visibility = if (pts.size >= 3) View.VISIBLE else View.GONE }
            status()
            if (mode == 1 && pts.size == 4) {
                val q = pts.toList(); setMode(0)
                fun go() { info.text = "Ištiesinama…"
                    Thread { val r = PhotoPlan.rectify(this, q)
                        runOnUiThread { if (r == null) Toast.makeText(this, "Nepavyko ištiesinti (kampai vienoje linijoje?)", Toast.LENGTH_LONG).show()
                            else { dlg.dismiss(); openPhotoPlan(hint = 2) } } }.start() }
                // plotas mažas – tikriausiai pažymėti ne plano rėmelio kampai (pvz. bokšto) – paklausti
                val area = kotlin.math.abs((0 until 4).sumOf { i -> val a = q[i]; val b = q[(i + 1) % 4]; (a[0] * b[1] - b[0] * a[1]).toDouble() }) / 2
                if (area < 0.3 * PhotoPlan.w * PhotoPlan.h)
                    android.app.AlertDialog.Builder(this).setTitle("Ištiesinti pagal šiuos kampus?")
                        .setMessage("Pažymėtas plotas – tik %.0f %% nuotraukos. ⛶ ištiesina VISĄ planą pagal jo rėmelio kampus; kranams skirtas 🎯.".format(Locale.US, area * 100 / (PhotoPlan.w * PhotoPlan.h)))
                        .setPositiveButton("Ištiesinti") { _, _ -> go() }.setNegativeButton("Atšaukti", null).show()
                else go()
            } else if (mode == 3 && pts.size == 2) {
                val dpx = kotlin.math.hypot((pts[1][0] - pts[0][0]).toDouble(), (pts[1][1] - pts[0][1]).toDouble())
                if (dpx < 5) { Toast.makeText(this, "Taškai per arti", Toast.LENGTH_SHORT).show(); setMode(3); return@btn }
                val input = EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setSelectAllOnFocus(true)
                    setText(if (PhotoPlan.mpp.isNaN()) "45" else "%.2f".format(Locale.US, dpx * PhotoPlan.mpp)) }
                android.app.AlertDialog.Builder(this).setTitle("Atstumas tarp taškų, m")
                    .setMessage((if (PhotoPlan.mpp.isNaN()) "" else "Pagal dabartinį mastelį – %.2f m.\n".format(Locale.US, dpx * PhotoPlan.mpp)) +
                        "Įveskite tikrą atstumą metrais (pvz. krano ašis – strėlės galas = strėlės ilgis; matmuo 6000 → 6).")
                    .setView(input)
                    .setPositiveButton("Nustatyti mastelį") { _, _ ->
                        input.text.toString().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { d -> PhotoPlan.setScale(this, d / dpx) }
                        setMode(0); pv.invalidate() }
                    .setNegativeButton("Atšaukti") { _, _ -> setMode(0) }.show()
            }
        }
        okBtn = btn("\u2713", Gravity.BOTTOM or Gravity.END, 0) {
            if (mode == 2 && pts.size >= 3) {
                val cc = PhotoPlan.circleLs(pts)
                if (cc == null) { Toast.makeText(this, "Taškai vienoje linijoje – žymėkite toliau vienas nuo kito", Toast.LENGTH_LONG).show(); setMode(2); return@btn }
                val input = EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setText("45") ; setSelectAllOnFocus(true) }
                val known = if (PhotoPlan.mpp.isNaN()) "" else "Pagal dabartinį mastelį šio apskritimo spindulys %.2f m (mažesnis apie tą patį centrą – strėlės siekis, didesnis – pavojinga krovinio kritimo zona).\n\nJei tai strėlės siekis ir norite mastelį nustatyti pagal jį – įveskite spindulį metrais; tik patikrai – Atšaukti.\n\n".format(Locale.US, cc[2] * PhotoPlan.mpp)
                if (!PhotoPlan.mpp.isNaN()) input.setText("%.1f".format(Locale.US, cc[2] * PhotoPlan.mpp))
                android.app.AlertDialog.Builder(this).setTitle("Apskritimo spindulys, m")
                    .setMessage(known + "Spindulys plane – %.0f px. Įveskite spindulį metrais (pvz. R45000 → 45). Geriausia – vidinis apskritimas (strėlės siekis).".format(Locale.US, cc[2]))
                    .setView(input)
                    .setPositiveButton("Gerai") { _, _ ->
                        val r = input.text.toString().replace(',', '.').toDoubleOrNull()
                        if (r == null || r <= 0) { setMode(0); return@setPositiveButton }
                        val old = PhotoPlan.mpp; PhotoPlan.setScale(this, r / cc[2]); setMode(0)
                        val diff = if (old.isNaN()) "" else " (anksčiau %.2f cm – skirtumas %+.1f %%)".format(Locale.US, old * 100, (r / cc[2] / old - 1) * 100)
                        val ll = PhotoPlan.latLonOf(cc[0] / PhotoPlan.w, cc[1] / PhotoPlan.h)
                        android.app.AlertDialog.Builder(this).setTitle("Mastelis nustatytas")
                            .setMessage("1 plano taškas = %.2f cm%s.\nKitas apskritimas – patikrai: skirtumas > 1 %% – planas ištiesintas netiksliai.".format(Locale.US, r / cc[2] * 100, diff))
                            .setPositiveButton("Pastatyti kraną apskritimo centre") { _, _ ->
                                if (ll != null) { if (!Crane3D.on) { Crane3D.on = true }
                                    val c = Crane3D.add(ll[0], ll[1]); c.jib = r; Crane3D.save(this); showCraneEdit(c.id) } }
                            .setNegativeButton("Gerai", null).show()
                        pv.invalidate()
                    }.setNegativeButton("Atšaukti") { _, _ -> setMode(0) }.show()
            }
        }
        (okBtn.layoutParams as android.widget.FrameLayout.LayoutParams).bottomMargin = (140 * dp).toInt()
        (plus.layoutParams as android.widget.FrameLayout.LayoutParams).bottomMargin = (80 * dp).toInt()   // virš apatinės juostos – juosta užima visą plotį
        okBtn.setTextColor(0xFFFFD600.toInt())
        // mastelio paveiksliukas (be užrašų): juosta iš baltų / juodų dalių su brūkšneliais, kaip brėžinio mastelio liniuotė
        fun scaleIcon() = object : android.graphics.drawable.Drawable() {
            val pw = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val pk = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
            val pl = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = android.graphics.Paint.Style.STROKE; strokeWidth = maxOf(1f, 1.2f * dp) }
            override fun draw(c: android.graphics.Canvas) {
                val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat()
                val x0 = b.left + w * 0.06f; val x1 = b.right - w * 0.06f; val yc = b.exactCenterY(); val bh = h * 0.30f
                val seg = (x1 - x0) / 3f
                for (i in 0 until 3) c.drawRect(x0 + i * seg, yc - bh / 2, x0 + (i + 1) * seg, yc + bh / 2, if (i % 2 == 0) pk else pw)
                c.drawRect(x0, yc - bh / 2, x1, yc + bh / 2, pl)
                for (i in 0..3) { val x = x0 + i * seg; c.drawLine(x, yc - bh / 2 - h * 0.14f, x, yc + bh / 2 + h * 0.14f, pl) }
            }
            override fun setAlpha(a: Int) {}
            override fun setColorFilter(f: android.graphics.ColorFilter?) {}
            @Deprecated("") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
        }
        b1N?.let { v -> val ic = scaleIcon().apply { setBounds(0, 0, (30 * dp).toInt(), (14 * dp).toInt()) }
            v.text = android.text.SpannableString(" ").apply { setSpan(android.text.style.ImageSpan(ic, android.text.style.DynamicDrawableSpan.ALIGN_BOTTOM), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            v.tag = "scale" }
        // mygtukų poros: ilgai palaikius mygtukas pasikeičia į porinį (su vibracija), bakstelėjus – atlieka savo funkciją; būsena įsimenama
        fun pair(a: TextView, b: TextView?, key: String, aLong: (() -> Unit)? = null) {
            if (b == null) { aLong?.let { f -> a.setOnLongClickListener { f(); true } }; return }
            val sp = getSharedPreferences("bar_pairs", MODE_PRIVATE)
            fun show(second: Boolean) { a.visibility = if (second) View.GONE else View.VISIBLE; b.visibility = if (second) View.VISIBLE else View.GONE; sp.edit().putBoolean(key, second).apply() }
            show(sp.getBoolean(key, false))
            // maža porinio mygtuko ikonėlė apačioje dešinėje – matosi, kas atsiras ilgai palaikius
            fun badge(v: TextView) = object : android.graphics.drawable.Drawable() {
                val t = v.text; val ic = if (v.tag == "scale") scaleIcon() else null
                val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f * dp; color = Color.WHITE; textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true }
                val pb = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC1C2230.toInt() }
                override fun draw(c: android.graphics.Canvas) {
                    val r = 9f * dp; val cx = bounds.right - r; val cy = bounds.bottom - r
                    c.drawCircle(cx, cy, r, pb)
                    if (ic != null) { ic.setBounds((cx - r * 0.8f).toInt(), (cy - r * 0.45f).toInt(), (cx + r * 0.8f).toInt(), (cy + r * 0.45f).toInt()); ic.draw(c) }
                    else c.drawText(t.toString(), cx, cy + pt.textSize * 0.36f, pt)
                }
                override fun setAlpha(a: Int) {}
                override fun setColorFilter(f: android.graphics.ColorFilter?) {}
                @Deprecated("") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
            }
            a.foreground = badge(b); b.foreground = badge(a)
            a.setOnLongClickListener { it.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS, android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING); show(true); true }
            b.setOnLongClickListener { it.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS, android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING); show(false); true }
        }
        pair(bFit, b1N, "fit_1n", undoRect)   // ⛶ ↔ 1:N (nuotraukai – ⛶ ilgai: atšaukti ištiesinimą)
        pair(bCirc, bLine, "circ_line")       // ◯ ↔ ⟷
        pair(bCrane, bFolder, "crane_folder") // 🏗 ↔ 📂
        pair(bCompass, bNArrow, "compass_narrow") // 🧭 ↔ brėžinio N rodyklė
        run {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            for ((_, v) in barItems.sortedBy { it.first }) row.addView(v, LinearLayout.LayoutParams((48 * dp).toInt(), (48 * dp).toInt()).apply { setMargins((4 * dp).toInt(), 0, (4 * dp).toInt(), 0) })
            val sv = android.widget.HorizontalScrollView(this)
            sv.isHorizontalScrollBarEnabled = false
            sv.addView(row)
            root.addView(sv, android.widget.FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins((10 * dp).toInt(), 0, (10 * dp).toInt(), (14 * dp).toInt()) })
        }
        setMode(0)
        pv.headProvider = { Heading.trueHeading() ?: Double.NaN }
        pv.onCraneLong = { id -> showCraneEdit(id) }
        pv.onCraneTap = { id -> showCraneControl(id) }
        planCentre = { pv.centreLatLon() }; craneParent = root
        dlg.setOnDismissListener { craneEdit?.close(); craneBar?.close(); planCentre = null; craneParent = null; ObjectStore.saveCurrent(this); refreshHome() }
        dlg.setContentView(root)
        dlg.show()
        // apačios naršymo (gestų) juosta paslepiama – planas per visą ekraną; braukus nuo krašto juosta trumpam atsiranda
        dlg.window?.let { w ->
            w.navigationBarColor = Color.BLACK
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false)
                w.insetsController?.let { c -> c.hide(android.view.WindowInsets.Type.navigationBars() or android.view.WindowInsets.Type.statusBars())
                    c.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
            } else {
                @Suppress("DEPRECATION")
                w.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
            }
        }
        when (hint) {
            1 -> Toast.makeText(this, "Planas įkeltas. Jei fotografuotas kampu – ⛶ ištiesinkite (4 kampai), tada ◯ mastelis pagal krano apskritimą", Toast.LENGTH_LONG).show()
            2 -> Toast.makeText(this, "Ištiesinta. Dabar ◯ – mastelis pagal krano apskritimą", Toast.LENGTH_LONG).show()
        }
    }

    private fun craneCtx(): Pair<DoubleArray?, Double> {
        val hd = Heading.trueHeading() ?: Double.NaN
        planCentre?.let { return Pair(it(), hd) }
        return Pair(null, hd)
    }

    /** Kranų sąrašas: pridėti ties kryželiu, pasirinkti kraną. */
    private fun showCrane3D() {
        val (ci, _) = craneCtx()
        val l = Crane3D.list
        val names = l.map { c -> "Kranas ${c.id}${if (c.id == Crane3D.activeId) " (sukasi su planšete)" else ""} · bokštas %.1f m · strėlė %.0f m · uodega %.0f m".format(Locale.US, c.h, c.jib, c.tail) }
        android.app.AlertDialog.Builder(this).setTitle("Kranai 3D (${l.size})")
            .setItems((names + "+ Pridėti kraną ties kryželiu").toTypedArray()) { _, w ->
                if (w < l.size) showCraneEdit(l[w].id)
                else if (ci != null) { val c = Crane3D.add(ci[0], ci[1]); Crane3D.save(this); showCraneEdit(c.id) }
                else Toast.makeText(this, "Kryželio vieta nežinoma – atidarykite žemėlapį", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Uždaryti", null).show()
    }

    private var craneEdit: CraneEditPanel? = null

    /** Krano valdymo pultas pagrindiniame lange (bakstelėjus bokštą) – apačioje per vidurį, virš įrankių juostos. */
    private var craneBar: CraneControlBar? = null
    private fun showCraneControl(id: Int) {
        val c = Crane3D.byId(id) ?: return
        craneBar?.close()
        val root = craneParent ?: findViewById<android.view.ViewGroup>(android.R.id.content)
        val bar = CraneControlBar(this, c, { craneCtx().second }, onClose = { craneBar = null })
        root.addView(bar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL).apply { bottomMargin = (58 * resources.displayMetrics.density).toInt() })
        craneBar = bar
        Toast.makeText(this, "Kranas ${c.id} – valdymas (ilgai palaikius bokštą – matmenys)", Toast.LENGTH_SHORT).show()
    }
    private fun showCraneEdit(id: Int) {
        val c = Crane3D.byId(id) ?: return
        val (_, head) = craneCtx()
        craneEdit?.close()
        val root = craneParent ?: findViewById<android.view.ViewGroup>(android.R.id.content)
        val pnl = CraneEditPanel(this, c, head, onMore = { cr -> showCraneMore(cr) }, onClose = { craneEdit = null })
        pnl.elevation = 30 * resources.displayMetrics.density
        root.addView(pnl, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        craneEdit = pnl
    }

    /** Ankstesnės krano vietos (grąžinimui), naujausia gale. */
    private fun craneMove(c: Crane3D.C, la: Double, lo: Double, what: String) {
        val d = Crane3D.distTo(c, la, lo)
        c.lat = la; c.lon = lo; Crane3D.save(this)
        Toast.makeText(this, "Kranas ${c.id} perkeltas $what (%.1f m)".format(Locale.US, d), Toast.LENGTH_SHORT).show()
        craneEdit?.showMain()
    }
    /** Krano pririšimas koordinatėmis iš „Daugiau…“: įvedamos ar įklijuojamos (iškarpinė įrašoma pati); planas jau pririštas – galima kaip antras taškas (šiaurė). */
    private fun pinCrane(c: Crane3D.C) {
        fun say(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_LONG).show()
        if (PhotoPlan.mpp.isNaN()) { say("Pirma nustatykite mastelį (◯ / ⟷ / 1:N)"); return }
        val uv = PhotoPlan.uvOf(c.lat, c.lon) ?: return
        fun parse(t: String?): DoubleArray? {
            val n = Regex("-?\\d+\\.\\d+").findAll(t ?: return null).map { it.value.toDouble() }.toList()
            return if (n.size >= 2 && n[0] in -90.0..90.0 && n[1] in -180.0..180.0) doubleArrayOf(n[0], n[1]) else null
        }
        val clip = try { (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() } catch (_: Exception) { null }
        val e = EditText(this).apply { setHint("54.7400170, 25.2545162"); inputType = android.text.InputType.TYPE_CLASS_TEXT
            parse(clip)?.let { setText("%.7f, %.7f".format(Locale.US, it[0], it[1])) } }
        android.app.AlertDialog.Builder(this).setTitle("Krano ${c.id} bokšto centro koordinatės")
            .setMessage("Platuma, ilguma (iškarpinėje esančios įrašytos pačios)").setView(e)
            .setPositiveButton("Pririšti") { _, _ ->
                val ll = parse(e.text.toString()) ?: run { say("Neteisingos koordinatės"); return@setPositiveButton }
                val others = Crane3D.list.filter { it.id != c.id }
                fun one() {
                    PhotoPlan.anchorOne(this, uv, ll[0], ll[1]); craneEdit?.close()
                    NorthLog.add(this, "Planas pririštas kranu ${c.id} (%.7f, %.7f)%s".format(Locale.US, ll[0], ll[1], if (PhotoPlan.anchored >= 2) "" else " – šiaurė nežinoma"))
                    say("Kranas ${c.id} pririštas" + if (PhotoPlan.anchored >= 2) "" else ". Šiaurei: pririškite ir antrą kraną arba 🧭 → brėžinio rodyklė")
                }
                if (!PhotoPlan.pinned || others.isEmpty()) { one(); return@setPositiveButton }
                // planas jau pririštas – šis kranas gali būti antras taškas (planas pasukamas, nustatoma šiaurė)
                val items = listOf("Tik pastumti planą prie šio krano") + others.map { "Antras taškas su kranu ${it.id} (nustatyti šiaurę)" }
                android.app.AlertDialog.Builder(this).setTitle("Planas jau pririštas")
                    .setItems(items.toTypedArray()) { _, w ->
                        if (w == 0) { one(); return@setItems }
                        val o = others[w - 1]; val uo = PhotoPlan.uvOf(o.lat, o.lon) ?: return@setItems
                        val ratio = PhotoPlan.anchorTwo(this, uo, doubleArrayOf(o.lat, o.lon), uv, ll); craneEdit?.close()
                        NorthLog.add(this, "Plano šiaurė: kranas ${o.id} + kranas ${c.id} (koordinatės) – plano viršus %.1f° (%s), mastelio skirtumas %+.2f %%".format(Locale.US, PhotoPlan.rot, Geo.compassName(PhotoPlan.rot), (ratio - 1) * 100))
                        say("Pririšta dviem kranais: plano viršus %.1f° (%s), mastelio skirtumas %+.1f %%".format(Locale.US, PhotoPlan.rot, Geo.compassName(PhotoPlan.rot), (ratio - 1) * 100))
                    }.setNegativeButton("Atšaukti", null).show()
            }.setNegativeButton("Atšaukti", null).show()
    }

    private fun showCraneMore(c: Crane3D.C): List<Triple<String, Boolean, () -> Unit>> {
        val (ci, _) = craneCtx()
        val l = ArrayList<Triple<String, Boolean, () -> Unit>>()
        val hm = java.text.SimpleDateFormat("HH:mm", Locale.US)
        fun dist(la: Double, lo: Double) = "%.0f m nuo krano".format(Locale.US, Crane3D.distTo(c, la, lo))
        // krano (bokšto centro) koordinatės – kuriomis jis pririštas; bakstelėjus nukopijuojamos
        val pp = Crane3D.posOf(c); val coord = "%.7f, %.7f".format(Locale.US, pp[0], pp[1])
        l.add(Triple(if (PhotoPlan.pinned) "Pririšti iš naujo koordinatėmis…" else "Pririšti koordinatėmis (įvesti / įklijuoti)…", false) { pinCrane(c) })
        if (PhotoPlan.pinned) l.add(Triple("Koordinatės: $coord (nukopijuoti)", false) {
            (getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Kranas ${c.id}", coord))
            android.widget.Toast.makeText(this, "Nukopijuota: $coord", android.widget.Toast.LENGTH_SHORT).show() })
        if (!PosFilter.yLat.isNaN()) {
            val la = PosFilter.yLat; val lo = PosFilter.yLon
            l.add(Triple("Į paskutinį geltoną tašką (${hm.format(java.util.Date(PosFilter.yFrom))}–${hm.format(java.util.Date(PosFilter.yTo))}, ${dist(la, lo)})", false) { craneMove(c, la, lo, "į geltoną tašką") })
        }
        l.add(Triple("Ištrinti kraną", true) { craneEdit?.close(); Crane3D.remove(c.id); Crane3D.save(this) })
        return l
    }
}
