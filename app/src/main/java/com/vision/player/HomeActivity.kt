package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.app.AlertDialog
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var timeTv: TextView
    private lateinit var dateTv: TextView
    private val fmtTime = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
    private val fmtDate = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("pt", "BR"))

    // Atualiza o relógio e agenda a próxima atualização para a virada do minuto
    private val tick = object : Runnable {
        override fun run() {
            val now = Date()
            timeTv.text = fmtTime.format(now)
            dateTv.text = fmtDate.format(now).replaceFirstChar { it.uppercase() }
            h.postDelayed(this, 60_000L - (System.currentTimeMillis() % 60_000L) + 50L)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.BLACK)
        root.setPadding(dp(80), dp(20), dp(80), dp(20))
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        root.addView(logo, LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.WRAP_CONTENT))
        val warn = TextView(this)
        warn.text = "A lista não está funcionando. Contate o seu revendedor."
        warn.setTextColor(Color.parseColor("#FF3B30"))
        warn.textSize = 26f
        warn.gravity = Gravity.CENTER
        warn.visibility = View.GONE
        root.addView(warn)
        fun go(m: String) { startActivity(Intent(this, PlayerActivity::class.java).putExtra("mode", m)) }
        fun lp(): LinearLayout.LayoutParams {
            val l = LinearLayout.LayoutParams(0, dp(125), 1f)
            l.setMargins(dp(10), dp(10), dp(10), dp(10))
            return l
        }
        val a = btn("ASSISTIR TV", 30f, radius = 28, icon = R.drawable.ic_tv) { go("live") }
        val f = btn("FAVORITOS", 30f, radius = 28, icon = R.drawable.ic_heart) { go("fav") }
        val row = LinearLayout(this)
        row.addView(a, lp())
        row.addView(f, lp())
        root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val sl = LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT)
        sl.topMargin = dp(10)
        root.addView(btn("Configurações", 20f) { askPin { startActivity(Intent(this, SettingsActivity::class.java)) } }, sl)

        // Hora e data no canto superior direito (só na tela inicial)
        timeTv = TextView(this)
        timeTv.textSize = 34f
        timeTv.setTextColor(Color.WHITE)
        timeTv.setTypeface(null, android.graphics.Typeface.BOLD)
        timeTv.gravity = Gravity.END
        dateTv = TextView(this)
        dateTv.textSize = 18f
        dateTv.setTextColor(Color.parseColor("#BBBBBB"))
        dateTv.gravity = Gravity.END
        val clock = LinearLayout(this)
        clock.orientation = LinearLayout.VERTICAL
        clock.gravity = Gravity.END
        clock.addView(timeTv)
        clock.addView(dateTv)
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.BLACK)
        frame.addView(root, FrameLayout.LayoutParams(-1, -1))
        val cl = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)
        cl.topMargin = dp(18)
        cl.rightMargin = dp(36)
        frame.addView(clock, cl)
        setContentView(frame)
        a.requestFocus()
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { warn.visibility = View.VISIBLE } }
        }.start()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == KeyEvent.ACTION_UP) {
                val dialog = AlertDialog.Builder(this).setTitle("Deseja Sair do Aplicativo?")
                    .setPositiveButton("Sim") { _, _ -> finishAffinity() }
                    .setNegativeButton("Não", null).show()
                val green = android.graphics.drawable.GradientDrawable().apply {
                    setColor(LIME); cornerRadius = dp(18).toFloat()
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.apply { setTextColor(Color.BLACK); background = green }
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.apply { setTextColor(Color.BLACK); background = green }
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() { super.onResume(); h.removeCallbacks(tick); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }
}
