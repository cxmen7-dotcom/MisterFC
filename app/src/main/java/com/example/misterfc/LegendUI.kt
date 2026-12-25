package com.example.misterfc

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.misterfc.engine.Countries
import com.example.misterfc.engine.Legend
import com.example.misterfc.engine.Pos
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

/** Guardado del modo leyenda: archivo aparte, independiente de tu club de mánager. */
object LegendStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "legend.sav")

    fun load(ctx: Context): Legend? = try {
        val f = file(ctx)
        if (f.exists()) ObjectInputStream(f.inputStream().buffered()).use { it.readObject() as? Legend } else null
    } catch (_: Throwable) { null }

    fun save(ctx: Context, l: Legend?) {
        try {
            val f = file(ctx)
            if (l == null) { f.delete(); return }
            val tmp = File(ctx.filesDir, "legend.tmp")
            ObjectOutputStream(tmp.outputStream().buffered()).use { it.writeObject(l) }
            tmp.renameTo(f)
        } catch (_: Throwable) { }
    }
}

@Composable
fun LegendPage() {
    val ctx = LocalContext.current
    var legend by remember { mutableStateOf(LegendStore.load(ctx)) }
    var tick by remember { mutableIntStateOf(0) }
    val touch: () -> Unit = { legend?.let { LegendStore.save(ctx, it) }; tick++ }
    val l = legend
    if (l == null) {
        LegendCreate { created -> LegendStore.save(ctx, created); legend = created; tick++ }
    } else {
        LegendMain(l, tick, touch) { LegendStore.save(ctx, null); legend = null }
    }
}

@Composable
private fun LegendCreate(onCreate: (Legend) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableIntStateOf(1) }
    var pos by rememberSaveable { mutableIntStateOf(3) }
    HeroCard("🌟 Modo leyenda", "17 años", sub = "Vive la carrera completa de un futbolista") {
        Text("Empiezas en un club modesto con una promesa por descubrir. Juega, entrena, decide, ficha por clubes de otros países, gana premios y retírate convertido en leyenda.", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
    Panel {
        OutlinedTextField(name, { name = it.take(22) }, label = { Text("Nombre de tu jugador") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text("País", color = C.Dim, fontSize = 12.sp)
        ChipRow(Countries.all.map { it.id }, country, { id -> Countries.flag(id) + " " + (Countries.get(id)?.name ?: "") }) { country = it }
        Spacer(Modifier.height(10.dp))
        Text("Posición", color = C.Dim, fontSize = 12.sp)
        ChipRow(Pos.values().toList(), Pos.values()[pos], { it.label }) { pos = it.ordinal }
        Button(onClick = { onCreate(Legend(name.trim().ifBlank { "Leyenda" }, country, Pos.values()[pos], System.nanoTime())) },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(52.dp)) { Text("Empezar mi carrera", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun LegendMain(l: Legend, tick: Int, touch: () -> Unit, onDelete: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val flag = Countries.flag(l.clubCountry)
    key(tick) {
        HeroCard("${l.name} · ${Countries.flag(l.countryId)} ${l.pos.label}", "${l.ovr()}", sub = "${l.age} años · $flag ${l.clubName} · ${l.role()}") {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag("Potencial " + "★".repeat(l.potStars()) + "☆".repeat(6 - l.potStars()), C.CardHi, C.Gold)
                Tag("Temporada ${l.season}", C.CardHi, C.Accent)
            }
        }
        SegTabs(listOf("Temporada", "Entreno", "Vida", "Carrera"), tab) { tab = it }
        Spacer(Modifier.height(6.dp))
        when (tab) {
            0 -> LegendSeason(l, touch)
            1 -> LegendTraining(l, touch)
            2 -> LegendLife(l)
            else -> LegendCareer(l, onDelete)
        }
        val ctxM = LocalContext.current
        l.moment?.let { m ->
            Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = C.Bg.copy(alpha = 0.97f)) {
                    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
                        Text("⚔️ ${l.bigTitle()}", color = C.Dim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(l.bigScore(), fontSize = 52.sp, fontFamily = Display, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp))
                        Text("Minuto ${m.minute}'", color = C.Accent, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(12.dp))
                        Text(m.title.uppercase(), color = C.Gold, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        Text(m.text, fontSize = 17.sp, modifier = Modifier.padding(vertical = 8.dp))
                        Text("Elige la opción. El porcentaje es tu probabilidad de éxito.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        for ((i, o) in m.options.withIndex()) {
                            Button(onClick = { val r = l.answerMoment(i); android.widget.Toast.makeText(ctxM, r, android.widget.Toast.LENGTH_LONG).show(); touch() }, modifier = Modifier.fillMaxWidth().height(60.dp).padding(vertical = 4.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (i == 0) C.CardHi else C.Card, contentColor = C.Text)) {
                                Text(o, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("${m.pcts[i]}%", color = C.Accent, fontWeight = FontWeight.ExtraBold, fontFamily = Display, fontSize = 22.sp)
                            }
                        }
                    }
                }
            }
        }
        l.event?.let { e ->
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text(e.title) },
                text = {
                    Column {
                        Text(e.text, color = C.Dim)
                        Spacer(Modifier.height(8.dp))
                        for ((i, o) in e.options.withIndex()) OutlinedButton(onClick = { l.answerEvent(i); touch() }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(o, fontSize = 13.sp) }
                    }
                }
            )
        }
    }
}

@Composable
private fun LegendSeason(l: Legend, touch: () -> Unit) {
    if (l.phase == 2) { LegendEnd(l); return }
    if (l.wcActive()) { LegendWorldCup(l, touch); return }
    if (l.phase == 1) {
        SectionTitle("Fin de la temporada ${l.season}")
        Panel { for (s in l.summary) Text(s, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        SectionTitle("Tu futuro")
        Text(if (l.contract <= 1) "Tu contrato termina: decide dónde jugarás." else "Puedes seguir o aceptar una oferta mejor.", color = C.Dim, fontSize = 12.sp)
        for ((i, o) in l.offers.withIndex()) Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (o.current) "🔁 " else "✉️ ") + o.clubName, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${Countries.flag(o.countryId)} División ${o.tier} · papel: ${l.role(o.strength)}", color = C.Dim, fontSize = 12.sp)
                    Text("${Legend.fmt(o.wage.toLong())}/sem · ${o.years} temporadas", color = C.Gold, fontSize = 12.sp)
                }
                Button(onClick = { l.chooseOffer(i); touch() }) { Text(if (o.current) "Seguir" else "Fichar") }
            }
        }
        if (l.canRetire()) OutlinedButton(onClick = { l.retire(); touch() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("🏁 Retirarme del fútbol") }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Partidos", "${l.sApps}", C.Accent, Modifier.weight(1f))
        MiniStat("Goles", "${l.sGoals}", C.Gold, Modifier.weight(1f))
        MiniStat("Asist.", "${l.sAssists}", Color3, Modifier.weight(1f))
        MiniStat("Nota", if (l.sApps == 0) "—" else "%.1f".format(l.avgRating()), C.Accent, Modifier.weight(1f))
    }
    l.nextBigLabel()?.let { Panel { Text("⚔️ Próximo partido: ${it}. Habrá jugadas clave en las que decides tú.", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp) } }
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Jornada ${l.matchNo}/${Legend.MATCHES}", fontWeight = FontWeight.Bold)
            Text("${l.sPts} pts · ${l.sW}G ${l.sD}E ${l.sL}P", color = C.Dim, fontSize = 13.sp)
        }
        SmallBar(l.matchNo / Legend.MATCHES.toFloat(), C.Accent, Modifier.fillMaxWidth().padding(vertical = 6.dp), 8)
        Meter("Ánimo", l.morale, C.Accent); Meter("Forma", l.form, C.Gold); Meter("Energía", l.energy, if (l.energy < 40) C.Red else C.Accent)
        if (l.injured > 0) Text("🩹 Lesionado: ${l.injured} semanas", color = C.Red, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { l.playMatch(); touch() }, modifier = Modifier.weight(1f).height(48.dp)) { Text("⚽ Jugar") }
            OutlinedButton(onClick = { l.playMany(5); touch() }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Simular 5") }
            OutlinedButton(onClick = { l.playMany(Legend.MATCHES); touch() }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Toda") }
        }
        Text("La simulación se detiene cuando hay una decisión importante.", color = C.Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    SectionTitle("Últimos partidos")
    Panel { for (s in l.log.take(10)) Text(s, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp)) }
}

private val Color3 = androidx.compose.ui.graphics.Color(0xFF5AA9FF)

@Composable
private fun Meter(label: String, v: Int, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Dim, fontSize = 12.sp, modifier = Modifier.width(60.dp))
        SmallBar(v / 100f, color, Modifier.weight(1f), 7)
        Text("$v", fontSize = 12.sp, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
    }
}

@Composable
private fun LegendWorldCup(l: Legend, touch: () -> Unit) {
    val w = l.wc ?: return
    HeroCard("🌎 Mundial · ${w.flag} ${w.nation}", "${w.played}/${if (w.played < 3) 3 else 7}", C.Gold, sub = if (w.played < 3) "Fase de grupos · ${w.pts} pts" else "Eliminatorias: pierdes y te vas") {
        Text("Próximo: ${w.stageLabel()}", color = C.Accent, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 6.dp))
    }
    Panel {
        Button(onClick = { l.wcPlay(); touch() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("⚽ Jugar ${w.stageLabel()}", fontWeight = FontWeight.Bold) }
        Text("En cada partido decides jugadas clave. Con minutos de juego, tus decisiones pueden cambiar el resultado.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
    SectionTitle("Tu Mundial")
    Panel {
        if (w.log.isEmpty()) Text("Aún no has jugado.", color = C.Dim, fontSize = 13.sp)
        for (s in w.log) Text(s, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
    }
}

@Composable
private fun LegendLife(l: Legend) {
    val status = when (l.rel) { 2 -> "💍 Casado con ${l.partner}"; 1 -> "❤️ En pareja con ${l.partner}"; else -> "Soltero" }
    HeroCard("Vida personal", "${l.fame}", C.Gold, sub = "Fama · $status") {
        if (l.rel >= 1) Column(Modifier.padding(top = 6.dp)) { Meter("Relación", l.bond, C.Accent) }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Hijos", "${l.kids}", C.Accent, Modifier.weight(1f))
        MiniStat("Fundación", if (l.charity > 0) "Nv ${l.charity}" else "—", C.Gold, Modifier.weight(1f))
        MiniStat("Ahorros", Legend.fmt(l.money), Color3, Modifier.weight(1f))
    }
    SectionTitle("Patrocinio")
    Panel {
        val sp = l.sponsor
        if (sp == null) Text("Sin marca. Con algo de fama, las marcas te ofrecerán contratos entre partidos.", color = C.Dim, fontSize = 13.sp)
        else {
            KeyValue("Marca", sp)
            KeyValue("Paga", "${Legend.fmt(l.sponsorPay.toLong())} por partido", true)
            KeyValue("Contrato", "${l.sponsorLeft} temporada(s)")
        }
    }
    SectionTitle("Cómo funciona")
    Panel { Text("Durante la temporada aparecen decisiones: conocer a alguien, pedir matrimonio, tener hijos, crisis de pareja, escándalos y fundaciones. Una relación estable sube tu ánimo; si la descuidas, se enfría. Cada dos temporadas, si estás convocado, juegas el Mundial.", color = C.Dim, fontSize = 12.sp) }
}

@Composable
private fun LegendTraining(l: Legend, touch: () -> Unit) {
    val names = Legend.attrNames(l.pos)
    SectionTitle("Atributos")
    Panel {
        for (i in 0 until 5) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(names[i], modifier = Modifier.width(92.dp), fontSize = 13.sp)
            SmallBar(l.attr[i] / 99f, if (l.focus == i) C.Gold else C.Accent, Modifier.weight(1f), 8)
            Text("${l.attr[i]}", fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
        }
    }
    SectionTitle("Enfoque semanal")
    Panel {
        ChipRow((0..5).toList(), l.focus, { if (it == 5) "😴 Descanso" else names[it] }) { l.chooseFocus(it); touch() }
        Text("Lo que entrenas se nota al terminar la temporada. El descanso recupera energía y evita lesiones. Jugar bien también te hace crecer.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
    SectionTitle("Contrato")
    Panel {
        KeyValue("Club", l.clubName)
        KeyValue("Sueldo", "${Legend.fmt(l.wage.toLong())}/sem")
        KeyValue("Contrato", "${l.contract} temporadas")
        KeyValue("Valor de mercado", Legend.fmt(l.marketValue()), true)
        KeyValue("Ahorros", Legend.fmt(l.money), true)
        KeyValue("Fama", "${l.fame}")
    }
}

@Composable
private fun LegendCareer(l: Legend, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    HeroCard("Legado", "${l.legacy()}", C.Gold, sub = l.legacyTitle())
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Partidos", "${l.apps}", C.Accent, Modifier.weight(1f))
        MiniStat("Goles", "${l.goals}", C.Gold, Modifier.weight(1f))
        MiniStat("Asist.", "${l.assists}", Color3, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Ligas", "${l.leagues}", C.Gold, Modifier.weight(1f))
        MiniStat("Balones", "${l.balones}", C.Gold, Modifier.weight(1f))
        MiniStat("Partidos selección", "${l.caps}", Color3, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat("Mundiales ganados", "${l.intlTitles}", C.Gold, Modifier.weight(1f))
        MiniStat("Goles Mundial", "${l.wcGoals}", C.Accent, Modifier.weight(1f))
        MiniStat("Hijos", "${l.kids}", Color3, Modifier.weight(1f))
    }
    SectionTitle("Vitrina")
    Panel {
        if (l.trophies.isEmpty()) Text("Aún sin títulos. ¡A por el primero!", color = C.Dim, fontSize = 13.sp)
        for (t in l.trophies.reversed()) Text("🏆 $t", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
    }
    SectionTitle("Historial")
    Panel {
        if (l.history.isEmpty()) Text("Termina tu primera temporada para ver tu historia.", color = C.Dim, fontSize = 13.sp)
        for (h in l.history.reversed()) Text(h, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
    }
    TextButton(onClick = { if (confirm) onDelete() else confirm = true }, modifier = Modifier.padding(top = 8.dp)) {
        Text(if (confirm) "¿Seguro? Se borra esta carrera. Toca otra vez." else "Abandonar esta carrera", color = C.Red)
    }
}

@Composable
private fun LegendEnd(l: Legend) {
    HeroCard("Carrera terminada", "${l.legacy()}", C.Gold, sub = "${l.legacyTitle()} · se retira a los ${l.age} años") {
        Text("${l.apps} partidos · ${l.goals} goles · ${l.assists} asistencias · ${l.leagues} ligas · ${l.balones} Balones de Oro", color = C.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
    }
    Text("Mira tu vitrina e historial en la pestaña Carrera. Para empezar otra, abandona esta carrera allí.", color = C.Dim, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
}
