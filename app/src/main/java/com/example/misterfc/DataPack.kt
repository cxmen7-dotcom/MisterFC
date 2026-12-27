package com.example.misterfc

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.misterfc.engine.Club
import com.example.misterfc.engine.PackClub
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Paquete de datos OPCIONAL que importa el propio usuario desde su teléfono (un .zip con clubs.csv, stadiums.csv y club_logos/).
 * Nada de esto viene en el APK ni en el repositorio: la app solo lleva una tabla de números (assets/pack_map.txt)
 * que dice qué ids del paquete van en cada país y división. Sin paquete, el juego usa clubes inventados.
 */
object DataPack {
    private var app: Context? = null
    private val cache = HashMap<Int, ImageBitmap?>()

    fun init(ctx: Context) { app = ctx.applicationContext }

    private fun dir(): File? = app?.let { File(it.filesDir, "datapack") }
    fun installed(): Boolean = dir()?.let { File(it, "clubs.txt").exists() } ?: false
    fun clubCount(): Int = try { File(dir(), "clubs.txt").readLines().size } catch (e: Exception) { 0 }

    private fun mapLines(ctx: Context): List<String> = try {
        ctx.assets.open("pack_map.txt").bufferedReader().readLines().filter { it.isNotBlank() }
    } catch (e: Exception) { emptyList() }

    private fun neededIds(ctx: Context): Set<Int> =
        mapLines(ctx).flatMap { l -> l.split("|").drop(1).flatMap { it.split(",").mapNotNull { x -> x.trim().toIntOrNull() } } }.toSet()

    private fun compLines(ctx: Context): List<String> = try {
        ctx.assets.open("comp_map.txt").bufferedReader().readLines().filter { it.isNotBlank() }
    } catch (e: Exception) { emptyList() }

    private fun parseRows(text: String): Map<Int, String> {
        val out = HashMap<Int, String>()
        for (raw in text.removePrefix("\uFEFF").lines()) {
            val i = raw.indexOf(','); if (i <= 0) continue
            val id = raw.substring(0, i).trim().toIntOrNull() ?: continue
            var v = raw.substring(i + 1).trim()
            if (v.length >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length - 1).replace("\"\"", "\"")
            if (v.isNotEmpty()) out[id] = v
        }
        return out
    }

    /** Lee el zip y guarda solo lo necesario (unos 560 escudos). Devuelve un mensaje para el usuario. */
    fun import(ctx: Context, uri: Uri): String {
        val need = neededIds(ctx)
        if (need.isEmpty()) return "Esta versión de la app no trae el mapa de clubes."
        val compNeed = compLines(ctx).flatMap { l -> l.split("|").drop(1).flatMap { it.split(",").mapNotNull { x -> x.trim().toIntOrNull() } } }.toSet()
        val tmp = File(ctx.filesDir, "datapack_tmp"); tmp.deleteRecursively(); File(tmp, "logos").mkdirs()
        var clubsTxt: String? = null; var stadTxt: String? = null; var compTxt: String? = null; var logos = 0
        try {
            val ins = ctx.contentResolver.openInputStream(uri) ?: return "No pude abrir el archivo."
            ZipInputStream(ins.buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.isDirectory) continue
                    val n = e.name.replace('\\', '/')
                    val base = n.substringAfterLast('/')
                    when {
                        base == "clubs.csv" -> clubsTxt = z.readBytes().toString(Charsets.UTF_8)
                        base == "stadiums.csv" -> stadTxt = z.readBytes().toString(Charsets.UTF_8)
                        base == "competitions.csv" -> compTxt = z.readBytes().toString(Charsets.UTF_8)
                        n.contains("competition_logos/") && base.endsWith(".webp") -> {
                            val id = base.removeSuffix(".webp").toIntOrNull()
                            if (id != null && id in compNeed) { File(tmp, "logos/c$id.webp").outputStream().use { o -> z.copyTo(o) }; logos++ }
                        }
                        n.contains("club_logos/") && base.endsWith(".webp") -> {
                            val id = base.removeSuffix(".webp").toIntOrNull()
                            if (id != null && id in need) { File(tmp, "logos/$id.webp").outputStream().use { o -> z.copyTo(o) }; logos++ }
                        }
                    }
                }
            }
        } catch (e: Exception) { tmp.deleteRecursively(); return "No pude leer el zip: ${e.message ?: "archivo dañado"}" }
        val names = clubsTxt?.let { parseRows(it) }.orEmpty().filterKeys { it in need }
        if (names.isEmpty()) { tmp.deleteRecursively(); return "No parece un paquete de datos válido (falta clubs.csv)." }
        val stads = stadTxt?.let { parseRows(it) }.orEmpty()
        File(tmp, "clubs.txt").writeText(names.entries.joinToString("\n") { "${it.key}\t${it.value}\t${stads[it.key] ?: ""}" })
        val compIds = compLines(ctx).flatMap { l -> l.split("|").drop(1).flatMap { it.split(",").mapNotNull { x -> x.trim().toIntOrNull() } } }.toSet()
        val comps = compTxt?.let { parseRows(it) }.orEmpty().filterKeys { it in compIds }
        if (comps.isNotEmpty()) File(tmp, "comps.txt").writeText(comps.entries.joinToString("\n") { "${it.key}\t${it.value}" })
        val d = dir()!!; d.deleteRecursively(); tmp.renameTo(d); cache.clear()
        return "Paquete instalado: ${names.size} clubes y $logos escudos. Vale para las carreras nuevas."
    }

    fun remove() { dir()?.deleteRecursively(); cache.clear() }

    /** Clubes reales por división para un país (null si no hay paquete o el país no está en el mapa). */
    fun forCountry(ctx: Context, countryId: Int): List<List<PackClub>>? {
        if (!installed()) return null
        val d = dir() ?: return null
        val info = HashMap<Int, PackClub>()
        try {
            for (l in File(d, "clubs.txt").readLines()) {
                val p = l.split("\t"); val id = p.getOrNull(0)?.toIntOrNull() ?: continue
                info[id] = PackClub(id, p.getOrNull(1) ?: continue, p.getOrNull(2)?.ifBlank { null })
            }
        } catch (e: Exception) { return null }
        val line = mapLines(ctx).firstOrNull { it.substringBefore('|').trim() == countryId.toString() } ?: return null
        val tiers = line.split("|").drop(1).map { t -> t.split(",").mapNotNull { x -> x.trim().toIntOrNull()?.let { info[it] } } }
        return if (tiers.all { it.isEmpty() }) null else tiers
    }

    /** Nombres reales de liga y divisiones [liga, div1..div4] (vacío = usar el nombre del juego). */
    fun compsFor(ctx: Context, countryId: Int): List<String>? {
        val d = dir() ?: return null
        val f = File(d, "comps.txt"); if (!f.exists()) return null
        val names = HashMap<Int, String>()
        try { for (l in f.readLines()) { val p = l.split("\t"); val id = p.getOrNull(0)?.toIntOrNull() ?: continue; names[id] = clean(p.getOrNull(1) ?: continue) } } catch (e: Exception) { return null }
        val line = compLines(ctx).firstOrNull { it.substringBefore('|').trim() == countryId.toString() } ?: return null
        val p = line.split("|")
        val league = p.getOrNull(1)?.trim()?.toIntOrNull()?.let { names[it] } ?: ""
        val divs = (p.getOrNull(2) ?: "").split(",").map { x -> x.trim().toIntOrNull()?.let { names[it] } ?: "" }
        val out = listOf(league) + (0 until 4).map { divs.getOrNull(it) ?: "" }
        return if (out.all { it.isBlank() }) null else out
    }

    private fun clean(n: String) = n.removeSuffix(" Apertura").removeSuffix(" Clausura").trim()

    /** Ids de los logos de competición de las 4 divisiones de un país (0 = ninguno). */
    fun compLogoIds(ctx: Context, countryId: Int): List<Int>? {
        if (!installed()) return null
        val line = compLines(ctx).firstOrNull { it.substringBefore('|').trim() == countryId.toString() } ?: return null
        val ids = (line.split("|").getOrNull(2) ?: "").split(",").map { it.trim().toIntOrNull() ?: 0 }
        val ok = (0 until 4).map { i -> ids.getOrNull(i)?.takeIf { it != 0 && File(dir(), "logos/c$it.webp").exists() } ?: 0 }
        return if (ok.all { it == 0 }) null else ok
    }

    fun compLogo(id: Int): ImageBitmap? {
        if (id == 0) return null
        val key = -id
        if (cache.containsKey(key)) return cache[key]
        val b = try { dir()?.let { File(it, "logos/c$id.webp") }?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } } catch (e: Exception) { null }
        cache[key] = b
        return b
    }

    fun logo(id: Int): ImageBitmap? {
        if (id == 0) return null
        if (cache.containsKey(id)) return cache[id]
        val b = try { dir()?.let { File(it, "logos/$id.webp") }?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } } catch (e: Exception) { null }
        cache[id] = b
        return b
    }

    fun of(c: Club): ImageBitmap? = if (c.logo == 0) null else logo(c.logo)
}
