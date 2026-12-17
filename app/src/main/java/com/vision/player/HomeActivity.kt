package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class HomeActivity : Activity() {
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
            val l = LinearLayout.LayoutParams(0, dp(150), 1f)
            l.setMargins(dp(10), dp(10), dp(10), dp(10))
            return l
        }
        val a = btn("AO VIVO", 34f) { go("live") }
        val f = btn("FAVORITOS", 34f) { go("fav") }
        val row = LinearLayout(this)
        row.addView(a, lp())
        row.addView(f, lp())
        root.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val sl = LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT)
        sl.topMargin = dp(10)
        root.addView(btn("Configurações", 20f) { askPin { startActivity(Intent(this, SettingsActivity::class.java)) } }, sl)
        setContentView(root)
        a.requestFocus()
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { warn.visibility = View.VISIBLE } }
        }.start()
    }
}
