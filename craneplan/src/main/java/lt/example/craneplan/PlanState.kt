package lt.example.craneplan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Vienas kranas plane: padėtis plano paveikslo taškais, modelis, matmenys, strėlės azimutas (° pagal laikrodžio rodyklę nuo plano viršaus). */
class Crane(val id: Int, var x: Double, var y: Double, var model: Int, var jib: Double, var tail: Double,
            var az: Double, var h: Double, var cabR: Boolean) {
    var built: Built? = null
    var key = ""
}

/** Projekto išsaugojimas: paveikslas (plan.png) + kranai ir mastelis (project.json) programos duomenyse. */
object Store {
    private fun img(ctx: Context) = File(ctx.filesDir, "plan.png")
    private fun js(ctx: Context) = File(ctx.filesDir, "project.json")

    fun saveImage(ctx: Context, b: Bitmap) {
        val tmp = File(ctx.filesDir, "plan.tmp")
        tmp.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tmp.renameTo(img(ctx))
    }

    fun save(ctx: Context, name: String, mpp: Double, pdfMmPx: Double, cranes: List<Crane>, nextId: Int) {
        val o = JSONObject()
        o.put("name", name)
        if (!mpp.isNaN()) o.put("mpp", mpp)
        if (!pdfMmPx.isNaN()) o.put("pdfMmPx", pdfMmPx)
        o.put("nextId", nextId)
        val a = JSONArray()
        for (k in cranes) {
            val c = JSONObject()
            c.put("id", k.id); c.put("x", k.x); c.put("y", k.y); c.put("model", k.model)
            c.put("jib", k.jib); c.put("tail", k.tail); c.put("az", k.az); c.put("h", k.h); c.put("cabR", k.cabR)
            a.put(c)
        }
        o.put("cranes", a)
        js(ctx).writeText(o.toString())
    }

    class Loaded(val bmp: Bitmap, val name: String, val mpp: Double, val pdfMmPx: Double, val cranes: List<Crane>, val nextId: Int)

    fun load(ctx: Context): Loaded? {
        if (!img(ctx).exists()) return null
        val b = BitmapFactory.decodeFile(img(ctx).path) ?: return null
        var name = ""; var mpp = Double.NaN; var pdf = Double.NaN; var next = 1
        val list = ArrayList<Crane>()
        try {
            if (js(ctx).exists()) {
                val o = JSONObject(js(ctx).readText())
                name = o.optString("name", "")
                mpp = if (o.has("mpp")) o.getDouble("mpp") else Double.NaN
                pdf = if (o.has("pdfMmPx")) o.getDouble("pdfMmPx") else Double.NaN
                next = o.optInt("nextId", 1)
                val a = o.optJSONArray("cranes")
                if (a != null) for (i in 0 until a.length()) {
                    val c = a.getJSONObject(i)
                    list.add(Crane(c.getInt("id"), c.getDouble("x"), c.getDouble("y"), c.getInt("model").coerceIn(0, Models.all.size - 1),
                        c.getDouble("jib"), c.getDouble("tail"), c.getDouble("az"), c.getDouble("h"), c.optBoolean("cabR", true)))
                }
            }
        } catch (_: Exception) {
        }
        return Loaded(b, name, mpp, pdf, list, next)
    }
}
