package com.inutri

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Made-up patient, types, places and times only. */
private class FakeBooking : BookingRepository {
    var fail = false
    var failRequest = false
    var taken = false
    val types = mutableListOf(ConsultType("t1", "Seguimento", 45, 40.0))
    val slots = mutableListOf(
        FreeSlot(Instant.parse("2026-12-14T10:00:00Z"), Instant.parse("2026-12-14T10:45:00Z"), "l1", LocationKind.InPerson, "Consultório Centro"),
        FreeSlot(Instant.parse("2026-12-14T10:45:00Z"), Instant.parse("2026-12-14T11:30:00Z"), "l1", LocationKind.InPerson, "Consultório Centro"),
    )
    val appointments = mutableListOf<Appointment>()
    val requested = mutableListOf<Pair<String, FreeSlot>>()
    val cancelled = mutableListOf<String>()
    val seen = mutableListOf<String>()
    var slotsAsked: Pair<Instant, Instant>? = null

    override suspend fun patientId(): String? = "p1"
    override suspend fun consultTypes(): List<ConsultType> {
        if (fail) throw HomeException()
        return types
    }
    override suspend fun freeSlots(typeId: String, from: Instant, to: Instant): List<FreeSlot> {
        slotsAsked = from to to
        return slots.toList()
    }
    override suspend fun appointments(): List<Appointment> {
        if (fail) throw HomeException()
        return appointments.toList()
    }
    override suspend fun request(patientId: String, typeId: String, slot: FreeSlot) {
        if (taken) {
            slots.remove(slot)
            throw SlotTakenException()
        }
        if (failRequest) throw HomeException()
        requested += patientId to slot
        slots.remove(slot)
        appointments += Appointment("new", slot.startsAt, slot.endsAt, AppointmentStatus.Requested)
    }
    override suspend fun cancel(appointmentId: String) {
        cancelled += appointmentId
    }
    override suspend fun markSeen(appointmentIds: List<String>, at: Instant) {
        seen += appointmentIds
    }
}

class BookingControllerTest {
    private val now = Instant.parse("2026-12-10T09:00:00Z")
    private fun controller(repository: BookingRepository? = FakeBooking()) = BookingController(repository) { now }

    @Test
    fun withOneTypeItsFreeTimesShowAtOnceForTheNextWeeks() = runTest {
        val fake = FakeBooking()
        val booking = controller(fake)
        booking.open()
        val state = booking.state.value
        assertEquals("t1", state.type?.id)
        assertEquals(2, state.slots.size)
        assertEquals(now to now + BookingController.SLOTS_AHEAD, fake.slotsAsked)
    }

    @Test
    fun withSeveralTypesSheChoosesFirst() = runTest {
        val fake = FakeBooking().apply { types += ConsultType("t2", "Avaliação", 60) }
        val booking = controller(fake)
        booking.open()
        assertNull(booking.state.value.type)
        assertEquals(listOf("Avaliação", "Seguimento"), booking.state.value.types.map { it.name })
        booking.chooseType(fake.types[1])
        assertEquals("t2", booking.state.value.type?.id)
    }

    @Test
    fun sheRequestsAChosenTimeAndSeesItAsRequested() = runTest {
        val fake = FakeBooking()
        val booking = controller(fake)
        booking.open()
        val slot = booking.state.value.slots.first()
        booking.choose(slot)
        booking.request()
        val state = booking.state.value
        assertEquals(listOf("p1" to slot), fake.requested)
        assertNull(state.chosen)
        assertEquals(AppointmentStatus.Requested, state.appointments.single().status)
        assertEquals(listOf(fake.slots.single()), state.slots)
        assertEquals(Notice(BookingTexts.REQUESTED, false), state.notice)
    }

    @Test
    fun aTimeTakenMeanwhileIsExplainedAndTheTimesRefresh() = runTest {
        val fake = FakeBooking().apply { taken = true }
        val booking = controller(fake)
        booking.open()
        booking.choose(booking.state.value.slots.first())
        booking.request()
        val state = booking.state.value
        assertEquals(Notice(BookingTexts.SLOT_TAKEN, true), state.notice)
        assertEquals(1, state.slots.size)
        assertNull(state.chosen)
    }

    @Test
    fun problemsAreExplained() = runTest {
        val failing = controller(FakeBooking().apply { fail = true })
        failing.open()
        assertEquals(BookingTexts.LOAD_FAILED, failing.state.value.notice?.text)

        val sending = controller(FakeBooking().apply { failRequest = true })
        sending.open()
        sending.choose(sending.state.value.slots.first())
        sending.request()
        assertEquals(BookingTexts.SEND_FAILED, sending.state.value.notice?.text)
        assertTrue(sending.state.value.chosen != null)

        val none = controller(null)
        none.open()
        assertEquals(Texts.NOT_CONFIGURED, none.state.value.notice?.text)
    }

    @Test
    fun sheCancelsHerOwnRequestAfterConfirming() = runTest {
        val fake = FakeBooking().apply {
            appointments += Appointment("a1", now + 60.minutes * 48, now + 60.minutes * 49, AppointmentStatus.Requested)
        }
        val booking = controller(fake)
        booking.open()
        booking.cancel() // nothing asked yet
        assertTrue(fake.cancelled.isEmpty())
        booking.askCancel("a1")
        booking.cancel()
        assertEquals(listOf("a1"), fake.cancelled)
        assertEquals(AppointmentStatus.Cancelled, booking.state.value.appointments.single().status)
        assertNull(booking.state.value.cancelling)
        assertEquals(BookingTexts.CANCELLED, booking.state.value.notice?.text)
    }

    @Test
    fun aConfirmedAppointmentIsNotCancelledFromTheApp() = runTest {
        val fake = FakeBooking().apply {
            appointments += Appointment("a1", now + 60.minutes * 48, now + 60.minutes * 49, AppointmentStatus.Confirmed)
        }
        val booking = controller(fake)
        booking.open()
        booking.askCancel("a1")
        booking.cancel()
        assertTrue(fake.cancelled.isEmpty())
    }

    @Test
    fun noticesAreMarkedSeenOnce() = runTest {
        val fake = FakeBooking().apply {
            appointments += Appointment("a1", now + 60.minutes * 48, now + 60.minutes * 49, AppointmentStatus.Confirmed, decidedAt = now)
            appointments += Appointment("a2", now + 60.minutes * 72, now + 60.minutes * 73, AppointmentStatus.Requested)
        }
        val booking = controller(fake)
        booking.loadAppointments()
        assertEquals(listOf("a1"), bookingNotices(booking.state.value.appointments).map { it.id })
        booking.dismissNotices()
        assertEquals(listOf("a1"), fake.seen)
        assertTrue(bookingNotices(booking.state.value.appointments).isEmpty())
        booking.dismissNotices()
        assertEquals(listOf("a1"), fake.seen)
    }

    @Test
    fun signingOutForgetsHerAppointments() = runTest {
        val fake = FakeBooking().apply {
            appointments += Appointment("a1", now + 60.minutes * 48, now + 60.minutes * 49, AppointmentStatus.Confirmed)
        }
        val booking = controller(fake)
        booking.loadAppointments()
        booking.reset()
        assertTrue(booking.state.value.appointments.isEmpty())
    }
}
