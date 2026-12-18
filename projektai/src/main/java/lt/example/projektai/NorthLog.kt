package lt.example.projektai

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Šiaurės žurnalas: kada ir kaip nustatyta plano šiaurė ir sukalibruota planšetės kryptis (failas siaure_zurnalas.txt). */
object NorthLog {
    private fun file(ctx: Context) = File(ctx.filesDir, "siaure_zurnalas.txt")

    fun add(ctx: Context, text: String) {
        try {
            val t = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            val proj = ObjectStore.activeName(ctx) ?: PhotoPlan.name
            file(ctx).appendText("$t\t$proj\t$text\n")
        } catch (_: Exception) {}
    }

    /** Naujausi įrašai viršuje. */
    fun text(ctx: Context): String = try {
        val l = file(ctx).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() } ?: emptyList()
        if (l.isEmpty()) "Įrašų dar nėra." else l.asReversed().take(200).joinToString("\n\n") { line ->
            val p = line.split('\t'); if (p.size >= 3) "${p[0]} · ${p[1]}\n${p[2]}" else line }
    } catch (_: Exception) { "Žurnalo perskaityti nepavyko." }

    private fun lines(ctx: Context): MutableList<String> = try { file(ctx).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }?.toMutableList() ?: mutableListOf() } catch (_: Exception) { mutableListOf() }
    private fun write(ctx: Context, l: List<String>) { try { file(ctx).writeText(if (l.isEmpty()) "" else l.joinToString("\n", postfix = "\n")) } catch (_: Exception) {} }

    /** Žurnalas: ilgai palaikius įrašą – ištrinti jį; „Ištrinti viską“ – visus (nustatymai nekeičiami, trinami tik įrašai). */
    fun show(ctx: Context) {
        val dp = ctx.resources.displayMetrics.density
        val box = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.VERTICAL; val p = (16 * dp).toInt(); setPadding(p, p / 2, p, p / 2) }
        var dlg: android.app.AlertDialog? = null
        fun fill() {
            box.removeAllViews()
            val l = lines(ctx)
            if (l.isEmpty()) { box.addView(android.widget.TextView(ctx).apply { text = "Įrašų nėra."; textSize = 14f }); return }
            for (idx in l.indices.reversed()) {
                val p = l[idx].split('\t')
                val tv = android.widget.TextView(ctx).apply {
                    text = if (p.size >= 3) "${p[0]} · ${p[1]}\n${p[2]}" else l[idx]; textSize = 14f
                    setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
                    setOnLongClickListener {
                        android.app.AlertDialog.Builder(ctx).setTitle("Ištrinti šį įrašą?").setMessage(text)
                            .setPositiveButton("Ištrinti") { _, _ -> val cur = lines(ctx); if (idx < cur.size) { cur.removeAt(idx); write(ctx, cur) }; fill() }
                            .setNegativeButton("Atšaukti", null).show(); true }
                }
                box.addView(tv)
            }
        }
        fill()
        dlg = android.app.AlertDialog.Builder(ctx).setTitle("Šiaurės žurnalas (ilgai palaikius – ištrinti)")
            .setView(android.widget.ScrollView(ctx).apply { addView(box) })
            .setPositiveButton("Uždaryti", null)
            .setNeutralButton("Ištrinti viską") { _, _ ->
                android.app.AlertDialog.Builder(ctx).setTitle("Ištrinti visą žurnalą?").setMessage("Nustatyta šiaurė ir kryptis lieka – trinami tik įrašai.")
                    .setPositiveButton("Ištrinti") { _, _ -> write(ctx, emptyList()) }.setNegativeButton("Atšaukti", null).show() }
            .show()
    }
}
