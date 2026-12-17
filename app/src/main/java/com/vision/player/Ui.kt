package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.VectorDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.LruCache
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

val LIME: Int = Color.parseColor("#9BFF00")

fun Context.dp(x: Int): Int = (x * resources.displayMetrics.density).toInt()
fun Context.toast(t: String) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

/**
 * Botão. radius = arredondamento em dp. icon = drawable (opcional) que aparece à ESQUERDA do texto.
 * Ícones vetoriais são pintados com a cor do texto; imagens PNG ficam como estão.
 */
fun Context.btn(
    t: String, size: Float = 24f, radius: Int = 14, icon: Int = 0,
    accent: Int = LIME, vpad: Int = 16, hpad: Int = 24, onClick: () -> Unit
): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = size
    v.gravity = Gravity.CENTER
    v.isFocusable = true
    v.isClickable = true
    v.setPadding(dp(hpad), dp(vpad), dp(hpad), dp(vpad))
    val ic: Drawable? = if (icon != 0) getDrawable(icon)?.mutate() else null
    if (ic != null) {
        val s = dp((size * 1.5f).toInt())
        ic.setBounds(0, 0, s, s)
        v.setCompoundDrawablesRelative(ic, null, null, null)
        v.compoundDrawablePadding = dp(16)
    }
    fun paint(f: Boolean) {
        val g = GradientDrawable()
        g.setColor(if (f) accent else Color.parseColor("#1A1A1A"))
        g.cornerRadius = dp(radius).toFloat()
        g.setStroke(dp(2), accent)
        v.background = g
        val tc = if (f && accent == LIME) Color.BLACK else Color.WHITE
        v.setTextColor(tc)
        if (ic is VectorDrawable) ic.setTint(tc)
    }
    paint(false)
    v.setOnFocusChangeListener { _, f -> paint(f) }
    v.setOnClickListener { onClick() }
    return v
}

fun Activity.askPin(title: String, pin: String, ok: () -> Unit) {
    val e = EditText(this)
    e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    e.hint = "Senha"
    AlertDialog.Builder(this).setTitle(title).setView(e)
        .setPositiveButton("OK") { _, _ ->
            if (e.text.toString() == pin) ok() else toast("Senha incorreta")
        }
        .setNegativeButton("Cancelar", null).show()
}

/** Janelinha de confirmação (Sim / Não) no mesmo estilo verde e arredondado dos menus. */
fun Activity.confirmDialog(title: String, yes: String, no: String, onYes: () -> Unit) {
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER
    box.setPadding(dp(32), dp(28), dp(32), dp(28))
    val bg = GradientDrawable()
    bg.setColor(Color.parseColor("#111111"))
    bg.cornerRadius = dp(24).toFloat()
    bg.setStroke(dp(2), LIME)
    box.background = bg
    val t = TextView(this)
    t.text = title
    t.textSize = 26f
    t.setTextColor(Color.WHITE)
    t.gravity = Gravity.CENTER
    box.addView(t, LinearLayout.LayoutParams(-1, -2))
    val row = LinearLayout(this)
    val bYes = btn(yes, 22f, radius = 20) { d.dismiss(); onYes() }
    val bNo = btn(no, 22f, radius = 20) { d.dismiss() }
    val lp1 = LinearLayout.LayoutParams(0, -2, 1f)
    lp1.setMargins(dp(8), 0, dp(8), 0)
    val lp2 = LinearLayout.LayoutParams(0, -2, 1f)
    lp2.setMargins(dp(8), 0, dp(8), 0)
    row.addView(bYes, lp1)
    row.addView(bNo, lp2)
    val rl = LinearLayout.LayoutParams(-1, -2)
    rl.topMargin = dp(24)
    box.addView(row, rl)
    d.setContentView(box)
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.show()
    d.window?.setLayout(dp(600), WindowManager.LayoutParams.WRAP_CONTENT)
    bNo.requestFocus()
}

fun Activity.askPin(ok: () -> Unit) {
    askPin("Senha das configurações", Store.pin, ok)
}

/** Carregador simples de logos (cache em memória, miniaturas pequenas). */
object Img {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val bad = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(4)
    private val main = Handler(Looper.getMainLooper())

    fun load(url: String, iv: ImageView) {
        iv.tag = url
        val c = if (url.isBlank()) null else cache.get(url)
        if (c != null) { iv.setImageBitmap(c); return }
        iv.setImageDrawable(null)
        if (url.isBlank() || synchronized(bad) { url in bad }) return
        pool.execute {
            if (iv.tag != url) return@execute
            val bm = try { fetch(url) } catch (e: Exception) { null }
            if (bm == null) { synchronized(bad) { bad.add(url) }; return@execute }
            cache.put(url, bm)
            main.post { if (iv.tag == url) iv.setImageBitmap(bm) }
        }
    }

    private fun fetch(url: String): Bitmap? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "VisionPlayer/1.0")
        val bytes = c.inputStream.use { it.readBytes() }
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var s = 1
        while (o.outWidth / (s * 2) >= 128 && o.outHeight / (s * 2) >= 128) s *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = s
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2)
    }
}
