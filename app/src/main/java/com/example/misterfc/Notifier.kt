package com.example.misterfc

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Aviso local (sin internet) a la hora del próximo partido.
 * Solo avisa: el partido se juega al abrir la app. Se envía UN aviso por ausencia, para no saturar.
 */
object Notifier {
    private const val PREFS = "reminder"
    private const val CHANNEL = "matches"

    /** true mientras la app está en pantalla: entonces no hace falta avisar. */
    @Volatile var appVisible = false

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, on: Boolean) { prefs(c).edit().putBoolean("enabled", on).apply() }
    fun askedPermission(c: Context): Boolean = prefs(c).getBoolean("asked", false)
    fun markAsked(c: Context) { prefs(c).edit().putBoolean("asked", true).apply() }

    fun hasPermission(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(c: Context): PendingIntent =
        PendingIntent.getBroadcast(
            c, 1, Intent(c, MatchAlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    fun schedule(c: Context, at: Long) {
        prefs(c).edit().putLong("at", at).apply()
        try {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(c))
        } catch (e: Exception) { }
    }

    fun cancel(c: Context) {
        prefs(c).edit().remove("at").apply()
        try {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(alarmIntent(c))
        } catch (e: Exception) { }
    }

    /** Tras reiniciar el teléfono las alarmas se pierden: se vuelve a programar la guardada. */
    fun rescheduleFromPrefs(c: Context) {
        val at = prefs(c).getLong("at", 0L)
        if (enabled(c) && at > System.currentTimeMillis()) schedule(c, at)
    }

    @SuppressLint("MissingPermission")
    fun show(c: Context) {
        if (!enabled(c) || appVisible || !hasPermission(c)) return
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Partidos", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            c, 2,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Next Legend")
            .setContentText("⚽ Ya toca tu partido. Abre la app para ver el resultado.")
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try { NotificationManagerCompat.from(c).notify(1001, n) } catch (e: Exception) { }
    }
}

class MatchAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { Notifier.show(context) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Notifier.rescheduleFromPrefs(context)
    }
}
