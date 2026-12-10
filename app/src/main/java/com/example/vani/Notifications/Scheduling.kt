package com.example.vani.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A reminder fires at a time: it shows a system notification and adds a list entry. */
object ReminderScheduler {

    const val EXTRA_TITLE = "title"
    const val EXTRA_MESSAGE = "message"

    /** Example: scheduleIn(context, 10 * 60_000L, "Reminder", "Drink water") */
    fun scheduleIn(context: Context, delayMillis: Long, title: String, message: String) =
        scheduleAt(context, System.currentTimeMillis() + delayMillis, title, message)

    fun scheduleAt(context: Context, triggerAt: Long, title: String, message: String) {
        val app = context.applicationContext
        NotificationStore.init(app)

        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (triggerAt % Int.MAX_VALUE).toInt()

        val pending = PendingIntent.getBroadcast(
            app,
            requestCode,
            Intent(app, ReminderReceiver::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_MESSAGE, message),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val canBeExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()

        if (canBeExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }

        val at = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(triggerAt))
        NotificationStore.add(NotificationType.Reminder, "Reminder set", "$message at $at")
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Reminder"
        val message = intent.getStringExtra(ReminderScheduler.EXTRA_MESSAGE) ?: ""

        NotificationStore.init(context)
        val id = NotificationStore.add(NotificationType.Reminder, title, message)
        NotificationHelper.show(context, id.toInt(), title, message)
    }
}

/** Sets a real alarm in the phone's clock app and logs it. */
object AlarmHelper {

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String = "VANI alarm"): Boolean {
        val app = context.applicationContext
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, label)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            app.startActivity(intent)
            NotificationStore.init(app)
            val h12 = if (hour % 12 == 0) 12 else hour % 12
            val ampm = if (hour < 12) "AM" else "PM"
            NotificationStore.add(
                NotificationType.Alarm,
                "Alarm set",
                String.format(Locale.getDefault(), "%d:%02d %s", h12, minute, ampm)
            )
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}