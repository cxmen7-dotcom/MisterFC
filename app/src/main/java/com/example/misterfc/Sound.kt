package com.example.misterfc

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sonidos y música generados por código (sin archivos de audio ni licencias).
 * Los efectos y la música se sintetizan al abrir la app, en un hilo aparte.
 */
object Sound {
    enum class Fx { GOAL, GOAL_AGAINST, WHISTLE, WIN, LOSE, COIN, CLICK, ERROR, LEVEL }

    private const val RATE = 22050
    private val io = Executors.newSingleThreadExecutor()
    private val tracks = HashMap<Fx, AudioTrack>()
    private var music: AudioTrack? = null
    private var ready = false
    private var inForeground = false
    @Volatile var sfxOn = true; private set
    @Volatile var musicOn = true; private set
    private var prefsCtx: Context? = null

    fun init(ctx: Context) {
        if (prefsCtx != null) return
        prefsCtx = ctx.applicationContext
        val p = ctx.getSharedPreferences("sound", Context.MODE_PRIVATE)
        sfxOn = p.getBoolean("sfx", true)
        musicOn = p.getBoolean("music", true)
        io.execute {
            try {
                for (fx in Fx.values()) tracks[fx] = makeStatic(effect(fx), 0.9f, false)
                music = makeStatic(song(), 0.22f, true)
                ready = true
                if (inForeground && musicOn) music?.play()
            } catch (_: Throwable) { ready = false }
        }
    }

    fun setSfx(on: Boolean) { sfxOn = on; save() }
    fun setMusic(on: Boolean) {
        musicOn = on; save()
        io.execute { try { if (on && inForeground) music?.play() else music?.pause() } catch (_: Throwable) {} }
    }

    private fun save() {
        prefsCtx?.getSharedPreferences("sound", Context.MODE_PRIVATE)?.edit()?.putBoolean("sfx", sfxOn)?.putBoolean("music", musicOn)?.apply()
    }

    fun onResume() { inForeground = true; io.execute { try { if (ready && musicOn) music?.play() } catch (_: Throwable) {} } }
    fun onPause() { inForeground = false; io.execute { try { music?.pause() } catch (_: Throwable) {} } }

    fun play(fx: Fx) {
        if (!sfxOn || !ready) return
        io.execute {
            try {
                val t = tracks[fx] ?: return@execute
                t.stop(); t.reloadStaticData(); t.play()
            } catch (_: Throwable) {}
        }
    }

    // ---------------------------------------------------------------- síntesis

    private fun makeStatic(data: ShortArray, vol: Float, loop: Boolean): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(data.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(data, 0, data.size)
        t.setVolume(vol)
        if (loop) t.setLoopPoints(0, data.size, -1)
        return t
    }

    private class Note(val freq: Double, val ms: Int, val vol: Double = 0.6, val wave: Int = 0, val startMs: Int = -1)

    private fun wave(kind: Int, ph: Double): Double = when (kind) {
        1 -> 2.0 * Math.abs(2.0 * (ph - Math.floor(ph + 0.5))) - 1.0     // triangular
        2 -> if (sin(2 * PI * ph) >= 0) 0.6 else -0.6                    // cuadrada suave
        else -> sin(2 * PI * ph)
    }

    /** Mezcla notas en una pista; cada nota empieza donde acaba la anterior salvo que tenga startMs. */
    private fun mix(notes: List<Note>, tailMs: Int = 150): ShortArray {
        var cursor = 0; var end = 0
        val placed = notes.map { n -> val s = if (n.startMs >= 0) n.startMs else cursor; cursor = s + n.ms; end = maxOf(end, s + n.ms); n to s }
        val total = (end + tailMs) * RATE / 1000
        val buf = DoubleArray(total)
        for ((n, s) in placed) {
            val i0 = s * RATE / 1000; val len = (n.ms + tailMs / 2) * RATE / 1000
            for (i in 0 until len) {
                val idx = i0 + i; if (idx >= total) break
                val tt = i / RATE.toDouble()
                val atk = minOf(1.0, i / (RATE * 0.008))
                val env = atk * exp(-tt * (4000.0 / maxOf(n.ms, 60)))
                buf[idx] += wave(n.wave, (n.freq * tt) % 1.0) * env * n.vol
            }
        }
        return ShortArray(total) { (buf[it].coerceIn(-1.0, 1.0) * 30000).toInt().toShort() }
    }

    private fun hz(semi: Int) = 440.0 * Math.pow(2.0, (semi) / 12.0) // semi respecto a La4

    private fun effect(fx: Fx): ShortArray = when (fx) {
        Fx.GOAL -> mix(listOf(Note(hz(-2), 110, 0.5, 1), Note(hz(2), 110, 0.5, 1), Note(hz(5), 110, 0.55, 1), Note(hz(10), 420, 0.6, 1),
            Note(hz(14), 380, 0.35, 0, 330), Note(hz(17), 380, 0.3, 0, 330)))
        Fx.GOAL_AGAINST -> mix(listOf(Note(hz(-5), 200, 0.55, 1), Note(hz(-9), 420, 0.55, 1)))
        Fx.WHISTLE -> mix(listOf(Note(2900.0, 260, 0.35, 0), Note(3050.0, 420, 0.35, 0)), 80)
        Fx.WIN -> mix(listOf(Note(hz(-2), 140, 0.5, 1), Note(hz(-2), 140, 0.5, 1), Note(hz(-2), 140, 0.5, 1), Note(hz(2), 360, 0.55, 1),
            Note(hz(0), 160, 0.5, 1), Note(hz(2), 160, 0.5, 1), Note(hz(5), 620, 0.6, 1)))
        Fx.LOSE -> mix(listOf(Note(hz(-2), 260, 0.5, 1), Note(hz(-5), 260, 0.5, 1), Note(hz(-9), 600, 0.5, 1)))
        Fx.COIN -> mix(listOf(Note(hz(14), 70, 0.45, 2), Note(hz(19), 260, 0.45, 2)))
        Fx.CLICK -> mix(listOf(Note(hz(12), 40, 0.35, 0)), 40)
        Fx.ERROR -> mix(listOf(Note(hz(-14), 110, 0.5, 2), Note(hz(-14), 160, 0.5, 2, 150)))
        Fx.LEVEL -> mix(listOf(Note(hz(3), 100, 0.45, 1), Note(hz(7), 100, 0.45, 1), Note(hz(10), 100, 0.45, 1), Note(hz(15), 400, 0.5, 1)))
    }

    /** Melodía suave en bucle: 8 compases con acordes Am – F – C – G y notas de escala pentatónica. */
    private fun song(): ShortArray {
        val beat = 520               // ms por tiempo
        val chords = listOf(listOf(-12, -9, -5), listOf(-16, -12, -9), listOf(-21, -17, -14), listOf(-19, -15, -12)) // La menor, Fa, Do, Sol (en semitonos desde A4)
        val roots = listOf(-24, -28, -21, -26)
        val pent = intArrayOf(0, 3, 5, 7, 10, 12, 15)    // pentatónica menor de La
        val notes = ArrayList<Note>()
        val rnd = java.util.Random(7)
        for (bar in 0 until 8) {
            val ci = bar % 4
            val t0 = bar * 4 * beat
            for (ch in chords[ci]) notes.add(Note(hz(ch), 4 * beat, 0.10, 0, t0))
            for (b in 0 until 4) notes.add(Note(hz(roots[ci]), beat - 40, 0.22, 1, t0 + b * beat))
            var last = 5
            for (e in 0 until 8) {
                if (rnd.nextInt(10) < 3) continue
                val step = (last + rnd.nextInt(3) - 1).coerceIn(0, pent.size - 1)
                last = step
                notes.add(Note(hz(pent[step]), beat / 2 + 120, 0.13, 1, t0 + e * (beat / 2)))
            }
        }
        val total = 8 * 4 * beat
        val data = mix(notes, 0)
        // recorta a una duración exacta para que el bucle no tenga cortes
        val n = total * RATE / 1000
        return if (data.size >= n) data.copyOf(n) else data.copyOf(n)
    }
}
