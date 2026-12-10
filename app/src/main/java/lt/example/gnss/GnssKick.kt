package lt.example.gnss

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * Sustingusio lusto perkrovimas: vietos nustatymas trumpam (RESTART_MS) išjungiamas ir vėl įjungiamas – lustas iš naujo skaičiuoja vietą.
 * 2026-12-10 planšetė: „delete_aiding_data“ programoms Android ignoruoja; GPS užklausų atsisakymas 6 s lusto neperkrauna (vieta ta pati);
 * vietos nustatymo išjungimas / įjungimas – perkrauna kaskart. Reikia leidimo WRITE_SECURE_SETTINGS, kurį vieną kartą suteikia adb:
 *   adb shell pm grant lt.example.gnss android.permission.WRITE_SECURE_SETTINGS
 * Be jo žadinama nebus. Jei programa nutrūktų vietai esant išjungtai – grąžinama paleidus (recover).
 */
object GnssKick {
    const val RESTART_MS = 6_000L
    private const val PREF = "gnss_kick"
    private val main = Handler(Looper.getMainLooper())
    @Volatile var restarting = false; private set
    @Volatile var lastMs = 0L; private set

    fun allowed(ctx: Context) = ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    fun kick(ctx0: Context, now: Long): Boolean {
        val ctx = ctx0.applicationContext
        if (restarting || !allowed(ctx)) return false
        val cr = ctx.contentResolver
        val mode = try { Settings.Secure.getInt(cr, Settings.Secure.LOCATION_MODE) } catch (_: Exception) { return false }
        if (mode == Settings.Secure.LOCATION_MODE_OFF) return false
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("restore", mode).commit()
        val ok = try { Settings.Secure.putInt(cr, Settings.Secure.LOCATION_MODE, Settings.Secure.LOCATION_MODE_OFF) } catch (_: Exception) { false }
        if (!ok) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove("restore").apply(); return false }
        restarting = true; lastMs = now
        main.postDelayed({ recover(ctx); restarting = false }, RESTART_MS)
        return true
    }

    /** Grąžina vietos nustatymą, jei jis liko išjungtas po žadinimo. */
    @Suppress("DEPRECATION")
    fun recover(ctx0: Context) {
        val ctx = ctx0.applicationContext
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val mode = p.getInt("restore", -1)
        if (mode < 0) return
        try { Settings.Secure.putInt(ctx.contentResolver, Settings.Secure.LOCATION_MODE, mode) } catch (_: Exception) {}
        p.edit().remove("restore").apply()
    }
}
