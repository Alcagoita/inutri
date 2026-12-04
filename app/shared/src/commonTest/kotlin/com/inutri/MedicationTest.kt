package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up plans and doses only. */
class MedicationTest {
    private fun day(text: String) = LocalDate.parse(text)
    private fun at(text: String) = LocalDateTime.parse(text)

    // 2026-11-23 is a Monday; weekday 3 is Thursday.
    private val plan = ActivePlan(day("2026-09-01"), day("2026-12-14"), 3, null, emptyList())

    @Test
    fun theMedicationDayIsThePlanWeekdayForGlp1PatientsOnly() {
        assertTrue(isMedicationDay(plan, true, day("2026-11-26")))
        assertFalse(isMedicationDay(plan, true, day("2026-11-25")))
        assertFalse(isMedicationDay(plan, false, day("2026-11-26")))
        assertFalse(isMedicationDay(plan.copy(medicationWeekday = null), true, day("2026-11-26")))
        assertFalse(isMedicationDay(null, true, day("2026-11-26")))
    }

    @Test
    fun remindersAt9OnTheWeekdayAfterNowAndUpToThePlanEnd() {
        val times = medicationReminderTimes(plan, true, at("2026-11-23T12:00:00"))
        assertEquals(listOf("2026-11-26", "2026-12-03", "2026-12-10").map { at("${it}T09:00:00") }, times)
        // Today, before and after 9:00.
        assertEquals(at("2026-11-26T09:00:00"), medicationReminderTimes(plan, true, at("2026-11-26T08:59:00")).first())
        assertEquals(at("2026-12-03T09:00:00"), medicationReminderTimes(plan, true, at("2026-11-26T09:00:00")).first())
    }

    @Test
    fun atMostEightAheadAndNoneWithoutGlp1OrPlan() {
        val long = plan.copy(end = day("2027-06-30"))
        assertEquals(REMINDERS_AHEAD, medicationReminderTimes(long, true, at("2026-11-23T12:00:00")).size)
        assertTrue(medicationReminderTimes(plan, false, at("2026-11-23T12:00:00")).isEmpty())
        assertTrue(medicationReminderTimes(null, true, at("2026-11-23T12:00:00")).isEmpty())
        assertTrue(medicationReminderTimes(plan, true, at("2026-12-15T08:00:00")).isEmpty())
    }

    @Test
    fun theLatestDoseOnOrBeforeToday() {
        val doses = listOf(Dose(day("2026-11-12"), 2.5), Dose(day("2026-11-19"), 5.0), Dose(day("2026-11-26"), 7.5))
        assertEquals(Dose(day("2026-11-19"), 5.0), latestDose(doses, day("2026-11-23")))
        assertNull(latestDose(doses, day("2026-11-01")))
    }

    @Test
    fun doseWithADecimalComma() {
        assertEquals("5 mg", doseLabel(5.0))
        assertEquals("2,5 mg", doseLabel(2.5))
        assertEquals("0,25 mg", doseLabel(0.25))
        assertEquals("7,5 mg", doseLabel(7.50))
    }

    @Test
    fun theNotificationCarriesNoHealthData() {
        val text = (ReminderTexts.TITLE + " " + ReminderTexts.TEXT).lowercase()
        listOf("medica", "dose", "mg", "glp", "peso").forEach { assertFalse(it in text, it) }
    }
}
