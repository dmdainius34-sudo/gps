package lt.example.prijungti

import android.app.Activity
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * „Prijungti“: viena piktograma – paspaudus paleidžia Termux skriptą ~/prijungti.sh (Termux RUN_COMMAND) ir parodo rezultatą.
 * Planšetėje skriptas prijungia telefoną per adb (adball.sh), telefone – kas ten įrašyta.
 * Vienkartinė sąranka: Termux ~/.termux/termux.properties: allow-external-apps=true ir leidimas „Run commands in Termux“.
 */
class MainActivity : Activity() {
    private lateinit var out: TextView
    private lateinit var again: Button

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        val dp = resources.displayMetrics.density
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(0xFF101418.toInt())
        val pad = (24 * dp).toInt()
        root.setPadding(pad, pad, pad, pad)
        out = TextView(this)
        out.textSize = 18f
        out.setTextColor(Color.WHITE)
        out.gravity = Gravity.CENTER
        root.addView(out)
        again = Button(this)
        again.text = "Dar kartą"
        again.isAllCaps = false
        again.setOnClickListener { run() }
        root.addView(again)
        setContentView(root)
        @Suppress("DEPRECATION")
        root.setOnApplyWindowInsetsListener { v, ins ->
            v.setPadding(ins.systemWindowInsetLeft + pad, ins.systemWindowInsetTop + pad, ins.systemWindowInsetRight + pad, ins.systemWindowInsetBottom + pad)
            ins
        }
        root.requestApplyInsets()
        if (checkSelfPermission("com.termux.permission.RUN_COMMAND") != PackageManager.PERMISSION_GRANTED) {
            out.text = "Leiskite „Run commands in Termux“"
            requestPermissions(arrayOf("com.termux.permission.RUN_COMMAND"), 1)
        } else run()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        if (r.isNotEmpty() && r[0] == PackageManager.PERMISSION_GRANTED) run()
        else out.text = "Nėra leidimo „Run commands in Termux“ (Nustatymai → Programos → Prijungti → Leidimai)"
    }

    private fun run() {
        out.text = "Jungiamasi…"
        val home = "/data/data/com.termux/files/home"
        val i = Intent()
        i.setComponent(ComponentName("com.termux", "com.termux.app.RunCommandService"))
        i.setAction("com.termux.RUN_COMMAND")
        i.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
        i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-l", "$home/prijungti.sh"))
        i.putExtra("com.termux.RUN_COMMAND_WORKDIR", home)
        i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        val back = Intent(this, MainActivity::class.java)
        back.putExtra("termux_result", true)
        val pi = PendingIntent.getActivity(this, 7, back, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        i.putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pi)
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } catch (e: Exception) {
            out.text = "Termux nepaleistas: ${e.message}\n\nTermux: ~/.termux/termux.properties → allow-external-apps=true, tada paleiskite Termux iš naujo."
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val r = intent.getBundleExtra("result")
        if (r != null) {
            val so = r.getString("stdout", "").trim()
            val se = r.getString("stderr", "").trim()
            val ec = r.getInt("exitCode", -1)
            val em = r.getString("errmsg", "")
            out.text = (if (so.isNotEmpty()) so else if (se.isNotEmpty()) se else if (!em.isNullOrEmpty()) em else "(be išvesties)") + (if (ec != 0) "\n\nklaida: $ec" else "")
        }
    }
}
