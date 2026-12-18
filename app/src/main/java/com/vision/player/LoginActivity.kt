package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class LoginActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        if (Store.server.isNotEmpty()) {
            startActivity(Intent(this, HomeActivity::class.java)); finish(); return
        }
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.gravity = Gravity.CENTER
        outer.setPadding(dp(20), dp(12), dp(20), dp(12))

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        outer.addView(logo, LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.WRAP_CONTENT))

        // Quadro verde arredondado, fundo preto
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setPadding(dp(32), dp(18), dp(32), dp(20))
        val bg = GradientDrawable()
        bg.setColor(Color.BLACK)
        bg.cornerRadius = dp(28).toFloat()
        bg.setStroke(dp(3), LIME)
        card.background = bg

        val title = TextView(this)
        title.text = "Bem vindo"
        title.textSize = 34f
        title.setTextColor(LIME)
        title.setTypeface(null, Typeface.BOLD)
        title.gravity = Gravity.CENTER
        card.addView(title)
        val sub = TextView(this)
        sub.text = "Entre com seus Dados"
        sub.textSize = 20f
        sub.setTextColor(LIME)
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, 0, 0, dp(6))
        card.addView(sub)

        fun field(label: String, hint: String, type: Int, last: Boolean): EditText {
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            val lb = TextView(this)
            lb.text = label
            lb.textSize = 22f
            lb.setTextColor(LIME)
            lb.setTypeface(null, Typeface.BOLD)
            row.addView(lb, LinearLayout.LayoutParams(dp(120), LinearLayout.LayoutParams.WRAP_CONTENT))
            val e = vpField(hint, type)
            e.imeOptions = if (last) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
            row.addView(e, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(10)
            card.addView(row, lp)
            return e
        }
        val sv = field("URL :", "http://servidor.com:8080", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI, false)
        val us = field("Usuário :", "Seu usuário", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, false)
        val pw = field("Senha :", "Sua senha", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, true)

        val st = TextView(this)
        st.textSize = 20f
        st.gravity = Gravity.CENTER
        st.setPadding(0, dp(8), 0, 0)
        card.addView(st)

        fun enter() {
            val s = Api.fix(sv.text.toString())
            val u = us.text.toString().trim()
            val p = pw.text.toString()
            if (sv.text.isBlank() || u.isEmpty() || p.isEmpty()) {
                st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Preencha URL, usuário e senha."
                return
            }
            st.setTextColor(LIME); st.text = "Entrando..."
            spin(true)
            Thread {
                try {
                    Store.server = s; Store.user = u; Store.pass = p
                    Api.auth()
                    runOnUiThread { spin(false); startActivity(Intent(this, HomeActivity::class.java)); finish() }
                } catch (ex: Exception) {
                    Store.server = ""
                    runOnUiThread { spin(false); st.setTextColor(Color.parseColor("#FF3B30")); st.text = "Não foi possível entrar. Verifique os dados." }
                }
            }.start()
        }
        pw.setOnEditorActionListener { _, _, _ -> enter(); true }

        val lp = LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(10)
        card.addView(btn("ENTRAR", 24f, radius = 20, padV = 10) { enter() }, lp)

        outer.addView(card, LinearLayout.LayoutParams(dp(640), LinearLayout.LayoutParams.WRAP_CONTENT))

        val sc = ScrollView(this)
        sc.setBackgroundColor(Color.BLACK)
        sc.isFillViewport = true
        sc.addView(outer, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        setContentView(sc)
        sv.requestFocus()
    }
}
