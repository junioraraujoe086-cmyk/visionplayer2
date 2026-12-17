package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Tela de abertura: logo e, embaixo, a versão do aplicativo. */
class SplashActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.BLACK)
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        root.addView(logo, LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.WRAP_CONTENT))
        val v = TextView(this)
        v.text = "Versão $APP_VERSION"
        v.textSize = 20f
        v.setTextColor(Color.GRAY)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(12), 0, 0)
        root.addView(v)
        setContentView(root)
        h.postDelayed({
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }, 2000)
    }

    override fun onDestroy() { super.onDestroy(); h.removeCallbacksAndMessages(null) }
}
