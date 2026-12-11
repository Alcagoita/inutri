package com.inutri

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import kotlin.time.Instant

// ---------------------------------------------------------------------------
// Plan (INU-16): the latest published version of the plan whose dates include today.
// ---------------------------------------------------------------------------

/** A line of the calculations: never shown in the app (INU-79), kept for the shopping guide and the barcode reader. */
data class PlanItem(val food: String, val grams: Double)

/** A meal's values stored when the version was published (INU-81): the patient reads them only when they are on. */
data class MealValues(
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    /** At least one food of the meal comes from the INSA table, as imported or edited. */
    val insaSource: Boolean,
)

data class PlanMeal(
    val name: String,
    val position: Int,
    val items: List<PlanItem>,
    /** plan_meals.id: the key of its stored values. */
    val id: String = "",
    val time: LocalTime? = null,
    /** Null: the meal still follows the calculations, and its text is built from them ([mealText]). */
    val patientText: String? = null,
    /** False: the professional turned the meal's values off for her. */
    val showNutrition: Boolean = true,
    /** Null when the server gives none (turned off, or not stored). */
    val values: MealValues? = null,
)

/** One published version of a plan, as the app reads it. */
data class PlanVersion(val version: Int, val note: String?, val meals: List<PlanMeal>)

/** A plan row with its published versions (row-level security never gives the app a draft). */
data class PlanRecord(
    val start: LocalDate,
    val end: LocalDate,
    /** 0 = Monday … 6 = Sunday, GLP-1 only (plans.medication_weekday). */
    val medicationWeekday: Int?,
    val versions: List<PlanVersion>,
)

/** What the plan screen shows. */
data class ActivePlan(
    val start: LocalDate,
    val end: LocalDate,
    val medicationWeekday: Int?,
    val note: String?,
    val meals: List<PlanMeal>,
)

/**
 * The plan whose dates include [today], with its latest published version; null when there is none
 * (before the first plan, after the end date, or nothing published yet): "À espera do teu novo plano".
 */
fun activePlan(plans: List<PlanRecord>, today: LocalDate): ActivePlan? {
    val plan = plans.filter { today >= it.start && today <= it.end }.maxByOrNull { it.start } ?: return null
    val version = plan.versions.maxByOrNull { it.version } ?: return null
    val meals = version.meals.sortedBy { it.position }
    return ActivePlan(plan.start, plan.end, plan.medicationWeekday, version.note?.trim()?.ifEmpty { null }, meals)
}

/** Week [current] of [total] of the plan: week 1 starts on the start date. */
data class PlanWeek(val current: Int, val total: Int)

fun planWeek(start: LocalDate, end: LocalDate, today: LocalDate): PlanWeek {
    val total = (start.daysUntil(end) / 7) + 1
    val current = (start.daysUntil(today) / 7 + 1).coerceIn(1, total)
    return PlanWeek(current, total)
}

/** "1 set – 15 dez · semana 13 de 15". */
fun planPeriodLabel(plan: ActivePlan, today: LocalDate): String {
    val week = planWeek(plan.start, plan.end, today)
    return "${dayLabel(plan.start)} – ${dayLabel(plan.end)} · semana ${week.current} de ${week.total}"
}

/** "125 g", "12,5 g" (pt-PT decimal comma). */
fun gramsLabel(grams: Double): String {
    val tenths = kotlin.math.round(grams * 10).toLong()
    val whole = tenths / 10
    val rest = tenths % 10
    return if (rest == 0L) "$whole g" else "$whole,$rest g"
}

private val weekdays = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")
private val fullMonths = listOf(
    "janeiro", "fevereiro", "março", "abril", "maio", "junho",
    "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
)

/** "Segunda, 23 de novembro". */
fun longDayLabel(day: LocalDate): String = "${weekdays[day.dayOfWeek.ordinal]}, ${dayMonthLabel(day)}"

/** "7 de dezembro". */
fun dayMonthLabel(day: LocalDate): String = "${day.day} de ${fullMonths[day.month.ordinal]}"

/** 0 = Monday … 6 = Sunday, as plans.medication_weekday. */
fun weekdayIndex(day: LocalDate): Int = day.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal

// ---------------------------------------------------------------------------
// The patient plan (INU-79, INU-84): time, name and her text per meal; values only when on; never per food.
// ---------------------------------------------------------------------------

/** "Peito de frango" becomes "peito de frango" inside a sentence; a first word in capitals ("UHT") stays. */
private fun inSentence(name: String): String {
    val text = name.trim()
    val first = text.split(' ', ',').first()
    if (first.length > 1 && first == first.uppercase() && first != first.lowercase()) return text
    return text.replaceFirstChar { it.lowercaseChar() }
}

/** "100 g de peito de frango", one line per food: the text of a meal that still follows the calculations. */
fun calculationsText(items: List<PlanItem>): String =
    items.filter { it.grams > 0 }.joinToString("\n") { "${gramsLabel(it.grams)} de ${inSentence(it.food)}" }

/** The text she reads for a meal: the professional's text, or the one built from the calculations. */
fun mealText(meal: PlanMeal): String = (meal.patientText ?: calculationsText(meal.items)).trim()

/** "Pão de centeio, queijo fresco": her text on one line, for the Nutrição summary. */
fun mealSummary(meal: PlanMeal): String =
    mealText(meal).lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

/** "8h", "10h30", or null: how the app shows a meal's time, as the website and the PDF do. */
fun timeLabel(time: LocalTime?): String? {
    time ?: return null
    return if (time.minute == 0) "${time.hour}h" else "${time.hour}h${time.minute.toString().padStart(2, '0')}"
}

/** "8h · Pequeno-almoço", or just the name when there is no time. */
fun mealHeading(meal: PlanMeal): String = listOfNotNull(timeLabel(meal.time), meal.name.trim()).joinToString(" · ")

/** The meal's values she sees: only when the professional left them on and they were stored at publishing. */
fun shownValues(meal: PlanMeal): MealValues? = if (meal.showNutrition) meal.values else null

/** "450 kcal · proteína 20,0 g · hidratos 50,0 g · gordura 10,0 g": the meal's totals, never per food. */
fun mealValuesLabel(values: MealValues): String = listOf(
    "${kotlin.math.round(values.kcal).toLong()} kcal",
    "proteína ${oneDecimal(values.proteinG)} g",
    "hidratos ${oneDecimal(values.carbsG)} g",
    "gordura ${oneDecimal(values.fatG)} g",
).joinToString(" · ")

/** "20,0", "12,5" (pt-PT decimal comma, always one decimal). */
private fun oneDecimal(value: Double): String {
    val tenths = kotlin.math.round(value * 10).toLong()
    return "${tenths / 10},${kotlin.math.abs(tenths % 10)}"
}

/** The INSA line goes with the values: only when a meal whose values she sees uses the INSA table. */
fun showsInsaSource(meals: List<PlanMeal>): Boolean = meals.any { shownValues(it)?.insaSource == true }

/** The source line the INSA table asks for, as the website and the PDF write it (web/src/foods/insa.ts). */
const val INSA_SOURCE =
    "Fonte: Base de Dados da Composição de Alimentos. Instituto Nacional de Saúde Doutor Ricardo Jorge, I. P.- INSA. v 7.1 - 2026"

/** "Olá, Ana": only the first name. */
fun firstName(name: String?): String? = name?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.ifEmpty { null }

// ---------------------------------------------------------------------------
// Documents (INU-16, INU-61): only the library documents ticked for her.
// ---------------------------------------------------------------------------

data class PatientDocument(
    /** patient_documents.id: the row she marks as seen. */
    val id: String,
    val name: String,
    val storagePath: String,
    val sharedAt: Instant,
    val seenAt: Instant?,
    /** Set when the professional replaced the file. */
    val updatedAt: Instant?,
    /** library_documents.category: where the app shows it (INU-70, INU-72). */
    val category: DocumentCategory = DocumentCategory.Document,
)

/** library_documents.category: recipes in Nutrição, tools in Hábitos, the rest with the support documents. */
enum class DocumentCategory(val value: String) {
    Document("document"), Recipe("recipe"), Tool("tool");

    companion object {
        /** An unknown or missing value is a support document, the database default. */
        fun of(value: String?): DocumentCategory = entries.firstOrNull { it.value == value } ?: Document
    }
}

/** Her documents split by category, each list newest first with "Novo" and "Atualizado" on top. */
data class DocumentShelves(
    val recipes: List<PatientDocument>,
    val documents: List<PatientDocument>,
    val tools: List<PatientDocument>,
)

fun documentShelves(all: List<PatientDocument>): DocumentShelves {
    val sorted = sortDocuments(all)
    return DocumentShelves(
        recipes = sorted.filter { it.category == DocumentCategory.Recipe },
        documents = sorted.filter { it.category == DocumentCategory.Document },
        tools = sorted.filter { it.category == DocumentCategory.Tool },
    )
}

enum class DocumentBadge(val label: String) { New("Novo"), Updated("Atualizado") }

/** "Novo" until she opens it; "Atualizado" when the file was replaced after she last opened it. */
fun documentBadge(document: PatientDocument): DocumentBadge? {
    val seen = document.seenAt ?: return DocumentBadge.New
    val updated = document.updatedAt ?: return null
    return if (updated > seen) DocumentBadge.Updated else null
}

/** "PDF", "Imagem" or "Documento", from the file name. */
fun documentKind(storagePath: String): String = when (storagePath.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "PDF"
    "png", "jpg", "jpeg", "webp", "heic" -> "Imagem"
    "xls", "xlsx", "csv" -> "Folha de cálculo"
    else -> "Documento"
}

/** The type the phone opens the file with. */
fun documentMimeType(storagePath: String): String = when (storagePath.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "application/pdf"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    "heic" -> "image/heic"
    "xls" -> "application/vnd.ms-excel"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "csv" -> "text/csv"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "txt" -> "text/plain"
    else -> "application/octet-stream"
}

/** A safe local file name: the document name plus the stored file's extension. */
fun documentFileName(document: PatientDocument): String {
    val extension = document.storagePath.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }
    val base = document.name.map { if (it.isLetterOrDigit() || it == ' ' || it == '-') it else '_' }.joinToString("").trim().take(60)
        .ifEmpty { "documento" }
    return if (extension.isEmpty()) base else "$base.$extension"
}

/** Newest first; "Novo" and "Atualizado" before the rest. */
fun sortDocuments(documents: List<PatientDocument>): List<PatientDocument> =
    documents.sortedWith(compareBy<PatientDocument> { documentBadge(it) == null }.thenByDescending { it.updatedAt ?: it.sharedAt })
