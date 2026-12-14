package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.time.Instant

/**
 * [BookingRepository] on her own rows (INU-94 migration). Row-level security and the appointments trigger let her
 * read only her appointments, request only in a free time and cancel only her own request. She reads locations only
 * through my_locations() and free times only through free_slots(), never other appointments.
 */
class SupabaseBooking(private val client: SupabaseClient) : BookingRepository {

    override suspend fun patientId(): String? = call {
        jsonRows(client.from("patients").select(Columns.list("id")) { limit(1) }.data)
            .firstOrNull()?.let { (it["id"] as? JsonPrimitive)?.contentOrNull }
    }

    override suspend fun consultTypes(): List<ConsultType> = call {
        val data = client.from("consult_types").select(Columns.list("id", "name", "duration_minutes", "price_eur")) {
            filter { eq("active", true) }
            order("name", Order.ASCENDING)
        }.data
        jsonRows(data).mapNotNull(::consultTypeOf)
    }

    override suspend fun freeSlots(typeId: String, from: Instant, to: Instant): List<FreeSlot> = call {
        val professional = professionalIdOf(client.postgrest.rpc("my_professional_id").data) ?: return@call emptyList()
        val params = buildJsonObject {
            put("p_professional_id", professional)
            put("p_consult_type_id", typeId)
            put("p_from", from.toString())
            put("p_to", to.toString())
        }
        jsonRows(client.postgrest.rpc("free_slots", params).data).mapNotNull(::freeSlotOf)
    }

    override suspend fun appointments(): List<Appointment> = call {
        val locations = jsonRows(client.postgrest.rpc("my_locations").data).mapNotNull(::locationOf).associateBy { it.id }
        val columns = Columns.raw(
            "id,starts_at,ends_at,status,location_id,message,cancelled_by,decided_at,patient_seen_at,consult_types(name)",
        )
        val data = client.from("appointments").select(columns) { order("starts_at", Order.ASCENDING) }.data
        jsonRows(data).mapNotNull { appointmentOf(it, locations) }
    }

    override suspend fun request(patientId: String, typeId: String, slot: FreeSlot) = call {
        client.from("appointments").insert(newRequestRow(patientId, typeId, slot))
        Unit
    }

    override suspend fun cancel(appointmentId: String) = call {
        // The trigger sets cancelled_by = patient.
        client.from("appointments").update(buildJsonObject { put("status", AppointmentStatus.Cancelled.db) }) {
            filter {
                eq("id", appointmentId)
                eq("status", AppointmentStatus.Requested.db)
            }
        }
        Unit
    }

    override suspend fun markSeen(appointmentIds: List<String>, at: Instant) = call {
        if (appointmentIds.isNotEmpty()) {
            client.from("appointments").update(buildJsonObject { put("patient_seen_at", at.toString()) }) {
                filter { isIn("id", appointmentIds) }
            }
        }
        Unit
    }

    override suspend fun waitlist(): List<WaitlistEntry> = call {
        val columns = Columns.raw("id,consult_type_id,until_date,status,offered_at,offered_starts_at,consult_types(name)")
        val data = client.from("waitlist").select(columns) {
            filter { isIn("status", listOf(WaitlistStatus.Waiting.db, WaitlistStatus.Offered.db)) }
            order("created_at", Order.ASCENDING)
        }.data
        jsonRows(data).mapNotNull(::waitlistEntryOf)
    }

    override suspend fun joinWaitlist(patientId: String, typeId: String, until: LocalDate) = call {
        try {
            client.from("waitlist").insert(newWaitlistRow(patientId, typeId, until))
        } catch (e: PostgrestRestException) {
            // One open row per patient and type (23505): she is already on the list, for example from another phone.
            if (e.code != "23505") throw e
        }
        Unit
    }

    override suspend fun leaveWaitlist(entryId: String) = call {
        client.from("waitlist").update(buildJsonObject { put("status", WaitlistStatus.Left.db) }) {
            filter {
                eq("id", entryId)
                isIn("status", listOf(WaitlistStatus.Waiting.db, WaitlistStatus.Offered.db))
            }
        }
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: PostgrestRestException) {
        if (isSlotTaken(e.code, e.message)) throw SlotTakenException(e) else throw HomeException(e)
    } catch (e: Exception) {
        throw HomeException(e)
    }
}

/** The uuid that my_professional_id() returns, as JSON ("…" or null). */
fun professionalIdOf(data: String): String? =
    (runCatching { Json.parseToJsonElement(data) }.getOrNull() as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

/**
 * The database refuses a time that is no longer free: the trigger's check ("this time is not free", 23514)
 * or, when two requests race, the no-overlap exclusion (23P01).
 */
fun isSlotTaken(code: String?, message: String?): Boolean =
    code == "23P01" || (code == "23514" && message?.contains("this time is not free") == true)
