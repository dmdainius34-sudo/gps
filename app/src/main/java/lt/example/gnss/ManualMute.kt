package lt.example.gnss

import android.content.Context

/**
 * Rankinis palydovo užtildymas (C/N0 grafike – jungikliai pagal sistemą, palydovo kortelėje – mygtukas): užtildytas palydovas
 * neįtraukiamas į programos padėtį, kol vėl įjungiamas. Raktas – kaip palydovų sąraše („GPS12“, „BDS37“); C/N0 grafike tildoma
 * ir atskira juosta („GPS12/L5“) – tada kita to palydovo juosta lieka naudojama. Išsaugoma.
 */
object ManualMute {
    @Volatile var keys: Set<String> = emptySet()
        private set
    private var ctx: Context? = null

    fun load(c: Context) {
        ctx = c.applicationContext
        keys = c.getSharedPreferences("manual_mute", Context.MODE_PRIVATE).getStringSet("keys", emptySet())?.toSet() ?: emptySet()
    }

    /** Juostos raktas: „GPS12/L1“ (L1 / E1 / B1 / G1) arba „GPS12/L5“ (L5 / E5a / B2a). */
    fun bandKey(key: String, l5: Boolean) = key + if (l5) "/L5" else "/L1"

    /** Visas palydovas užtildytas: senas viso palydovo raktas arba užtildytos abi juostos. */
    fun has(key: String) = key in keys || (bandKey(key, false) in keys && bandKey(key, true) in keys)

    /** Viena juosta užtildyta (pati arba visas palydovas). */
    fun hasBand(key: String, l5: Boolean) = key in keys || bandKey(key, l5) in keys

    /** Visas palydovas (palydovo kortelė): juostų raktai išvalomi, kad liktų viena būsena. */
    @Synchronized fun set(key: String, muted: Boolean) {
        keys = (keys - key - bandKey(key, false) - bandKey(key, true)).let { if (muted) it + key else it }
        save()
    }

    /** Viena juosta (C/N0 grafiko jungikliai): senas viso palydovo raktas išskaidomas į abi juostas, tada keičiama tik ši. */
    @Synchronized fun setBand(key: String, l5: Boolean, muted: Boolean) {
        var k = keys
        if (key in k) k = k - key + bandKey(key, false) + bandKey(key, true)
        k = if (muted) k + bandKey(key, l5) else k - bandKey(key, l5)
        keys = k
        save()
    }

    private fun save() {
        ctx?.getSharedPreferences("manual_mute", Context.MODE_PRIVATE)?.edit()?.putStringSet("keys", keys)?.apply()
    }
}
