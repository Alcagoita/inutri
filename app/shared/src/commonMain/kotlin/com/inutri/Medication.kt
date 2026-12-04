package com.inutri

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

// ---------------------------------------------------------------------------
// Medication-day reminder (INU-19). GLP-1 patients only; the day comes from the plan
// (plans.medication_weekday, set by the professional). The app never advises on the dose.
// ---------------------------------------------------------------------------

/** The hour of the reminder on the medication day, on the phone's clock. */
val REMINDER_TIME = LocalTime(9, 0)

/** How many reminders are set ahead; they are set again every time the app opens. */
const val REMINDERS_AHEAD = 8

/** A dose recorded by the professional (doses table). */
data class Dose(val takenOn: LocalDate, val mg: Double)

/** True on the plan's medication weekday, for a GLP-1 patient. */
fun isMedicationDay(plan: ActivePlan?, onGlp1: Boolean, day: LocalDate): Boolean {
    val weekday = plan?.medicationWeekday ?: return false
    return onGlp1 && weekdayIndex(day) == weekday
}

/**
 * The next reminder times: the medication weekday at [REMINDER_TIME], after [now], up to the plan's end date.
 * Empty when she is not on GLP-1, has no active plan, or the plan has no medication day.
 */
fun medicationReminderTimes(plan: ActivePlan?, onGlp1: Boolean, now: LocalDateTime, max: Int = REMINDERS_AHEAD): List<LocalDateTime> {
    if (!onGlp1 || plan == null) return emptyList()
    val weekday = plan.medicationWeekday ?: return emptyList()
    val times = mutableListOf<LocalDateTime>()
    var day = now.date
    while (day <= plan.end && times.size < max) {
        if (weekdayIndex(day) == weekday) {
            val at = LocalDateTime(day, REMINDER_TIME)
            if (at > now) times += at
        }
        day = day.plus(DatePeriod(days = 1))
    }
    return times
}

/** The latest dose recorded on or before [today]. */
fun latestDose(doses: List<Dose>, today: LocalDate): Dose? = doses.filter { it.takenOn <= today }.maxByOrNull { it.takenOn }

/** "5 mg", "2,5 mg", "0,25 mg" (pt-PT decimal comma, no trailing zeros). */
fun doseLabel(mg: Double): String {
    val hundredths = kotlin.math.round(mg * 100).toLong()
    val whole = hundredths / 100
    val rest = (hundredths % 100).toString().padStart(2, '0').trimEnd('0')
    return if (rest.isEmpty()) "$whole mg" else "$whole,$rest mg"
}

/**
 * Local notifications on the phone (no server). The text never carries health data:
 * no medication, no dose (CLAUDE.md, "Notification and email texts never carry health data").
 */
interface Reminders {
    /** Her choice in the app, kept on the phone. On by default. */
    var medicationEnabled: Boolean

    /** Replaces the medication reminders with these local times. May ask the phone's permission. */
    suspend fun scheduleMedication(times: List<LocalDateTime>, title: String, text: String)

    fun cancelMedication()
}

object ReminderTexts {
    val TITLE get() = AppConfig.APP_NAME
    const val TEXT = "Tens um lembrete na app."
    const val CARD_TITLE = "Hoje é o dia da tua medicação"
    fun cardDose(dose: Dose) = "Dose registada pela tua nutricionista: ${doseLabel(dose.mg)}"
    const val CARD_NO_DOSE = "A tua nutricionista ainda não registou uma dose."
    const val SWITCH_LABEL = "Lembrete no dia da medicação"
    const val ON = "Ligado"
    const val OFF = "Desligado"
}
