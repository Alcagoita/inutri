package com.inutri

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * Medication-day reminders as local notifications (INU-19): one alarm per day, set again every time the app
 * opens, and after the phone restarts (from the times kept here). No server, no health data in the text.
 */
class AndroidReminders(private val activity: FragmentActivity) : Reminders {
    private val store = ReminderStore(activity)

    override var medicationEnabled: Boolean
        get() = store.enabled
        set(value) {
            store.enabled = value
        }

    override suspend fun scheduleMedication(times: List<LocalDateTime>, title: String, text: String) {
        askPermission()
        cancelMedication()
        val millis = times.map { it.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() }
        store.save(millis, title, text)
        scheduleAll(activity, millis)
    }

    override fun cancelMedication() {
        cancelAll(activity, store.count)
        store.save(emptyList(), "", "")
    }

    /** Android 13 and later ask the patient once; if she says no, the alarms simply show nothing. */
    private fun askPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 19)
    }

    internal companion object {
        fun scheduleAll(context: Context, millis: List<Long>) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            millis.forEachIndexed { index, at ->
                if (at > System.currentTimeMillis()) {
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, index))
                }
            }
        }

        fun cancelAll(context: Context, count: Int) {
            val alarms = context.getSystemService(AlarmManager::class.java) ?: return
            repeat(maxOf(count, REMINDERS_AHEAD)) { alarms.cancel(pending(context, it)) }
        }

        private fun pending(context: Context, index: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                REQUEST_BASE + index,
                Intent(context, ReminderReceiver::class.java).setAction(ACTION_SHOW),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        const val ACTION_SHOW = "com.inutri.SHOW_MEDICATION_REMINDER"
        private const val REQUEST_BASE = 1900
    }
}

/** The reminder times and texts kept on the phone, so the alarms survive a restart. */
internal class ReminderStore(context: Context) {
    private val prefs = context.getSharedPreferences("inutri_reminders", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("medication_enabled", true)
        set(value) = prefs.edit().putBoolean("medication_enabled", value).apply()

    val times: List<Long> get() = prefs.getString("medication_times", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
    val count: Int get() = times.size
    val title: String get() = prefs.getString("medication_title", "").orEmpty()
    val text: String get() = prefs.getString("medication_text", "").orEmpty()

    fun save(times: List<Long>, title: String, text: String) {
        prefs.edit()
            .putString("medication_times", times.joinToString(","))
            .putString("medication_title", title)
            .putString("medication_text", text)
            .apply()
    }
}

/** Shows the reminder when an alarm goes off, and sets the alarms again after the phone restarts. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = ReminderStore(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> if (store.enabled) AndroidReminders.scheduleAll(context, store.times)
            AndroidReminders.ACTION_SHOW -> if (store.enabled) show(context, store.title, store.text)
        }
    }

    private fun show(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Lembretes", NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(com.inutri.shared.R.drawable.ic_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val CHANNEL = "reminders"
        const val NOTIFICATION_ID = 19
    }
}
