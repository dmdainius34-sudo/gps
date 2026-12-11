package lt.example.gnss

import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build

/**
 * Paleidimo ikona ir paleidimo animacija pagal paros laiką: dieną (Saulė virš horizonto) – J (dienos dangus, Saulė),
 * naktį ir sutemus – D (naktinis dangus, Šiaurinė žvaigždė). Ikona – du activity-alias (LauncherDay / LauncherNight), perjungiami tik kai
 * Vault išeina į foną (onStop), su DONT_KILL_APP; paleidimo animacija – Android 13+ setSplashScreenTheme (galioja kitam paleidimui).
 * Saulės aukštis – SunCal.sunAzEl paskutinėje Vault vietoje (jei jos nėra – Vilnius).
 */
object DayIcon {
    @Volatile var lastDay: Boolean? = null; private set

    fun isDay(ms: Long = System.currentTimeMillis()): Boolean {
        val p = try { LiveRtk.selfPos(ms) } catch (_: Throwable) { null }
        val lat = p?.get(0) ?: 54.74; val lon = p?.get(1) ?: 25.25
        return SunCal.sunAzEl(ms, lat, lon).second > -0.27   // regimasis aukštis jau su refrakcija; −0,27° – Saulės viršutinis kraštas ties horizontu
    }

    fun apply(a: Activity) {
        val day = try { isDay() } catch (_: Throwable) { return }
        lastDay = day
        val pm = a.packageManager
        val dayC = ComponentName(a, "lt.example.gnss.LauncherDay"); val nightC = ComponentName(a, "lt.example.gnss.LauncherNight")
        fun on(c: ComponentName) = pm.getComponentEnabledSetting(c).let {
            it == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (it == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && c == nightC) }
        try {
            // pirmiau įjungiama nauja, tada išjungiama sena – kad nė akimirkos nebūtų be paleidimo ikonos
            val want = if (day) dayC else nightC; val other = if (day) nightC else dayC
            if (!on(want)) pm.setComponentEnabledSetting(want, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            if (on(other)) pm.setComponentEnabledSetting(other, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 33) try {
            a.splashScreen.setSplashScreenTheme(if (day) R.style.Theme_GnssApp_Day else R.style.Theme_GnssApp)
        } catch (_: Exception) {}
    }
}
