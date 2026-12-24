package com.example.vani.commands

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Alarms, timers (phone's Clock app) and reminders (VANI's own notification). */
object TimeCommands {

    private val DURATION = Regex("""\b(?:(?:in|after)\s+)?(\d+)\s*(seconds?|secs?|minutes?|mins?|mint|hours?|hrs?|ghante|ghanta)\b(?:\s+(?:baad|bad|mein|me|later|ke liye|ka|for))?""")

    // group 1: saade/sava/paune, 2: hour, 3: minute, 4: am/pm/baje
    private val CLOCK = Regex("""\b(?:(?:at|for)\s+)?(?:(saade|sade|sava|sawa|paune)\s+)?(\d{1,2})(?:(?::|\s+baj\s?kar\s+|\s+)(\d{2}))?(?:\s*(am|pm|a m|p m|baje|bje|o ?clock)\b)?""")

    private val MORNING = Regex("""\b(?:subah|morning)\b""")
    private val EVENING = Regex("""\b(?:shaam|sham|evening|afternoon|dopahar|raat|night|tonight)\b""")
    private val TOMORROW = Regex("""\b(?:tomorrow|kal)\b""")
    private val DAY_WORDS = Regex("""\b(?:(?:in the|at)\s+)?(?:tomorrow|today|tonight|kal|aaj|subah|morning|shaam|sham|evening|afternoon|dopahar|raat|night)(?:\s+(?:ko|ke))?\b""")

    fun handle(context: Context, raw: String): CommandResult? {
        val prepared = raw.lowercase()
            .replace("a.m.", "am").replace("p.m.", "pm")
            .replace(Regex("""(\d{1,2})[:.](\d{2})"""), "$1 colon $2")
        val t = NumberWords.toDigits(TextNormalizer.canonicalVerbs(TextNormalizer.clean(prepared)))
            .replace(" colon ", ":")
            .replace("half an hour", "30 minutes")
            .replace("aadha ghanta", "30 minute")

        // don't steal messages or song names that contain these words
        if (Regex("""\b(?:whatsapp|youtube|spotify|search|play)\b""").containsMatchIn(t)) return null

        val reminder = Regex("""\bremind(?:er|ers)?\b|\byaad\s+(?:dila|dilana|dilao|dila do)\b""").containsMatchIn(t)
        val alarm = Regex("""\balarms?\b""").containsMatchIn(t)
        val timer = Regex("""\btimer\b""").containsMatchIn(t)
        if (!reminder && !alarm && !timer) return null

        val cancel = Regex("""\b(?:cancel|delete|remove|stop|off|band|hatao|hata do)\b""").containsMatchIn(t)
        val show = Regex("""\b(?:show|open|dikhao|dikha do|kholo)\b""").containsMatchIn(t)

        return when {
            reminder && cancel && t.none { it.isDigit() } ->
                PendingAction.askConfirm("Should I delete all your reminders?", "Delete all") { c ->
                    Reminders.cancelAll(c)
                    ok("Okay, all reminders are deleted.")
                }
            reminder -> setReminder(context, t)
            cancel || show -> openClock(context)
            timer -> setTimer(context, t)
            else -> setAlarm(context, t)
        }
    }

    private fun millisOf(match: MatchResult): Long {
        val n = match.groupValues[1].toLong()
        val unit = match.groupValues[2]
        return n * when {
            unit.startsWith("s") -> 1_000L
            unit.startsWith("m") -> 60_000L
            else -> 3_600_000L
        }
    }

    /** Next time matching what was said, or null if there is no clear time. */
    private fun clockTime(t: String, nearest: Boolean): Pair<Calendar, MatchResult>? {
        // prefer a number marked with baje/am/pm or ":" over any other number
        val all = CLOCK.findAll(t).toList()
        val match = all.firstOrNull { it.groupValues[4].isNotEmpty() || ":" in it.value }
            ?: all.firstOrNull() ?: return null

        var hour = match.groupValues[2].toInt()
        var minute = match.groupValues[3].toIntOrNull() ?: 0
        when (match.groupValues[1]) {
            "saade", "sade" -> minute = 30
            "sava", "sawa" -> minute = 15
            "paune" -> { minute = 45; hour = if (hour == 1) 12 else hour - 1 }
        }
        if (hour > 23 || minute > 59) return null

        val mark = match.groupValues[4].replace(" ", "")
        val night = Regex("""\b(?:raat|night)\b""").containsMatchIn(t)
        var fixed = true
        when {
            mark == "am" || MORNING.containsMatchIn(t) -> hour %= 12
            night && (hour == 12 || hour < 5) -> hour %= 12
            mark == "pm" || EVENING.containsMatchIn(t) -> hour = hour % 12 + 12
            else -> fixed = false
        }

        val now = Calendar.getInstance()
        val tomorrow = TOMORROW.containsMatchIn(t)
        val time = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (tomorrow) {
            time.add(Calendar.DAY_OF_YEAR, 1)
        } else {
            // no am/pm said: for reminders take whichever of 6:00 / 18:00 comes first
            val step = if (nearest && !fixed && hour in 1..11) 12 else 24
            while (!time.after(now)) time.add(Calendar.HOUR_OF_DAY, step)
        }
        return time to match
    }

    private fun show(time: Long): String =
        SimpleDateFormat("h:mm a, d MMM", Locale.ENGLISH).format(Date(time))

    private fun setAlarm(context: Context, t: String): CommandResult {
        val relative = DURATION.find(t)
        val time = if (relative != null) {
            Calendar.getInstance().apply { timeInMillis += millisOf(relative) }
        } else {
            clockTime(t, nearest = false)?.first
                ?: return fail("Tell me the time, for example “subah 6 baje alarm lagao”.")
        }
        if (time.timeInMillis - System.currentTimeMillis() > 86_400_000L) {
            return fail("The Clock app alarm only works for the next 24 hours. Please set a reminder instead.")
        }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, time.get(Calendar.HOUR_OF_DAY))
            .putExtra(AlarmClock.EXTRA_MINUTES, time.get(Calendar.MINUTE))
            .putExtra(AlarmClock.EXTRA_MESSAGE, "VANI alarm")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return if (startSafely(context, intent)) ok("Okay, alarm set for ${show(time.timeInMillis)}.")
        else fail("Sorry, I couldn't set the alarm.")
    }

    private fun setTimer(context: Context, t: String): CommandResult {
        val match = DURATION.find(t) ?: return fail("For how long? Say “5 minute ka timer lagao”.")
        val seconds = millisOf(match) / 1000
        if (seconds !in 1..86_400) return fail("A timer can be up to 24 hours.")
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return if (startSafely(context, intent)) ok("Okay, timer started for ${match.groupValues[1]} ${match.groupValues[2]}.")
        else fail("Sorry, I couldn't start the timer.")
    }

    private fun openClock(context: Context): CommandResult =
        if (startSafely(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))) ok("Here are your alarms. You can change them here.")
        else fail("Sorry, I couldn't open the Clock app.")

    private fun setReminder(context: Context, t: String): CommandResult {
        val relative = DURATION.find(t)
        val time: Long
        val timeText: String
        if (relative != null) {
            time = System.currentTimeMillis() + millisOf(relative)
            timeText = relative.value
        } else {
            val found = clockTime(t, nearest = true)
                ?: return fail("When should I remind you? Say “shaam 7 baje study ka reminder lagao”.")
            time = found.first.timeInMillis
            timeText = found.second.value
        }

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            startSafely(
                context,
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
            return fail("Please allow VANI's notifications, then ask me again.")
        }

        val message = messageFrom(t.replace(timeText, " "))
        Reminders.add(context, time, message)
        return ok("Okay, I'll remind you: $message, at ${show(time)}.")
    }

    /** Removes the command words and keeps what the reminder is about. */
    private fun messageFrom(text: String): String {
        var s = text
            .replace(DAY_WORDS, " ")
            .replace(Regex("""\b(?:remind me|remind|(?:a |an )?reminders?|mujhe|yaad (?:dilana|dila dena|dila do|dilao|dila))\b"""), " ")
            .replace(Regex("""\s+"""), " ").trim()
        val edge = "(?:set|add|create|lagao|laga do|laga|karo|kar do|dena|to|for|ki|ke|ka|ko|at|on|that|about|liye|the|a|an)"
        val start = Regex("^$edge(?:\\s+|$)")
        val end = Regex("(?:^|\\s+)$edge$")
        var before: String
        do {
            before = s
            s = s.replace(start, "").replace(end, "").trim()
        } while (s != before)
        return s.ifBlank { "Reminder" }.replaceFirstChar { it.uppercase() }
    }
}

/** Saved reminders, so they can be restored after a phone restart. */
object Reminders {

    private const val PREFS = "vani_reminders"
    private const val CHANNEL = "vani_reminders"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun add(context: Context, time: Long, message: String) {
        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        prefs(context).edit().putString(id.toString(), "$time|$message").apply()
        schedule(context, id, time, message)
    }

    private fun pending(context: Context, id: Int, message: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, id,
            Intent(context, ReminderReceiver::class.java).putExtra("id", id).putExtra("message", message),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun schedule(context: Context, id: Int, time: Long, message: String) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val operation = pending(context, id, message)
        // without the exact-alarm permission Android may deliver it a few minutes late
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
        }
    }

    fun restore(context: Context) {
        prefs(context).all.forEach { (key, value) ->
            val parts = (value as String).split("|", limit = 2)
            schedule(context, key.toInt(), parts[0].toLong(), parts[1])
        }
    }

    fun cancelAll(context: Context) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        prefs(context).all.keys.forEach { alarms.cancel(pending(context, it.toInt(), "")) }
        prefs(context).edit().clear().apply()
    }

    fun show(context: Context, id: Int, message: String) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Reminders").build()
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("VANI reminder")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(id, notification)
        } catch (error: SecurityException) {
            // notification permission was removed
        }
        prefs(context).edit().remove(id.toString()).apply()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val message = intent.getStringExtra("message")
        if (message != null) {
            Reminders.show(context, intent.getIntExtra("id", 0), message)
        } else {
            Reminders.restore(context) // phone restarted or app updated
        }
    }
}