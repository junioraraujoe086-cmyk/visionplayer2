package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

val LIME: Int = Color.parseColor("#9BFF00")

fun Context.dp(x: Int): Int = (x * resources.displayMetrics.density).toInt()
fun Context.toast(t: String) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

fun Context.btn(t: String, size: Float = 24f, onClick: () -> Unit): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = size
    v.gravity = Gravity.CENTER
    v.isFocusable = true
    v.isClickable = true
    v.setPadding(dp(24), dp(16), dp(24), dp(16))
    fun paint(f: Boolean) {
        val g = GradientDrawable()
        g.setColor(if (f) LIME else Color.parseColor("#1A1A1A"))
        g.cornerRadius = dp(14).toFloat()
        g.setStroke(dp(2), LIME)
        v.background = g
        v.setTextColor(if (f) Color.BLACK else Color.WHITE)
    }
    paint(false)
    v.setOnFocusChangeListener { _, f -> paint(f) }
    v.setOnClickListener { onClick() }
    return v
}

fun Activity.askPin(ok: () -> Unit) {
    val e = EditText(this)
    e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    e.hint = "Senha"
    AlertDialog.Builder(this).setTitle("Senha das configurações").setView(e)
        .setPositiveButton("OK") { _, _ ->
            if (e.text.toString() == Store.pin) ok() else toast("Senha incorreta")
        }
        .setNegativeButton("Cancelar", null).show()
}
