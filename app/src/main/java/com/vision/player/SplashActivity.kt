package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Abertura: logo + versão. Verifica a internet antes de seguir. */
class SplashActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        Session.reset()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.BLACK)
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        root.addView(logo, LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.WRAP_CONTENT))
        val ver = TextView(this)
        ver.text = "Versão " + versionName()
        ver.textSize = 20f
        ver.setTextColor(Color.parseColor("#BBBBBB"))
        ver.gravity = Gravity.CENTER
        ver.setPadding(0, dp(12), 0, 0)
        root.addView(ver)
        setContentView(root)

        val t0 = System.currentTimeMillis()
        Thread {
            val ok = Net.online(this)
            val wait = 2200L - (System.currentTimeMillis() - t0)
            if (wait > 0) {
                try { Thread.sleep(wait) } catch (e: InterruptedException) {}
            }
            runOnUiThread {
                if (!isFinishing) {
                    if (ok) next() else noNet()
                }
            }
        }.start()
    }

    private fun next() {
        if (Store.server.isEmpty()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        val home = Intent(this, HomeActivity::class.java)
        val mode = Store.str("lastMode")
        if (!Store.homeOn && (mode == "live" || mode == "fav")) {
            // Página Inicial desligada: abre direto no último canal (a Página Inicial fica por baixo, para o "voltar")
            val play = Intent(this, PlayerActivity::class.java).putExtra("mode", mode)
            startActivities(arrayOf(home, play))
        } else {
            startActivity(home)
        }
        finish()
    }

    private fun noNet() {
        vpDialog("Aviso ⚠️", "Sem Conexão com a Internet", false,
            Pair<String, () -> Unit>("Fechar", { finishAffinity() }))
    }
}
