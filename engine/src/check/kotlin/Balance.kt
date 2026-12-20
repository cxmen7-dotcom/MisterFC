import com.example.misterfc.engine.*

/** Simula carreras de un jugador "activo" para vigilar el equilibrio económico y deportivo. */
object BalanceRun {
    @JvmStatic fun main(args: Array<String>) {
        val seeds = if (args.isNotEmpty()) args[0].toInt() else 6
        val seasonsN = if (args.size > 1) args[1].toInt() else 12
        val t0 = 1_700_000_000_000L
        val summary = ArrayList<String>()
        for (sd in 1..seeds) {
            val cid = 1 + sd % 14
            val g = Game.create(900L + sd); g.startOwnClub("Bot", cid, "Bot FC", t0)
            val uc = g.userClub
            val line = StringBuilder("seed $sd país $cid: ")
            var now = t0; var seasons = 0; var steps = 0
            var lastMoney = uc.money
            while (seasons < seasonsN && !g.fired && steps < 900) {
                steps++
                now += 86_400_000L
                // gestión de un jugador razonable
                if (uc.sponsor == null && g.sponsorOffers.isNotEmpty()) g.chooseSponsor(0)
                for (slot in 1..2) if (g.sponsorOf(slot) == null && g.slotUnlocked(slot)) { g.requestExtraOffers(slot); g.chooseExtraSponsor(0) }
                if (!g.passesSold()) g.sellPasses(10)
                try { g.trainSession(g.dayOf(now, 0), now) } catch (e: Throwable) { }
                if (steps % 5 == 0) {
                    val reserve = uc.players.sumOf { it.wage.toLong() } * 12
                    for (f in listOf(Facility.TRAINING, Facility.STADIUM)) if (g.canUpgrade(f) && uc.money > Economy.upgradeCost(uc, f) + reserve) g.upgrade(f)
                    for (role in 0..3) if (g.staffLevel(role) < 3 && uc.money > g.staffCost(role) + reserve) g.upgradeStaff(role)
                    for (k in 0..2) if (uc.money > g.commercialCost(k) * 2 + reserve && g.commercialLevel(k) < g.commercialMax()) g.upgradeCommercial(k)
                    // fichajes: mejor agente libre que se pueda pagar
                    if (uc.players.size < 28) {
                        val best = g.freeAgentSearch(null).filter { it.wage * 52L < uc.money / 3 }.maxByOrNull { it.ovr }
                        if (best != null && best.ovr > uc.players.sortedBy { it.ovr }.take(6).last().ovr) g.signFreeAgent(best.id, 2)
                    }
                    for (p in uc.players.filter { it.contract <= 1 && it.ovr >= 50 }) g.renew(p.id, 2)
                }
                val before = g.season
                val tierBefore = uc.tier
                try { g.advance(); } catch (e: IllegalStateException) { break }
                if (g.adDue) g.acknowledgeAd()
                uc.players.forEach { if (it.injured > 0 && steps % 3 == 0) it.injured-- }
                if (g.season != before) {
                    seasons++
                    val h = g.history.lastOrNull()
                    line.append("T$seasons d$tierBefore→${uc.tier} caja ${uc.money / 1000}k | ")
                    lastMoney = uc.money
                }
            }
            if (g.fired) line.append("DESPEDIDO")
            summary.add(line.toString())
            println(line)
        }
    }
}
