package com.example.misterfc

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import android.graphics.Bitmap
import com.example.misterfc.engine.CatchUp
import com.example.misterfc.engine.Events
import com.example.misterfc.engine.GameEvent
import com.example.misterfc.engine.Game
import com.example.misterfc.engine.MatchReport
import com.example.misterfc.engine.OfferResult
import com.example.misterfc.engine.SeasonSummary
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.util.concurrent.Executors

/**
 * Guarda y carga la partida en el almacenamiento del teléfono (sin internet)
 * y expone el estado a la interfaz.
 *
 * `tick` sube cada vez que algo cambia en el juego, para que Compose vuelva a dibujar.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    var game by mutableStateOf<Game?>(null)
        private set
    var tick by mutableIntStateOf(0)
        private set
    var report by mutableStateOf<MatchReport?>(null)
        private set
    var summary by mutableStateOf<SeasonSummary?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
    var crest by mutableStateOf<ImageBitmap?>(null)
        private set
    var catchUp by mutableStateOf<CatchUp?>(null)
        private set
    var events by mutableStateOf<List<GameEvent>>(emptyList())
        private set
    private var lastFetch = 0L

    private var pendingAd = false

    private val saveFile: File
        get() = File(getApplication<Application>().filesDir, "career.sav")

    init {
        game = loadFromDisk() ?: Game.create(System.nanoTime())
        crest = CrestManager.load(getApplication())?.asImageBitmap()
        events = EventsRepo.loadCached(getApplication())
        attachEvents()
    }

    private fun loadFromDisk(): Game? = try {
        if (!saveFile.exists()) null
        else ObjectInputStream(saveFile.inputStream().buffered()).use { it.readObject() as Game }
    } catch (e: Throwable) {
        null // partida de una versión anterior o dañada: se empieza una nueva
    }

    private val io = Executors.newSingleThreadExecutor()

    /** Serializa en el momento (rápido) y escribe el archivo en un hilo aparte para no trabar la pantalla. */
    fun save() {
        val g = game ?: return
        refreshReminder()
        val bytes = try {
            val bos = ByteArrayOutputStream()
            ObjectOutputStream(bos).use { it.writeObject(g) }
            bos.toByteArray()
        } catch (e: Exception) {
            return
        }
        io.execute {
            try {
                val tmp = File(saveFile.parentFile, "career.tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(saveFile)) {
                    saveFile.delete()
                    tmp.renameTo(saveFile)
                }
            } catch (e: Exception) {
                // si falla el guardado no rompemos la partida en curso
            }
        }
    }

    /** Ejecuta una acción sobre el juego, refresca la pantalla y guarda. */
    fun <T> act(block: (Game) -> T): T? {
        val g = game ?: return null
        val r = block(g)
        tick++
        save()
        return r
    }

    /** Igual que act, pero muestra el mensaje del resultado. */
    fun doAction(block: (Game) -> OfferResult): OfferResult? {
        val r = act(block)
        if (r != null) toast = r.message
        return r
    }

    fun startCareer(name: String, clubId: Int) {
        act { it.startCareer(name, clubId) }
    }

    fun startOwnClub(manager: String, country: Int, clubName: String) {
        act { it.startOwnClub(manager, country, clubName) }
    }

    fun setCrest(bmp: Bitmap) {
        CrestManager.save(getApplication(), bmp)
        crest = bmp.asImageBitmap()
    }

    fun clearCrest() {
        CrestManager.delete(getApplication())
        crest = null
    }

    fun newCareer() {
        saveFile.delete()
        clearCrest()
        game = Game.create(System.nanoTime())
        attachEvents()
        report = null
        summary = null
        pendingAd = false
        tick++
        refreshReminder()
    }

    fun play() {
        val g = game ?: return
        if (g.fired) return
        val w = g.advanceNow()
        report = w.userMatch
        summary = w.seasonSummary
        // El anuncio solo se considera cuando hubo un partido del usuario
        pendingAd = w.userMatch != null && w.adDue
        tick++
        save()
    }

    /** Programa (o cancela) el aviso de la hora del próximo partido. */
    fun refreshReminder() {
        val g = game ?: return
        val app = getApplication<Application>()
        if (g.careerStarted && !g.fired && g.autoMode && g.nextSlotAt > System.currentTimeMillis() && Notifier.enabled(app)) {
            Notifier.schedule(app, g.nextSlotAt)
        } else {
            Notifier.cancel(app)
        }
    }

    /** Número del día local (para el entrenamiento diario). */
    fun today(): Long {
        val now = System.currentTimeMillis()
        return Math.floorDiv(now + java.util.TimeZone.getDefault().getOffset(now).toLong(), 86_400_000L)
    }

    fun trainToday(): com.example.misterfc.engine.SessionResult? {
        val r = act { it.trainSession(today()) }
        if (r != null) toast = r.message
        return r
    }

    fun createYouth(pos: com.example.misterfc.engine.Pos, name: String): com.example.misterfc.engine.YouthResult? {
        val r = act { it.createYouth(pos, name) }
        if (r != null) toast = r.message
        return r
    }

    fun closeReport() { report = null }
    fun closeCatchUp() { catchUp = null }

    /**
     * Calendario automático: juega los partidos que ya tocaron según el reloj del teléfono.
     * No se ejecuta si hay un resultado abierto en pantalla, para no pisarlo.
     */
    private fun attachEvents() {
        game?.boostProvider = { t -> Events.boostsAt(events, t) }
    }

    /** Descarga los eventos de la consola (máx. cada 10 min). Sin internet se queda con los últimos guardados. */
    fun refreshEvents(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch < 10 * 60_000L) return
        lastFetch = now
        EventsRepo.fetch(getApplication()) { list ->
            if (list != null) { events = list; tick++ }
        }
    }

    val playerCode: String by lazy { EventsRepo.playerCode(getApplication()) }

    private fun claimGifts(g: Game) {
        if (!g.careerStarted || g.fired || events.none { it.type == Events.GIFT }) return
        val msgs = g.claimGifts(events, playerCode, System.currentTimeMillis())
        if (msgs.isNotEmpty()) { toast = msgs.joinToString("\n"); tick++; save() }
    }

    fun checkSchedule() {
        val g = game ?: return
        refreshEvents()
        claimGifts(g)
        tickAuctions(g)
        if (g.careerStarted) g.touchDay(today())
        if (report != null || summary != null || catchUp != null) return
        val r = g.runDue() ?: return
        if (r.slotsPlayed == 1 && r.reports.size == 1) report = r.reports[0]
        else if (r.slotsPlayed > 1) catchUp = r
        if (r.summary != null) summary = r.summary
        pendingAd = r.reports.isNotEmpty() && g.adDue
        tick++
        save()
    }
    private fun tickAuctions(g: Game) {
        if (!g.careerStarted || g.fired) return
        val sig = { g.auctions.size * 31 + g.auctions.sumOf { it.bid.toLong() + it.bidderId * 7L + it.id }.toInt() }
        val before = sig()
        g.auctionTick()
        if (sig() != before) { tick++; save() }
    }

    fun closeSummary() { summary = null }

    /** true una sola vez cuando toca intentar mostrar el anuncio. */
    fun takePendingAd(): Boolean {
        val p = pendingAd
        pendingAd = false
        return p
    }

    /** Se llama solo cuando el anuncio realmente se mostró: reinicia el contador de 6 partidos. */
    fun adShown() {
        act { it.acknowledgeAd() }
    }
}
