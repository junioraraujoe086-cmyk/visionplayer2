package com.vision.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date

class SettingsActivity : Activity() {
    private lateinit var logoBtn: TextView
    private lateinit var lockBtn: TextView

    private fun logoLabel() = "Logos dos canais: " + if (Store.showLogos) "Ligado" else "Desligado"
    private fun lockLabel() = "Bloquear canais adultos: " + if (Store.lockOn) "Ligado" else "Desligado"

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
        return listOf("adult", "xxx", "18+", "+18", "porn", "sexo", "sex", "erotic", "erótic", "erotic").any { x.contains(it) }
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
                AlertDialog.Builder(this).setTitle("Pastas com bloqueio adulto (senha 0000)")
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

    private fun pickHiddenCats() {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val cats = Data.cats
                val saved = Store.hiddenCats
                val checked = BooleanArray(cats.size) { cats[it].id in saved }
                AlertDialog.Builder(this).setTitle("Pastas ocultas no Assistir TV")
                    .setMultiChoiceItems(cats.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                    .setPositiveButton("Salvar") { _, _ ->
                        Store.hiddenCats = cats.filterIndexed { i, _ -> checked[i] }.map { it.id }.toSet()
                        toast("Pastas atualizadas")
                    }.setNegativeButton("Cancelar", null).show()
            }
        }.start()
    }

    private fun pickHiddenChannels() {
        Thread {
            try { Data.ensure() } catch (e: Exception) { runOnUiThread { toast("Lista indisponível") }; return@Thread }
            runOnUiThread {
                val all = Data.chans.filter { it.cat !in Store.hiddenCats }
                val cats = Data.cats.filter { c -> all.any { it.cat == c.id } }
                val names = cats.map { it.name }.toTypedArray()
                AlertDialog.Builder(this).setTitle("Escolha a pasta").setItems(names) { _, pos ->
                    val cat = cats[pos]
                    val list = Data.inCat(cat.id)
                    val saved = Store.hiddenChannels
                    val checked = BooleanArray(list.size) { list[it].id in saved }
                    AlertDialog.Builder(this).setTitle("Canais: ${cat.name}")
                        .setMultiChoiceItems(list.map { it.name }.toTypedArray(), checked) { _, i, v -> checked[i] = v }
                        .setPositiveButton("Salvar") { _, _ ->
                            val ids = saved.toMutableSet()
                            list.forEachIndexed { i, ch -> if (checked[i]) ids.add(ch.id) else ids.remove(ch.id) }
                            Store.hiddenChannels = ids
                            toast("Canais atualizados")
                        }.setNegativeButton("Cancelar", null).show()
                }.show()
            }
        }.start()
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(36), dp(14), dp(36), dp(14))
        val title = TextView(this)
        title.text = "Configurações"
        title.textSize = 27f
        title.setTextColor(LIME)
        title.gravity = Gravity.CENTER
        col.addView(title)
        fun section(t: String) {
            val v = TextView(this); v.text = t; v.textSize = 17f; v.setTextColor(LIME)
            v.setPadding(dp(4), dp(12), dp(4), dp(2)); col.addView(v)
        }
        fun add(t: String, f: () -> Unit, red: Boolean = false): TextView {
            val v = btn(t, 16f, radius = 16, onClick = f)
            if (red) { val bg = android.graphics.drawable.GradientDrawable(); bg.setColor(Color.parseColor("#8F2020")); bg.cornerRadius = dp(16).toFloat(); bg.setStroke(dp(2), Color.parseColor("#FF5252")); v.background = bg }
            return v
        }
        fun pair(a: Pair<String, () -> Unit>, b: Pair<String, () -> Unit>, redSecond: Boolean = false) {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
            val x = LinearLayout.LayoutParams(0, dp(58), 1f); x.setMargins(dp(5), dp(4), dp(5), dp(4))
            row.addView(add(a.first, a.second), x)
            row.addView(add(b.first, b.second, redSecond), x)
            col.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        section("Canais Favoritos")
        val favButton = add("Escolher Canais Favoritos", { favs() })
        val favLp = LinearLayout.LayoutParams(-1, dp(58)); favLp.setMargins(dp(5), dp(4), dp(5), dp(4))
        col.addView(favButton, favLp)
        section("Conta")
        pair("Informações da Conta" to { info() }, "Atualizar Lista" to { refresh() })
        val logoutButton = add("Sair da Conta", { logout() }, true)
        val logoutLp = LinearLayout.LayoutParams(-1, dp(58)); logoutLp.setMargins(dp(5), dp(4), dp(5), dp(4))
        col.addView(logoutButton, logoutLp)
        section("Canais")
        val row1 = LinearLayout(this); row1.orientation = LinearLayout.HORIZONTAL
        val lp1 = LinearLayout.LayoutParams(0, dp(58), 1f); lp1.setMargins(dp(5), dp(4), dp(5), dp(4))
        logoBtn = add(logoLabel(), { Store.showLogos = !Store.showLogos; logoBtn.text = logoLabel() })
        lockBtn = add(lockLabel(), { toggleLock() })
        row1.addView(logoBtn, lp1); row1.addView(lockBtn, lp1); col.addView(row1)
        pair("Ocultar Pastas" to { pickHiddenCats() }, "Bloquear Pastas" to { pickLocked(false) })
        val hideChannels = add("Ocultar Canais", { pickHiddenChannels() })
        val hideLp = LinearLayout.LayoutParams(-1, dp(58)); hideLp.setMargins(dp(5), dp(4), dp(5), dp(4))
        col.addView(hideChannels, hideLp)
        section("Aplicativo")
        pair("Proporção de Tela" to { aspect() }, "Trocar Senha" to { pass() })
        val v = TextView(this); v.text = "Vision Player versão 1.2"; v.setTextColor(Color.GRAY); v.gravity = Gravity.CENTER
        v.setPadding(0, dp(12), 0, 0); col.addView(v)
        val sc = ScrollView(this); sc.setBackgroundColor(Color.BLACK); sc.addView(col); setContentView(sc)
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
                Store.favs = emptySet(); Store.lockedCats = emptySet(); Store.put("lastLive", ""); Store.put("lastFav", "")
                Data.reset()
                startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            .setNegativeButton("Cancelar", null).show()
    }
}
