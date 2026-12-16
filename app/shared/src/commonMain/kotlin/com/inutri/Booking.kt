package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlin.time.Instant

/*
 * "Marcar consulta" (INU-96, decided in INU-93). She sees the free times of the periods her professional opened,
 * requests one, sees the state of her appointments and cancels a request. The professional approves or declines on
 * the website. Free times come only from the database function free_slots, so the app, the website and the public
 * page show the same times. No health data here, and no push notifications: notices show when she opens the app.
 */

/** An active consult type of her professional. The price is informative only (no payments). */
data class ConsultType(val id: String, val name: String, val durationMinutes: Int, val priceEur: Double? = null)

enum class LocationKind(val db: String) {
    InPerson("in_person"), Online("online");

    companion object {
        fun of(value: String?): LocationKind? = entries.firstOrNull { it.db == value }
    }
}

/** A place of her professional: its name, and the address for an in-person one. */
data class Location(val id: String, val kind: LocationKind, val name: String, val address: String? = null)

/** One free time from free_slots: start, end and the location's kind and name only. */
data class FreeSlot(val startsAt: Instant, val endsAt: Instant, val locationId: String, val locationKind: LocationKind, val locationName: String)

enum class AppointmentStatus(val db: String) {
    Requested("requested"), Confirmed("confirmed"), Declined("declined"), Cancelled("cancelled");

    companion object {
        fun of(value: String?): AppointmentStatus? = entries.firstOrNull { it.db == value }
    }
}

/** One of her own appointments. [message] is the professional's note when she declines or cancels. */
data class Appointment(
    val id: String,
    val startsAt: Instant,
    val endsAt: Instant,
    val status: AppointmentStatus,
    val consultTypeName: String? = null,
    val locationId: String? = null,
    val location: Location? = null,
    val message: String? = null,
    val cancelledByProfessional: Boolean = false,
    val decidedAt: Instant? = null,
    val seenAt: Instant? = null,
)

/** The free times of one day, in order. */
data class SlotDay(val day: LocalDate, val slots: List<FreeSlot>)

/** Free times grouped by her local day, each day and its times in order. */
fun slotDays(slots: List<FreeSlot>, zone: TimeZone): List<SlotDay> =
    slots.sortedWith(compareBy({ it.startsAt }, { it.locationName }))
        .groupBy { it.startsAt.toLocalDateTime(zone).date }
        .map { (day, list) -> SlotDay(day, list) }

/**
 * What she sees under "As tuas marcações": requests and confirmed appointments still to come, then declined
 * and cancelled ones still to come (so she knows the state), all by time. Past ones are not shown.
 */
fun upcomingAppointments(all: List<Appointment>, now: Instant): List<Appointment> =
    all.filter { it.endsAt > now }.sortedWith(
        compareBy<Appointment>({ if (it.status == AppointmentStatus.Requested || it.status == AppointmentStatus.Confirmed) 0 else 1 }, { it.startsAt }),
    )

/**
 * The notices to show when she opens the app (until she marks them seen): a request the professional confirmed
 * or declined, or an appointment the professional cancelled. Her own cancellations and the appointments the
 * professional booked by hand are no notice.
 */
fun bookingNotices(all: List<Appointment>): List<Appointment> = all.filter { appointment ->
    appointment.seenAt == null && when (appointment.status) {
        AppointmentStatus.Confirmed, AppointmentStatus.Declined -> appointment.decidedAt != null
        AppointmentStatus.Cancelled -> appointment.cancelledByProfessional
        AppointmentStatus.Requested -> false
    }
}.sortedBy { it.startsAt }

/** Only a request still to come can be cancelled by her. */
fun canCancel(appointment: Appointment, now: Instant): Boolean =
    appointment.status == AppointmentStatus.Requested && appointment.startsAt > now

/** "10h", "10h30". */
fun hourLabel(at: Instant, zone: TimeZone): String {
    val time = at.toLocalDateTime(zone)
    return if (time.minute == 0) "${time.hour}h" else "${time.hour}h${time.minute.toString().padStart(2, '0')}"
}

/** "12 de dezembro às 10h". */
fun whenLabel(at: Instant, zone: TimeZone): String = "${dayMonthLabel(at.toLocalDateTime(zone).date)} às ${hourLabel(at, zone)}"

/** "60 min · 50 €", "45 min · 42,50 €", "30 min". */
fun consultTypeLabel(type: ConsultType): String {
    val price = type.priceEur ?: return "${type.durationMinutes} min"
    return "${type.durationMinutes} min · ${euroLabel(price)}"
}

/** "50 €", "42,50 €" (pt-PT decimal comma). */
fun euroLabel(value: Double): String {
    val cents = kotlin.math.round(value * 100).toLong()
    val whole = cents / 100
    val rest = cents % 100
    return if (rest == 0L) "$whole €" else "$whole,${rest.toString().padStart(2, '0')} €"
}

/** ", online," or ", em Consultório Centro,"; empty when the location is unknown. */
private fun wherePhrase(kind: LocationKind?, name: String?): String = when {
    kind == LocationKind.Online -> ", online,"
    name.isNullOrBlank() -> ""
    else -> ", em $name,"
}

fun slotWhere(slot: FreeSlot): String = if (slot.locationKind == LocationKind.Online) BookingTexts.ONLINE else slot.locationName

fun appointmentWhere(appointment: Appointment): String? = appointment.location?.let { if (it.kind == LocationKind.Online) BookingTexts.ONLINE else it.name }

// ---------------------------------------------------------------------------
// Rows from the server
// ---------------------------------------------------------------------------

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.num(key: String): Double? =
    (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }

private fun JsonObject.instant(key: String): Instant? = str(key)?.let { runCatching { Instant.parse(it) }.getOrNull() }

/** A consult_types row (id, name, duration_minutes, price_eur). */
fun consultTypeOf(row: JsonObject): ConsultType? {
    val id = row.str("id") ?: return null
    val name = row.str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val minutes = (row["duration_minutes"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } ?: return null
    return ConsultType(id, name, minutes, row.num("price_eur"))
}

/** A row of my_locations(). The video-room link is not read here. */
fun locationOf(row: JsonObject): Location? {
    val id = row.str("id") ?: return null
    val kind = LocationKind.of(row.str("kind")) ?: return null
    return Location(id, kind, row.str("name").orEmpty(), row.str("address"))
}

/** A row of free_slots(). */
fun freeSlotOf(row: JsonObject): FreeSlot? {
    val start = row.instant("starts_at") ?: return null
    val end = row.instant("ends_at") ?: return null
    val location = row.str("location_id") ?: return null
    val kind = LocationKind.of(row.str("location_kind")) ?: return null
    return FreeSlot(start, end, location, kind, row.str("location_name").orEmpty())
}

/** An appointments row with its embedded consult type name; the location is joined from my_locations(). */
fun appointmentOf(row: JsonObject, locations: Map<String, Location> = emptyMap()): Appointment? {
    val id = row.str("id") ?: return null
    val start = row.instant("starts_at") ?: return null
    val end = row.instant("ends_at") ?: return null
    val status = AppointmentStatus.of(row.str("status")) ?: return null
    val locationId = row.str("location_id")
    return Appointment(
        id = id,
        startsAt = start,
        endsAt = end,
        status = status,
        consultTypeName = (row["consult_types"] as? JsonObject)?.str("name"),
        locationId = locationId,
        location = locationId?.let(locations::get),
        message = row.str("message")?.trim()?.takeIf { it.isNotEmpty() },
        cancelledByProfessional = row.str("cancelled_by") == "professional",
        decidedAt = row.instant("decided_at"),
        seenAt = row.instant("patient_seen_at"),
    )
}

/** What she may insert (policy patient_requests_appointment): a request from the app, for herself. */
fun newRequestRow(patientId: String, typeId: String, slot: FreeSlot): JsonObject = buildJsonObject {
    put("patient_id", patientId)
    put("consult_type_id", typeId)
    put("location_id", slot.locationId)
    put("starts_at", slot.startsAt.toString())
    put("ends_at", slot.endsAt.toString())
    put("origin", "app")
    put("status", "requested")
}

/** Patient app voice: warm and clear. Day, time and place only: never health data. */
object BookingTexts {
    const val TITLE = "Marcar consulta"
    const val HOME_SUBTITLE = "Pede uma hora à tua nutricionista"
    const val MINE = "As tuas marcações"
    const val CHOOSE_TYPE = "Que consulta queres marcar?"
    const val CHOOSE_TIME = "Escolhe uma hora"
    const val NO_TYPES = "A tua nutricionista ainda não tem consultas para marcar pela app."
    const val NO_SLOTS = "Não há horas livres nas próximas semanas. Fala com a tua nutricionista na próxima consulta."
    const val INTRO = "Escolhe a hora que te dá jeito. A tua nutricionista confirma o pedido e avisamos-te aqui e por email."
    const val REQUEST = "Pedir esta hora"
    const val REQUESTED = "Pedido enviado. Avisamos-te quando a tua nutricionista responder."
    const val SLOT_TAKEN = "Esta hora acabou de ficar ocupada. Escolhe outra, por favor."
    const val LOAD_FAILED = "Não conseguimos carregar as horas livres. Verifica a internet e tenta outra vez."
    const val SEND_FAILED = "Não conseguimos enviar o pedido. Verifica a internet e tenta outra vez."
    const val CANCEL = "Cancelar pedido"
    const val CANCEL_ASK = "Cancelar este pedido?"
    const val CANCEL_YES = "Sim, cancelar"
    const val CANCEL_NO = "Não"
    const val CANCELLED = "Pedido cancelado."
    const val CANCEL_FAILED = "Não conseguimos cancelar o pedido. Verifica a internet e tenta outra vez."
    const val SEEN = "Entendido"
    const val MESSAGE = "Mensagem da tua nutricionista"
    const val ONLINE = "Online"
    const val BACK = "← Início"

    fun statusLabel(status: AppointmentStatus): String = when (status) {
        AppointmentStatus.Requested -> "Pedido"
        AppointmentStatus.Confirmed -> "Confirmada"
        AppointmentStatus.Declined -> "Não confirmada"
        AppointmentStatus.Cancelled -> "Desmarcada"
    }

    /** "A tua próxima consulta: 12 de dezembro às 10h". */
    fun next(appointment: Appointment, zone: TimeZone) = "A tua próxima consulta: ${whenLabel(appointment.startsAt, zone)}"

    /** "Pediste 12 de dezembro às 10h. À espera de resposta." */
    fun pending(appointment: Appointment, zone: TimeZone) = "Pediste ${whenLabel(appointment.startsAt, zone)}. À espera de resposta."

    /** The notice in the app: day, time and place, never the professional's message or health data. */
    fun notice(appointment: Appointment, zone: TimeZone): String {
        val at = whenLabel(appointment.startsAt, zone)
        val where = wherePhrase(appointment.location?.kind, appointment.location?.name)
        return when (appointment.status) {
            AppointmentStatus.Confirmed -> "A tua consulta de $at$where foi confirmada."
            AppointmentStatus.Declined -> "O teu pedido para $at$where não pôde ser aceite. Podes pedir outra hora."
            AppointmentStatus.Cancelled -> "A tua consulta de $at$where foi desmarcada pela tua nutricionista. Podes pedir outra hora."
            AppointmentStatus.Requested -> "Pediste $at$where."
        }
    }
}
