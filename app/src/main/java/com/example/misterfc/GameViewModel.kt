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
    /** Minuto desde el que arranca la animación del partido (45 si ya viste la primera parte en vivo). */
    var reportStart by mutableIntStateOf(0)
    var liveHalftime by mutableStateOf(
        try { app.getSharedPreferences("live", android.content.Context.MODE_PRIVATE).getBoolean("halftime", true) } catch (e: Throwable) { true }
    )
        private set
    fun toggleLiveHalftime(on: Boolean) {
        liveHalftime = on
        try { getApplication<Application>().getSharedPreferences("live", android.content.Context.MODE_PRIVATE).edit().putBoolean("halftime", on).apply() } catch (e: Throwable) { }
    }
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
        DataPack.init(app)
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
        if (r != null) {
            toast = r.message
            Sound.play(if (!r.accepted) Sound.Fx.ERROR else if (r.message.contains('+')) Sound.Fx.COIN else Sound.Fx.CLICK)
        }
        return r
    }

    fun startCareer(name: String, clubId: Int) {
        act { it.startCareer(name, clubId) }
    }

    fun startOwnClub(manager: String, country: Int, clubName: String) {
        val pk = try { DataPack.forCountry(getApplication(), country) } catch (e: Throwable) { null }
        val cp = try { DataPack.compsFor(getApplication(), country) } catch (e: Throwable) { null }
        val wd = try { com.example.misterfc.engine.Countries.all.filter { it.id != country }.mapNotNull { c -> DataPack.forCountry(getApplication(), c.id)?.let { c.id to it } }.toMap() } catch (e: Throwable) { null }
        act { it.startOwnClub(manager, country, clubName, pack = pk, comps = cp, world = wd, compLogos = DataPack.compLogoIds(getApplication(), country)) }
    }

    fun setCrest(bmp: Bitmap) {
        CrestManager.save(getApplication(), bmp)
        crest = bmp.asImageBitmap()
    }

    fun clearCrest() {
        CrestManager.delete(getApplication())
        crest = null
    }

    /** Copia de seguridad: un .zip con la partida, el escudo y el código de jugador. */
    fun exportBackup(uri: android.net.Uri): Boolean = try {
        val g = game ?: return false
        val bos = ByteArrayOutputStream()
        ObjectOutputStream(bos).use { it.writeObject(g) }
        val ctx = getApplication<Application>()
        ctx.contentResolver.openOutputStream(uri)!!.use { out ->
            java.util.zip.ZipOutputStream(out.buffered()).use { z ->
                z.putNextEntry(java.util.zip.ZipEntry("game.sav")); z.write(bos.toByteArray()); z.closeEntry()
                val crestF = File(ctx.filesDir, "crest.png")
                if (crestF.exists()) { z.putNextEntry(java.util.zip.ZipEntry("crest.png")); z.write(crestF.readBytes()); z.closeEntry() }
                z.putNextEntry(java.util.zip.ZipEntry("player_code.txt")); z.write(playerCode.toByteArray()); z.closeEntry()
            }
        }
        true
    } catch (e: Throwable) { false }

    /** Restaura una copia. Devuelve null si salió bien o el motivo del fallo. */
    fun importBackup(uri: android.net.Uri): String? {
        val ctx = getApplication<Application>()
        try {
            var gameBytes: ByteArray? = null; var crestBytes: ByteArray? = null; var codeText: String? = null
            ctx.contentResolver.openInputStream(uri)!!.use { inp ->
                java.util.zip.ZipInputStream(inp.buffered()).use { z ->
                    while (true) {
                        val e = z.nextEntry ?: break
                        val data = z.readBytes()
                        when (e.name) { "game.sav" -> gameBytes = data; "crest.png" -> crestBytes = data; "player_code.txt" -> codeText = String(data).trim() }
                    }
                }
            }
            val gb = gameBytes ?: return "El archivo no es una copia de Next Legend."
            val loaded = ObjectInputStream(gb.inputStream()).use { it.readObject() } as? Game ?: return "La copia está dañada."
            if (!loaded.careerStarted) return "La copia no tiene una carrera iniciada."
            saveFile.writeBytes(gb)
            crestBytes?.let { File(ctx.filesDir, "crest.png").writeBytes(it) } ?: CrestManager.delete(ctx)
            codeText?.takeIf { it.length == 6 }?.let { File(ctx.filesDir, "player_code.txt").writeText(it) }
            game = loaded
            crest = CrestManager.load(ctx)?.asImageBitmap()
            attachEvents()
            report = null; summary = null; catchUp = null; pendingAd = false
            tick++
            refreshReminder()
            return null
        } catch (e: Throwable) {
            return "No se pudo leer la copia (${e.javaClass.simpleName})."
        }
    }

    /** Juega la siguiente ronda del torneo especial y muestra el partido. */
    fun playTournamentRound() {
        val g = game ?: return
        val rep = g.playTournamentRound()
        if (rep != null) report = rep
        tick++
        save()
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
        val w = g.advanceNow(startLive = liveHalftime)
        if (w.liveStarted) { tick++; return }
        reportStart = 0
        report = w.userMatch
        summary = w.seasonSummary
        // El anuncio solo se considera cuando hubo un partido del usuario
        pendingAd = w.userMatch != null && w.adDue
        tick++
        save()
    }

    /** Programa los avisos (partido, subasta, recordatorio diario) según el estado de la partida. */
    fun refreshReminder() {
        val g = game ?: return
        val app = getApplication<Application>()
        if (!g.careerStarted || g.fired) { Notifier.cancelAll(app); return }
        val now = System.currentTimeMillis()
        val list = ArrayList<Reminder>()
        if (Notifier.enabled(app) && g.autoMode && g.nextSlotAt > now) {
            val ni = g.nextInfo()
            val rival = ni?.opponentId?.takeIf { it >= 0 }?.let { g.clubs[it].name }
            val text = when {
                ni == null -> "⚽ Ya toca tu partido. Abre la app para ver el resultado."
                rival != null -> "⚽ ${ni.label}: ${if (ni.home) "recibes a" else "visitas a"} $rival. Revisa tu alineación y mira el resultado."
                ni.playing -> "🏆 ${ni.label}: te toca jugar la copa. Mira tu sorteo y tu alineación."
                else -> "⚽ Ya toca la jornada. Abre la app para seguirla."
            }
            list.add(Reminder(1, g.nextSlotAt, "⚽ Toca tu partido", text))
        }
        if (Notifier.aucEnabled(app)) {
            val a = g.myAuctions().firstOrNull { it.endsAt > now + 60_000L }
            if (a != null) {
                val nm = g.auctionPlayer(a)?.name ?: "un jugador"
                val at = maxOf(now + 30_000L, a.endsAt - 10 * 60_000L)
                val lead = a.bidderId == g.userClubId && !a.outbid
                list.add(Reminder(2, at, "🔨 Subasta por terminar",
                    if (lead) "Vas ganando la puja por $nm, pero termina en unos minutos. ¿Subes la oferta para asegurarlo?"
                    else "Te superaron en la puja por $nm y termina en unos minutos. ¡Todavía puedes responder!"))
            }
        }
        if (Notifier.dailyEnabled(app)) {
            val tz = java.util.Calendar.getInstance()
            tz.timeInMillis = now
            tz.set(java.util.Calendar.HOUR_OF_DAY, 19); tz.set(java.util.Calendar.MINUTE, 0); tz.set(java.util.Calendar.SECOND, 0); tz.set(java.util.Calendar.MILLISECOND, 0)
            val day = today()
            val pending = g.dailyClaimable(day) || !g.trainedToday(day)
            if (tz.timeInMillis <= now || !pending) tz.add(java.util.Calendar.DAY_OF_YEAR, 1)
            val streak = g.loginStreak
            val text = if (streak >= 2) "🔥 Llevas $streak días seguidos. Entra para reclamar tu premio diario, entrenar y mantener la racha."
                else "🎁 Tu premio diario, el entrenamiento y las misiones de hoy te esperan."
            list.add(Reminder(3, tz.timeInMillis, "🎁 Tu club te espera", text))
        }
        Notifier.sync(app, list)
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

    fun closeReport() { report = null; reportStart = 0 }

    /** Segunda parte: se juega el resto del partido con los cambios hechos en el descanso. */
    fun finishLive() {
        val g = game ?: return
        if (!g.liveActive()) return
        g.liveSecondHalf()
        liveContinue()
    }

    /** Decisión del usuario en un momento clave (pateador del penal o táctica del minuto 75). */
    fun liveDecide(choice: Int) {
        val g = game ?: return
        g.liveDecide(choice)
        liveContinue()
    }

    private fun liveContinue() {
        val g = game ?: return
        if (g.liveRun()) { tick++; return }          // otro momento clave
        if (!g.liveInSecond()) { tick++; return }    // llegamos al descanso
        val w = g.advanceNow()
        reportStart = 45
        report = w.userMatch
        summary = w.seasonSummary ?: summary
        pendingAd = w.userMatch != null && w.adDue
        tick++
        save()
    }
    fun liveSub(xiIndex: Int, playerId: Int): String? { val r = game?.liveSub(xiIndex, playerId); tick++; return r }
    fun liveFormation(f: com.example.misterfc.engine.Formation) { game?.liveFormation(f); tick++ }
    fun liveStyle(s: com.example.misterfc.engine.Style) { game?.liveStyle(s); tick++ }
    fun closeCatchUp() { catchUp = null }

    /**
     * Calendario automático: juega los partidos que ya tocaron según el reloj del teléfono.
     * No se ejecuta si hay un resultado abierto en pantalla, para no pisarlo.
     */
    private fun attachEvents() {
        game?.boostProvider = { t -> Events.boostsAt(events, t) }
    }

    /** Descarga los eventos de la consola (máx. cada 20 s con la app abierta). Sin internet se queda con los últimos guardados. */
    fun refreshEvents(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch < 20_000L) return
        lastFetch = now
        EventsRepo.fetch(getApplication()) { list ->
            if (list != null) { events = list; tick++; game?.let { claimGifts(it) } }
        }
    }

    /** Revisa la consola ahora mismo (botón de Más → Código) y dice qué pasó. */
    fun checkGiftsNow() {
        val g = game ?: return
        lastFetch = System.currentTimeMillis()
        toast = "Buscando regalos…"
        EventsRepo.fetch(getApplication()) { list ->
            if (list == null) { toast = "No se pudo conectar: revisa tu internet e inténtalo otra vez."; return@fetch }
            events = list; tick++
            val now = System.currentTimeMillis()
            val msgs = g.claimGifts(list, playerCode, now)
            if (msgs.isNotEmpty()) { toast = msgs.joinToString("\n"); save() }
            else {
                val gifts = list.filter { (it.type == Events.GIFT || it.type == Events.GIFT_PLAYER) && it.activeAt(now) }
                val other = gifts.count { it.target.isNotEmpty() && !it.target.equals(playerCode, ignoreCase = true) }
                toast = when {
                    gifts.isEmpty() -> "No hay regalos activos en la consola ahora mismo."
                    other > 0 && other == gifts.size -> "Hay $other regalo(s) activos, pero son para otro código. Tu código es $playerCode."
                    else -> "No hay regalos nuevos para tu código ($playerCode). Si ya lo recibiste, aparece en tu plantilla."
                }
            }
        }
    }

    val playerCode: String by lazy { EventsRepo.playerCode(getApplication()) }

    private fun claimGifts(g: Game) {
        if (!g.careerStarted || g.fired || events.none { it.type == Events.GIFT || it.type == Events.GIFT_PLAYER }) return
        val msgs = g.claimGifts(events, playerCode, System.currentTimeMillis())
        if (msgs.isNotEmpty()) { toast = msgs.joinToString("\n"); tick++; save() }
    }

    fun checkSchedule() {
        val g = game ?: return
        refreshEvents()
        claimGifts(g)
        tickAuctions(g)
        if (g.careerStarted) {
            g.touchDay(today())
            val before = g.achUnlockedCount()
            g.checkAchievements()
            if (g.achUnlockedCount() != before) { tick++; save(); Sound.play(Sound.Fx.LEVEL) }
        }
        if (report != null || summary != null || catchUp != null || g.liveActive()) return
        val r = g.runDue(startLive = liveHalftime) ?: return
        if (g.liveActive()) {
            // jornadas atrasadas ya simuladas: se muestran después del partido en vivo
            if (r.slotsPlayed > 0) { catchUp = r; if (r.summary != null) summary = r.summary }
            tick++; save(); return
        }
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
    fun closeTrophy() { game?.popTrophy(); tick++; save() }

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
