package com.inutri

import kotlinx.datetime.LocalDateTime
import platform.Foundation.NSDateComponents
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

/**
 * Medication-day reminders as local notifications (INU-19), one per day, set again every time the app opens.
 * No server, no health data in the text.
 */
class IosReminders : Reminders {
    private val defaults = NSUserDefaults.standardUserDefaults
    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    // Stored as "off" so that the default (nothing stored) is on.
    override var medicationEnabled: Boolean
        get() = !defaults.boolForKey(OFF_KEY)
        set(value) = defaults.setBool(!value, OFF_KEY)

    override suspend fun scheduleMedication(times: List<LocalDateTime>, title: String, text: String) {
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ -> }
        cancelMedication()
        val ids = times.map { at ->
            val id = "$ID_PREFIX${at.date}"
            val content = UNMutableNotificationContent().apply {
                setTitle(title)
                setBody(text)
            }
            val components = NSDateComponents().apply {
                year = at.year.toLong()
                month = at.month.ordinal.toLong() + 1
                day = at.day.toLong()
                hour = at.hour.toLong()
                minute = at.minute.toLong()
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(components, repeats = false)
            center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), withCompletionHandler = null)
            id
        }
        defaults.setObject(ids, IDS_KEY)
    }

    override fun cancelMedication() {
        @Suppress("UNCHECKED_CAST")
        val ids = (defaults.arrayForKey(IDS_KEY) as? List<String>).orEmpty()
        if (ids.isNotEmpty()) center.removePendingNotificationRequestsWithIdentifiers(ids)
        defaults.removeObjectForKey(IDS_KEY)
    }

    private companion object {
        const val OFF_KEY = "inutri_medication_reminders_off"
        const val IDS_KEY = "inutri_medication_reminder_ids"
        const val ID_PREFIX = "medication-"
    }
}
