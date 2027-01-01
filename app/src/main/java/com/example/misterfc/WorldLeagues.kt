package com.example.misterfc

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Countries
import com.example.misterfc.engine.Game

/** Pestaña "Ligas" del Mundo: tablas, goleadores y campeones de los otros países. */
@Composable
fun ForeignLeaguesPanel(g: Game) {
    val countries = g.foreignCountries()
    if (countries.isEmpty()) { Panel { Text("No hay otras ligas.", color = C.Dim) }; return }
    var cid by remember { mutableIntStateOf(countries.first().id) }
    var tier by remember { mutableIntStateOf(1) }
    var sub by remember { mutableIntStateOf(0) }
    val co = Countries.get(cid) ?: countries.first()
    val fl = g.foreignLeague(co.id)
    ChipRow(countries.map { it.id }, cid, { id -> Countries.get(id)?.let { "${it.flag} ${it.name}" } ?: "" }) { cid = it }
    Spacer(Modifier.height(6.dp))
    if (fl == null) return
    Panel {
        Text("${co.flag} ${co.league}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text(co.tagline, color = C.Dim, fontSize = 12.sp)
        Text("Temporada ${fl.season} · jornada ${fl.round}/18", color = C.Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
    ChipRow(listOf(1, 2, 3, 4), tier, { co.divisions.getOrNull(it - 1) ?: "División $it" }) { tier = it }
    Spacer(Modifier.height(6.dp))
    SegTabs(listOf("Tabla", "Goleadores", "Campeones"), sub) { sub = it }
    Spacer(Modifier.height(6.dp))
    when (sub) {
        0 -> {
            val tb = fl.table(tier)
            Panel {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("#", Modifier.width(24.dp), color = C.Dim, fontSize = 11.sp)
                    Text("Club", Modifier.weight(1f), color = C.Dim, fontSize = 11.sp)
                    Text("PJ", Modifier.width(28.dp), color = C.Dim, fontSize = 11.sp)
                    Text("DG", Modifier.width(34.dp), color = C.Dim, fontSize = 11.sp)
                    Text("Pts", Modifier.width(32.dp), color = C.Dim, fontSize = 11.sp)
                }
                tb.forEachIndexed { i, c ->
                    val zone = when { tier > 1 && i < 2 -> C.Accent; tier < 4 && i >= tb.size - 2 -> C.Red; i == 0 && tier == 1 -> C.Gold; else -> null }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(24.dp), color = zone ?: C.Dim, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        DataPack.logo(fl.logo(c))?.let { lg -> androidx.compose.foundation.Image(bitmap = lg, contentDescription = null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)) }
                        Text(fl.names[c], Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                        Text("${fl.pl[c]}", Modifier.width(28.dp), fontSize = 13.sp)
                        Text("${fl.gf[c] - fl.ga[c]}", Modifier.width(34.dp), fontSize = 13.sp, color = C.Dim)
                        Text("${fl.pts[c]}", Modifier.width(32.dp), fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
                Text(
                    (if (tier > 1) "🟢 asciende · " else "") + (if (tier < 4) "🔴 desciende" else "") + (if (tier == 1) " · 🏆 campeón" else ""),
                    color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        1 -> {
            val ts = fl.topScorers(tier, 15)
            Panel {
                if (ts.isEmpty()) Text("Aún no se han jugado partidos.", color = C.Dim, fontSize = 13.sp)
                ts.forEachIndexed { i, (name, club, goals) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(24.dp), color = C.Dim, fontSize = 13.sp)
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(club, color = C.Dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("⚽ $goals", fontWeight = FontWeight.Black, color = C.Gold)
                    }
                }
            }
        }
        else -> {
            val rows = fl.hist.map { it.split("|") }.filter { it.size >= 6 && it[1] == tier.toString() }.reversed()
            if (fl.moves.isNotEmpty() && tier == 1) {
                SectionTitle("Cambios de división de la última temporada")
                Panel { for (m in fl.moves) Text(m, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            }
            if (tier == 1) {
                val cups = fl.cupHist().map { it.split("|") }.filter { it.size >= 4 }.reversed()
                SectionTitle("🏆 ${com.example.misterfc.engine.Countries.cupName(co.id)}")
                Panel {
                    if (cups.isEmpty()) Text("Todavía no se ha jugado ninguna final.", color = C.Dim, fontSize = 13.sp)
                    for (r in cups) Column(Modifier.padding(vertical = 4.dp)) {
                        Text("T${r[0]} · 🏆 ${r[1]}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Final ante ${r[2]} · ${r[3]}", color = C.Dim, fontSize = 11.sp)
                    }
                }
            }
            SectionTitle("Campeones · ${co.divisions.getOrNull(tier - 1) ?: "División $tier"}")
            Panel {
                if (rows.isEmpty()) Text("Todavía no ha terminado ninguna temporada.", color = C.Dim, fontSize = 13.sp)
                for (r in rows) Column(Modifier.padding(vertical = 4.dp)) {
                    Text("T${r[0]} · 🏆 ${r[2]}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Subcampeón: ${r[3]} · Goleador: ${r[4]} (${r[5]})", color = C.Dim, fontSize = 11.sp)
                }
            }
        }
    }
}
