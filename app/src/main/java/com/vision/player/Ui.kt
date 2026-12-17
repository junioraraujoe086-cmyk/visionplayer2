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
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

val LIME: Int = Color.parseColor("#9BFF00")
val RED: Int = Color.parseColor("#FF3B30")

fun Context.dp(x: Int): Int = (x * resources.displayMetrics.density).toInt()
fun Context.toast(t: String) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

fun Context.versionName(): String {
    val v: String? = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { null }
    return v ?: "1.2"
}

/** Janela verde e arredondada (mesmo estilo dos menus). O primeiro botão já abre selecionado. */
fun Activity.vpDialog(title: String, msg: String, cancelable: Boolean, vararg btns: Pair<String, () -> Unit>): Dialog {
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.setPadding(dp(28), dp(24), dp(28), dp(24))
    val bg = GradientDrawable()
    bg.setColor(Color.parseColor("#111111"))
    bg.cornerRadius = dp(28).toFloat()
    bg.setStroke(dp(2), LIME)
    box.background = bg
    if (title.isNotEmpty()) {
        val t = TextView(this)
        t.text = title
        t.textSize = 26f
        t.setTextColor(LIME)
        t.setTypeface(null, android.graphics.Typeface.BOLD)
        t.gravity = Gravity.CENTER
        box.addView(t)
    }
    val m = TextView(this)
    m.text = msg
    m.textSize = 22f
    m.setTextColor(Color.WHITE)
    m.gravity = Gravity.CENTER
    m.setPadding(0, dp(12), 0, dp(20))
    box.addView(m)
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER
    var first: View? = null
    for (item in btns) {
        val action = item.second
        val b = btn(item.first, 22f, radius = 20) { d.dismiss(); action() }
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(dp(8), 0, dp(8), 0)
        row.addView(b, lp)
        if (first == null) first = b
    }
    box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    d.setContentView(box)
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.window?.setLayout(dp(560), WindowManager.LayoutParams.WRAP_CONTENT)
    d.setCancelable(cancelable)
    d.setCanceledOnTouchOutside(false)
    d.show()
    first?.requestFocus()
    return d
}

/**
 * Botão. radius = arredondamento em dp. icon = drawable (opcional) que aparece à ESQUERDA do texto.
 * Ícones vetoriais são pintados com a cor do texto; imagens PNG ficam como estão.
 */
fun Context.btn(t: String, size: Float = 24f, radius: Int = 14, icon: Int = 0, accent: Int = LIME, padV: Int = 16, onClick: () -> Unit): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = size
    v.gravity = Gravity.CENTER
    v.isFocusable = true
    v.isClickable = true
    v.setPadding(dp(24), dp(padV), dp(24), dp(padV))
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
        val green = accent == LIME
        val tc = if (f) (if (green) Color.BLACK else Color.WHITE) else (if (green) Color.WHITE else accent)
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

fun Activity.askPin(ok: () -> Unit) = askPin("Senha das configurações", Store.pin, ok)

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
