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
    private fun lockLabel() = "Bloquear canais adultos: " + if (Store.lockOn) "Ligado 🔒" else "Desligado"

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
                AlertDialog.Builder(this).setTitle("Pastas bloqueadas (senha 0000)")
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

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(dp(120), dp(20), dp(120), dp(20))
        val title = TextView(this)
        title.text = "Configurações"
        title.textSize = 30f
        title.setTextColor(LIME)
        title.gravity = Gravity.CENTER
        col.addView(title)
        fun add(t: String, f: () -> Unit): TextView {
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(10)
            val v = btn(t, 22f, onClick = f)
            col.addView(v, lp)
            return v
        }
        add("Escolher canais favoritos") { favs() }
        add("Informações da conta") { info() }
        logoBtn = add(logoLabel()) {
            Store.showLogos = !Store.showLogos
            logoBtn.text = logoLabel()
        }
        lockBtn = add(lockLabel()) { toggleLock() }
        add("Escolher pastas bloqueadas") { pickLocked(false) }
        add("Proporção de tela") { aspect() }
        add("Trocar senha") { pass() }
        add("Atualizar lista") { refresh() }
        add("Sair da conta") { logout() }
        val v = TextView(this)
        v.text = "Vision Player versão 1.0"
        v.setTextColor(Color.GRAY)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(16), 0, 0)
        col.addView(v)
        val sc = ScrollView(this)
        sc.setBackgroundColor(Color.BLACK)
        sc.addView(col)
        setContentView(sc)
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
