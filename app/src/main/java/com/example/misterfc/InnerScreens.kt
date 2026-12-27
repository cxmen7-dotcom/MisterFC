package com.example.misterfc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.misterfc.engine.Game
import kotlin.math.max

// ---------------------------------------------------------------- piezas comunes del rediseño interior

/** Tarjeta grande con degradado: etiqueta, cifra en fuente Display y contenido extra. */
@Composable
fun HeroCard(label: String, value: String, accent: Color = C.Accent, sub: String? = null, content: @Composable ColumnScope.() -> Unit = {}) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), C.Card, C.Card)))
            .border(1.dp, accent.copy(alpha = 0.55f), shape).padding(18.dp)
    ) {
        Text(label.uppercase(), color = C.Dim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text(value, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = Display, color = C.Text)
        if (sub != null) Text(sub, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

/** Cifra pequeña con etiqueta y una franja de color. */
@Composable
fun MiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Box(Modifier.width(22.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.height(6.dp))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, fontFamily = Display, maxLines = 1)
        Text(label, color = C.Dim, fontSize = 11.sp, maxLines = 1)
    }
}

/** Nivel con casillas: ■■■□□ */
@Composable
fun Pips(level: Int, max: Int, color: Color = C.Accent) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..max) Box(Modifier.width(18.dp).height(7.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= level) color else C.Line))
    }
}

@Composable
private fun FlowBar(label: String, v: Int, top: Int, color: Color, sign: String, g: Game) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = C.Dim, fontSize = 12.sp)
            Text(sign + g.money(v), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = color)
        }
        SmallBar(if (top <= 0) 0f else v / top.toFloat(), color, Modifier.fillMaxWidth().padding(top = 3.dp), 8)
    }
}

// ---------------------------------------------------------------- finanzas

@Composable
fun FinancePanel(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val out = c.lastWages + c.lastUpkeep
    val net = c.lastIncome - out
    val top = max(c.lastIncome, max(c.lastWages, c.lastUpkeep))
    Column {
        HeroCard("Caja del club", g.money(c.money), if (net >= 0) C.Accent else C.Red,
            sub = (if (net >= 0) "▲ +" else "▼ ") + g.money(net) + " por semana") {
            if (net < 0 && c.money > 0) {
                val weeks = (c.money / max(1, -net)).toInt()
                Text("A este ritmo la caja aguanta ≈ $weeks semanas.", color = C.Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        SectionTitle("Cada semana")
        Panel {
            FlowBar("Ingresos (patrocinio + TV + tienda)", c.lastIncome, top, C.Accent, "+", g)
            FlowBar("Sueldos", c.lastWages, top, C.Red, "−", g)
            FlowBar("Mantenimiento", c.lastUpkeep, top, C.Gold, "−", g)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Balance semanal", fontWeight = FontWeight.Bold)
                Text((if (net >= 0) "+" else "−") + g.money(Math.abs(net)), fontWeight = FontWeight.Black, color = if (net >= 0) C.Accent else C.Red)
            }
        }
        SectionTitle("Esta temporada")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("Taquilla", g.money(c.seasonGate), C.Accent, Modifier.weight(1f))
            MiniStat("Premios", g.money(c.seasonPrize), C.Gold, Modifier.weight(1f))
            MiniStat("Bonos", g.money(c.seasonBonus), Color(0xFF5AA9FF), Modifier.weight(1f))
        }
        Text("Sube los ingresos con patrocinadores, estadio y títulos; los sueldos son tu mayor gasto.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---------------------------------------------------------------- patrocinadores

@Composable
private fun SponsorCard(name: String, weekly: String, bonus: String, contract: String, slotIcon: String, tag: String? = null, action: (@Composable () -> Unit)? = null) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(C.Accent.copy(alpha = 0.5f), C.CardHi))), contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), fontFamily = Display, fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("$slotIcon $name", fontWeight = FontWeight.Bold, maxLines = 1)
                if (tag != null) Text(tag, color = C.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Tag("$weekly/partido", C.CardHi, C.Accent)
                    Tag("🏆 $bonus", C.CardHi, C.Gold)
                    Tag("📅 $contract", C.CardHi, C.Dim)
                }
            }
        }
        if (action != null) { Spacer(Modifier.height(8.dp)); action() }
    }
}

@Composable
fun SponsorsPage(vm: GameViewModel, g: Game) {
    val c = g.userClub
    val total = (c.sponsor?.weekly ?: 0) + (c.sponsor2?.weekly ?: 0) + (c.sponsor3?.weekly ?: 0)
    HeroCard("Ingresos por patrocinio", "${g.money(total)}", sub = "por partido jugado · contratos por temporadas · 3 espacios: pecho, mangas y estadio")
    for (slot in 0..2) {
        val icon = when (slot) { 0 -> "👕"; 1 -> "💪"; else -> "🏟" }
        SectionTitle(when (slot) { 0 -> "Pecho · principal"; 1 -> "Mangas"; else -> "Estadio" })
        val s = g.sponsorOf(slot)
        if (s != null) SponsorCard(s.name, g.money(s.weekly), g.money(s.winBonus), g.sponsorContract(s), icon, g.sponsorTag(s))
        else if (slot != 0 && g.userClub.sponsor?.exclusive == true) {
            Panel { Text("🔒 ${g.userClub.sponsor!!.name} es tu socio global y tiene la exclusividad de pecho, mangas y estadio.", color = C.Dim, fontSize = 13.sp) }
        } else if (slot == 0) {
            if (g.sponsorOffers.isEmpty()) Text("Sin ofertas por ahora.", color = C.Dim)
            val best = g.sponsorOffers.maxOfOrNull { it.weekly } ?: 0
            g.sponsorOffers.forEachIndexed { i, o ->
                SponsorCard(o.name, g.money(o.weekly), g.money(o.winBonus), g.sponsorContract(o), icon, g.sponsorTag(o)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { vm.doAction { it.chooseSponsor(i) } }) { Text("Firmar") }
                        if (o.weekly == best && g.sponsorOffers.size > 1) { Spacer(Modifier.width(8.dp)); Tag("⭐ La mejor", C.CardHi, C.Gold) }
                    }
                }
            }
        } else if (!g.slotUnlocked(slot)) {
            Panel { Text("🔒 Necesitas prestigio ${g.slotRep(slot)} (tu club tiene ${c.reputation}). Sube de prestigio ganando y ascendiendo.", color = C.Dim, fontSize = 13.sp) }
        } else if (g.extraOffersSlot() == slot && g.extraOffers().isNotEmpty()) {
            g.extraOffers().forEachIndexed { i, o ->
                SponsorCard(o.name, g.money(o.weekly), g.money(o.winBonus), g.sponsorContract(o), icon, g.sponsorTag(o)) {
                    Button(onClick = { vm.doAction { it.chooseExtraSponsor(i) } }) { Text("Firmar") }
                }
            }
        } else {
            Panel {
                Text("Hueco libre. Pide ofertas a las marcas.", color = C.Dim, fontSize = 13.sp)
                OutlinedButton(onClick = { vm.doAction { it.requestExtraOffers(slot) } }, modifier = Modifier.padding(top = 6.dp)) { Text("Pedir ofertas") }
            }
        }
    }
}

// ---------------------------------------------------------------- cuerpo técnico

@Composable
fun StaffPage(vm: GameViewModel, g: Game) {
    val c = g.userClub
    HeroCard("Sueldos del cuerpo técnico", "${g.money(g.staffWages(c))}", C.Gold, sub = "por semana · caja ${g.money(c.money)}")
    val icons = listOf("🧑‍🏫", "🩺", "📊", "🌱")
    for (row in 0..1) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (col in 0..1) {
            val r = row * 2 + col
            val lvl = g.staffLevel(r); val mx = g.staffMax()
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(C.Card).border(1.dp, C.Line, RoundedCornerShape(20.dp)).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(C.CardHi), contentAlignment = Alignment.Center) { Text(icons[r], fontSize = 28.sp) }
                Spacer(Modifier.height(8.dp))
                Text(g.staffRoles[r], fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Pips(lvl, mx, if (lvl >= mx) C.Gold else C.Accent)
                Text("Nivel $lvl/$mx", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                Text(g.staffEffects[r], color = C.Dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                if (lvl < mx) Button(onClick = { vm.doAction { it.upgradeStaff(r) } }, modifier = Modifier.fillMaxWidth()) { Text("Mejorar ${g.money(g.staffCost(r))}", fontSize = 12.sp, maxLines = 1) }
                else Tag("MÁXIMO", C.CardHi, C.Gold)
            }
        }
    }
    Text("Cada nivel cuesta un pago único y suma un sueldo semanal.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
}

// ---------------------------------------------------------------- cantera

@Composable
fun YouthHero(g: Game, count: Int) {
    val cap = g.academyCap()
    HeroCard("🌱 Equipo juvenil Sub-20", "$count/$cap", sub = "promesas en la cantera") {
        SmallBar(if (cap == 0) 0f else count / cap.toFloat(), C.Accent, Modifier.fillMaxWidth().padding(vertical = 8.dp), 8)
        Text("Cada vez que juega tu primer equipo, la Sub-20 juega su partido y las promesas crecen. A los 20 años dejan la cantera: asciéndelas antes.", color = C.Dim, fontSize = 12.sp)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Fuerza Sub-20", if (count == 0) "—" else "%.1f".format(g.academyStrength()), C.Accent, Modifier.weight(1f))
        MiniStat("Ascendidos", "${g.youthPromoted}", C.Gold, Modifier.weight(1f))
    }
    SectionTitle("Esta temporada")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Victorias", "${g.youthW}", C.Accent, Modifier.weight(1f))
        MiniStat("Empates", "${g.youthD}", C.Dim, Modifier.weight(1f))
        MiniStat("Derrotas", "${g.youthL}", C.Red, Modifier.weight(1f))
        MiniStat("Goles", "${g.youthGF}-${g.youthGA}", C.Gold, Modifier.weight(1f))
    }
    Text("Más plazas y mejor crecimiento: sube la Cantera en Instalaciones y contrata un técnico de cantera.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
}
