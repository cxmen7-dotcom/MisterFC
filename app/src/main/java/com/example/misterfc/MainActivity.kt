package com.example.misterfc

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()
    private lateinit var ads: AdManager

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshReminder() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        // Si la app se cierra por un error, guarda el detalle para mostrarlo la próxima vez que abras.
        val crashFile = java.io.File(filesDir, "crash.txt")
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, e ->
            try { crashFile.writeText(android.util.Log.getStackTraceString(e).take(3500)) } catch (_: Throwable) {}
            prev?.uncaughtException(th, e)
        }
        val lastCrash: String? = try { if (crashFile.exists()) crashFile.readText().also { crashFile.delete() } else null } catch (_: Throwable) { null }
        Sound.init(applicationContext)
        ads = AdManager(applicationContext)
        // Android 13+: pide permiso para avisarte cuando toque un partido (solo la primera vez).
        if (Build.VERSION.SDK_INT >= 33 && !Notifier.askedPermission(this) &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Notifier.markAsked(this)
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        Thread { MobileAds.initialize(this) { ads.preload() } }.start()
        setContent {
            AppTheme {
                AppRoot(vm = vm, onContinueAfterMatch = { continueAfterMatch() })
                CrashDialog(lastCrash)
            }
        }
    }

    override fun onResume() { super.onResume(); Sound.onResume() }
    override fun onPause() { Sound.onPause(); super.onPause() }

    /** El jugador cierra el resumen del partido; si toca anuncio (cada 6 partidos) se intenta mostrar. */
    private fun continueAfterMatch() {
        vm.closeReport()
        vm.closeCatchUp()
        if (vm.takePendingAd()) {
            ads.show(this) { vm.adShown() }
        }
    }

    override fun onStart() {
        super.onStart()
        Notifier.appVisible = true
    }

    override fun onResume() {
        super.onResume()
        vm.checkSchedule()
    }

    override fun onStop() {
        super.onStop()
        Notifier.appVisible = false
        vm.save()
    }
}

/**
 * Anuncio intersticial de AdMob.
 * Sin internet no se carga ningún anuncio y el juego sigue normal: el contador solo se
 * reinicia cuando un anuncio realmente se muestra, así que se reintenta en el siguiente partido.
 */
class AdManager(private val context: Context) {

    companion object {
        // ID de unidad de anuncio de PRUEBA de Google. Cámbialo por el tuyo antes de publicar.
        const val AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    }

    private var ad: InterstitialAd? = null
    private var loading = false

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** Los anuncios de Google exigen el hilo principal: si nos llaman desde otro, se reenvía. */
    fun preload() {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) { main.post { preload() }; return }
        if (ad != null || loading) return
        loading = true
        InterstitialAd.load(
            context,
            AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    ad = loaded
                    loading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    ad = null
                    loading = false
                }
            }
        )
    }

    /** Devuelve true si había un anuncio listo y se mostró. */
    fun show(activity: Activity, onShown: () -> Unit): Boolean {
        val current = ad
        if (current == null) {
            preload()
            return false
        }
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                onShown()
            }

            override fun onAdDismissedFullScreenContent() {
                ad = null
                preload()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                ad = null
                preload()
            }
        }
        current.show(activity)
        return true
    }
}

@androidx.compose.runtime.Composable
private fun CrashDialog(initial: String?) {
    var crash by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val txt = crash ?: return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { crash = null },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { crash = null }) { androidx.compose.material3.Text("Cerrar") } },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("error", txt))
            }) { androidx.compose.material3.Text("Copiar error") }
        },
        title = { androidx.compose.material3.Text("La app se cerró por un error") },
        text = {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.heightIn(max = 320.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) { androidx.compose.material3.Text(txt, fontSize = 10.sp) }
        }
    )
}
