package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date

class SettingsActivity : Activity() {
    private lateinit var logoBtn: TextView
    private lateinit var lockBtn: TextView
    private val RED = Color.parseColor("#FF3B30")

    private fun logoLabel() = "Logo dos Canais: " + if (Store.showLogos) "Ligado" else "Desligado"
    private fun lockLabel() = "Bloquear Canais Adultos: " + if (Store.lockOn) "Ligado" else "Desligado"

    private fun toggleLock() {
        if (Store.lockOn) {
            Store.lockOn = false
            lockBtn.text = lockLabel()
            toast("Bloqueio desligado")
        } else {
            Store.lockOn = true
            lockBtn.text = lockLabel()
            if (Store.lockedCats.isEmpty()) pickLocked(true) else toast("Bloqueio ligado")
        }
    }

    private fun looksAdult(n: String): Boolean {
        val x = n.lowercase()
        return listOf("adult", "xxx", "18+", "+18", "porn", "sexo", "sex", "erotic", "erótic").any { x.contains(it) }
    }

    // Escolher quais pastas (categorias) ficam com cadeado. Senha dos canais adultos: 0000
    private fun pickLocked(auto: Boolean) {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val cats = Data.cats
                val saved = Store.lockedCats
                val checked = BooleanArray(cats.size) {
                    if (saved.isEmpty() && auto) looksAdult(cats[it].name) else cats[it].id in saved
                }
                AlertDialog.Builder(this).setTitle("Bloquear pastas (senha 0000)")
                    .setMultiChoiceItems(cats.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                    .setPositiveButton("Salvar") { _, _ ->
                        val ids = cats.filterIndexed { i, _ -> checked[i] }.map { it.id }.toSet()
                        Store.lockedCats = ids
                        toast(if (ids.isEmpty()) "Nenhuma pasta bloqueada" else "${ids.size} pasta(s) bloqueada(s)")
                    }
                    .setNegativeButton("Cancelar", null).show()
            }
        }.start()
    }

    // Ocultar pastas do Ao Vivo
    private fun pickHidden() {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val cats = Data.cats
                val saved = Store.hiddenCats
                val checked = BooleanArray(cats.size) { cats[it].id in saved }
                val dlg = AlertDialog.Builder(this).setTitle("Ocultar pastas (marque as que quer esconder)")
                    .setMultiChoiceItems(cats.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                    .setPositiveButton("Salvar") { _, _ ->
                        val ids = cats.filterIndexed { i, _ -> checked[i] }.map { it.id }.toSet()
                        Store.hiddenCats = ids
                        toast(if (ids.isEmpty()) "Nenhuma pasta oculta" else "${ids.size} pasta(s) oculta(s)")
                    }
                    .setNeutralButton("Marcar todas", null)
                    .setNegativeButton("Cancelar", null).create()
                dlg.show()
                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    for (i in cats.indices) { checked[i] = true; dlg.listView.setItemChecked(i, true) }
                }
            }
        }.start()
    }

    // Ocultar canais de uma pasta
    private fun hideChannels() {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val names = Data.cats.map { it.name }.toTypedArray()
                AlertDialog.Builder(this).setTitle("Pasta").setItems(names) { _, i -> pickHiddenChannels(Data.cats[i]) }.show()
            }
        }.start()
    }

    private fun pickHiddenChannels(c: Cat) {
        val list = Data.inCat(c.id)
        val hid = Store.hiddenChs
        val checked = BooleanArray(list.size) { list[it].id in hid }
        AlertDialog.Builder(this).setTitle("Ocultar canais: ${c.name}")
            .setMultiChoiceItems(list.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
            .setPositiveButton("Salvar") { _, _ ->
                val n = Store.hiddenChs.toMutableSet()
                list.forEachIndexed { i, ch -> if (checked[i]) n.add(ch.id) else n.remove(ch.id) }
                Store.hiddenChs = n
                toast("Canais ocultos salvos")
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun mk(t: String, red: Boolean = false, f: () -> Unit): TextView =
        btn(t, 17f, radius = 12, accent = if (red) RED else LIME, vpad = 10, hpad = 12, onClick = f)

    // Coloca os botões em 2 colunas
    private fun grid(col: LinearLayout, items: List<TextView>) {
        var i = 0
        while (i < items.size) {
            val r = LinearLayout(this)
            r.baselineAligned = false
            val l1 = LinearLayout.LayoutParams(0, -1, 1f)
            l1.setMargins(dp(5), dp(4), dp(5), dp(4))
            r.addView(items[i], l1)
            val l2 = LinearLayout.LayoutParams(0, if (i + 1 < items.size) -1 else 0, 1f)
            l2.setMargins(dp(5), dp(4), dp(5), dp(4))
            if (i + 1 < items.size) r.addView(items[i + 1], l2) else r.addView(View(this), l2)
            col.addView(r, LinearLayout.LayoutParams(-1, -2))
            i += 2
        }
    }

    private fun header(col: LinearLayout, t: String) {
        val h = TextView(this)
        h.text = t
        h.textSize = 19f
        h.setTypeface(null, Typeface.BOLD)
        h.setTextColor(LIME)
        h.setPadding(dp(6), dp(12), 0, dp(2))
        col.addView(h)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(70), dp(14), dp(70), dp(14))
        val title = TextView(this)
        title.text = "Configurações"
        title.textSize = 28f
        title.setTextColor(Color.WHITE)
        title.setTypeface(null, Typeface.BOLD)
        title.gravity = Gravity.CENTER
        col.addView(title)

        val favBtn = mk("Escolher Canais Favoritos") { favs() }
        header(col, "Canais Favoritos")
        grid(col, listOf(favBtn))

        header(col, "Conta")
        grid(col, listOf(
            mk("Informações da Conta") { info() },
            mk("Atualizar Lista") { refresh() },
            mk("Sair da Conta", red = true) { logout() }
        ))

        logoBtn = mk(logoLabel()) {
            Store.showLogos = !Store.showLogos
            logoBtn.text = logoLabel()
        }
        lockBtn = mk(lockLabel()) { toggleLock() }
        header(col, "Canais")
        grid(col, listOf(
            logoBtn,
            lockBtn,
            mk("Ocultar Pastas") { pickHidden() },
            mk("Bloquear Pastas") { pickLocked(false) },
            mk("Ocultar Canais") { hideChannels() }
        ))

        header(col, "Aplicativo")
        grid(col, listOf(
            mk("Proporção de Tela") { aspect() },
            mk("Trocar Senha") { pass() }
        ))

        val v = TextView(this)
        v.text = "Vision Player versão $APP_VERSION"
        v.setTextColor(Color.GRAY)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(14), 0, 0)
        col.addView(v)
        val sc = ScrollView(this)
        sc.setBackgroundColor(Color.BLACK)
        sc.addView(col)
        setContentView(sc)
        favBtn.requestFocus()
    }

    private fun favs() {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val names = Data.cats.map { it.name }.toTypedArray()
                AlertDialog.Builder(this).setTitle("Categoria").setItems(names) { _, i -> pick(Data.cats[i]) }.show()
            }
        }.start()
    }

    private fun pick(c: Cat) {
        val list = Data.inCat(c.id)
        val f = Store.favs
        val checked = BooleanArray(list.size) { list[it].id in f }
        AlertDialog.Builder(this).setTitle(c.name)
            .setMultiChoiceItems(list.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
            .setPositiveButton("Salvar") { _, _ ->
                val n = Store.favs.toMutableSet()
                list.forEachIndexed { i, ch -> if (checked[i]) n.add(ch.id) else n.remove(ch.id) }
                Store.favs = n
                toast("Favoritos salvos")
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun info() {
        Thread {
            try {
                val u = Api.auth()
                val exp = u.optString("exp_date")
                val d = if (exp.isEmpty() || exp == "null") "Ilimitada" else SimpleDateFormat("dd/MM/yyyy").format(Date(exp.toLong() * 1000))
                val t = "Validade: $d\nConexões ativas: ${u.optString("active_cons")}\nConexões máximas: ${u.optString("max_connections")}\nUsuário: ${Store.user}"
                runOnUiThread { AlertDialog.Builder(this).setTitle("Conta").setMessage(t).setPositiveButton("OK", null).show() }
            } catch (e: Exception) {
                runOnUiThread { toast("Lista indisponível") }
            }
        }.start()
    }

    private fun aspect() {
        AlertDialog.Builder(this).setTitle("Proporção de tela")
            .setSingleChoiceItems(arrayOf("Ajustar", "Esticar", "Preencher"), Store.aspect) { d, i -> Store.aspect = i; d.dismiss() }
            .show()
    }

    private fun pass() {
        val e = EditText(this)
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        e.hint = "Nova senha (mínimo 4 números)"
        AlertDialog.Builder(this).setTitle("Trocar senha").setView(e)
            .setPositiveButton("Salvar") { _, _ ->
                val s = e.text.toString()
                if (s.length >= 4) { Store.pin = s; toast("Senha alterada") } else toast("Senha muito curta")
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun refresh() {
        Data.reset()
        toast("Atualizando...")
        Thread {
            try { Data.ensure(); runOnUiThread { toast("Lista atualizada") } } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") } }
        }.start()
    }

    private fun logout() {
        AlertDialog.Builder(this).setTitle("Sair da conta?")
            .setPositiveButton("Sair") { _, _ ->
                Store.server = ""; Store.user = ""; Store.pass = ""
                Store.favs = emptySet(); Store.lockedCats = emptySet(); Store.hiddenCats = emptySet(); Store.hiddenChs = emptySet(); Store.put("lastLive", ""); Store.put("lastFav", "")
                Data.reset()
                startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            .setNegativeButton("Cancelar", null).show()
    }
}
