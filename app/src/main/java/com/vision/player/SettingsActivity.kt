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
    private lateinit var homeBtn: TextView

    private fun logoLabel() = "Logo dos Canais: " + if (Store.showLogos) "Ligado" else "Desligado"
    private fun lockLabel() = "Bloquear Canais Adultos: " + if (Store.lockOn) "Ligado 🔒" else "Desligado"

    private fun homeLabel() = "Ativar Página Inicial: " + if (Store.homeOn) "Ligado" else "Desligado"

    private fun toggleHome() {
        if (Store.homeOn) {
            vpDialog("⚠️ Atenção", "Quando desativado, ao abrir o aplicativo ele irá para o último canal assistido.\n\nContinuar ?", true,
                Pair<String, () -> Unit>("Sim", {
                    Store.homeOn = false
                    homeBtn.text = homeLabel()
                    toast("Página Inicial desativada")
                }),
                Pair<String, () -> Unit>("Não", { }))
        } else {
            Store.homeOn = true
            homeBtn.text = homeLabel()
            toast("Página Inicial ativada")
        }
    }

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

    private fun looksAdult(n: String) = isAdultName(n)

    // Carrega a lista (com a bolinha verde girando) e só então executa
    private fun withData(then: () -> Unit) {
        spin(true)
        Thread {
            try {
                Data.ensure()
                runOnUiThread { spin(false); then() }
            } catch (e: Exception) {
                runOnUiThread { spin(false); toast("Lista indisponível") }
            }
        }.start()
    }

    // Escolher quais pastas (categorias) ficam com cadeado. Senha dos canais adultos: 0000
    private fun pickLocked(auto: Boolean) {
        withData {
                val cats = Data.cats
                val saved = Store.lockedCats
                val checked = BooleanArray(cats.size) {
                    if (saved.isEmpty() && auto) looksAdult(cats[it].name) else cats[it].id in saved
                }
                AlertDialog.Builder(this).setTitle("Pastas bloqueadas (senha 0000)")
                    .setMultiChoiceItems(cats.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                    .setPositiveButton("Salvar") { _, _ ->
                        val ids = cats.filterIndexed { i, _ -> checked[i] }.map { it.id }.toSet()
                        Store.lockedCats = ids
                        toast(if (ids.isEmpty()) "Nenhuma pasta bloqueada" else "${ids.size} pasta(s) bloqueada(s)")
                    }
                    .setNegativeButton("Cancelar", null).show()
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(70), dp(12), dp(70), dp(20))
        val title = TextView(this)
        title.text = "Configurações"
        title.textSize = 26f
        title.setTextColor(LIME)
        title.gravity = Gravity.CENTER
        col.addView(title)

        fun mk(t: String, accent: Int = LIME, f: () -> Unit): TextView =
            btn(t, 17f, radius = 12, accent = accent, padV = 9, onClick = f)

        // Título da seção + botões em 2 colunas
        fun section(name: String, vararg items: View) {
            val hd = TextView(this)
            hd.text = name
            hd.textSize = 18f
            hd.setTextColor(LIME)
            hd.setTypeface(null, Typeface.BOLD)
            hd.setPadding(dp(6), dp(12), 0, dp(2))
            col.addView(hd)
            var i = 0
            while (i < items.size) {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.HORIZONTAL
                for (j in i until minOf(i + 2, items.size)) {
                    val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    lp.setMargins(dp(5), dp(4), dp(5), dp(4))
                    row.addView(items[j], lp)
                }
                if (i + 1 >= items.size) {
                    val lp = LinearLayout.LayoutParams(0, 1, 1f)
                    lp.setMargins(dp(5), dp(4), dp(5), dp(4))
                    row.addView(View(this), lp)
                }
                col.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
                i += 2
            }
        }

        val bFav = mk("Escolher Canais Favoritos") { favs() }
        val bInfo = mk("Informações da Conta") { info() }
        val bRefresh = mk("Atualizar Lista") { refresh() }
        val bOut = mk("Sair da Conta", RED) { logout() }
        logoBtn = mk(logoLabel()) {
            Store.showLogos = !Store.showLogos
            logoBtn.text = logoLabel()
        }
        lockBtn = mk(lockLabel()) { toggleLock() }
        val bHideCats = mk("Ocultar Pastas") { hideCats() }
        val bHideChans = mk("Ocultar Canais") { hideChans() }
        val bLockCats = mk("Bloquear Pastas") { pickLocked(false) }
        val bAspect = mk("Proporção de Tela") { aspect() }
        val bPass = mk("Trocar Senha") { pass() }
        homeBtn = mk(homeLabel()) { toggleHome() }

        section("Canais Favoritos", bFav)
        section("Conta", bInfo, bRefresh, bOut)
        section("Canais", logoBtn, lockBtn, bHideCats, bHideChans, bLockCats)
        section("Página Inicial", homeBtn)
        section("Aplicativo", bAspect, bPass)

        val v = TextView(this)
        v.text = "Vision Player versão " + versionName()
        v.setTextColor(Color.GRAY)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(16), 0, 0)
        col.addView(v)
        val sc = ScrollView(this)
        sc.setBackgroundColor(Color.BLACK)
        sc.addView(col)
        setContentView(sc)
        bFav.requestFocus()
    }

    // Ocultar pastas inteiras do "Assistir TV"
    private fun hideCats() {
        withData {
                val cats = Data.cats
                val saved = Store.hiddenCats
                val checked = BooleanArray(cats.size) { cats[it].id in saved }
                AlertDialog.Builder(this).setTitle("Ocultar Pastas (marque as que quer esconder)")
                    .setMultiChoiceItems(cats.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                    .setPositiveButton("Salvar") { _, _ ->
                        val ids = cats.filterIndexed { i, _ -> checked[i] }.map { it.id }.toSet()
                        Store.hiddenCats = ids
                        toast(if (ids.isEmpty()) "Nenhuma pasta oculta" else "${ids.size} pasta(s) oculta(s)")
                    }
                    .setNegativeButton("Cancelar", null).show()
        }
    }

    // Ocultar canais específicos dentro de uma pasta
    private fun hideChans() {
        withData {
                val names = Data.cats.map { it.name }.toTypedArray()
                AlertDialog.Builder(this).setTitle("Pasta").setItems(names) { _, i -> pickHidden(Data.cats[i]) }.show()
        }
    }

    private fun pickHidden(c: Cat) {
        val list = Data.inCat(c.id)
        val hid = Store.hiddenChans
        val checked = BooleanArray(list.size) { list[it].id in hid }
        AlertDialog.Builder(this).setTitle("Ocultar canais: " + c.name)
            .setMultiChoiceItems(list.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
            .setPositiveButton("Salvar") { _, _ ->
                val n = Store.hiddenChans.toMutableSet()
                list.forEachIndexed { i, ch -> if (checked[i]) n.add(ch.id) else n.remove(ch.id) }
                Store.hiddenChans = n
                toast("Canais ocultos salvos")
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun favs() {
        withData {
                val names = Data.cats.map { it.name }.toTypedArray()
                AlertDialog.Builder(this).setTitle("Categoria").setItems(names) { _, i -> pick(Data.cats[i]) }.show()
        }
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
        spin(true)
        Thread {
            try {
                val u = Api.auth()
                val exp = u.optString("exp_date")
                val d = if (exp.isEmpty() || exp == "null") "Ilimitada" else SimpleDateFormat("dd/MM/yyyy").format(Date(exp.toLong() * 1000))
                val t = "Validade: $d\nConexões ativas: ${u.optString("active_cons")}\nConexões máximas: ${u.optString("max_connections")}\nUsuário: ${Store.user}"
                runOnUiThread { spin(false); AlertDialog.Builder(this).setTitle("Conta").setMessage(t).setPositiveButton("OK", null).show() }
            } catch (e: Exception) {
                runOnUiThread { spin(false); toast("Lista indisponível") }
            }
        }.start()
    }

    private fun aspect() {
        AlertDialog.Builder(this).setTitle("Proporção de tela")
            .setSingleChoiceItems(arrayOf("Ajustar", "Esticar", "Preencher"), Store.aspect) { d, i -> Store.aspect = i; d.dismiss() }
            .show()
    }

    private fun pass() {
        numPad("Nova senha (4 a 8 números)", 0, 8) { x ->
            if (x.length >= 4) { Store.pin = x; toast("Senha alterada"); true } else { toast("Senha muito curta"); false }
        }
    }

    private fun refresh() {
        Data.reset()
        spin(true)
        Thread {
            try { Data.ensure(); runOnUiThread { spin(false); toast("Lista atualizada") } }
            catch (e: Exception) { runOnUiThread { spin(false); toast("Lista indisponível") } }
        }.start()
    }

    private fun logout() {
        vpDialog("Sair da conta?", "Você precisará entrar novamente.", true,
            Pair<String, () -> Unit>("Sair", {
                Store.server = ""; Store.user = ""; Store.pass = ""
                Store.favs = emptySet(); Store.lockedCats = emptySet()
                Store.hiddenCats = emptySet(); Store.hiddenChans = emptySet()
                Store.put("lastLive", ""); Store.put("lastFav", ""); Store.put("lastMode", ""); Store.put("recent", ""); Store.profileName = ""
                Session.reset()
                Data.reset()
                startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
            }),
            Pair<String, () -> Unit>("Cancelar", { }))
    }
}
