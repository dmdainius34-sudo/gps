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

    fun show(ctx: Context) {
        val tv = android.widget.TextView(ctx).apply { text = text(ctx); textSize = 14f; setTextIsSelectable(true)
            val p = (16 * ctx.resources.displayMetrics.density).toInt(); setPadding(p, p / 2, p, p / 2) }
        android.app.AlertDialog.Builder(ctx).setTitle("Šiaurės žurnalas")
            .setView(android.widget.ScrollView(ctx).apply { addView(tv) })
            .setPositiveButton("Uždaryti", null).show()
    }
}
