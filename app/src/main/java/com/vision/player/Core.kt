package com.vision.player

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder

data class Cat(val id: String, val name: String)
data class Ch(val id: String, val num: Int, val name: String, val icon: String, val cat: String)

object Store {
    private lateinit var p: SharedPreferences
    fun init(c: Context) { if (!::p.isInitialized) p = c.applicationContext.getSharedPreferences("vp", 0) }
    fun str(k: String, d: String = ""): String = p.getString(k, d) ?: d
    fun put(k: String, v: String) { p.edit().putString(k, v).apply() }
    var server: String
        get() = str("server")
        set(v) { put("server", v) }
    var user: String
        get() = str("user")
        set(v) { put("user", v) }
    var pass: String
        get() = str("pass")
        set(v) { put("pass", v) }
    var pin: String
        get() = str("pin", "8989")
        set(v) { put("pin", v) }
    var showLogos: Boolean
        get() = p.getBoolean("logos", true)
        set(v) { p.edit().putBoolean("logos", v).apply() }
    var lockOn: Boolean
        get() = p.getBoolean("lockOn", false)
        set(v) { p.edit().putBoolean("lockOn", v).apply() }
    var lockedCats: Set<String>
        get() = p.getStringSet("lockedCats", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("lockedCats", v).apply() }
    // Senha dos canais adultos (fixa)
    val adultPin: String get() = "0000"
    var aspect: Int
        get() = p.getInt("aspect", 0)
        set(v) { p.edit().putInt("aspect", v).apply() }
    var favs: Set<String>
        get() = p.getStringSet("favs", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("favs", v).apply() }
    // Pastas e canais ocultos (só afetam o "Assistir TV")
    var hiddenCats: Set<String>
        get() = p.getStringSet("hiddenCats", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("hiddenCats", v).apply() }
    var hiddenChans: Set<String>
        get() = p.getStringSet("hiddenChans", null)?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("hiddenChans", v).apply() }
}

object Net {
    private fun hasTransport(c: Context): Boolean = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val n = cm.activeNetwork
        val caps = if (n == null) null else cm.getNetworkCapabilities(n)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) { false }

    private fun reach(host: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), 2500) }
        true
    } catch (e: Exception) { false }

    /** Chamar fora da thread principal. */
    fun online(c: Context): Boolean {
        if (!hasTransport(c)) return false
        if (reach("1.1.1.1", 443) || reach("8.8.8.8", 53)) return true
        val s = Store.server
        if (s.isNotEmpty()) {
            try {
                val u = URL(s)
                return reach(u.host, if (u.port > 0) u.port else 80)
            } catch (e: Exception) {}
        }
        return false
    }
}

object Api {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    fun fix(s: String): String {
        var x = s.trim().trimEnd('/')
        if (!x.startsWith("http")) x = "http://$x"
        return x
    }
    fun http(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "VisionPlayer/1.2")
        return c.inputStream.bufferedReader().use { it.readText() }
    }
    fun api(action: String = "", extra: String = ""): String {
        var u = "${Store.server}/player_api.php?username=${enc(Store.user)}&password=${enc(Store.pass)}"
        if (action.isNotEmpty()) u += "&action=$action"
        return http(u + extra)
    }
    fun auth(): JSONObject {
        val ui = JSONObject(api()).optJSONObject("user_info")
        if (ui == null || ui.optString("auth") != "1" || ui.optString("status", "Active") != "Active") throw Exception("auth")
        return ui
    }
    fun url(c: Ch) = "${Store.server}/live/${enc(Store.user)}/${enc(Store.pass)}/${c.id}.m3u8"
    fun epg(id: String): List<String> {
        val a = JSONObject(api("get_short_epg", "&stream_id=$id&limit=2")).optJSONArray("epg_listings") ?: return emptyList()
        return (0 until a.length()).map { String(Base64.decode(a.getJSONObject(it).optString("title"), Base64.DEFAULT), Charsets.UTF_8) }
    }
}

object Data {
    var cats = listOf<Cat>()
    var chans = listOf<Ch>()
    var ok = false
    @Synchronized
    fun ensure() {
        if (ok) return
        val ca = JSONArray(Api.api("get_live_categories"))
        val ch = JSONArray(Api.api("get_live_streams"))
        cats = (0 until ca.length()).map { val o = ca.getJSONObject(it); Cat(o.optString("category_id"), o.optString("category_name")) }
        chans = (0 until ch.length()).map { val o = ch.getJSONObject(it); Ch(o.optString("stream_id"), o.optInt("num", it + 1), o.optString("name"), o.optString("stream_icon"), o.optString("category_id")) }
        if (chans.isEmpty()) throw Exception("vazio")
        ok = true
    }
    fun reset() { ok = false }
    fun inCat(id: String) = chans.filter { it.cat == id }
    fun favs(): List<Ch> { val f = Store.favs; return chans.filter { it.id in f } }

    // "Assistir TV": já sem as pastas e canais ocultados nas configurações
    fun liveIn(id: String): List<Ch> {
        if (id in Store.hiddenCats) return emptyList()
        val hc = Store.hiddenChans
        return chans.filter { it.cat == id && it.id !in hc }
    }
    fun liveCats(): List<Cat> = cats.filter { liveIn(it.id).isNotEmpty() }
    fun livePool(): List<Ch> {
        val hcat = Store.hiddenCats
        val hch = Store.hiddenChans
        return chans.filter { it.cat !in hcat && it.id !in hch }
    }
}
