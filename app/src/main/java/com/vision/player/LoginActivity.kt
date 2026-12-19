package com.vision.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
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

        // Fundo: preto, com o verde subindo de baixo (como no exemplo)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.HORIZONTAL
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.BLACK, Color.BLACK, Color.BLACK, Color.parseColor("#455A00"))
        )

        // ---- Lado esquerdo: logo ----
        val left = FrameLayout(this)
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.logo)
        logo.adjustViewBounds = true
        left.addView(logo, FrameLayout.LayoutParams(dp(240), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))

        // ---- Lado direito: formulário ----
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
        col.setPadding(dp(30), dp(14), dp(50), dp(14))

        val title = TextView(this)
        title.text = "Bem-vindo"
        title.textSize = 44f
        title.setTextColor(LIME)
        title.setTypeface(null, Typeface.BOLD)
        title.gravity = Gravity.CENTER
        col.addView(title)
        val sub = TextView(this)
        sub.text = "Insira os Dados do seu Login"
        sub.textSize = 21f
        sub.setTextColor(LIME)
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, 0, 0, dp(10))
        col.addView(sub)

        // Campo: moldura arredondada + desenho verde + texto (fica verde e grosso quando selecionado)
        fun field(icon: Int, hint: String, type: Int, last: Boolean): Pair<EditText, LinearLayout> {
            val box = LinearLayout(this)
            box.gravity = Gravity.CENTER_VERTICAL
            box.setPadding(dp(16), 0, dp(12), 0)
            fun paintBox(f: Boolean) {
                val g = GradientDrawable()
                g.setColor(Color.parseColor(if (f) "#14240A" else "#0E0E0E"))
                g.cornerRadius = dp(12).toFloat()
                g.setStroke(dp(if (f) 4 else 2), if (f) LIME else Color.parseColor("#4A4A4A"))
                box.background = g
            }
            paintBox(false)
            val ic = ImageView(this)
            ic.setImageResource(icon)
            box.addView(ic, LinearLayout.LayoutParams(dp(30), dp(30)))
            val e = EditText(this)
            e.background = null
            e.hint = hint
            e.textSize = 20f
            e.setTextColor(Color.WHITE)
            e.setHintTextColor(Color.parseColor("#B8B8B8"))
            e.inputType = type
            e.imeOptions = if (last) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
            e.setPadding(dp(14), 0, dp(8), 0)
            e.setOnFocusChangeListener { _, f -> paintBox(f) }
            box.addView(e, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58))
            lp.topMargin = dp(12)
            col.addView(box, lp)
            return Pair(e, box)
        }

        val txt = InputType.TYPE_CLASS_TEXT
        val nm = field(R.drawable.ic_user_circle, "Nome", txt or InputType.TYPE_TEXT_FLAG_CAP_WORDS, false).first
        val us = field(R.drawable.ic_user, "Usuário", txt or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, false).first
        val (pw, pwBox) = field(R.drawable.ic_lock, "Senha", txt or InputType.TYPE_TEXT_VARIATION_PASSWORD, false)
        val sv = field(R.drawable.ic_globe, "Url  (http://servidor:porta/)", txt or InputType.TYPE_TEXT_VARIATION_URI, true).first
        pw.transformationMethod = PasswordTransformationMethod.getInstance()

        // Olhinho para mostrar/esconder a senha
        val eye = ImageView(this)
        eye.setImageResource(R.drawable.ic_eye_off)
        eye.isFocusable = true
        eye.isClickable = true
        eye.setPadding(dp(6), dp(6), dp(6), dp(6))
        var shown = false
        eye.setOnClickListener {
            shown = !shown
            val pos = pw.selectionStart
            pw.transformationMethod = if (shown) HideReturnsTransformationMethod.getInstance() else PasswordTransformationMethod.getInstance()
            eye.setImageResource(if (shown) R.drawable.ic_eye else R.drawable.ic_eye_off)
            if (pos >= 0) pw.setSelection(pos)
        }
        eye.setOnFocusChangeListener { _, f ->
            if (f) {
                val g = GradientDrawable()
                g.cornerRadius = dp(10).toFloat()
                g.setStroke(dp(2), LIME)
                eye.background = g
            } else eye.background = null
        }
        pwBox.addView(eye, LinearLayout.LayoutParams(dp(38), dp(38)))

        val st = TextView(this)
        st.textSize = 19f
        st.gravity = Gravity.CENTER
        st.setPadding(0, dp(10), 0, 0)

        fun enter() {
            val s = Api.fix(sv.text.toString())
            val u = us.text.toString().trim()
            val p = pw.text.toString()
            if (sv.text.isBlank() || u.isEmpty() || p.isEmpty()) {
                st.setTextColor(RED); st.text = "Preencha usuário, senha e URL."
                return
            }
            st.setTextColor(LIME); st.text = "Entrando..."
            spin(true)
            Thread {
                try {
                    Store.server = s; Store.user = u; Store.pass = p
                    Api.auth()
                    Store.profileName = nm.text.toString().trim()
                    runOnUiThread { spin(false); startActivity(Intent(this, HomeActivity::class.java)); finish() }
                } catch (ex: Exception) {
                    Store.server = ""
                    runOnUiThread { spin(false); st.setTextColor(RED); st.text = "Não foi possível entrar. Verifique os dados." }
                }
            }.start()
        }
        sv.setOnEditorActionListener { _, _, _ -> enter(); true }

        // Botões: Entrar | Sair (contorno e texto verdes)
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER
        val bEnter = btn("Entrar", 24f, radius = 14, padV = 12, limeText = true) { enter() }
        val bExit = btn("Sair", 24f, radius = 14, padV = 12, limeText = true) { finishAffinity() }
        bEnter.setTypeface(null, Typeface.BOLD)
        bExit.setTypeface(null, Typeface.BOLD)
        for (x in listOf(bEnter, bExit)) {
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(dp(8), 0, dp(8), 0)
            row.addView(x, lp)
        }
        val rl = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        rl.topMargin = dp(18)
        col.addView(row, rl)
        col.addView(st)

        val sc = ScrollView(this)
        sc.isFillViewport = true
        sc.addView(col, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        root.addView(sc, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f))
        setContentView(root)
        nm.requestFocus()
    }
}
