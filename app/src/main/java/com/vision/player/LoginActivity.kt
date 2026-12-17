package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class LoginActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val splash = LinearLayout(this)
        splash.orientation = LinearLayout.VERTICAL
        splash.gravity = Gravity.CENTER
        splash.setBackgroundColor(Color.BLACK)
        val logo = ImageView(this); logo.setImageResource(R.drawable.logo); logo.adjustViewBounds = true
        splash.addView(logo, LinearLayout.LayoutParams(dp(340), LinearLayout.LayoutParams.WRAP_CONTENT))
        val version = TextView(this); version.text = "Versão 1.2"; version.textSize = 18f
        version.setTextColor(Color.GRAY); version.gravity = Gravity.CENTER
        val vlp = LinearLayout.LayoutParams(-1, -2); vlp.topMargin = dp(10); splash.addView(version, vlp)
        setContentView(splash)
        handler.postDelayed({
            if (!hasInternet()) {
                AlertDialog.Builder(this).setTitle("Aviso ⚠️")
                    .setMessage("Sem Conexão com a Internet")
                    .setCancelable(false)
                    .setPositiveButton("Fechar") { _, _ -> finishAffinity() }.show()
            } else if (Store.server.isNotEmpty()) {
                startActivity(Intent(this, HomeActivity::class.java)); finish()
            } else showLogin()
        }, 850)
    }

    private fun hasInternet(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun showLogin() {
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER; root.setBackgroundColor(Color.BLACK)
        val logo = ImageView(this); logo.setImageResource(R.drawable.logo); logo.adjustViewBounds = true
        root.addView(logo, LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT))
        val version = TextView(this); version.text = "Versão 1.2"; version.textSize = 15f
        version.setTextColor(Color.GRAY); version.gravity = Gravity.CENTER
        root.addView(version)
        fun field(h: String, pw: Boolean): EditText {
            val e = EditText(this); e.hint = h; e.textSize = 20f
            e.setTextColor(Color.WHITE); e.setHintTextColor(Color.GRAY)
            e.inputType = if (pw) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
            e.setSingleLine()
            val lp = LinearLayout.LayoutParams(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT); lp.topMargin = dp(6)
            root.addView(e, lp); return e
        }
        val sv = field("Servidor (ex: http://servidor.com:8080)", false)
        val us = field("Usuário", false); val pw = field("Senha", true)
        val st = TextView(this); st.textSize = 20f; st.gravity = Gravity.CENTER; root.addView(st)
        val lp = LinearLayout.LayoutParams(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT); lp.topMargin = dp(14)
        root.addView(btn("ENTRAR", 22f) {
            val s = Api.fix(sv.text.toString()); val u = us.text.toString().trim(); val p = pw.text.toString()
            if (sv.text.isBlank() || u.isEmpty() || p.isEmpty()) {
                st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Preencha servidor, usuário e senha."; return@btn
            }
            st.setTextColor(Color.WHITE); st.text = "Entrando..."
            Thread {
                try {
                    Store.server = s; Store.user = u; Store.pass = p; Api.auth()
                    runOnUiThread { startActivity(Intent(this, HomeActivity::class.java)); finish() }
                } catch (ex: Exception) {
                    Store.server = ""
                    runOnUiThread { st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Não foi possível entrar. Verifique os dados." }
                }
            }.start()
        }, lp)
        setContentView(root)
    }

    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
