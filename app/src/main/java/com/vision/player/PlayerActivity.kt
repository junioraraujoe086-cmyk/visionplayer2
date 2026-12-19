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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PlayerActivity : Activity() {
    private lateinit var exo: ExoPlayer
    private lateinit var pv: PlayerView
    private lateinit var banner: LinearLayout
    private lateinit var bIcon: ImageView
    private lateinit var bName: TextView
    private lateinit var bEpg: TextView
    private lateinit var bNext: TextView
    private lateinit var rowNext: LinearLayout
    private lateinit var rowProg: LinearLayout
    private lateinit var tStart: TextView
    private lateinit var tEnd: TextView
    private lateinit var barFill: View
    private var query = ""
    private var rowOff = 0
    private val hm = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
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

    private val GREEN_SEL = Color.parseColor("#2E9E4A")
    private val GREEN_TXT = Color.parseColor("#3FD068")
    private lateinit var hdrTitle: TextView
    private lateinit var hdrCount: TextView

    private class Row(val num: String, val title: String, val icon: String)
    private class VH(val num: TextView, val logo: ImageView, val name: TextView)

    // Só entra no histórico depois de assistir uns segundos
    private val rec = Runnable {
        val c = list.getOrNull(cur) ?: return@Runnable
        if (!Data.isAdult(c)) Store.addRecent(c.id)
    }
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
        spinner.bringToFront()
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
        if (!fav) Session.panelCat = c.cat
        play(list.indexOf(c))
    }

    // Escolheu um canal na lista: se for o mesmo que já está passando, só esconde a lista (não recarrega)
    private fun pickChannel(k: Int) {
        val ch = shown.getOrNull(k) ?: return
        if (!fav) curCat?.let { Session.panelCat = it.id }
        val same = list.getOrNull(cur)?.id == ch.id
        list = shown
        if (same && !gaveUp) { cur = k; hidePanel(); return }
        play(k); hidePanel()
    }

    // Lista de canais de uma pasta (incluindo as pastas especiais)
    private fun listOfCat(id: String): List<Ch>? = when (id) {
        V_FAV -> Data.favs()
        V_RECENT -> Data.recent()
        else -> null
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
        l.dividerHeight = dp(2)
        l.setPadding(dp(6), dp(6), dp(6), dp(6))
        l.clipToPadding = false
        l.setDrawSelectorOnTop(false)
        val green = GradientDrawable()
        green.setColor(GREEN_SEL)
        green.cornerRadius = dp(6).toFloat()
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
                row.setPadding(act.dp(12), act.dp(8), act.dp(12), act.dp(8))
                val num = TextView(act)
                num.textSize = 18f
                num.setTextColor(Color.parseColor("#CCCCCC"))
                row.addView(num, LinearLayout.LayoutParams(act.dp(54), -2))
                val logo = ImageView(act)
                logo.scaleType = ImageView.ScaleType.FIT_CENTER
                val ll = LinearLayout.LayoutParams(act.dp(38), act.dp(38))
                ll.rightMargin = act.dp(10)
                row.addView(logo, ll)
                val name = TextView(act)
                name.textSize = 20f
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
            view.background = null
            if (!withNum) {
                vh.name.setTextColor(if (p == mark) GREEN_TXT else Color.WHITE)
                vh.name.setTypeface(null, if (p == mark) Typeface.BOLD else Typeface.NORMAL)
            }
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
        tStart = txt(Color.WHITE, 17f)
        tEnd = txt(Color.WHITE, 17f)
        val track = LinearLayout(this)
        track.weightSum = 100f
        val tb = GradientDrawable()
        tb.setColor(Color.parseColor("#55FFFFFF"))
        tb.cornerRadius = dp(6).toFloat()
        track.background = tb
        barFill = View(this)
        val fb = GradientDrawable()
        fb.setColor(LIME)
        fb.cornerRadius = dp(6).toFloat()
        barFill.background = fb
        track.addView(barFill, LinearLayout.LayoutParams(0, -1, 0f))
        rowProg = LinearLayout(this)
        rowProg.gravity = Gravity.CENTER_VERTICAL
        rowProg.visibility = View.GONE
        rowProg.addView(tStart)
        val tl = LinearLayout.LayoutParams(0, dp(10), 1f)
        tl.setMargins(dp(14), 0, dp(14), 0)
        rowProg.addView(track, tl)
        rowProg.addView(tEnd)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(bName)
        col.addView(rowNow)
        val pl = LinearLayout.LayoutParams(-1, -2)
        pl.topMargin = dp(4); pl.bottomMargin = dp(2)
        col.addView(rowProg, pl)
        col.addView(rowNext)
        banner = LinearLayout(this)
        banner.gravity = Gravity.CENTER_VERTICAL
        val bb = GradientDrawable()
        bb.setColor(Color.parseColor("#E6000000"))
        bb.cornerRadius = dp(26).toFloat()
        bb.setStroke(dp(3), LIME)
        banner.background = bb
        banner.setPadding(dp(28), dp(14), dp(28), dp(14))
        banner.visibility = View.GONE
        val il = LinearLayout.LayoutParams(dp(84), dp(84))
        il.rightMargin = dp(22)
        banner.addView(bIcon, il)
        banner.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val bl = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        bl.setMargins(dp(28), 0, dp(28), dp(24))
        root.addView(banner, bl)

        showLogos = Store.showLogos
        catAd = RowAdapter(false, false)
        chAd = RowAdapter(showLogos, true)
        catList = lv()
        chList = lv()
        catList.adapter = catAd
        chList.adapter = chAd
        panel = LinearLayout(this)
        panel.setBackgroundColor(Color.parseColor("#F2000000"))
        panel.visibility = View.GONE
        catList.setBackgroundColor(Color.parseColor("#33FFFFFF"))
        panel.addView(catList, LinearLayout.LayoutParams(dp(200), -1))
        // Cabeçalho da lista: nome da pasta + posição (ex.: 35/132)
        hdrTitle = TextView(this)
        hdrTitle.textSize = 22f
        hdrTitle.setTextColor(Color.WHITE)
        hdrTitle.setTypeface(null, Typeface.BOLD)
        hdrTitle.maxLines = 1
        hdrTitle.ellipsize = android.text.TextUtils.TruncateAt.END
        hdrCount = TextView(this)
        hdrCount.textSize = 18f
        hdrCount.setTextColor(Color.parseColor("#CCCCCC"))
        val hdr = LinearLayout(this)
        hdr.gravity = Gravity.CENTER_VERTICAL
        hdr.setPadding(dp(18), dp(12), dp(18), dp(6))
        hdr.addView(hdrTitle, LinearLayout.LayoutParams(0, -2, 1f))
        hdr.addView(hdrCount)
        val chCol = LinearLayout(this)
        chCol.orientation = LinearLayout.VERTICAL
        chCol.addView(hdr, LinearLayout.LayoutParams(-1, -2))
        chCol.addView(chList, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(chCol, LinearLayout.LayoutParams(dp(440), -1))
        root.addView(panel, FrameLayout.LayoutParams(dp(640), -1, Gravity.START))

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
        // Bolinha verde por último = aparece por cima da lista e de tudo
        root.addView(spinner, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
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
        cats = if (fav) listOf(Cat("fav", "Favoritos")) else
            listOf(Cat(V_SEARCH, "🔍  Buscar"), Cat(V_FAV, "❤️  Favoritos"), Cat(V_RECENT, "🕐  Últimos Assistidos")) + Data.liveCats()
        refreshCats()
        catList.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) {
                val c = cats.getOrNull(i) ?: return
                if (catAd.mark != i) { catAd.mark = i; catAd.notifyDataSetChanged() }
                showCat(c)
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        chList.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) { updateCount(i) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        catList.setOnItemClickListener { _, _, i, _ ->
            val c = cats.getOrNull(i) ?: return@setOnItemClickListener
            if (c.id == V_SEARCH) { askSearch(); return@setOnItemClickListener }
            if (!fav && catLocked(c.id)) unlockThen(c.id) { showCat(c); chList.requestFocus() } else chList.requestFocus()
        }
        chList.setOnItemClickListener { _, _, i, _ ->
            val cc = curCat
            if (cc != null && cc.id == V_SEARCH && i == 0) { askSearch(); return@setOnItemClickListener }
            if (cc != null && !fav && catLocked(cc.id)) {
                unlockThen(cc.id) { showCat(cc); chList.requestFocus() }
                return@setOnItemClickListener
            }
            val k = i - rowOff
            val ch = shown.getOrNull(k) ?: return@setOnItemClickListener
            if (chLocked(ch)) {
                unlockThen(ch.cat) {
                    curCat?.let { showCat(it) }
                    pickChannel(k)
                }
                return@setOnItemClickListener
            }
            pickChannel(k)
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
        val vl = if (fav) null else listOfCat(Session.panelCat)
        if (vl != null && vl.any { it.id == c.id }) {
            list = vl
        } else {
            list = if (fav) pool else Data.liveIn(c.cat)
            if (!fav) Session.panelCat = c.cat
        }
        play(list.indexOf(c))
    }

    private fun askSearch() {
        askText("Buscar canal", "Digite o nome do canal", query, "Buscar") { q ->
            query = q
            val c = cats.firstOrNull { it.id == V_SEARCH } ?: return@askText
            showCat(c)
            chList.requestFocus()
            if (shown.isNotEmpty()) chList.setSelection(1)
        }
    }

    private fun updateCount(i: Int) {
        hdrCount.text = if (shown.isEmpty()) "" else "${(i - rowOff + 1).coerceIn(1, shown.size)}/${shown.size}"
    }

    private fun showCat(c: Cat) {
        curCat = c
        hdrTitle.text = c.name
        val locked = !fav && catLocked(c.id)
        shown = if (locked) emptyList() else when (c.id) {
            V_SEARCH -> Data.search(query).filter { !catLocked(it.cat) }
            V_FAV -> Data.favs()
            V_RECENT -> Data.recent()
            else -> if (fav) Data.favs() else Data.liveIn(c.id)
        }
        rowOff = if (c.id == V_SEARCH && !locked) 1 else 0
        val rows = ArrayList<Row>()
        if (locked) {
            rows.add(Row("", "🔒  Pasta bloqueada\nPressione OK e digite a senha", ""))
        } else {
            if (rowOff == 1) rows.add(Row("", if (query.isBlank()) "🔍  Pressione OK e digite o nome" else "🔍  Busca: $query  (OK para mudar)", ""))
            if (shown.isEmpty()) {
                val msg = when (c.id) {
                    V_SEARCH -> if (query.isBlank()) "" else "Nenhum canal encontrado"
                    V_FAV -> "Nenhum favorito escolhido.\nEscolha em Configurações."
                    V_RECENT -> "Nenhum canal assistido ainda."
                    else -> ""
                }
                if (msg.isNotEmpty()) rows.add(Row("", msg, ""))
            }
            shown.forEach { rows.add(if (chLocked(it)) Row(it.num.toString(), "🔒  Bloqueado", "") else Row(it.num.toString(), it.name, it.icon)) }
        }
        chAd.rows = rows
        chAd.notifyDataSetChanged()
        val id = list.getOrNull(cur)?.id
        val idx = shown.indexOfFirst { it.id == id }
        chList.setSelection(if (idx >= 0) idx + rowOff else 0)
        updateCount(if (idx >= 0) idx + rowOff else 0)
    }

    private fun showPanel() {
        if (cats.isEmpty()) return
        h.removeCallbacks(hide)
        banner.visibility = View.GONE
        panel.visibility = View.VISIBLE
        val c = list.getOrNull(cur)
        var ci = 0
        if (!fav) {
            val pc = Session.panelCat
            ci = if (pc.isNotEmpty()) cats.indexOfFirst { it.id == pc } else -1
            if (ci < 0) ci = cats.indexOfFirst { it.id == c?.cat }
            if (ci < 0) ci = minOf(3, cats.size - 1)
        }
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
        Store.put("lastMode", if (fav) "fav" else "live")
        stopLoading()
        startLoading()
        h.removeCallbacks(rec)
        h.postDelayed(rec, 8000)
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
        rowProg.visibility = View.GONE
        Img.load(c.icon, bIcon)
        banner.visibility = View.VISIBLE
        h.removeCallbacks(hide)
        h.postDelayed(hide, 6000)
        Thread {
            try {
                val g = Api.epg(c.id)
                if (g.isNotEmpty()) {
                    runOnUiThread {
                        if (list.getOrNull(cur)?.id != c.id) return@runOnUiThread
                        val now = System.currentTimeMillis() / 1000
                        var i = g.indexOfFirst { it.start in 1..now && it.end > now }
                        val inTime = i >= 0
                        if (i < 0) i = 0
                        val p = g[i]
                        bEpg.text = p.title
                        if (inTime && p.end > p.start) {
                            tStart.text = hm.format(Date(p.start * 1000))
                            tEnd.text = hm.format(Date(p.end * 1000))
                            val pct = ((now - p.start) * 100f / (p.end - p.start)).coerceIn(2f, 100f)
                            val lp = barFill.layoutParams as LinearLayout.LayoutParams
                            lp.weight = pct
                            barFill.layoutParams = lp
                            rowProg.visibility = View.VISIBLE
                        }
                        val nx = g.getOrNull(i + 1)
                        if (nx != null && nx.title.isNotBlank()) {
                            bNext.text = if (nx.start > 0) hm.format(Date(nx.start * 1000)) + "  " + nx.title else nx.title
                            rowNext.visibility = View.VISIBLE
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
