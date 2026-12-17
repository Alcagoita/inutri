package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Made-up types, places and times only. */
class BookingTest {
    private val lisbon = TimeZone.of("Europe/Lisbon")
    private val now = Instant.parse("2026-12-10T09:00:00Z")
    private val office = Location("l1", LocationKind.InPerson, "Consultório Centro", "Rua Inventada 1, Lisboa")
    private val video = Location("l2", LocationKind.Online, "Videochamada")

    private fun row(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject
    private fun at(iso: String) = Instant.parse(iso)
    private fun slot(start: String, location: String = "l1", kind: LocationKind = LocationKind.InPerson, name: String = "Consultório Centro") =
        FreeSlot(at(start), at(start) + kotlin.time.Duration.parse("45m"), location, kind, name)
    private fun appointment(
        id: String,
        start: String,
        status: AppointmentStatus,
        decided: Boolean = false,
        byProfessional: Boolean = false,
        seen: Boolean = false,
        location: Location? = office,
    ) = Appointment(
        id = id, startsAt = at(start), endsAt = at(start) + kotlin.time.Duration.parse("1h"), status = status,
        location = location, cancelledByProfessional = byProfessional,
        decidedAt = if (decided) now else null, seenAt = if (seen) now else null,
    )

    @Test
    fun hoursAndDaysReadNaturally() {
        assertEquals("10h", hourLabel(at("2026-12-12T10:00:00Z"), lisbon))
        assertEquals("14h30", hourLabel(at("2026-12-12T14:30:00Z"), lisbon))
        // Summer time in Lisbon: UTC+1.
        assertEquals("10h05", hourLabel(at("2027-06-01T09:05:00Z"), lisbon))
        assertEquals("12 de dezembro às 10h", whenLabel(at("2026-12-12T10:00:00Z"), lisbon))
    }

    @Test
    fun pricesAreInformativeAndInEuros() {
        assertEquals("60 min · 50 €", consultTypeLabel(ConsultType("t1", "Primeira consulta", 60, 50.0)))
        assertEquals("45 min · 42,50 €", consultTypeLabel(ConsultType("t2", "Seguimento", 45, 42.5)))
        assertEquals("30 min", consultTypeLabel(ConsultType("t3", "Revisão", 30)))
        assertEquals("0,05 €", euroLabel(0.05))
    }

    @Test
    fun freeTimesAreGroupedByHerDayInOrder() {
        val days = slotDays(
            listOf(slot("2026-12-15T10:00:00Z"), slot("2026-12-14T15:00:00Z"), slot("2026-12-14T09:00:00Z")),
            lisbon,
        )
        assertEquals(listOf(LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-15")), days.map { it.day })
        assertEquals(listOf(at("2026-12-14T09:00:00Z"), at("2026-12-14T15:00:00Z")), days[0].slots.map { it.startsAt })
    }

    @Test
    fun aLateTimeBelongsToHerLocalDay() {
        // 23h30 UTC on 14 June is 00h30 on 15 June in Lisbon (summer time).
        val days = slotDays(listOf(slot("2027-06-14T23:30:00Z")), lisbon)
        assertEquals(LocalDate.parse("2027-06-15"), days.single().day)
    }

    @Test
    fun upcomingShowsActiveFirstAndHidesThePast() {
        val list = upcomingAppointments(
            listOf(
                appointment("past", "2026-12-01T10:00:00Z", AppointmentStatus.Confirmed),
                appointment("declined", "2026-12-11T10:00:00Z", AppointmentStatus.Declined, decided = true),
                appointment("later", "2026-12-20T10:00:00Z", AppointmentStatus.Requested),
                appointment("soon", "2026-12-12T10:00:00Z", AppointmentStatus.Confirmed, decided = true),
            ),
            now,
        )
        assertEquals(listOf("soon", "later", "declined"), list.map { it.id })
    }

    @Test
    fun noticesAreOnlyDecisionsAndCancellationsByTheProfessionalNotYetSeen() {
        val notices = bookingNotices(
            listOf(
                appointment("confirmed", "2026-12-12T10:00:00Z", AppointmentStatus.Confirmed, decided = true),
                appointment("declined", "2026-12-13T10:00:00Z", AppointmentStatus.Declined, decided = true),
                appointment("cancelledByHer", "2026-12-14T10:00:00Z", AppointmentStatus.Cancelled),
                appointment("cancelledByProfessional", "2026-12-15T10:00:00Z", AppointmentStatus.Cancelled, byProfessional = true),
                appointment("bookedByHand", "2026-12-16T10:00:00Z", AppointmentStatus.Confirmed),
                appointment("waiting", "2026-12-17T10:00:00Z", AppointmentStatus.Requested),
                appointment("seen", "2026-12-18T10:00:00Z", AppointmentStatus.Confirmed, decided = true, seen = true),
            ),
        )
        assertEquals(listOf("confirmed", "declined", "cancelledByProfessional"), notices.map { it.id })
    }

    @Test
    fun noticeTextsCarryDayTimeAndPlaceOnly() {
        val confirmed = appointment("a", "2026-12-12T10:00:00Z", AppointmentStatus.Confirmed, decided = true)
            .copy(message = "Texto inventado", consultTypeName = "Seguimento")
        assertEquals("A tua consulta de 12 de dezembro às 10h, em Consultório Centro, foi confirmada.", BookingTexts.notice(confirmed, lisbon))
        val online = appointment("b", "2026-12-12T10:00:00Z", AppointmentStatus.Declined, decided = true, location = video)
        assertEquals("O teu pedido para 12 de dezembro às 10h, online, não pôde ser aceite. Podes pedir outra hora.", BookingTexts.notice(online, lisbon))
        val cancelled = appointment("c", "2026-12-12T10:00:00Z", AppointmentStatus.Cancelled, byProfessional = true, location = null)
        assertEquals(
            "A tua consulta de 12 de dezembro às 10h foi desmarcada pela tua nutricionista. Podes pedir outra hora.",
            BookingTexts.notice(cancelled, lisbon),
        )
        // The professional's message never goes into a notice.
        assertFalse(BookingTexts.notice(confirmed, lisbon).contains("Texto inventado"))
    }

    @Test
    fun statusLabelsAndMessageTitleFollowTheBrandReview() {
        assertEquals(
            listOf("Pedido", "Confirmada", "Não confirmada", "Desmarcada"),
            listOf(AppointmentStatus.Requested, AppointmentStatus.Confirmed, AppointmentStatus.Declined, AppointmentStatus.Cancelled)
                .map { BookingTexts.statusLabel(it) },
        )
        assertEquals("Mensagem da tua nutricionista", BookingTexts.MESSAGE)
        // The note on the plan keeps its own title.
        assertEquals("Nota da tua nutricionista", HomeTexts.NOTE_TITLE)
    }

    @Test
    fun noTextUsesForbiddenWords() {
        val texts = listOf(
            BookingTexts.TITLE, BookingTexts.HOME_SUBTITLE, BookingTexts.INTRO, BookingTexts.NO_SLOTS, BookingTexts.NO_TYPES,
            BookingTexts.REQUESTED, BookingTexts.SLOT_TAKEN, BookingTexts.CANCELLED,
        )
        for (text in texts) for (word in listOf("milagre", "rápido", "dose recomendada")) assertFalse(text.lowercase().contains(word), text)
    }

    @Test
    fun onlyARequestStillToComeCanBeCancelled() {
        assertTrue(canCancel(appointment("a", "2026-12-12T10:00:00Z", AppointmentStatus.Requested), now))
        assertFalse(canCancel(appointment("b", "2026-12-12T10:00:00Z", AppointmentStatus.Confirmed), now))
        assertFalse(canCancel(appointment("c", "2026-12-01T10:00:00Z", AppointmentStatus.Requested), now))
    }

    @Test
    fun homeSubtitleShowsTheNextConsultThenAPendingRequest() {
        val requested = appointment("r", "2026-12-14T10:00:00Z", AppointmentStatus.Requested)
        val confirmed = appointment("c", "2026-12-20T15:00:00Z", AppointmentStatus.Confirmed)
        assertEquals("A tua próxima consulta: 20 de dezembro às 15h", bookingHomeSubtitle(listOf(requested, confirmed), now, lisbon))
        assertEquals("Pediste 14 de dezembro às 10h. À espera de resposta.", bookingHomeSubtitle(listOf(requested), now, lisbon))
        assertEquals(BookingTexts.HOME_SUBTITLE, bookingHomeSubtitle(emptyList(), now, lisbon))
    }

    @Test
    fun rowsFromTheServerAreRead() {
        assertEquals(
            ConsultType("t1", "Seguimento", 45, 40.0),
            consultTypeOf(row("""{"id":"t1","name":" Seguimento ","duration_minutes":45,"price_eur":"40.00"}""")),
        )
        assertNull(consultTypeOf(row("""{"id":"t1","name":"Seguimento","duration_minutes":0}""")))
        assertEquals(
            slot("2026-12-14T10:00:00Z", "l2", LocationKind.Online, "Videochamada"),
            freeSlotOf(row("""{"starts_at":"2026-12-14T10:00:00+00:00","ends_at":"2026-12-14T10:45:00+00:00","location_id":"l2","location_kind":"online","location_name":"Videochamada"}""")),
        )
        assertNull(freeSlotOf(row("""{"starts_at":"2026-12-14T10:00:00+00:00","ends_at":"2026-12-14T10:45:00+00:00","location_id":"l2","location_kind":"elsewhere"}""")))
        val read = appointmentOf(
            row(
                """{"id":"a1","starts_at":"2026-12-14T10:00:00+00:00","ends_at":"2026-12-14T11:00:00+00:00","status":"cancelled",
                   "location_id":"l1","message":"  ","cancelled_by":"professional","decided_at":null,"patient_seen_at":null,
                   "consult_types":{"name":"Seguimento"}}""",
            ),
            mapOf("l1" to office),
        )
        assertNotNull(read)
        assertEquals(AppointmentStatus.Cancelled, read.status)
        assertEquals("Seguimento", read.consultTypeName)
        assertEquals(office, read.location)
        assertNull(read.message)
        assertTrue(read.cancelledByProfessional)
        assertEquals(office, locationOf(row("""{"id":"l1","kind":"in_person","name":"Consultório Centro","address":"Rua Inventada 1, Lisboa","meeting_url":null}""")))
    }

    @Test
    fun aRequestRowIsFromTheAppAndRequested() {
        val request = newRequestRow("p1", "t1", slot("2026-12-14T10:00:00Z"))
        assertEquals(
            row(
                """{"patient_id":"p1","consult_type_id":"t1","location_id":"l1","starts_at":"2026-12-14T10:00:00Z",
                   "ends_at":"2026-12-14T10:45:00Z","origin":"app","status":"requested"}""",
            ),
            request,
        )
    }

    @Test
    fun serverAnswersAreUnderstood() {
        assertEquals("b3c5d0de-0000-4000-8000-000000000001", professionalIdOf("\"b3c5d0de-0000-4000-8000-000000000001\""))
        assertNull(professionalIdOf("null"))
        assertTrue(isSlotTaken("23P01", "conflicting key value violates exclusion constraint"))
        assertTrue(isSlotTaken("23514", "this time is not free"))
        assertFalse(isSlotTaken("23514", "the patient belongs to another professional"))
        assertFalse(isSlotTaken("42501", "not allowed"))
    }
}
