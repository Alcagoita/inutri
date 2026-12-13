package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Made-up types, places and times only. */
class WaitlistTest {
    private val lisbon = TimeZone.of("Europe/Lisbon")
    private val now = Instant.parse("2026-12-10T09:00:00Z")
    private val today = LocalDate.parse("2026-12-10")
    private val start = Instant.parse("2026-12-14T10:00:00Z")

    private fun row(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject
    private fun day(iso: String) = LocalDate.parse(iso)
    private fun slot(iso: String) = Instant.parse(iso).let { FreeSlot(it, it + 1.hours, "l1", LocationKind.InPerson, "Consultório Centro") }
    private fun entry(status: WaitlistStatus, at: Instant? = null, id: String = "w1") =
        WaitlistEntry(id, "t1", day("2026-12-30"), status, "Seguimento", at?.let { now }, at)
    private fun appointment(status: AppointmentStatus, at: Instant = start, decidedAt: Instant? = null) =
        Appointment("a1", at, at + 1.hours, status, decidedAt = decidedAt)

    @Test
    fun theListIsSuggestedOnlyWhenTheFirstTimeIsFar() {
        assertTrue(firstTimeIsFar(emptyList(), today, lisbon))
        assertFalse(firstTimeIsFar(listOf(slot("2026-12-30T10:00:00Z")), today, lisbon))
        assertTrue(firstTimeIsFar(listOf(slot("2026-12-31T10:00:00Z")), today, lisbon))
        // The earliest time counts, whatever the order.
        assertFalse(firstTimeIsFar(listOf(slot("2027-01-20T10:00:00Z"), slot("2026-12-12T10:00:00Z")), today, lisbon))
    }

    @Test
    fun theDatesToChooseNeverPassTheFirstFreeTime() {
        assertEquals(
            listOf("2026-12-17", "2026-12-24", "2026-12-29").map(::day),
            untilChoices(listOf(slot("2026-12-29T10:00:00Z")), today, lisbon),
        )
        assertEquals(listOf("2026-12-17", "2026-12-24").map(::day), untilChoices(listOf(slot("2026-12-24T10:00:00Z")), today, lisbon))
        assertEquals(day("2027-02-04"), untilChoices(emptyList(), today, lisbon).last())
    }

    @Test
    fun anOfferIsOpenUntilItPassesOrSheAnswers() {
        val offer = entry(WaitlistStatus.Offered, start)
        assertEquals(start, offeredTime(offer, emptyList(), now))
        assertNull(offeredTime(entry(WaitlistStatus.Waiting), emptyList(), now))
        assertNull(offeredTime(entry(WaitlistStatus.Left, start), emptyList(), now))
        assertNull(offeredTime(offer, emptyList(), start))
        assertNull(offeredTime(offer, listOf(appointment(AppointmentStatus.Requested)), now))
        assertNull(offeredTime(offer, listOf(appointment(AppointmentStatus.Confirmed)), now))
        assertNull(offeredTime(offer, listOf(appointment(AppointmentStatus.Declined, decidedAt = now + 1.hours)), now))
        // Another time, a cancelled request, or a refusal from before the offer do not answer it.
        assertEquals(start, offeredTime(offer, listOf(appointment(AppointmentStatus.Requested, start + 1.hours)), now))
        assertEquals(start, offeredTime(offer, listOf(appointment(AppointmentStatus.Cancelled)), now))
        assertEquals(start, offeredTime(offer, listOf(appointment(AppointmentStatus.Declined, decidedAt = now - 1.hours)), now))
    }

    @Test
    fun offersShowByTimeAndClosedRowsAreNotOnTheList() {
        val later = entry(WaitlistStatus.Offered, start + 2.hours, "later")
        val sooner = entry(WaitlistStatus.Offered, start, "sooner")
        val waiting = entry(WaitlistStatus.Waiting, id = "waiting")
        val all = listOf(later, sooner, waiting, entry(WaitlistStatus.Left, id = "left"), entry(WaitlistStatus.Booked, id = "booked"))
        assertEquals(listOf("sooner", "later"), openOffers(all, emptyList(), now).map { it.id })
        assertEquals(listOf("later", "sooner", "waiting"), openEntries(all).map { it.id })
    }

    @Test
    fun rowsFromTheServerAreRead() {
        assertEquals(
            WaitlistEntry("w1", "t1", day("2026-12-30"), WaitlistStatus.Offered, "Seguimento", now, start),
            waitlistEntryOf(
                row(
                    """{"id":"w1","consult_type_id":"t1","until_date":"2026-12-30","status":"offered",
                       "offered_at":"2026-12-10T09:00:00+00:00","offered_starts_at":"2026-12-14T10:00:00+00:00",
                       "consult_types":{"name":"Seguimento"}}""",
                ),
            ),
        )
        // An inactive type comes without its name.
        assertEquals(
            WaitlistEntry("w1", "t1", day("2026-12-30"), WaitlistStatus.Waiting),
            waitlistEntryOf(
                row("""{"id":"w1","consult_type_id":"t1","until_date":"2026-12-30","status":"waiting","offered_at":null,"offered_starts_at":null,"consult_types":null}"""),
            ),
        )
        assertNull(waitlistEntryOf(row("""{"id":"w1","consult_type_id":"t1","until_date":"soon","status":"waiting"}""")))
        assertNull(waitlistEntryOf(row("""{"id":"w1","consult_type_id":"t1","until_date":"2026-12-30","status":"other"}""")))
    }

    @Test
    fun sheOnlyJoinsAsWaiting() {
        assertEquals(
            row("""{"patient_id":"p1","consult_type_id":"t1","until_date":"2026-12-30","status":"waiting"}"""),
            newWaitlistRow("p1", "t1", day("2026-12-30")),
        )
    }

    @Test
    fun textsCarryDayAndTimeOnlyAndNoForbiddenWords() {
        assertEquals("Abriu uma vaga mais cedo: 14 de dezembro às 10h.", WaitlistTexts.offer(start, lisbon))
        assertEquals("Antes de 30 de dezembro", WaitlistTexts.before(day("2026-12-30")))
        val texts = listOf(
            WaitlistTexts.JOIN, WaitlistTexts.JOINED, WaitlistTexts.WAITING, WaitlistTexts.DATE_PASSED, WaitlistTexts.OFFER_HOW,
            WaitlistTexts.OFFER_GONE, WaitlistTexts.LEAVE_ASK, WaitlistTexts.LEFT,
        )
        for (text in texts) for (word in listOf("milagre", "rápido", "dose recomendada")) assertFalse(text.lowercase().contains(word), text)
    }
}
