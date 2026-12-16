package lt.example.projektai

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Objektai (statybvietės): kiekvienas – pavadinimas, plano nuotrauka su masteliu / pririšimu (PhotoPlan) ir kranai (Crane3D).
 * Saugoma files/objects/<id>/plan.png + meta.json. Aktyvus objektas – tas, kurio planas ir kranai dabar programoje;
 * prieš perjungiant jo būsena įrašoma atgal.
 */
object ObjectStore {
    /** anchored – pririštas prie koordinačių (📍) – tai jau „objektas“ žemėlapyje; nepririštas – „projektas“. */
    class Obj(val id: String, val name: String, val created: Long, val anchored: Boolean)

    private fun root(ctx: Context) = File(ctx.filesDir, "objects").apply { mkdirs() }
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("objects", Context.MODE_PRIVATE)
    fun activeId(ctx: Context): String? = prefs(ctx).getString("active", null)?.takeIf { File(root(ctx), it).exists() }
    fun activeName(ctx: Context): String? = activeId(ctx)?.let { id -> list(ctx).firstOrNull { it.id == id }?.name }

    fun list(ctx: Context): List<Obj> = (root(ctx).listFiles() ?: emptyArray()).filter { it.isDirectory }.mapNotNull { d ->
        try { val m = JSONObject(File(d, "meta.json").readText())
            val anc = m.optJSONObject("photoplan")?.optJSONObject("anchored")?.optString("v")?.toIntOrNull() ?: 0
            Obj(d.name, m.optString("name", d.name), m.optLong("created", 0L), anc > 0) } catch (_: Exception) { null }
    }.sortedBy { it.name.lowercase() }

    /** Dabartinę būseną (plano nuotrauka, jos nustatymai, kranai) įrašyti į aktyvų objektą. */
    @Synchronized fun saveCurrent(ctx: Context) {
        val id = activeId(ctx) ?: return
        val d = File(root(ctx), id)
        try {
            val plan = File(ctx.filesDir, "photoplan.png")
            if (plan.exists()) plan.copyTo(File(d, "plan.png"), overwrite = true)
            val m = try { JSONObject(File(d, "meta.json").readText()) } catch (_: Exception) { JSONObject() }
            val pp = JSONObject()
            for ((k, v) in ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE).all) pp.put(k, JSONObject().put("t", v?.javaClass?.simpleName ?: "").put("v", v.toString()))
            m.put("photoplan", pp)
            Crane3D.save(ctx)
            m.put("cranes", ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE).getString("list", "[]"))
            m.put("saved", System.currentTimeMillis())
            File(d, "meta.json").writeText(m.toString())
        } catch (_: Exception) {}
    }

    /** Naujas objektas (dabartinis išsaugomas); naujas – be plano ir be kranų. Grąžina id. */
    @Synchronized fun create(ctx: Context, name: String): String {
        saveCurrent(ctx)
        val id = System.currentTimeMillis().toString()
        val d = File(root(ctx), id).apply { mkdirs() }
        File(d, "meta.json").writeText(JSONObject().put("name", name).put("created", System.currentTimeMillis()).toString())
        prefs(ctx).edit().putString("active", id).apply()
        // tuščias planas ir kranų sąrašas
        File(ctx.filesDir, "photoplan.png").delete()
        ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE).edit().clear().apply()
        PhotoPlan.load(ctx)
        Crane3D.list = emptyList(); Crane3D.save(ctx)
        return id
    }

    /** Atidaryti objektą: dabartinis išsaugomas, šio planas ir kranai įkeliami. */
    @Synchronized fun open(ctx: Context, id: String): Boolean {
        if (id == activeId(ctx)) return true
        val d = File(root(ctx), id); if (!d.exists()) return false
        saveCurrent(ctx)
        val m = try { JSONObject(File(d, "meta.json").readText()) } catch (_: Exception) { return false }
        val plan = File(d, "plan.png"); val cur = File(ctx.filesDir, "photoplan.png")
        if (plan.exists()) plan.copyTo(cur, overwrite = true) else cur.delete()
        val e = ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE).edit().clear()
        m.optJSONObject("photoplan")?.let { pp ->
            for (k in pp.keys()) { val o = pp.getJSONObject(k); val v = o.optString("v")
                when (o.optString("t")) {
                    "Integer" -> e.putInt(k, v.toInt()); "Long" -> e.putLong(k, v.toLong()); "Float" -> e.putFloat(k, v.toFloat())
                    "Boolean" -> e.putBoolean(k, v.toBoolean()); else -> e.putString(k, v)
                } }
        }
        e.commit()
        PhotoPlan.load(ctx)
        ctx.getSharedPreferences("crane3d", Context.MODE_PRIVATE).edit().putString("list", m.optString("cranes", "[]")).putBoolean("models_v2", true).commit()
        Crane3D.load(ctx)
        prefs(ctx).edit().putString("active", id).apply()
        return true
    }

    fun rename(ctx: Context, id: String, name: String) {
        val f = File(File(root(ctx), id), "meta.json")
        try { val m = JSONObject(f.readText()); m.put("name", name); f.writeText(m.toString()) } catch (_: Exception) {}
    }

    fun delete(ctx: Context, id: String) {
        File(root(ctx), id).deleteRecursively()
        if (prefs(ctx).getString("active", null) == id) prefs(ctx).edit().remove("active").apply()
    }

    /** Visi objektai / projektai į vieną ZIP (objects/<id>/meta.json, plan.png) – perkelti į kitą įrenginį. Grąžina objektų skaičių. */
    @Synchronized fun exportZip(ctx: Context, out: java.io.OutputStream): Int {
        saveCurrent(ctx)
        var n = 0
        java.util.zip.ZipOutputStream(out).use { z ->
            for (d in (root(ctx).listFiles() ?: emptyArray()).filter { it.isDirectory && File(it, "meta.json").exists() }) {
                for (f in d.listFiles() ?: emptyArray()) {
                    if (!f.isFile) continue
                    z.putNextEntry(java.util.zip.ZipEntry("objects/${d.name}/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
                }
                n++
            }
        }
        return n
    }

    /**
     * Objektai iš ZIP (exportZip): pridedami prie esamų (niekas neištrinama). Jei toks id jau yra – gaunamas naujas id,
     * pavadinimas lieka. Grąžina įkeltų objektų skaičių.
     */
    @Synchronized fun importZip(ctx: Context, input: java.io.InputStream): Int {
        val files = HashMap<String, HashMap<String, ByteArray>>()
        java.util.zip.ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val parts = e.name.split('/')
                if (!e.isDirectory && parts.size == 3 && parts[0] == "objects" && parts[2] in setOf("meta.json", "plan.png")
                    && parts[1].matches(Regex("[A-Za-z0-9_-]+"))) files.getOrPut(parts[1]) { HashMap() }[parts[2]] = z.readBytes()
            }
        }
        var n = 0; var seq = 0
        for ((id0, fs) in files) {
            val meta = fs["meta.json"] ?: continue
            try { JSONObject(String(meta)) } catch (_: Exception) { continue }
            var id = id0
            while (File(root(ctx), id).exists()) id = (System.currentTimeMillis() + (seq++)).toString()
            val d = File(root(ctx), id).apply { mkdirs() }
            for ((nm, b) in fs) File(d, nm).writeBytes(b)
            n++
        }
        return n
    }

    /** Pirmą kartą: jei plano nuotrauka jau yra, bet objektų nėra – ji tampa objektu (pavadinimas – failo vardas). */
    fun migrate(ctx: Context) {
        if (list(ctx).isNotEmpty() || !File(ctx.filesDir, "photoplan.png").exists()) return
        PhotoPlan.load(ctx)
        val id = System.currentTimeMillis().toString()
        val d = File(root(ctx), id).apply { mkdirs() }
        File(d, "meta.json").writeText(JSONObject().put("name", PhotoPlan.name.substringBeforeLast('.').ifBlank { "Objektas" }).put("created", System.currentTimeMillis()).toString())
        prefs(ctx).edit().putString("active", id).apply()
        saveCurrent(ctx)
    }
}
