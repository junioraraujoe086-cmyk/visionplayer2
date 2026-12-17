package com.vision.player

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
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
    private lateinit var bNext: TextView
    private lateinit var rowNext: LinearLayout
    private lateinit var spinner: ProgressBar
    private lateinit var unavail: TextView
    private var armed = false
    private var gaveUp = false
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
    private var showLogos = true
    private var curCat: Cat? = null
    private val unlocked = mutableSetOf<String>()
    private lateinit var catAd: RowAdapter
    private lateinit var chAd: RowAdapter

    private class Row(val num: String, val title: String, val icon: String)
    private class VH(val num: TextView, val logo: ImageView, val name: TextView)

    private val hide = Runnable { banner.visibility = View.GONE }
    private val retry = Runnable {
        try { exo.seekToDefaultPosition(); exo.prepare() } catch (e: Exception) {}
    }
    // 2 minutos carregando/travado -> avisa que o canal está indisponível
    private val loadTimeout = Runnable {
        armed = false
        gaveUp = true
        h.removeCallbacks(retry)
        spinner.visibility = View.GONE
        unavail.visibility = View.VISIBLE
    }

    private fun startLoading() {
        spinner.visibility = View.VISIBLE
        unavail.visibility = View.GONE
        if (!armed) { armed = true; h.postDelayed(loadTimeout, 120_000L) }
    }

    private fun stopLoading() {
        armed = false
        gaveUp = false
        h.removeCallbacks(loadTimeout)
        h.removeCallbacks(retry)
        spinner.visibility = View.GONE
        unavail.visibility = View.GONE
    }
    private val go = Runnable {
        val n = typed.toIntOrNull()
        typed = ""
        numTv.visibility = View.GONE
        val pool = if (fav) Data.favs() else Data.livePool()
        val c = pool.firstOrNull { it.num == n }
        if (c == null) toast("Canal não encontrado") else {
            if (chLocked(c)) unlockThen(c.cat) { openChannel(c) } else openChannel(c)
        }
    }

    private fun openChannel(c: Ch) {
        list = if (fav) Data.favs() else Data.liveIn(c.cat)
        play(list.indexOf(c))
    }

    // ---- bloqueio de canais adultos ----
    private fun catLocked(id: String) = Store.lockOn && id in Store.lockedCats && id !in unlocked
    private fun chLocked(c: Ch) = catLocked(c.cat)
    private fun catTitle(c: Cat) = (if (catLocked(c.id)) "🔒  " else "") + c.name

    private fun unlockThen(catId: String, then: () -> Unit) {
        askPin("Canais adultos", Store.adultPin) {
            unlocked.add(catId)
            refreshCats()
            then()
        }
    }

    private fun refreshCats() {
        catAd.rows = cats.map { Row("", catTitle(it), "") }
        catAd.notifyDataSetChanged()
    }

    // ---- lista com cantos arredondados e um único destaque verde (só na lista com foco) ----
    private fun lv(): ListView {
        val l = ListView(this)
        l.divider = ColorDrawable(Color.TRANSPARENT)
        l.dividerHeight = dp(8)
        l.setPadding(dp(10), dp(8), dp(10), dp(8))
        l.clipToPadding = false
        l.setDrawSelectorOnTop(true)
        val green = GradientDrawable()
        green.setColor(Color.parseColor("#889BFF00"))
        green.cornerRadius = dp(12).toFloat()
        val sel = StateListDrawable()
        sel.addState(intArrayOf(android.R.attr.state_focused), green)
        sel.addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        l.selector = sel
        return l
    }

    private inner class RowAdapter(val logos: Boolean, val withNum: Boolean) : BaseAdapter() {
        var rows: List<Row> = emptyList()
        var mark = -1
        private val act = this@PlayerActivity
        override fun getCount() = rows.size
        override fun getItem(p: Int): Any = rows[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, v: View?, g: ViewGroup): View {
            val view: View
            val vh: VH
            if (v == null) {
                val row = LinearLayout(act)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = Gravity.CENTER_VERTICAL
                row.setPadding(act.dp(14), act.dp(8), act.dp(14), act.dp(8))
                val num = TextView(act)
                num.textSize = 20f
                num.setTextColor(Color.parseColor("#CCCCCC"))
                row.addView(num, LinearLayout.LayoutParams(act.dp(62), -2))
                val logo = ImageView(act)
                logo.scaleType = ImageView.ScaleType.FIT_CENTER
                val ll = LinearLayout.LayoutParams(act.dp(44), act.dp(44))
                ll.rightMargin = act.dp(12)
                row.addView(logo, ll)
                val name = TextView(act)
                name.textSize = 22f
                name.setTextColor(Color.WHITE)
                name.maxLines = 2
                name.ellipsize = android.text.TextUtils.TruncateAt.END
                row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
                vh = VH(num, logo, name)
                row.tag = vh
                view = row
            } else {
                view = v
                vh = v.tag as VH
            }
            val r = rows[p]
            vh.num.visibility = if (withNum && r.num.isNotEmpty()) View.VISIBLE else View.GONE
            vh.num.text = r.num
            vh.name.text = r.title
            if (logos && withNum && r.num.isNotEmpty()) {
                vh.logo.visibility = View.VISIBLE
                Img.load(r.icon, vh.logo)
            } else {
                vh.logo.tag = null
                vh.logo.setImageDrawable(null)
                vh.logo.visibility = View.GONE
            }
            val bg = GradientDrawable()
            bg.cornerRadius = act.dp(12).toFloat()
            bg.setColor(Color.parseColor(if (p == mark) "#44FFFFFF" else "#1AFFFFFF"))
            view.background = bg
            return view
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
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_READY -> stopLoading()
                    Player.STATE_BUFFERING -> if (!gaveUp) startLoading()
                    Player.STATE_ENDED -> if (!gaveUp) { startLoading(); h.removeCallbacks(retry); h.postDelayed(retry, 4000) }
                    else -> {}
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (gaveUp) return
                startLoading()
                h.removeCallbacks(retry)
                h.postDelayed(retry, 4000)
            }
        })
        pv = PlayerView(this)
        pv.useController = false
        pv.player = exo
        // 0 = ajustar, 3 = esticar, 4 = preencher (zoom)
        pv.resizeMode = when (Store.aspect) { 1 -> 3; 2 -> 4; else -> 0 }
        root.addView(pv, FrameLayout.LayoutParams(-1, -1))

        spinner = ProgressBar(this)
        spinner.isIndeterminate = true
        spinner.indeterminateTintList = ColorStateList.valueOf(LIME)
        spinner.visibility = View.GONE
        root.addView(spinner, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
        unavail = TextView(this)
        unavail.text = "Canal Indisponível\nTroque de Canal"
        unavail.textSize = 30f
        unavail.setTextColor(Color.WHITE)
        unavail.setTypeface(null, Typeface.BOLD)
        unavail.gravity = Gravity.CENTER
        unavail.setPadding(dp(40), dp(24), dp(40), dp(24))
        val ub = GradientDrawable()
        ub.setColor(Color.parseColor("#DD111111"))
        ub.cornerRadius = dp(24).toFloat()
        ub.setStroke(dp(2), LIME)
        unavail.background = ub
        unavail.visibility = View.GONE
        root.addView(unavail, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        bIcon = ImageView(this)
        bIcon.scaleType = ImageView.ScaleType.FIT_CENTER
        bName = TextView(this)
        bName.textSize = 30f
        bName.setTextColor(Color.WHITE)
        bName.setTypeface(null, Typeface.BOLD)
        bName.maxLines = 1
        bName.ellipsize = android.text.TextUtils.TruncateAt.END
        fun lbl(t: String, c: Int, sz: Float): TextView {
            val x = TextView(this)
            x.text = t
            x.textSize = sz
            x.setTextColor(c)
            x.setTypeface(null, Typeface.BOLD)
            x.setPadding(0, 0, dp(14), 0)
            return x
        }
        fun txt(c: Int, sz: Float): TextView {
            val x = TextView(this)
            x.textSize = sz
            x.setTextColor(c)
            x.maxLines = 1
            x.ellipsize = android.text.TextUtils.TruncateAt.END
            return x
        }
        bEpg = txt(Color.WHITE, 20f)
        bNext = txt(Color.parseColor("#CCCCCC"), 17f)
        val rowNow = LinearLayout(this)
        rowNow.gravity = Gravity.CENTER_VERTICAL
        rowNow.addView(lbl("AGORA AO VIVO", Color.parseColor("#FF3B30"), 17f))
        rowNow.addView(bEpg, LinearLayout.LayoutParams(0, -2, 1f))
        rowNext = LinearLayout(this)
        rowNext.gravity = Gravity.CENTER_VERTICAL
        rowNext.visibility = View.GONE
        rowNext.addView(lbl("A SEGUIR", LIME, 15f))
        rowNext.addView(bNext, LinearLayout.LayoutParams(0, -2, 1f))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(bName)
        col.addView(rowNow)
        col.addView(rowNext)
        banner = LinearLayout(this)
        banner.gravity = Gravity.CENTER_VERTICAL
        banner.setBackgroundColor(Color.parseColor("#CC000000"))
        banner.setPadding(dp(32), dp(14), dp(32), dp(14))
        banner.visibility = View.GONE
        val il = LinearLayout.LayoutParams(dp(84), dp(84))
        il.rightMargin = dp(22)
        banner.addView(bIcon, il)
        banner.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(banner, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        showLogos = Store.showLogos
        catAd = RowAdapter(false, false)
        chAd = RowAdapter(showLogos, true)
        catList = lv()
        chList = lv()
        catList.adapter = catAd
        chList.adapter = chAd
        panel = LinearLayout(this)
        panel.setBackgroundColor(Color.parseColor("#EE000000"))
        panel.visibility = View.GONE
        panel.addView(catList, LinearLayout.LayoutParams(dp(290), -1))
        panel.addView(chList, LinearLayout.LayoutParams(dp(560), -1))
        root.addView(panel, FrameLayout.LayoutParams(dp(850), -1, Gravity.START))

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
        startLoading()

        Thread {
            try {
                Data.ensure()
                runOnUiThread { start() }
            } catch (e: Exception) {
                runOnUiThread {
                    stopLoading()
                    warn.text = "A lista não está funcionando.\nContate o seu revendedor."
                    warn.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun start() {
        cats = if (fav) listOf(Cat("fav", "Favoritos")) else Data.liveCats()
        refreshCats()
        catList.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) {
                val c = cats.getOrNull(i) ?: return
                if (catAd.mark != i) { catAd.mark = i; catAd.notifyDataSetChanged() }
                showCat(c)
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        catList.setOnItemClickListener { _, _, i, _ ->
            val c = cats.getOrNull(i) ?: return@setOnItemClickListener
            if (!fav && catLocked(c.id)) unlockThen(c.id) { showCat(c); chList.requestFocus() } else chList.requestFocus()
        }
        chList.setOnItemClickListener { _, _, i, _ ->
            val cc = curCat
            if (cc != null && !fav && catLocked(cc.id)) {
                unlockThen(cc.id) { showCat(cc); chList.requestFocus() }
                return@setOnItemClickListener
            }
            val ch = shown.getOrNull(i) ?: return@setOnItemClickListener
            if (chLocked(ch)) {
                unlockThen(ch.cat) {
                    curCat?.let { showCat(it) }
                    list = shown; play(i); hidePanel()
                }
                return@setOnItemClickListener
            }
            list = shown; play(i); hidePanel()
        }
        val pool = if (fav) Data.favs() else Data.livePool()
        if (pool.isEmpty()) {
            stopLoading()
            warn.setTextColor(Color.WHITE)
            warn.text = if (fav) "Nenhum canal favorito escolhido." else "Nenhum canal disponível.\nVerifique as pastas ocultas nas configurações."
            warn.visibility = View.VISIBLE
            return
        }
        val last = Store.str(if (fav) "lastFav" else "lastLive")
        val c = pool.firstOrNull { it.id == last && !chLocked(it) } ?: pool.firstOrNull { !chLocked(it) }
        if (c == null) { stopLoading(); showPanel(); return }
        list = if (fav) pool else Data.liveIn(c.cat)
        play(list.indexOf(c))
    }

    private fun showCat(c: Cat) {
        curCat = c
        val locked = !fav && catLocked(c.id)
        shown = if (locked) emptyList() else if (fav) Data.favs() else Data.liveIn(c.id)
        chAd.rows = if (locked) {
            listOf(Row("", "🔒  Pasta bloqueada\nPressione OK e digite a senha", ""))
        } else {
            shown.map { if (chLocked(it)) Row(it.num.toString(), "🔒  Bloqueado", "") else Row(it.num.toString(), it.name, it.icon) }
        }
        chAd.notifyDataSetChanged()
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
        catAd.mark = ci
        catAd.notifyDataSetChanged()
        catList.setSelection(ci)
        showCat(cats[ci])
        chList.requestFocus()
    }

    private fun hidePanel() { panel.visibility = View.GONE }

    private fun play(i: Int, dir: Int = 1) {
        if (list.isEmpty()) return
        var idx = i.mod(list.size)
        var tries = 0
        // pula canais de pastas bloqueadas
        while (chLocked(list[idx]) && tries < list.size) { idx = (idx + dir).mod(list.size); tries++ }
        if (chLocked(list[idx])) return
        cur = idx
        val c = list[cur]
        Store.put(if (fav) "lastFav" else "lastLive", c.id)
        stopLoading()
        startLoading()
        exo.setMediaItem(MediaItem.fromUri(Api.url(c)))
        exo.prepare()
        exo.playWhenReady = true
        showBanner(c)
    }

    private fun showBanner(c: Ch) {
        bName.text = "${c.num}  ${c.name}"
        bEpg.text = ""
        bNext.text = ""
        rowNext.visibility = View.GONE
        Img.load(c.icon, bIcon)
        banner.visibility = View.VISIBLE
        h.removeCallbacks(hide)
        h.postDelayed(hide, 5000)
        Thread {
            try {
                val g = Api.epg(c.id)
                if (g.isNotEmpty()) {
                    runOnUiThread {
                        if (list.getOrNull(cur)?.id == c.id) {
                            bEpg.text = g[0]
                            if (g.size > 1 && g[1].isNotBlank()) {
                                bNext.text = g[1]
                                rowNext.visibility = View.VISIBLE
                            }
                        }
                    }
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
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                // 1º voltar: abre a lista de canais. Com a lista aberta, voltar sai para o início.
                if (panel.visibility == View.VISIBLE || warn.visibility == View.VISIBLE || cats.isEmpty()) finish() else showPanel()
            }
            return true
        }
        if (panel.visibility == View.VISIBLE || warn.visibility == View.VISIBLE) return super.dispatchKeyEvent(e)
        if (e.action != KeyEvent.ACTION_DOWN) return true
        when (k) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> play(cur + 1, 1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> play(cur - 1, -1)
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
