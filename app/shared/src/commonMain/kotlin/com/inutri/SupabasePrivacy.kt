package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.time.Instant

/**
 * [PrivacyRepository] on her own rows. Row-level security lets her add only `app` consents recorded by herself and
 * data requests for her own row; she never reads `document_path` (not granted) nor anyone else's rows.
 */
class SupabasePrivacy(private val client: SupabaseClient) : PrivacyRepository {

    override suspend fun hasAppConsent(version: String): Boolean = call {
        val data = client.from("consents").select(Columns.list("id")) {
            filter {
                eq("method", "app")
                eq("text_version", version)
            }
            limit(1)
        }.data
        jsonRows(data).isNotEmpty()
    }

    override suspend fun giveAppConsent(version: String) = call {
        // accepted_at is set by the server for app consents (consents_set_accepted_at).
        client.from("consents").insert(
            buildJsonObject {
                put("patient_id", myPatientId())
                put("text_version", version)
                put("method", "app")
                put("recorded_by", "patient")
            },
        )
        Unit
    }

    override suspend fun dataRequests(): List<DataRequest> = call {
        val data = client.from("data_requests").select(Columns.list("kind", "created_at", "handled_at")) {
            order("created_at", Order.DESCENDING)
        }.data
        jsonRows(data).mapNotNull(::dataRequestOf)
    }

    override suspend fun requestData(kind: DataRequestKind) = call {
        client.from("data_requests").insert(
            buildJsonObject {
                put("patient_id", myPatientId())
                put("kind", kind.db)
            },
        )
        Unit
    }

    /** Her own patients row is the only one she can read. */
    private suspend fun myPatientId(): String {
        val rows = jsonRows(client.from("patients").select(Columns.list("id")) { limit(1) }.data)
        return rows.firstOrNull()?.let { (it["id"] as? JsonPrimitive)?.contentOrNull } ?: throw PrivacyException()
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: PrivacyException) {
        throw e
    } catch (e: Exception) {
        throw PrivacyException(e)
    }
}

/** A data_requests row. */
fun dataRequestOf(row: JsonObject): DataRequest? {
    val kind = DataRequestKind.of((row["kind"] as? JsonPrimitive)?.contentOrNull) ?: return null
    val created = (row["created_at"] as? JsonPrimitive)?.contentOrNull?.let(::parseInstant) ?: return null
    val handled = (row["handled_at"] as? JsonPrimitive)?.contentOrNull?.let(::parseInstant)
    return DataRequest(kind, created, handled)
}

private fun parseInstant(text: String): Instant? = try {
    Instant.parse(text)
} catch (_: IllegalArgumentException) {
    null
}
