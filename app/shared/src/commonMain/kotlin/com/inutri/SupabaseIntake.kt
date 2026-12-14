package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * [IntakeRepository] through the INU-101 database functions, the only way she reaches the questionnaire: she has no
 * access to its tables nor to the anamnesis.
 */
class SupabaseIntake(private val client: SupabaseClient) : IntakeRepository {

    override suspend fun status(): IntakeStatus = call {
        intakeStatusOf(Json.parseToJsonElement(client.postgrest.rpc("get_my_intake").data).jsonObject)
    }

    override suspend fun save(answers: JsonObject): Boolean = call {
        worked(client.postgrest.rpc("save_my_intake", buildJsonObject { put("p_answers", answers) }).data)
    }

    override suspend fun submit(): Boolean = call { worked(client.postgrest.rpc("submit_my_intake").data) }

    private fun worked(data: String) = data.trim() == "true"

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw HomeException(e)
    }
}
