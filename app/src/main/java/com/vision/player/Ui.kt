package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.VectorDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.LruCache
import android.view.Gravity
import android.view.KeyEvent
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
    return v ?: "1.5"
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
fun Context.btn(t: String, size: Float = 24f, radius: Int = 14, icon: Int = 0, accent: Int = LIME, padV: Int = 16, limeText: Boolean = false, onClick: () -> Unit): TextView {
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
        val tc = if (f) (if (green) Color.BLACK else Color.WHITE) else (if (green) (if (limeText) LIME else Color.WHITE) else accent)
        v.setTextColor(tc)
        if (ic is VectorDrawable) ic.setTint(tc)
    }
    paint(false)
    v.setOnFocusChangeListener { _, f -> paint(f) }
    v.setOnClickListener { onClick() }
    return v
}


/**
 * Botão da Página Inicial: fundo preto com borda verde; com foco fica todo verde.
 * vertical = ícone em cima e texto embaixo (quadros grandes). Senão, ícone à esquerda (botões da direita).
 */
fun Context.homeBtn(t: String, size: Float, icon: Int, vertical: Boolean, limeContent: Boolean, onClick: () -> Unit): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = size
    v.isFocusable = true
    v.isClickable = true
    val ic: Drawable? = if (icon != 0) getDrawable(icon)?.mutate() else null
    if (ic != null) {
        val s = dp(if (vertical) 92 else 32)
        ic.setBounds(0, 0, s, s)
        if (vertical) v.setCompoundDrawablesRelative(null, ic, null, null) else v.setCompoundDrawablesRelative(ic, null, null, null)
        v.compoundDrawablePadding = dp(if (vertical) 14 else 20)
    }
    if (vertical) { v.gravity = Gravity.CENTER; v.setPadding(dp(16), dp(16), dp(16), dp(16)) }
    else { v.gravity = Gravity.CENTER_VERTICAL or Gravity.START; v.setPadding(dp(26), dp(8), dp(16), dp(8)) }
    fun paint(f: Boolean) {
        val g = GradientDrawable()
        g.setColor(if (f) LIME else Color.parseColor("#D9000000"))
        g.cornerRadius = dp(10).toFloat()
        g.setStroke(dp(2), LIME)
        v.background = g
        val tc = if (f) Color.BLACK else if (limeContent) LIME else Color.WHITE
        v.setTextColor(tc)
        if (ic is VectorDrawable) ic.setTint(tc)
    }
    paint(false)
    v.setOnFocusChangeListener { _, f -> paint(f) }
    v.setOnClickListener { onClick() }
    return v
}

/** Fundo da Página Inicial: preto com um brilho verde escuro suave (degradê). */
fun Context.homeBackground(): GradientDrawable {
    val g = GradientDrawable()
    g.gradientType = GradientDrawable.RADIAL_GRADIENT
    g.colors = intArrayOf(Color.parseColor("#143300"), Color.parseColor("#071500"), Color.BLACK)
    g.setGradientCenter(0.72f, 0.72f)
    g.gradientRadius = resources.displayMetrics.widthPixels * 0.75f
    return g
}

/** Bolinha verde girando no meio da tela (liga/desliga). Chamar na thread principal, depois do setContentView. */
fun Activity.spin(on: Boolean) {
    val parent = findViewById<ViewGroup>(android.R.id.content) ?: return
    var v: View? = parent.findViewWithTag<View>("vp_spin")
    if (on) {
        if (v == null) {
            val pb = ProgressBar(this)
            pb.tag = "vp_spin"
            pb.isIndeterminate = true
            pb.indeterminateTintList = ColorStateList.valueOf(LIME)
            parent.addView(pb, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
            v = pb
        }
        v.visibility = View.VISIBLE
        v.bringToFront()
    } else {
        v?.visibility = View.GONE
    }
}

private fun Context.fieldBg(focused: Boolean): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(if (focused) Color.parseColor("#1A2E00") else Color.BLACK)
    g.cornerRadius = dp(14).toFloat()
    g.setStroke(dp(if (focused) 4 else 2), LIME)
    return g
}

/** Campo de texto verde arredondado (muda ao receber foco). */
fun Context.vpField(hint: String, inputType: Int, size: Float = 22f): EditText {
    val e = EditText(this)
    e.hint = hint
    e.textSize = size
    e.setTextColor(LIME)
    e.setHintTextColor(Color.parseColor("#557722"))
    e.inputType = inputType
    e.setSingleLine()
    e.setPadding(dp(16), dp(10), dp(16), dp(10))
    e.background = fieldBg(false)
    e.setOnFocusChangeListener { _, f -> e.background = fieldBg(f) }
    return e
}

/** Janela para digitar um texto (usada na busca de canais). */
fun Activity.askText(title: String, hint: String, initial: String, okLabel: String, onOk: (String) -> Unit): Dialog {
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.setPadding(dp(28), dp(22), dp(28), dp(22))
    val bg = GradientDrawable()
    bg.setColor(Color.parseColor("#111111"))
    bg.cornerRadius = dp(28).toFloat()
    bg.setStroke(dp(2), LIME)
    box.background = bg
    val t = TextView(this)
    t.text = title
    t.textSize = 26f
    t.setTextColor(LIME)
    t.setTypeface(null, android.graphics.Typeface.BOLD)
    t.gravity = Gravity.CENTER
    box.addView(t)
    val e = vpField(hint, InputType.TYPE_CLASS_TEXT, 24f)
    e.setText(initial)
    e.setSelection(e.text.length)
    e.imeOptions = EditorInfo.IME_ACTION_SEARCH
    fun done() { d.dismiss(); onOk(e.text.toString().trim()) }
    e.setOnEditorActionListener { _, _, _ -> done(); true }
    val lpe = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    lpe.setMargins(0, dp(14), 0, dp(16))
    box.addView(e, lpe)
    val row = LinearLayout(this)
    row.gravity = Gravity.CENTER
    val b1 = btn(okLabel, 22f, radius = 20) { done() }
    val b2 = btn("Cancelar", 22f, radius = 20) { d.dismiss() }
    for (b in listOf(b1, b2)) {
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(dp(8), 0, dp(8), 0)
        row.addView(b, lp)
    }
    box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    d.setContentView(box)
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.window?.setLayout(dp(600), WindowManager.LayoutParams.WRAP_CONTENT)
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    d.setCancelable(true)
    d.show()
    e.requestFocus()
    return d
}

/**
 * Teclado numérico na tela (sem teclado do sistema). Funciona com o controle remoto e com as teclas 0-9.
 * auto > 0: confere sozinho quando chegar nesse número de dígitos.
 * submit devolve true para fechar; false limpa e deixa digitar de novo.
 */
fun Activity.numPad(title: String, auto: Int, maxLen: Int, submit: (String) -> Boolean): Dialog {
    val d = Dialog(this)
    d.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.setPadding(dp(28), dp(18), dp(28), dp(18))
    val bg = GradientDrawable()
    bg.setColor(Color.parseColor("#111111"))
    bg.cornerRadius = dp(28).toFloat()
    bg.setStroke(dp(2), LIME)
    box.background = bg
    val t = TextView(this)
    t.text = title
    t.textSize = 24f
    t.setTextColor(LIME)
    t.setTypeface(null, android.graphics.Typeface.BOLD)
    t.gravity = Gravity.CENTER
    box.addView(t)
    val sb = StringBuilder()
    val disp = TextView(this)
    disp.textSize = 30f
    disp.gravity = Gravity.CENTER
    disp.setPadding(dp(12), dp(8), dp(12), dp(8))
    disp.background = fieldBg(false)
    fun refresh() {
        if (sb.isEmpty()) { disp.setTextColor(Color.parseColor("#557722")); disp.text = "Digite a senha" }
        else { disp.setTextColor(LIME); disp.text = "●".repeat(sb.length).toCharArray().joinToString(" ") }
    }
    refresh()
    val ld = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    ld.setMargins(0, dp(10), 0, dp(10))
    box.addView(disp, ld)
    fun tryOk() {
        if (sb.isEmpty()) return
        if (submit(sb.toString())) d.dismiss() else { sb.setLength(0); refresh() }
    }
    fun press(c: Char) {
        if (sb.length >= maxLen) return
        sb.append(c)
        refresh()
        if (auto > 0 && sb.length == auto) tryOk()
    }
    fun back() { if (sb.isNotEmpty()) { sb.setLength(sb.length - 1); refresh() } }
    var five: View? = null
    fun addRow(vararg keys: String) {
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER
        for (k in keys) {
            val b = btn(k, 26f, radius = 16, padV = 8) {
                when (k) { "Apagar" -> back(); "OK" -> tryOk(); else -> press(k[0]) }
            }
            if (k == "5") five = b
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp.setMargins(dp(5), dp(4), dp(5), dp(4))
            row.addView(b, lp)
        }
        box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }
    addRow("1", "2", "3")
    addRow("4", "5", "6")
    addRow("7", "8", "9")
    addRow("Apagar", "0", "OK")
    d.setContentView(box)
    d.setOnKeyListener { _, code, ev ->
        if (ev.action == KeyEvent.ACTION_DOWN) {
            when (code) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> { press('0' + (code - KeyEvent.KEYCODE_0)); true }
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> { press('0' + (code - KeyEvent.KEYCODE_NUMPAD_0)); true }
                KeyEvent.KEYCODE_DEL -> { back(); true }
                else -> false
            }
        } else false
    }
    d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    d.window?.setLayout(dp(420), WindowManager.LayoutParams.WRAP_CONTENT)
    d.setCancelable(true)
    d.setCanceledOnTouchOutside(false)
    d.show()
    five?.requestFocus()
    return d
}

fun Activity.askPin(title: String, pin: String, ok: () -> Unit) {
    numPad(title, pin.length, 8) { s ->
        if (s == pin) { ok(); true } else { toast("Senha incorreta"); false }
    }
}

fun Activity.askPin(ok: () -> Unit) = askPin("Senha das configurações", Store.pin, ok)

/** Ícone de rede: Wi-Fi com barras de sinal, monitor (cabo) ou sem rede. */
class NetIcon(c: Context) : View(c) {
    private var mode = 0   // 0 sem rede, 1 Wi-Fi, 2 cabo
    private var level = 0  // 0..3
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun set(m: Int, l: Int) { if (m != mode || l != level) { mode = m; level = l; invalidate() } }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val off = Color.parseColor("#444444")
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = w * 0.08f
        if (mode == 2) {
            p.color = LIME
            cv.drawRoundRect(RectF(w * 0.1f, h * 0.14f, w * 0.9f, h * 0.66f), w * 0.07f, w * 0.07f, p)
            cv.drawLine(w * 0.5f, h * 0.66f, w * 0.5f, h * 0.82f, p)
            cv.drawLine(w * 0.3f, h * 0.86f, w * 0.7f, h * 0.86f, p)
            return
        }
        val cx = w / 2f
        val cy = h * 0.85f
        for (i in 1..3) {
            val r = w * 0.17f * i + w * 0.06f
            p.color = if (mode == 1 && level >= i) LIME else off
            cv.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 225f, 90f, false, p)
        }
        p.style = Paint.Style.FILL
        p.color = if (mode == 1) LIME else off
        cv.drawCircle(cx, cy, w * 0.07f, p)
        if (mode == 0) {
            p.style = Paint.Style.STROKE
            p.color = RED
            cv.drawLine(w * 0.12f, h * 0.12f, w * 0.88f, h * 0.9f, p)
        }
    }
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
