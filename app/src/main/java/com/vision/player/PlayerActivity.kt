package com.vision.player

import android.app.Activity
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.net.URL

class PlayerActivity : Activity() {
    private lateinit var exo: ExoPlayer
    private lateinit var pv: PlayerView
    private lateinit var banner: LinearLayout
    private lateinit var bIcon: ImageView
    private lateinit var bName: TextView
    private lateinit var bEpg: TextView
    private lateinit var panel: LinearLayout
    private lateinit var catList: ListView
    private lateinit var chList: ListView
    private lateinit var warn: TextView
    private lateinit var numTv: TextView
    private val h = Handler(Looper.getMainLooper())
    private var fav = false
    private var cats = listOf<Cat>()
    private var list = listOf<Ch>()
    private var shown = listOf<Ch>()
    private var cur = 0
    private var typed = ""

    private val hide = Runnable { banner.visibility = View.GONE }
    private val go = Runnable {
        val n = typed.toIntOrNull()
        typed = ""
        numTv.visibility = View.GONE
        val pool = if (fav) Data.favs() else Data.chans
        val c = pool.firstOrNull { it.num == n }
        if (c == null) toast("Canal não encontrado") else {
            list = if (fav) pool else Data.inCat(c.cat)
            play(list.indexOf(c))
        }
    }

    private fun lv(): ListView {
        val l = ListView(this)
        l.divider = null
        l.selector = ColorDrawable(Color.parseColor("#559BFF00"))
        return l
    }

    private fun ad(items: List<String>): ArrayAdapter<String> {
        val act = this
        return object : ArrayAdapter<String>(act, android.R.layout.simple_list_item_1, items) {
            override fun getView(p: Int, v: View?, g: ViewGroup): View {
                val t = super.getView(p, v, g) as TextView
                t.setTextColor(Color.WHITE)
                t.textSize = 22f
                t.setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(14))
                return t
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        fav = intent.getStringExtra("mode") == "fav"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)

        exo = ExoPlayer.Builder(this).build()
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { toast("Canal indisponível") }
        })
        pv = PlayerView(this)
        pv.useController = false
        pv.player = exo
        // 0 = ajustar, 3 = esticar, 4 = preencher (zoom)
        pv.resizeMode = when (Store.aspect) { 1 -> 3; 2 -> 4; else -> 0 }
        root.addView(pv, FrameLayout.LayoutParams(-1, -1))

        bIcon = ImageView(this)
        bName = TextView(this)
        bName.textSize = 38f
        bName.setTextColor(Color.WHITE)
        bName.setTypeface(null, Typeface.BOLD)
        bEpg = TextView(this)
        bEpg.textSize = 22f
        bEpg.setTextColor(LIME)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(bName)
        col.addView(bEpg)
        banner = LinearLayout(this)
        banner.gravity = Gravity.CENTER_VERTICAL
        banner.setBackgroundColor(Color.parseColor("#CC000000"))
        banner.setPadding(dp(32), dp(20), dp(32), dp(20))
        banner.visibility = View.GONE
        val il = LinearLayout.LayoutParams(dp(110), dp(110))
        il.rightMargin = dp(24)
        banner.addView(bIcon, il)
        banner.addView(col)
        root.addView(banner, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        catList = lv()
        chList = lv()
        panel = LinearLayout(this)
        panel.setBackgroundColor(Color.parseColor("#EE000000"))
        panel.visibility = View.GONE
        panel.addView(catList, LinearLayout.LayoutParams(dp(300), -1))
        panel.addView(chList, LinearLayout.LayoutParams(dp(520), -1))
        root.addView(panel, FrameLayout.LayoutParams(dp(820), -1, Gravity.START))

        warn = TextView(this)
        warn.textSize = 34f
        warn.setTextColor(Color.parseColor("#FF3B30"))
        warn.gravity = Gravity.CENTER
        warn.setTypeface(null, Typeface.BOLD)
        warn.setBackgroundColor(Color.BLACK)
        warn.visibility = View.GONE
        root.addView(warn, FrameLayout.LayoutParams(-1, -1))

        numTv = TextView(this)
        numTv.textSize = 56f
        numTv.setTextColor(LIME)
        numTv.setPadding(dp(30), dp(20), dp(30), dp(20))
        numTv.visibility = View.GONE
        root.addView(numTv, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        setContentView(root)

        Thread {
            try {
                Data.ensure()
                runOnUiThread { start() }
            } catch (e: Exception) {
                runOnUiThread {
                    warn.text = "A lista não está funcionando.\nContate o seu revendedor."
                    warn.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun start() {
        cats = if (fav) listOf(Cat("fav", "Favoritos")) else Data.cats.filter { c -> Data.chans.any { it.cat == c.id } }
        catList.adapter = ad(cats.map { it.name })
        catList.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) { showCat(cats[i]) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        chList.setOnItemClickListener { _, _, i, _ -> list = shown; play(i); hidePanel() }
        val pool = if (fav) Data.favs() else Data.chans
        if (pool.isEmpty()) {
            warn.setTextColor(Color.WHITE)
            warn.text = "Nenhum canal favorito escolhido."
            warn.visibility = View.VISIBLE
            return
        }
        val last = Store.str(if (fav) "lastFav" else "lastLive")
        val c = pool.firstOrNull { it.id == last } ?: pool[0]
        list = if (fav) pool else Data.inCat(c.cat)
        play(list.indexOf(c))
    }

    private fun showCat(c: Cat) {
        shown = if (fav) Data.favs() else Data.inCat(c.id)
        chList.adapter = ad(shown.map { "${it.num}   ${it.name}" })
        val id = list.getOrNull(cur)?.id
        chList.setSelection(shown.indexOfFirst { it.id == id }.coerceAtLeast(0))
    }

    private fun showPanel() {
        if (cats.isEmpty()) return
        h.removeCallbacks(hide)
        banner.visibility = View.GONE
        panel.visibility = View.VISIBLE
        val c = list.getOrNull(cur)
        val ci = if (fav) 0 else cats.indexOfFirst { it.id == c?.cat }.coerceAtLeast(0)
        catList.setSelection(ci)
        showCat(cats[ci])
        chList.requestFocus()
    }

    private fun hidePanel() { panel.visibility = View.GONE }

    private fun play(i: Int) {
        if (list.isEmpty()) return
        cur = (i + list.size) % list.size
        val c = list[cur]
        Store.put(if (fav) "lastFav" else "lastLive", c.id)
        exo.setMediaItem(MediaItem.fromUri(Api.url(c)))
        exo.prepare()
        exo.playWhenReady = true
        showBanner(c)
    }

    private fun showBanner(c: Ch) {
        bName.text = "${c.num}  ${c.name}"
        bEpg.text = ""
        bIcon.setImageDrawable(null)
        banner.visibility = View.VISIBLE
        h.removeCallbacks(hide)
        h.postDelayed(hide, 5000)
        Thread {
            try {
                val bm = BitmapFactory.decodeStream(URL(c.icon).openStream())
                runOnUiThread { if (list.getOrNull(cur)?.id == c.id) bIcon.setImageBitmap(bm) }
            } catch (e: Exception) {}
            try {
                val g = Api.epg(c.id)
                if (g.isNotEmpty()) {
                    val t = "Agora: " + g[0] + (if (g.size > 1) "\nDepois: " + g[1] else "")
                    runOnUiThread { if (list.getOrNull(cur)?.id == c.id) bEpg.text = t }
                }
            } catch (e: Exception) {}
        }.start()
    }

    private fun digit(d: Int) {
        typed += d
        numTv.text = typed
        numTv.visibility = View.VISIBLE
        h.removeCallbacks(go)
        h.postDelayed(go, 2000)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val k = e.keyCode
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) {
            if (e.action == KeyEvent.ACTION_DOWN) { if (panel.visibility == View.VISIBLE) hidePanel() else finish() }
            return true
        }
        if (panel.visibility == View.VISIBLE || warn.visibility == View.VISIBLE) return super.dispatchKeyEvent(e)
        if (e.action != KeyEvent.ACTION_DOWN) return true
        when (k) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> play(cur + 1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> play(cur - 1)
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> showPanel()
            KeyEvent.KEYCODE_DPAD_RIGHT -> list.getOrNull(cur)?.let { showBanner(it) }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> digit(k - KeyEvent.KEYCODE_0)
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    override fun onStart() { super.onStart(); exo.playWhenReady = true }
    override fun onStop() { super.onStop(); exo.playWhenReady = false }
    override fun onDestroy() { super.onDestroy(); h.removeCallbacksAndMessages(null); exo.release() }
}
