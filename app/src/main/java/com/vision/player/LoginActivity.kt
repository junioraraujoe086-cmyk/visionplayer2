package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class LoginActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        if (Store.server.isNotEmpty()) {
            startActivity(Intent(this, HomeActivity::class.java)); finish(); return
        }
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.BLACK)
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        root.addView(logo, LinearLayout.LayoutParams(dp(340), LinearLayout.LayoutParams.WRAP_CONTENT))
        fun field(h: String, pw: Boolean): EditText {
            val e = EditText(this)
            e.hint = h
            e.textSize = 22f
            e.setTextColor(Color.WHITE)
            e.setHintTextColor(Color.GRAY)
            e.inputType = if (pw) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
            e.setSingleLine()
            val lp = LinearLayout.LayoutParams(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(6)
            root.addView(e, lp)
            return e
        }
        val sv = field("Servidor (ex: http://servidor.com:8080)", false)
        val us = field("Usuário", false)
        val pw = field("Senha", true)
        val st = TextView(this)
        st.textSize = 20f
        st.gravity = Gravity.CENTER
        root.addView(st)
        val lp = LinearLayout.LayoutParams(dp(560), LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(14)
        root.addView(btn("ENTRAR", 24f) {
            val s = Api.fix(sv.text.toString())
            val u = us.text.toString().trim()
            val p = pw.text.toString()
            if (sv.text.isBlank() || u.isEmpty() || p.isEmpty()) {
                st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Preencha servidor, usuário e senha."
                return@btn
            }
            st.setTextColor(Color.WHITE); st.text = "Entrando..."
            Thread {
                try {
                    Store.server = s; Store.user = u; Store.pass = p
                    Api.auth()
                    runOnUiThread { startActivity(Intent(this, HomeActivity::class.java)); finish() }
                } catch (ex: Exception) {
                    Store.server = ""
                    runOnUiThread { st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Não foi possível entrar. Verifique os dados." }
                }
            }.start()
        }, lp)
        setContentView(root)
    }
}
