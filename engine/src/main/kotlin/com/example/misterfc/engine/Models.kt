package com.example.misterfc.engine

import java.io.Serializable

enum class Pos(val label: String) { GK("POR"), DEF("DEF"), MID("MED"), FWD("DEL") }

enum class Formation(
    val label: String, val nDef: Int, val nMid: Int, val nFwd: Int,
    val attBonus: Double, val midBonus: Double, val defBonus: Double
) {
    F442("4-4-2", 4, 4, 2, 1.00, 1.00, 1.00),
    F433("4-3-3", 4, 3, 3, 1.03, 0.98, 0.98),
    F352("3-5-2", 3, 5, 2, 1.00, 1.04, 0.96),
    F532("5-3-2", 5, 3, 2, 0.96, 0.99, 1.05),
    F451("4-5-1", 4, 5, 1, 0.97, 1.04, 1.00),
    F4231("4-2-3-1", 4, 5, 1, 0.99, 1.03, 1.01),
    F343("3-4-3", 3, 4, 3, 1.05, 1.00, 0.94),
    F541("5-4-1", 5, 4, 1, 0.94, 1.00, 1.06),
    F4141("4-1-4-1", 4, 5, 1, 0.96, 1.02, 1.02),
    F3412("3-4-1-2", 3, 5, 2, 1.01, 1.03, 0.97),
    F4222("4-2-2-2", 4, 4, 2, 1.02, 1.00, 0.99),
    F4321("4-3-2-1", 4, 5, 1, 1.01, 1.03, 0.98),
    F3421("3-4-2-1", 3, 6, 1, 0.99, 1.05, 0.96);

    /** Posiciones de los 11 puestos, en orden: POR, DEF.., MED.., DEL.. */
    fun slots(): MutableList<Pos> {
        val l = ArrayList<Pos>()
        l.add(Pos.GK)
        repeat(nDef) { l.add(Pos.DEF) }
        repeat(nMid) { l.add(Pos.MID) }
        repeat(nFwd) { l.add(Pos.FWD) }
        return l
    }
}

enum class Style(val label: String, val att: Double, val def: Double) {
    DEFENSIVE("Defensivo", 0.95, 1.05),
    BALANCED("Equilibrado", 1.0, 1.0),
    ATTACKING("Ofensivo", 1.05, 0.95)
}

enum class Intensity(val label: String, val growth: Double, val recovery: Int, val injury: Double) {
    LIGHT("Recuperación", 0.75, 24, 0.8),
    NORMAL("Normal", 1.0, 20, 1.0),
    INTENSE("Intensa", 1.25, 15, 1.3)
}

enum class Facility(val label: String, val maxLevel: Int) {
    STADIUM("Estadio", 8),
    TRAINING("Centro de entrenamiento", 5),
    YOUTH("Cantera", 5),
    SCOUT("Ojeadores", 5)
}

class Player(
    val id: Int,
    var name: String,
    var age: Int,
    val pos: Pos,
    var ovr: Int,
    var pot: Int,
    var wage: Int,
    var contract: Int,
    var clubId: Int
) : Serializable {
    var fitness = 100
    var injured = 0
    var suspended = 0
    var goals = 0
    var assists = 0
    var apps = 0
    var yellows = 0
    var progress = 0.0
    var listedPrice = 0
    var youth = false
    /** XP hacia el siguiente punto de media (0..99). */
    var xp = 0
    /** Desviación de moral respecto a 70 (se guarda así para que las partidas viejas queden en 70). */
    var mood = 0
    /** Promesa de rol: 0 ninguna, 1 titular, 2 rotación. */
    var role = 0
    var roleSeason = 0
    var lastXp = 0
    /** Cláusula de rescisión (0 = la de por defecto). */
    var clause = 0
    /** Dorsal (0 = sin asignar todavía). */
    var number = 0
    /** Nacionalidad: id de país (0 = sin definir). */
    var nat = 0
    /** Partidos con la selección. */
    var caps = 0
    /** Tipo de lesión actual (índice+1 en Game.INJ_NAMES, 0 = sin definir). */
    var injType = 0
    /** Ya recibió tratamiento u operación en esta lesión. */
    var treated = false
    /** Lesiones sufridas en su carrera en tu club. */
    var injCount = 0
    /** Semanas de riesgo de recaída tras volver de una lesión. */
    var recov = 0
    /** Caché de posiciones (no se guarda; se recalcula a partir del id). */
    @Transient var spotCode = 0
    /** Posición principal fijada a mano (índice de Spot + 1, 0 = se calcula sola). Se usa en jugadores regalados desde la consola. */
    var spotPref = 0
    /** Posición que está aprendiendo (índice de Spot + 1, 0 = ninguna), su avance (0..100) y las ya aprendidas (máscara de bits). */
    var learnSpot = 0
    var learnProg = 0
    var learnedMask = 0
    /** Porterías a cero y goles encajados en la temporada (porteros). */
    var cs = 0
    var conc = 0
    /** Negociación de contrato: intentos en la semana (negStamp) y si pide salir del club. */
    var negTries = 0
    var negStamp = 0
    var wantsOut = false
    /** Premios individuales ganados en su carrera. */
    var awards = 0
    /** Trayectoria en tu club: líneas "S|temporada|edad|media|goles|asist|partidos" y "T|temporada|texto de traspaso". */
    var career: String? = null
    /** Cedido a préstamo desde la cantera (temporada de la cesión, 0 = no). */
    var youthLoan = 0
    val moral: Int get() = (70 + mood).coerceIn(0, 100)
    val available: Boolean get() = injured == 0 && suspended == 0
    /** Aviso corto de estado para listas y campo ("" si está bien). */
    val statusTag: String get() = when {
        injured > 0 -> "🩹 $injured sem"
        suspended > 0 -> "🟥 $suspended part."
        recov > 0 -> "⚠ recaída"
        fitness < 55 -> "😓 cansado"
        else -> ""
    }

    companion object { private const val serialVersionUID = 1L }
}

class Sponsor(val name: String, val weekly: Int, var weeksLeft: Int, val winBonus: Int) : Serializable {
    /** Temporadas restantes del contrato (0 = contrato antiguo medido en semanas). El pago `weekly` se cobra por partido jugado. */
    var seasonsLeft = 0
    /** Categoría de la marca + 1 (0 = desconocida) y nivel de la marca (1 local, 2 nacional, 3 global). */
    var cat1 = 0
    var tierB = 0
    /** Socio global: ocupa pecho, mangas y estadio, y no permite otros patrocinadores. */
    var exclusive = false
    companion object { private const val serialVersionUID = 1L }
}

class Club(val id: Int, var name: String, var tier: Int) : Serializable {
    val players = ArrayList<Player>()
    var formation = Formation.F442
    var style = Style.BALANCED
    var lineup = IntArray(11) { -1 }
    var autoSubs = true
    /** Tiradores elegidos [penal, tiro libre, córner] (id de jugador, -1 = automático). */
    var setPieceIds: IntArray? = null
    /** Instrucciones individuales: id de jugador → 1 ofensivo / 2 defensivo. */
    var instrMap: HashMap<Int, Int>? = null
    /** Paquete de datos opcional: nombre del estadio real y id del escudo importado (0 = ninguno). */
    var stadium: String? = null
    var logo = 0
    /** Zonas del estadio (nivel 0..5): césped, cubierta, pantallas y sonido, museo. */
    var zones: IntArray? = null
    var money = 0L
    var capacity = 1500
    var stadiumLevel = 1
    var trainingLevel = 1
    var youthLevel = 1
    var scoutLevel = 1
    var ticketPrice = 4
    var reputation = 20
    var sponsor: Sponsor? = null
    /** Patrocinadores extra: mangas y estadio (nulos en partidas viejas). */
    var sponsor2: Sponsor? = null
    var sponsor3: Sponsor? = null
    /** Cuerpo técnico: nivel 0..5 de cada rol. */
    /** Negocio del estadio: palcos VIP, tienda y gastronomía (nivel 0..5). */
    var vipLevel = 0
    /** Precio VIP = entrada × vipMult (0 = valor por defecto, 5). */
    var vipMult = 0
    /** Abonos de temporada vendidos: temporada, cantidad y descuento aplicado. */
    var passSeason = 0
    var passHolders = 0
    var passDiscount = 0
    var shopLevel = 0
    var foodLevel = 0
    var staffCoach = 0
    var staffPhysio = 0
    var staffAnalyst = 0
    var staffYouth = 0
    var intensity = Intensity.NORMAL
    var focus: Pos? = null
    var isUser = false
    var titles = 0
    var cups = 0
    val form = ArrayList<Char>()
    var lastIncome = 0
    var lastWages = 0
    var lastUpkeep = 0
    var seasonGate = 0L
    var seasonPrize = 0L
    var seasonBonus = 0L
    /** Charla previa: 0 ninguna, 1 tranquila, 2 motivadora, 3 exigente. */
    var talk = 0
    /** Prima por partido: 0 ninguna, 1 pequeña, 2 buena, 3 grande. */
    var bonus = 0
    /** Equipación: dibujo y colores (índices; 0 en colores = automático según el club). */
    var kitPattern = 0
    var kitC1 = 0
    var kitC2 = 0
    var lastTrainDay = 0L
    var trainStreak = 0
    var bestStreak = 0
    var youthCreated = 0
    var youthSeason = 0

    companion object { private const val serialVersionUID = 1L }
}

/** Alerta de mercado: avisa cuando aparece un jugador que cumple los criterios (pos -1 = cualquiera). */
class MarketAlert(val id: Int, val pos: Int, val minOvr: Int, val maxAge: Int) : Serializable {
    fun matches(p: Player) = (pos < 0 || p.pos.ordinal == pos) && p.ovr >= minOvr && p.age <= maxAge
    companion object { private const val serialVersionUID = 1L }
}

class Auction(
    val id: Int, val playerId: Int, val sellerId: Int, var bid: Int, var bidderId: Int,
    var endsAt: Long, var nextAiAt: Long, val gem: Boolean
) : Serializable {
    var outbid = false
    var userBid = false
    companion object { private const val serialVersionUID = 1L }
}

class Fixture(val home: Int, val away: Int) : Serializable {
    var homeGoals = -1
    var awayGoals = -1
    var penHome = -1
    var penAway = -1
    var winner = -1
    val played: Boolean get() = homeGoals >= 0

    companion object { private const val serialVersionUID = 1L }
}

class Slot(val isCup: Boolean, val round: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

class Cup : Serializable {
    var alive = ArrayList<Int>()
    val history = ArrayList<List<Fixture>>()
    var winnerId = -1
    /** Sorteo ya hecho de la próxima ronda (nulo en partidas viejas y cuando no hay ronda pendiente). */
    var drawn: ArrayList<Fixture>? = null
    var drawSeen = false

    companion object {
        private const val serialVersionUID = 1L
        val roundNames = listOf("Dieciseisavos", "Octavos", "Cuartos", "Semifinales", "Final")
    }
}

class Offer(val id: Int, val playerId: Int, val fromClubId: Int, var fee: Int, var weeksLeft: Int) : Serializable {
    /** Intercambio: id del jugador que ofrece el club + 1 (0 = oferta solo en dinero). */
    var swapRef = 0
    /** Rondas de contraoferta ya usadas y tope que el comprador pagaría (0 = aún sin calcular). */
    var rounds = 0
    var cap = 0
    companion object { private const val serialVersionUID = 1L }
}

class Standing(val clubId: Int) {
    var played = 0
    var won = 0
    var drawn = 0
    var lost = 0
    var gf = 0
    var ga = 0
    val points: Int get() = won * 3 + drawn
    val gd: Int get() = gf - ga
}

/** Respuesta de un jugador en una negociación. status: 0 rechaza, 1 contraoferta, 2 acepta, 3 no negocia. */
class NegResult(val status: Int, val message: String, val counterWage: Int = 0)

class OfferResult(val accepted: Boolean, val message: String, val counter: Int = 0)

class SeasonSummary(
    val season: Int, val tier: Int, val rank: Int, val points: Int, val champion: String,
    val promoted: Boolean, val relegated: Boolean, val objectiveRank: Int, val objectiveMet: Boolean,
    val confidenceDelta: Int, val prize: Int, val cupResult: String, val newTier: Int,
    val notes: List<String>
) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

class MatchReport(
    val competition: String, val round: String,
    val homeName: String, val awayName: String, val userIsHome: Boolean,
    val result: MatchResult, val attendance: Int, val gate: Int,
    val playerNames: Map<Int, String>,
    val homeId: Int = -1, val awayId: Int = -1
) {
    val userGoals: Int get() = if (userIsHome) result.homeGoals else result.awayGoals
    val oppGoals: Int get() = if (userIsHome) result.awayGoals else result.homeGoals
    /** Victoria del usuario (incluye tanda de penales). */
    val userWon: Boolean get() = if (userIsHome) result.homeWon else result.awayWon
    val userLost: Boolean get() = if (userIsHome) result.awayWon else result.homeWon
    /** Clásico contra tu rival histórico. */
    var classic: Boolean = false
    /** Clima y árbitro del partido (vacío si no aplica). */
    var envText: String = ""
}

/** Resultado de jugar los partidos que ya tocaron según el reloj (calendario automático). */
class CatchUp(
    val reports: List<MatchReport>,
    val summary: SeasonSummary?,
    val slotsPlayed: Int,
    val skipped: Boolean
)

class SessionResult(
    val ok: Boolean, val message: String,
    val gains: List<Triple<Player, Int, Boolean>> = emptyList(), val streak: Int = 0
)

class Mission(
    val id: Int, val text: String, val progress: Int, val target: Int, val reward: Int,
    val claimed: Boolean, val weekly: Boolean
) {
    val done: Boolean get() = progress >= target
}

class YouthResult(val ok: Boolean, val message: String, val player: Player? = null)

class WeekReport(
    val slotLabel: String,
    val userMatch: MatchReport?,
    val seasonSummary: SeasonSummary?,
    val adDue: Boolean,
    val liveStarted: Boolean = false
)


/** Torneo especial de eliminación directa (8 equipos) que se juega aparte de la liga. */
class Tournament(val name: String, val level: Int, val startDay: Long, ids: List<Int>) : Serializable {
    var current: ArrayList<Int> = ArrayList(ids)
    var round = 0               // 0 cuartos, 1 semifinal, 2 final, 3 terminado
    var alive = true
    var champion = -1
    var won = 0L                // premios cobrados
    var fee = 0
    val results = ArrayList<String>()
    companion object { private const val serialVersionUID = 1L }
}


/** Copa de selecciones (se juega al final de cada temporada; el Mundial, cada 4). */
class NationsCup(val kind: Int, val season: Int) : Serializable {
    var groups: List<List<Int>> = emptyList()
    val lines = ArrayList<String>()          // resultados en orden
    val tables = ArrayList<String>()         // tablas de grupo
    val scorers = ArrayList<String>()
    var champion = 0
    var runnerUp = 0
    var userNationFinish = ""                // "Campeón", "Final", "Semifinales", "Fase de grupos"
    /** País cuya selección dirigías en ese torneo (0 = el de tu club, en partidas viejas). */
    var managedNat = 0
    /** Jugadores de tu club convocados: id -> (nación, partidos). */
    val myCallups = ArrayList<IntArray>()    // [playerId, nat, partidos]
    val myNames = ArrayList<String>()
    var bonus = 0L
    /** Premios del torneo (nulo en partidas viejas). */
    var awards: ArrayList<AwardEntry>? = null
    val title: String get() = if (kind == 1) "Mundial Legend" else "Copa de Naciones"
    companion object { private const val serialVersionUID = 1L }
}


/** Promedios del equipo en tus últimos partidos. */
class TeamStats(
    val matches: Int, val w: Int, val d: Int, val l: Int, val gf: Double, val ga: Double,
    val shotsFor: Double, val shotsAg: Double, val poss: Double, val cleanSheets: Int
) { val conversion: Double get() = if (shotsFor <= 0) 0.0 else gf / shotsFor * 100.0 }

/** Habilidad del árbol del técnico. */
class SkillDef(val icon: String, val name: String, val desc: String, val perLevel: String)

/** Destino de la gira de pretemporada. */
class PreOpt(val nat: Int, val level: Int, val label: String, val cost: Long)

/** Sorteo de copa para mostrar: pares de ids de club (local, visitante). */
class CupDraw(val roundName: String, val pairs: List<IntArray>, val userIndex: Int)

/** Objetivo extra de la directiva. status: 0 en curso, 1 cumplido, 2 fallado. */
class ExtraObj(val icon: String, val text: String, val progress: String, val status: Int, val reward: String)

/** Premio individual. kind 0 = premio, 1 = integrante de un equipo ideal. */
class AwardEntry(
    val kind: Int, val icon: String, val title: String, val scope: String, val winner: String,
    val club: String, val nat: Int, val stat: String, val pid: Int, val mine: Boolean
) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Premios de una temporada: mundo, ligas y selecciones. */
class SeasonAwards(val season: Int) : Serializable {
    val entries = ArrayList<AwardEntry>()
    companion object { private const val serialVersionUID = 1L }
}

/** Trofeo ganado por el club del usuario. kind: 0 liga 1ª, 1 liga inferior, 2 copa, 3 torneo Bronce, 4 Plata, 5 Oro. */
/** Club de un paquete de datos importado por el usuario (id del paquete, nombre y estadio). */
class PackClub(val id: Int, val name: String, val stadium: String?) : Serializable

/** Leyenda del club (salón de la fama). */
class HofEntry(val id: Int, var name: String, var pos: String) : Serializable {
    var peak = 0
    var goals = 0
    var assists = 0
    var apps = 0
    var seasons = 0
    var bestSeasonGoals = 0
    var first = 0
    var last = 0
    var status = 0 // 0 en el club, 1 dejó el club
    var awards = 0
    val score: Int get() = peak * 3 + goals + assists / 2 + apps / 4 + seasons * 4 + awards * 15
    companion object { private const val serialVersionUID = 1L }
}

class TrophyWin(val kind: Int, val title: String, val detail: String, val season: Int, val prize: Long) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}


/** Copa internacional de clubes. kind 0 = Copa Élite Legend, kind 1 = Copa Desafío Legend. */
class IntlCup(val kind: Int, val season: Int) : Serializable {
    val teams = ArrayList<String>()
    val tables = ArrayList<String>()
    val lines = ArrayList<String>()
    val scorers = ArrayList<String>()
    var champion = ""
    var runnerUp = ""
    var userIn = false
    var userFinish = ""
    var userMatches = 0
    var prize = 0L
    /** Solo Copa Mundial de Campeones: el sorteo de octavos ya se mostró al usuario. */
    var drawSeen = false
    val title: String get() = when (kind) { 1 -> "Copa Desafío Legend"; 2 -> "Copa Mundial de Campeones"; else -> "Copa Élite Legend" }
    companion object { private const val serialVersionUID = 1L }
}


/** Cesión: inbound=false → un jugador tuyo está cedido a otro club; inbound=true → un jugador de otro club está cedido a ti. */
class Loan(val playerId: Int, val otherClubId: Int, val inbound: Boolean, val fee: Long, val buyPrice: Long, val season: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

class LoanOffer(val playerId: Int, val clubId: Int, var fee: Long, val buyPrice: Long) : Serializable {
    var tried = 0
    var floorFee = 0L
    companion object { private const val serialVersionUID = 1L }
}

/** Patrocinio del nombre del estadio. */
class NamingDeal(val brand: String, val weekly: Int, var weeksLeft: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}


/** Cláusula al vender: type 1 = recompra, type 2 = % de la futura venta. */
class SaleClause(val playerId: Int, val holderId: Int, val saleFee: Int, val type: Int, val untilSeason: Int, val season: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Suceso del vestuario pendiente de decidir. kind 0 conflicto, 1 cena de equipo, 2 fiesta sin permiso. */
class LockerEvent(val kind: Int, val aId: Int, val bId: Int, val text: String, val opts: ArrayList<String>, val cost: Int, val weekCreated: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}


/** Mensaje del buzón (junta directiva o vestuario). kind: 0 aviso de la junta, 1 minutos, 2 aumento, 3 premio de la junta. */
class InboxMsg(val id: Int, val kind: Int, val icon: String, val title: String, val text: String, val playerId: Int, val opts: ArrayList<String>, val season: Int, val week: Int) : Serializable {
    var answered = false
    var read = false
    var result = ""
    companion object { private const val serialVersionUID = 1L }
}

/** Viaje de ojeo a un país: tras unas semanas trae una lista de promesas para la cantera. */
class ScoutTrip(val country: Int, val startSlot: Int, val readySlot: Int) : Serializable {
    var done = false
    val found = ArrayList<Player>()
    val fees = ArrayList<Int>()
    companion object { private const val serialVersionUID = 1L }
}

/** Crédito bancario: se paga en cuotas semanales con intereses. */
class BankLoan(val id: Int, val principal: Int, val weeks: Int, val rate: Double, var remaining: Int, val weeklyPay: Int, var weeksLeft: Int) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Relación entre dos compañeros: kind 1 amigos, 2 rivales. */
class Bond(val id: Int, val a: Int, val b: Int, var kind: Int, val season: Int) : Serializable {
    var broken = false
    companion object { private const val serialVersionUID = 1L }
}

/** Leyenda retirada del club: puede tener la camiseta retirada y/o ser embajador. */
class RetiredStar(val id: Int, val name: String, val number: Int, val pos: String, val ovr: Int, val season: Int) : Serializable {
    var jerseyRetired = false
    var ambassador = false
    companion object { private const val serialVersionUID = 1L }
}

/** Oferta de trabajo de otro club para el entrenador. */
class JobOffer(val clubId: Int, val text: String) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Titular de prensa. */
class PressItem(val season: Int, val week: Int, val icon: String, val title: String, val body: String) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}

/** Pregunta de rueda de prensa con varias respuestas. */
class PressQ(val kind: Int, val week: Int, val q: String, val opts: List<String>) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}


/** Fichaje entre dos clubes de la IA (para la pestaña "Fichajes" del Mundo). */
class WorldMove(
    val season: Int, val week: Int, val playerName: String, val ovr: Int, val age: Int, val pot: Int,
    val fromName: String, val toName: String, val fee: Int, val big: Boolean, val pos: Pos
) : Serializable {
    companion object { private const val serialVersionUID = 1L }
}
