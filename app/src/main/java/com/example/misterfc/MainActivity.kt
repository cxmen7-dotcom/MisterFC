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
            }
        }
    }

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

    fun preload() {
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
