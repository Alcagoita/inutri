package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import kotlin.time.Clock

/** [FeedbackRepository] on the patient's own rows; row-level security keeps her to her own data. */
class SupabaseFeedback(private val client: SupabaseClient) : FeedbackRepository {

    override suspend fun profile(): PatientProfile? = call {
        val rows = rowsOf(client.from("patients").select(Columns.list("id", "on_glp1", "first_consult_date")) { limit(1) }.data)
        rows.firstOrNull()?.let(::profileOf)
    }

    override suspend fun sent(patientId: String): List<SentFeedback> = call {
        val data = client.from("feedback").select(Columns.list("week_start", "week_end", "on_glp1", "answers", "submitted_at", "reply")) {
            filter { eq("patient_id", patientId) }
            order("week_start", Order.DESCENDING)
            limit(8)
        }.data
        rowsOf(data).mapNotNull(::sentFeedbackOf)
    }

    override suspend fun measurements(patientId: String, week: FeedbackWeek): Map<String, Double> = call {
        val data = client.from("measurements").select(Columns.list("kind", "value", "measured_on")) {
            filter {
                eq("patient_id", patientId)
                isIn("kind", listOf("weight", "waist"))
                gte("measured_on", week.start.toString())
                lte("measured_on", week.end.toString())
            }
            order("measured_on", Order.DESCENDING)
        }.data
        latestMeasurements(rowsOf(data))
    }

    override suspend fun send(patientId: String, week: FeedbackWeek, onGlp1: Boolean, answers: Map<String, Answer>) = call {
        val row = buildJsonObject {
            put("patient_id", patientId)
            put("week_start", week.start.toString())
            put("week_end", week.end.toString())
            put("on_glp1", onGlp1)
            put("answers", answersToJson(answers))
            put("submitted_at", Clock.System.now().toString())
        }
        client.from("feedback").insert(row)
        Unit
    }

    override suspend fun addMeasurements(patientId: String, day: LocalDate, values: Map<String, Double>) = call {
        val rows = measurementRows(patientId, day, values)
        if (rows.isNotEmpty()) client.from("measurements").insert(rows)
        Unit
    }

    override suspend fun states(inputs: Map<String, String>): Map<String, FeedbackState?> = call {
        inputs.mapValues { (question, value) ->
            val params = buildJsonObject {
                put("p_question", question)
                put("p_value", value)
            }
            feedbackStateOf(client.postgrest.rpc("feedback_state", params).data)
        }
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: FeedbackException) {
        throw e
    } catch (e: PostgrestRestException) {
        // 23505: one feedback per week, already there.
        throw FeedbackException(if (e.code == "23505") FeedbackFailure.AlreadySent else FeedbackFailure.Network, e)
    } catch (e: Exception) {
        throw FeedbackException(FeedbackFailure.Network, e)
    }
}

private fun rowsOf(data: String): List<JsonObject> = Json.parseToJsonElement(data).jsonArray.filterIsInstance<JsonObject>()

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

fun profileOf(row: JsonObject): PatientProfile? {
    val id = row.text("id") ?: return null
    val onGlp1 = (row["on_glp1"] as? JsonPrimitive)?.booleanOrNull ?: return null
    val firstConsult = row.text("first_consult_date")?.let(LocalDate::parse)
    return PatientProfile(id, onGlp1, firstConsult)
}

/** A sent feedback row; drafts (no submitted_at) are left out. */
fun sentFeedbackOf(row: JsonObject): SentFeedback? {
    if (row.text("submitted_at") == null) return null
    val start = row.text("week_start")?.let(LocalDate::parse) ?: return null
    val end = row.text("week_end")?.let(LocalDate::parse) ?: return null
    val onGlp1 = (row["on_glp1"] as? JsonPrimitive)?.booleanOrNull ?: return null
    val answers = row["answers"] as? JsonObject ?: JsonObject(emptyMap())
    return SentFeedback(FeedbackWeek(start, end), onGlp1, answersFromJson(answers, questionsFor(onGlp1)), row.text("reply"))
}

/** Rows newest first → the newest weight and waist, under the feedback keys. */
fun latestMeasurements(rows: List<JsonObject>): Map<String, Double> {
    val keys = mapOf("weight" to FeedbackKeys.WEIGHT, "waist" to FeedbackKeys.WAIST)
    val result = mutableMapOf<String, Double>()
    for (row in rows) {
        val key = keys[row.text("kind")] ?: continue
        val value = (row["value"] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() } ?: continue
        if (key !in result) result[key] = value
    }
    return result
}

/** Her pending measurements from the feedback: weight in kg, waist in cm, recorded by her (INU-54). */
fun measurementRows(patientId: String, day: LocalDate, values: Map<String, Double>): List<JsonObject> {
    val kinds = mapOf(FeedbackKeys.WEIGHT to ("weight" to "kg"), FeedbackKeys.WAIST to ("waist" to "cm"))
    return values.mapNotNull { (key, value) ->
        val (kind, unit) = kinds[key] ?: return@mapNotNull null
        buildJsonObject {
            put("patient_id", patientId)
            put("measured_on", day.toString())
            put("kind", kind)
            put("value", value)
            put("unit", unit)
            put("recorded_by", "patient")
            put("status", "pending")
        }
    }
}
