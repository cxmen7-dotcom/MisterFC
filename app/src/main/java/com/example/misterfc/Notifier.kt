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

/** Un aviso programado: id 1 partido, 2 subasta, 3 recordatorio diario. */
class Reminder(val id: Int, val at: Long, val title: String, val text: String)

/**
 * Avisos locales (sin internet) que llegan aunque la app esté cerrada. Solo avisan: no cambian la partida.
 * El texto se calcula al guardar y se deja guardado en la alarma.
 */
object Notifier {
    private const val PREFS = "reminder"
    private const val CHANNEL = "matches"
    private const val CHANNEL2 = "reminders"
    val IDS = listOf(1, 2, 3)

    /** true mientras la app está en pantalla: entonces no hace falta avisar. */
    @Volatile var appVisible = false

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, on: Boolean) { prefs(c).edit().putBoolean("enabled", on).apply() }
    fun aucEnabled(c: Context): Boolean = prefs(c).getBoolean("auc", true)
    fun setAuc(c: Context, on: Boolean) { prefs(c).edit().putBoolean("auc", on).apply() }
    fun dailyEnabled(c: Context): Boolean = prefs(c).getBoolean("daily", true)
    fun setDaily(c: Context, on: Boolean) { prefs(c).edit().putBoolean("daily", on).apply() }
    fun askedPermission(c: Context): Boolean = prefs(c).getBoolean("asked", false)
    fun markAsked(c: Context) { prefs(c).edit().putBoolean("asked", true).apply() }

    fun hasPermission(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(c: Context, r: Reminder?, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c, id,
            Intent(c, MatchAlarmReceiver::class.java).setAction("rem$id").apply {
                putExtra("id", id)
                if (r != null) { putExtra("title", r.title); putExtra("text", r.text) }
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun scheduleOne(c: Context, r: Reminder) {
        prefs(c).edit().putLong("r${r.id}_at", r.at).putString("r${r.id}_t", r.title).putString("r${r.id}_x", r.text).apply()
        try {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, alarmIntent(c, r, r.id))
        } catch (e: Exception) { }
    }

    private fun cancelOne(c: Context, id: Int) {
        prefs(c).edit().remove("r${id}_at").remove("r${id}_t").remove("r${id}_x").apply()
        try {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(alarmIntent(c, null, id))
        } catch (e: Exception) { }
    }

    /** Deja programados exactamente estos avisos y cancela el resto. */
    fun sync(c: Context, list: List<Reminder>) {
        for (id in IDS) {
            val r = list.firstOrNull { it.id == id }
            if (r == null) cancelOne(c, id) else scheduleOne(c, r)
        }
    }

    fun cancelAll(c: Context) { for (id in IDS) cancelOne(c, id) }

    /** Tras reiniciar el teléfono las alarmas se pierden: se vuelven a programar las guardadas. */
    fun rescheduleFromPrefs(c: Context) {
        val p = prefs(c)
        for (id in IDS) {
            val at = p.getLong("r${id}_at", 0L)
            if (at > System.currentTimeMillis()) scheduleOne(c, Reminder(id, at, p.getString("r${id}_t", "") ?: "", p.getString("r${id}_x", "") ?: ""))
        }
    }

    @SuppressLint("MissingPermission")
    fun show(c: Context, id: Int, title: String?, text: String?) {
        if (appVisible || !hasPermission(c)) return
        val on = when (id) { 2 -> aucEnabled(c); 3 -> dailyEnabled(c); else -> enabled(c) }
        if (!on) return
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Partidos", NotificationManager.IMPORTANCE_DEFAULT))
            nm.createNotificationChannel(NotificationChannel(CHANNEL2, "Subastas y recordatorios", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            c, 20 + id,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val t = text?.takeIf { it.isNotBlank() } ?: "⚽ Ya toca tu partido. Abre la app para ver el resultado."
        val n = NotificationCompat.Builder(c, if (id == 1) CHANNEL else CHANNEL2)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title?.takeIf { it.isNotBlank() } ?: "Next Legend")
            .setContentText(t)
            .setStyle(NotificationCompat.BigTextStyle().bigText(t))
            .setAutoCancel(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try { NotificationManagerCompat.from(c).notify(1000 + id, n) } catch (e: Exception) { }
    }
}

class MatchAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifier.show(context, intent.getIntExtra("id", 1), intent.getStringExtra("title"), intent.getStringExtra("text"))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Notifier.rescheduleFromPrefs(context)
    }
}
