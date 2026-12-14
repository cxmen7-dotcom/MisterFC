package com.example.misterfc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.text.Normalizer

class CrestCheck(val ok: Boolean, val message: String)

/**
 * Escudo personalizado del club.
 *
 * La revisión usa ML Kit (reconocimiento de texto EN EL TELÉFONO, sin internet): lee el texto que
 * aparece dentro de la imagen y lo compara con una lista de clubes, ligas y marcas conocidas.
 * Es una barrera de seguridad, no una garantía legal: no reconoce logos que no tengan texto.
 */
object CrestManager {
    private const val SIZE = 512

    // Nombres de clubes, competiciones y marcas muy conocidas. Se compara sin tildes ni mayúsculas.
    private val BLOCKED = listOf(
        // clubes de Europa
        "real madrid", "fc barcelona", "barcelona", "atletico madrid", "sevilla fc", "valencia cf", "villarreal",
        "manchester united", "manchester city", "liverpool", "chelsea", "arsenal", "tottenham", "newcastle united",
        "juventus", "ac milan", "inter milan", "internazionale", "as roma", "napoli", "bayern", "borussia dortmund",
        "psg", "paris saint germain", "olympique", "ajax", "benfica", "fc porto", "celtic", "rangers fc",
        // clubes de América
        "boca juniors", "river plate", "independiente", "racing club", "flamengo", "corinthians", "palmeiras",
        "santos fc", "sao paulo", "fluminense", "gremio", "internacional", "atletico mineiro", "cruzeiro",
        "millonarios", "america de cali", "atletico nacional", "deportivo cali", "independiente santa fe",
        "junior de barranquilla", "once caldas", "deportivo pasto", "club america", "chivas", "cruz azul", "pumas unam",
        "tigres uanl", "monterrey", "colo colo", "universidad de chile", "penarol", "nacional de montevideo",
        "inter miami", "la galaxy", "lafc",
        // competiciones y federaciones
        "fifa", "uefa", "conmebol", "concacaf", "premier league", "la liga", "serie a", "bundesliga", "ligue 1",
        "champions league", "europa league", "copa libertadores", "copa america", "world cup", "mundial",
        "liga betplay", "dimayor", "mls",
        // marcas y patrocinadores
        "nike", "adidas", "puma", "umbro", "kappa", "new balance", "under armour", "fly emirates", "emirates",
        "qatar airways", "coca cola", "pepsi", "mcdonald", "red bull", "heineken", "santander", "rakuten",
        "playstation", "xbox", "disney", "marvel", "pokemon", "nintendo", "lego", "ea sports", "konami",
        // el juego que se tomó de referencia
        "dynasty xi"
    )

    private fun file(ctx: Context) = File(ctx.filesDir, "crest.png")

    fun load(ctx: Context): Bitmap? = try {
        val f = file(ctx)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    } catch (e: Exception) { null }

    fun save(ctx: Context, bmp: Bitmap) {
        try { file(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } } catch (e: Exception) { }
    }

    fun delete(ctx: Context) { try { file(ctx).delete() } catch (e: Exception) { } }

    /** Abre la imagen elegida, la reduce y la recorta en cuadrado (512x512). */
    fun decode(ctx: Context, uri: Uri): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 2 * SIZE || bounds.outHeight / sample > 2 * SIZE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        raw?.let { squareCrop(it) }
    } catch (e: Exception) { null }

    private fun squareCrop(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        return Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true)
    }

    /** Revisa el texto de la imagen en el teléfono. Si algo falla, NO aprueba (falla "cerrado"). */
    fun check(bitmap: Bitmap, onDone: (CrestCheck) -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { res ->
                val hit = findBlocked(res.text)
                onDone(
                    if (hit == null) CrestCheck(true, "Revisión superada: no se detectaron nombres de clubes ni marcas conocidas.")
                    else CrestCheck(false, "Rechazado: el escudo contiene «$hit», que es un club, competición o marca registrada. Usa un diseño propio.")
                )
                recognizer.close()
            }
            .addOnFailureListener {
                onDone(CrestCheck(false, "No pude revisar la imagen. Inténtalo de nuevo."))
                recognizer.close()
            }
    }

    internal fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    internal fun findBlocked(text: String): String? {
        val spaced = " " + normalize(text) + " "
        val joined = spaced.replace(" ", "")
        for (term in BLOCKED) {
            val t = normalize(term)
            if (spaced.contains(" $t ")) return term
            // detecta "realmadrid" pegado, solo para nombres largos (evita falsos positivos)
            val tj = t.replace(" ", "")
            if (tj.length >= 8 && joined.contains(tj)) return term
        }
        return null
    }
}
