package lt.example.gnss

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Po programos atnaujinimo (adb install -r, APK) Android ją sustabdo – ši žinutė paleidžia ją iš naujo
 * su tais pačiais nustatymais (varnelės, jungikliai išsaugoti); kabinos žemėlapis išvalomas. Leidimas rodyti virš kitų programų leidžia paleisti veiklą iš fono.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // po atnaujinimo kabinos žemėlapis išvalomas (kaip mygtukas „Išvalyti kabinos žemėlapį“) – mokosi iš naujo su nauju kodu
        try {
            CabinMap.load(ctx); CabinMap.clear()
            SignalHeading.mapClean = true
            ctx.getSharedPreferences("sky_cal", Context.MODE_PRIVATE).edit().putBoolean("cabin_clean_v2", true).apply()
        } catch (e: Exception) { android.util.Log.w("GnssApp", "Kabinos žemėlapio išvalymas po atnaujinimo: ${e.message}") }
        try {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        } catch (e: Exception) { android.util.Log.w("GnssApp", "Paleidimas po atnaujinimo: ${e.message}") }
    }
}
