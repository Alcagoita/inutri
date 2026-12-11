package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import kotlin.time.Instant

/** [HomeRepository] on the patient's own rows; row-level security keeps her to her data and to published plans. */
class SupabaseHome(private val client: SupabaseClient) : HomeRepository {

    override suspend fun profile(): HomeProfile? = call {
        val rows = jsonRows(client.from("patients").select(Columns.list("name", "on_glp1")) { limit(1) }.data)
        rows.firstOrNull()?.let { HomeProfile(it.string("name"), (it["on_glp1"] as? JsonPrimitive)?.booleanOrNull == true) }
    }

    override suspend fun doses(): List<Dose> = call {
        val data = client.from("doses").select(Columns.list("taken_on", "dose_mg")) {
            order("taken_on", Order.DESCENDING)
            limit(20)
        }.data
        jsonRows(data).mapNotNull(::doseOf)
    }

    override suspend fun plans(today: LocalDate): List<PlanRecord> = call {
        val columns = Columns.raw(
            "start_date,end_date,medication_weekday," +
                "plan_versions(version,status,note_to_patient," +
                "plan_meals(id,name,position,time,patient_text,show_nutrition,plan_items(grams,foods(name))))",
        )
        val data = client.from("plans").select(columns) {
            filter {
                lte("start_date", today.toString())
                gte("end_date", today.toString())
            }
        }.data
        val records = jsonRows(data).mapNotNull(::planRecordOf)
        // The stored values come from plan_meal_values: it gives her only the meals whose values are on (INU-81).
        val ids = records.flatMap { record -> record.versions.flatMap { version -> version.meals.map { it.id } } }.filter { it.isNotEmpty() }
        if (ids.isEmpty()) return@call records
        val values = client.from("plan_meal_values").select(
            Columns.list("plan_meal_id", "kcal", "protein_g", "carbs_g", "fat_g", "insa_source"),
        ) {
            filter { isIn("plan_meal_id", ids) }
        }.data
        withMealValues(records, jsonRows(values).mapNotNull(::mealValuesOf).toMap())
    }

    override suspend fun documents(): List<PatientDocument> = call {
        val columns = Columns.raw("id,shared_at,seen_at,library_documents(name,category,storage_path,updated_at)")
        jsonRows(client.from("patient_documents").select(columns).data).mapNotNull(::patientDocumentOf)
    }

    override suspend fun goals(): List<ConsultGoal> = call {
        val columns = Columns.list("consult_date", "text", "position", "review", "reviewed_on")
        jsonRows(client.from("consult_goals").select(columns).data).mapNotNull(::consultGoalOf)
    }

    override suspend fun download(storagePath: String): ByteArray = call {
        client.storage.from(DOCUMENTS_BUCKET).downloadAuthenticated(storagePath)
    }

    override suspend fun markSeen(documentId: String, at: Instant) = call {
        client.from("patient_documents").update(buildJsonObject { put("seen_at", at.toString()) }) {
            filter { eq("id", documentId) }
        }
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw HomeException(e)
    }

    private companion object {
        const val DOCUMENTS_BUCKET = "documents"
    }
}

internal fun jsonRows(data: String): List<JsonObject> = Json.parseToJsonElement(data).jsonArray.filterIsInstance<JsonObject>()

private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.number(key: String): Double? =
    (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }

private fun JsonObject.list(key: String): List<JsonObject> = (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

/** A plans row with its embedded versions, meals, items and food names. Drafts are left out. */
fun planRecordOf(row: JsonObject): PlanRecord? {
    val start = row.string("start_date")?.let(LocalDate::parse) ?: return null
    val end = row.string("end_date")?.let(LocalDate::parse) ?: return null
    val weekday = (row["medication_weekday"] as? JsonPrimitive)?.intOrNull
    val versions = row.list("plan_versions").filter { it.string("status") == "published" }.mapNotNull { version ->
        val number = (version["version"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
        val meals = version.list("plan_meals").map { meal ->
            val items = meal.list("plan_items").mapNotNull { item ->
                val grams = item.number("grams") ?: return@mapNotNull null
                val food = (item["foods"] as? JsonObject)?.string("name") ?: return@mapNotNull null
                PlanItem(food, grams)
            }
            PlanMeal(
                name = meal.string("name").orEmpty(),
                position = (meal["position"] as? JsonPrimitive)?.intOrNull ?: 0,
                items = items,
                id = meal.string("id").orEmpty(),
                time = meal.string("time")?.let(::timeOf),
                patientText = meal.string("patient_text"),
                showNutrition = (meal["show_nutrition"] as? JsonPrimitive)?.booleanOrNull ?: true,
            )
        }
        PlanVersion(number, version.string("note_to_patient"), meals)
    }
    return PlanRecord(start, end, weekday, versions)
}

/** "08:00:00" or "08:00" from a time column; null when it cannot be read. */
private fun timeOf(text: String): LocalTime? = runCatching { LocalTime.parse(text.take(5)) }.getOrNull()

/** A plan_meal_values row: the meal's id and the values stored at publishing. Null without all four values. */
fun mealValuesOf(row: JsonObject): Pair<String, MealValues>? {
    val id = row.string("plan_meal_id") ?: return null
    val values = MealValues(
        kcal = row.number("kcal") ?: return null,
        proteinG = row.number("protein_g") ?: return null,
        carbsG = row.number("carbs_g") ?: return null,
        fatG = row.number("fat_g") ?: return null,
        insaSource = (row["insa_source"] as? JsonPrimitive)?.booleanOrNull == true,
    )
    return id to values
}

/** Puts each meal's stored values on it; a meal whose values are off never gets any. */
fun withMealValues(records: List<PlanRecord>, values: Map<String, MealValues>): List<PlanRecord> = records.map { record ->
    record.copy(
        versions = record.versions.map { version ->
            version.copy(meals = version.meals.map { meal -> if (meal.showNutrition) meal.copy(values = values[meal.id]) else meal })
        },
    )
}

/** A patient_documents row with its library document. */
fun patientDocumentOf(row: JsonObject): PatientDocument? {
    val id = row.string("id") ?: return null
    val library = row["library_documents"] as? JsonObject ?: return null
    val path = library.string("storage_path") ?: return null
    return PatientDocument(
        id = id,
        name = library.string("name") ?: return null,
        storagePath = path,
        sharedAt = row.string("shared_at")?.let(Instant::parse) ?: return null,
        seenAt = row.string("seen_at")?.let(Instant::parse),
        updatedAt = library.string("updated_at")?.let(Instant::parse),
        category = DocumentCategory.of(library.string("category")),
    )
}

/** A doses row: the day and the dose in mg. */
fun doseOf(row: JsonObject): Dose? {
    val day = row.string("taken_on")?.let(LocalDate::parse) ?: return null
    val mg = row.number("dose_mg") ?: return null
    return Dose(day, mg)
}
