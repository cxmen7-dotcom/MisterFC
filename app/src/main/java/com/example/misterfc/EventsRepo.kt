package com.example.misterfc

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.example.misterfc.engine.GameEvent
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Eventos remotos (doble XP, etc.). El juego los descarga cuando hay internet y guarda la última copia,
 * así que sin conexión sigue usando los últimos eventos conocidos y todo funciona igual.
 * La consola (carpeta admin/) los publica editando el archivo events.json del repositorio.
 */
object EventsRepo {
    const val EVENTS_URL = "https://raw.githubusercontent.com/cxmen7-dotcom/MisterFC/main/events.json"
    private const val MAX_BYTES = 64 * 1024

    private fun file(ctx: Context) = File(ctx.filesDir, "events.json")

    fun parse(text: String): List<GameEvent> {
        val out = ArrayList<GameEvent>()
        try {
            val arr = JSONObject(text).optJSONArray("events") ?: return out
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val start = o.optLong("start", 0L)
                val end = o.optLong("end", 0L)
                if (end <= start) continue
                out.add(
                    GameEvent(
                        o.optString("id", "ev$i"), o.optString("type", ""), o.optString("title", ""),
                        o.optString("message", ""), o.optDouble("multiplier", 1.0), start, end,
                        o.optLong("amount", 0L), o.optString("target", "").trim().uppercase(),
                        o.optString("pname", "").trim().take(24), o.optInt("nat", 0), o.optInt("age", 0), o.optInt("ovr", 0), o.optInt("pot", 0), o.optString("pos", "")
                    )
                )
            }
        } catch (e: Exception) { /* JSON dañado: se ignora */ }
        return out
    }

    /** Código corto de este teléfono para recibir regalos dirigidos desde la consola. */
    fun playerCode(ctx: Context): String {
        val f = File(ctx.filesDir, "player_code.txt")
        try {
            if (f.exists()) {
                val t = f.readText().trim()
                if (t.length == 6) return t
            }
        } catch (e: Exception) { }
        val alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        val rnd = java.security.SecureRandom()
        val code = (1..6).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        try { f.writeText(code) } catch (e: Exception) { }
        return code
    }

    fun loadCached(ctx: Context): List<GameEvent> = try {
        val f = file(ctx)
        if (f.exists()) parse(f.readText()) else emptyList()
    } catch (e: Exception) { emptyList() }

    /** Descarga en un hilo aparte. onDone(null) si no hubo conexión o el archivo no es válido (se conserva la copia anterior). */
    fun fetch(ctx: Context, onDone: (List<GameEvent>?) -> Unit) {
        val app = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            var result: List<GameEvent>? = null
            try {
                val c = URL(EVENTS_URL + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
                c.setRequestProperty("Cache-Control", "no-cache")
                c.connectTimeout = 8000
                c.readTimeout = 8000
                c.useCaches = false
                if (c.responseCode == 200) {
                    val bytes = c.inputStream.use { it.readBytes() }
                    if (bytes.size <= MAX_BYTES) {
                        val text = String(bytes, Charsets.UTF_8)
                        JSONObject(text) // si no es JSON válido lanza excepción y no se guarda
                        file(app).writeText(text)
                        result = parse(text)
                    }
                }
                c.disconnect()
            } catch (e: Exception) { result = null }
            main.post { onDone(result) }
        }.start()
    }
}
