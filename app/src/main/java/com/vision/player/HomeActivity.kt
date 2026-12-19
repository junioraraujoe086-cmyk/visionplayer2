package com.vision.player

import android.app.Activity
import android.content.Intent
import android.content.Context
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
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
    private lateinit var netIcon: NetIcon
    private lateinit var netTv: TextView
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

    @Suppress("DEPRECATION")
    private fun updateNet() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val n = cm.activeNetwork
            val caps = if (n == null) null else cm.getNetworkCapabilities(n)
            when {
                caps == null -> { netIcon.set(0, 0); netTv.text = "Sem rede"; netTv.setTextColor(Color.parseColor("#FF3B30")) }
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> { netIcon.set(2, 0); netTv.text = "Cabo"; netTv.setTextColor(Color.parseColor("#BBBBBB")) }
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                    val lv = WifiManager.calculateSignalLevel(wm.connectionInfo.rssi, 4)
                    netIcon.set(1, lv)
                    netTv.text = when (lv) { 0 -> "Wi-Fi fraco"; 1 -> "Wi-Fi fraco"; 2 -> "Wi-Fi bom"; else -> "Wi-Fi forte" }
                    netTv.setTextColor(Color.parseColor("#BBBBBB"))
                }
                else -> { netIcon.set(1, 3); netTv.text = "Conectado"; netTv.setTextColor(Color.parseColor("#BBBBBB")) }
            }
        } catch (e: Exception) { }
    }

    private val netTick = object : Runnable {
        override fun run() { updateNet(); h.postDelayed(this, 4000L) }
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
        val a = btn("ASSISTIR TV", 28f, radius = 28, icon = R.drawable.ic_tv) { go("live") }
        val f = btn("FAVORITOS", 28f, radius = 28, icon = R.drawable.ic_heart) { go("fav") }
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
        // Sinal de Wi-Fi / cabo no canto superior esquerdo
        netIcon = NetIcon(this)
        netTv = TextView(this)
        netTv.textSize = 18f
        netTv.setTextColor(Color.parseColor("#BBBBBB"))
        netTv.setPadding(dp(10), 0, 0, 0)
        val net = LinearLayout(this)
        net.gravity = Gravity.CENTER_VERTICAL
        net.addView(netIcon, LinearLayout.LayoutParams(dp(46), dp(46)))
        net.addView(netTv)
        val nl = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START)
        nl.topMargin = dp(18)
        nl.leftMargin = dp(36)
        frame.addView(net, nl)
        setContentView(frame)
        a.requestFocus()
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { warn.visibility = View.VISIBLE } }
        }.start()
    }

    private var exitDlg: Dialog? = null

    // Voltar na página inicial: pergunta se quer sair
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK || e.keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0 && exitDlg?.isShowing != true) {
                exitDlg = vpDialog("", "Deseja Sair do Aplicativo ?", true,
                    Pair<String, () -> Unit>("Sim", { Session.reset(); finishAffinity() }),
                    Pair<String, () -> Unit>("Não", { }))
            }
            return true
        }
        return super.dispatchKeyEvent(e)
    }

    override fun onResume() { super.onResume(); h.removeCallbacks(tick); h.post(tick); h.removeCallbacks(netTick); h.post(netTick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick); h.removeCallbacks(netTick) }
}
