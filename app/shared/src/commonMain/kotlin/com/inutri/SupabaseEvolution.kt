package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/** [EvolutionRepository] on her own rows; row-level security lets her add only pending measurements recorded by her. */
class SupabaseEvolution(private val client: SupabaseClient) : EvolutionRepository {

    override suspend fun evolution(): EvolutionData? = call {
        val patient = jsonRows(
            client.from("patients").select(Columns.list("id", "fat_mass_display", "muscle_mass_display")) { limit(1) }.data,
        ).firstOrNull() ?: return@call null
        val id = patient.text("id") ?: return@call null
        val measurements = client.from("measurements").select(Columns.list("measured_on", "kind", "value", "unit", "recorded_by", "status")) {
            filter { eq("patient_id", id) }
            order("measured_on", Order.ASCENDING)
            order("created_at", Order.ASCENDING)
        }.data
        val doses = client.from("doses").select(Columns.list("taken_on", "dose_mg")) {
            filter { eq("patient_id", id) }
            order("taken_on", Order.ASCENDING)
        }.data
        EvolutionData(
            patientId = id,
            display = MassDisplay(unitOf(patient.text("fat_mass_display")), unitOf(patient.text("muscle_mass_display"))),
            measurements = jsonRows(measurements).mapNotNull(::measurementOf),
            doses = jsonRows(doses).mapNotNull(::doseOf),
        )
    }

    override suspend fun record(patientId: String, entries: List<Measurement>) = call {
        if (entries.isNotEmpty()) client.from("measurements").insert(entries.map { newMeasurementRow(patientId, it) })
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw HomeException(e)
    }
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun unitOf(db: String?): MeasureUnit = MeasureUnit.entries.firstOrNull { it.db == db } ?: MeasureUnit.Kg

/** A measurements row; null when a field is missing or unknown. */
fun measurementOf(row: JsonObject): Measurement? {
    val day = row.text("measured_on")?.let(LocalDate::parse) ?: return null
    val kind = MeasureKind.entries.firstOrNull { it.db == row.text("kind") } ?: return null
    val unit = MeasureUnit.entries.firstOrNull { it.db == row.text("unit") } ?: return null
    val value = (row["value"] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() } ?: return null
    return Measurement(day, kind, value, unit, byPatient = row.text("recorded_by") == "patient", pending = row.text("status") == "pending")
}

/** What she may insert: pending, recorded by her (policy patient_adds_pending_measurements). */
fun newMeasurementRow(patientId: String, m: Measurement): JsonObject = buildJsonObject {
    put("patient_id", patientId)
    put("measured_on", m.day.toString())
    put("kind", m.kind.db)
    put("value", m.value)
    put("unit", m.unit.db)
    put("recorded_by", "patient")
    put("status", "pending")
}
