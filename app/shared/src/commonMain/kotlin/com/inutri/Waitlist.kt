package com.inutri

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.time.Instant

/*
 * The waiting list (INU-97, decided in INU-93). When the first free time is far away, she asks to be told if an
 * earlier one opens, for one consult type and before a date. The server offers a time to the first in line; she
 * requests it like any other time (the professional still approves) or leaves the list. The app never offers or
 * books by itself. Notices carry day and time only, never health data.
 */

enum class WaitlistStatus(val db: String) {
    Waiting("waiting"), Offered("offered"), Booked("booked"), Left("left");

    companion object {
        fun of(value: String?): WaitlistStatus? = entries.firstOrNull { it.db == value }
    }
}

/** One of her own waiting-list rows. She wants a consult before [untilDate]. */
data class WaitlistEntry(
    val id: String,
    val consultTypeId: String,
    val untilDate: LocalDate,
    val status: WaitlistStatus,
    val consultTypeName: String? = null,
    val offeredAt: Instant? = null,
    val offeredStartsAt: Instant? = null,
)

/** The rows where she is still on the list. */
fun openEntries(all: List<WaitlistEntry>): List<WaitlistEntry> =
    all.filter { it.status == WaitlistStatus.Waiting || it.status == WaitlistStatus.Offered }

/**
 * The time offered to her and still to answer, or null. It is answered once she has a request or a consult at that
 * time, or the professional declined that request.
 */
fun offeredTime(entry: WaitlistEntry, appointments: List<Appointment>, now: Instant): Instant? {
    val start = entry.offeredStartsAt?.takeIf { entry.status == WaitlistStatus.Offered && it > now } ?: return null
    val answered = appointments.any { appointment ->
        appointment.startsAt == start && when (appointment.status) {
            AppointmentStatus.Requested, AppointmentStatus.Confirmed -> true
            AppointmentStatus.Declined -> {
                val decided = appointment.decidedAt
                val offered = entry.offeredAt
                decided != null && offered != null && decided >= offered
            }
            AppointmentStatus.Cancelled -> false
        }
    }
    return start.takeIf { !answered }
}

/** The offers to show when she opens the app, by time. */
fun openOffers(entries: List<WaitlistEntry>, appointments: List<Appointment>, now: Instant): List<WaitlistEntry> =
    entries.filter { offeredTime(it, appointments, now) != null }.sortedBy { it.offeredStartsAt }

/** How many days away the first free time must be for the app to suggest the waiting list (decided 13 December 2026). */
const val WAITLIST_FAR_DAYS = 21

/** True when there is no free time, or the first one is [WAITLIST_FAR_DAYS] or more days away. */
fun firstTimeIsFar(slots: List<FreeSlot>, today: LocalDate, zone: TimeZone): Boolean {
    val first = firstDay(slots, zone) ?: return true
    return first >= today + DatePeriod(days = WAITLIST_FAR_DAYS)
}

private fun firstDay(slots: List<FreeSlot>, zone: TimeZone): LocalDate? =
    slots.minOfOrNull { it.startsAt }?.toLocalDateTime(zone)?.date

/**
 * The dates she can choose from ("antes de …"): some weeks from today, never past the first free time, which is
 * itself the last choice. The last one is the widest.
 */
fun untilChoices(slots: List<FreeSlot>, today: LocalDate, zone: TimeZone): List<LocalDate> {
    val first = firstDay(slots, zone)
    val weeks = listOf(1, 2, 3, 4, 6, 8).map { today + DatePeriod(days = it * 7) }
    return if (first == null) weeks else weeks.filter { it < first } + first
}

/** A waitlist row with its embedded consult type name. */
fun waitlistEntryOf(row: JsonObject): WaitlistEntry? {
    fun text(from: JsonObject, key: String) = (from[key] as? JsonPrimitive)?.contentOrNull
    fun instant(key: String) = text(row, key)?.let { runCatching { Instant.parse(it) }.getOrNull() }
    return WaitlistEntry(
        id = text(row, "id") ?: return null,
        consultTypeId = text(row, "consult_type_id") ?: return null,
        untilDate = text(row, "until_date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null,
        status = WaitlistStatus.of(text(row, "status")) ?: return null,
        consultTypeName = (row["consult_types"] as? JsonObject)?.let { text(it, "name") },
        offeredAt = instant("offered_at"),
        offeredStartsAt = instant("offered_starts_at"),
    )
}

/** What she may insert (policy patient_joins_waitlist): herself, waiting. The database sets the order. */
fun newWaitlistRow(patientId: String, typeId: String, until: LocalDate): JsonObject = buildJsonObject {
    put("patient_id", patientId)
    put("consult_type_id", typeId)
    put("until_date", until.toString())
    put("status", WaitlistStatus.Waiting.db)
}

/** Patient app voice: warm and clear. Day and time only: never health data. */
object WaitlistTexts {
    const val TITLE = "Lista de espera"
    const val JOIN = "Avisa-me se abrir uma vaga mais cedo"
    const val UNTIL = "Queres a consulta antes de que dia?"
    const val JOIN_SEND = "Entrar na lista de espera"
    const val JOIN_NO = "Agora não"
    const val JOINED = "Estás na lista de espera. Avisamos-te se abrir uma vaga mais cedo."
    const val JOIN_FAILED = "Não conseguimos pôr-te na lista de espera. Verifica a internet e tenta outra vez."
    const val WAITING = "Avisamos-te aqui e por email se abrir uma vaga."
    const val DATE_PASSED = "Esta data já passou. Se quiseres, sai da lista e entra outra vez com uma nova data."
    const val OFFER_TITLE = "Abriu uma vaga mais cedo"
    const val OFFER_HOW = "Se te der jeito, pede esta hora. A tua nutricionista confirma o pedido."
    const val OFFER_GONE = "Esta vaga já não está livre."
    const val OFFER_SEE = "Ver a vaga"
    const val LEAVE = "Sair da lista de espera"
    const val LEAVE_ASK = "Sair da lista de espera? Se entrares outra vez, ficas no fim da lista."
    const val LEAVE_YES = "Sim, sair"
    const val LEFT = "Saíste da lista de espera."
    const val LEAVE_FAILED = "Não conseguimos tirar-te da lista de espera. Verifica a internet e tenta outra vez."

    /** "Antes de 22 de dezembro". */
    fun before(day: LocalDate) = "Antes de ${dayMonthLabel(day)}"

    /** The notice on Início: "Abriu uma vaga mais cedo: 18 de dezembro às 10h." */
    fun offer(start: Instant, zone: TimeZone) = "$OFFER_TITLE: ${whenLabel(start, zone)}."
}
