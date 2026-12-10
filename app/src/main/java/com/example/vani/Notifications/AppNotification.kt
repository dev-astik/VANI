package com.example.vani.notifications

enum class NotificationType(val chipLabel: String) {
    Reminder("Reminders"),
    Alarm("Alarms"),
    Voice("Voice"),
    Alert("Alerts")
}

data class AppNotification(
    val id: Long,
    val title: String,
    val message: String,
    val timestamp: Long,
    val type: NotificationType,
    val read: Boolean = false
)