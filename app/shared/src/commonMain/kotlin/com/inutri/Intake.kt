package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// The questionnaire before the first consult (INU-104). Her answers go to the private anamnesis on the website;
// the app only ever reads back her own draft, never the anamnesis (docs/modelo-de-dados.md).

/** A question with a text answer. [section] and [key] are the ones of `intake_responses.answers`. */
enum class IntakeField(val section: String, val key: String, val label: String, val hint: String? = null) {
    Snacks("usual_day", "snacks", "O que costumas petiscar entre refeições?", "Por exemplo, fruta, bolachas ou um iogurte."),
    Weekend("usual_day", "weekend", "O que muda ao fim de semana?", "Horários, refeições fora, pratos diferentes…"),
    MealTimes("eating_habits", "meal_times", "Os teus horários são certos ou mudam muito?", "Por exemplo, turnos, almoços tarde ou refeições que saltas."),
    Appetite("eating_habits", "appetite", "Como é o teu apetite ao longo do dia?", "Há alturas em que tens mais fome, ou menos?"),
    Preferences("eating_habits", "preferences", "O que mais gostas de comer?"),
    Aversions("eating_habits", "aversions", "O que não gostas ou não consegues comer?"),
    Allergies("allergies", "allergies", "Tens alguma alergia alimentar ou a medicamentos?", "Se não tens, escreve \"não\"."),
    Intolerances("allergies", "intolerances", "E intolerâncias?", "Alimentos que te fazem sentir mal, como o leite ou o glúten."),
    Medication("medication", "medication", "Que medicação tomas?", "O nome e, se souberes, há quanto tempo. Se não tomas, escreve \"não\"."),
    Supplements("medication", "supplements", "Tomas suplementos ou vitaminas?"),
    Glp1Name("medication", "glp1_name", "Se tomas medicação GLP-1, qual é?", "Se não tomas, deixa esta e as duas seguintes em branco."),
    Glp1Since("medication", "glp1_since", "Desde quando a tomas?", "Dia/mês/ano, por exemplo 15/09/2026. Se não te lembras do dia, põe um aproximado."),
    Glp1Effects("medication", "glp1_effects", "Tens sentido algum efeito?", "Bom ou menos bom, conta como te tens sentido."),
    WeightHistory("weight_history", "history", "Como tem sido a tua história com o peso?", "Mudanças ao longo dos anos, o que já experimentaste e como te sentiste."),
    Sleep("lifestyle", "sleep", "Como dormes?", "Quantas horas, mais ou menos, e se acordas com energia."),
    PhysicalActivity("lifestyle", "physical_activity", "Que movimento há na tua semana?", "Caminhadas, ginásio, trabalho em pé… tudo conta."),
    Goals("motivation_goals", "goals", "O que gostavas de alcançar com este acompanhamento?"),
}

/** One meal of her usual day. [time] stays as she typed it until it is saved. */
data class IntakeMeal(
    val name: String = "",
    val time: String = "",
    val place: String = "",
    val foods: String = "",
    val drinks: String = "",
) {
    val isBlank: Boolean get() = listOf(name, time, place, foods, drinks).all { it.isBlank() }
}

data class IntakeAnswers(
    val fields: Map<IntakeField, String> = emptyMap(),
    val meals: List<IntakeMeal> = emptyList(),
) {
    val isBlank: Boolean get() = fields.values.all { it.isBlank() } && meals.all { it.isBlank }
}

/** The short steps, one theme each. The usual day by meal is the first. */
enum class IntakeStep(val title: String, val intro: String, val fields: List<IntakeField>) {
    UsualDay("Um dia normal", "Conta-nos como é um dia normal para ti. Não há respostas certas.", emptyList()),
    BetweenMeals("Entre refeições e ao fim de semana", "Os pequenos momentos também contam a tua história.", listOf(IntakeField.Snacks, IntakeField.Weekend)),
    Rhythm("Horários e apetite", "Para o plano encaixar nos teus dias.", listOf(IntakeField.MealTimes, IntakeField.Appetite)),
    Tastes("Os teus gostos", "Comer bem também é comer do que se gosta.", listOf(IntakeField.Preferences, IntakeField.Aversions)),
    Allergies("Alergias e intolerâncias", "Para a tua nutricionista ter sempre isto em conta.", listOf(IntakeField.Allergies, IntakeField.Intolerances)),
    Medication(
        "Medicação e suplementos", "Só para a tua nutricionista saber. A app não dá conselhos sobre medicação.",
        listOf(IntakeField.Medication, IntakeField.Supplements, IntakeField.Glp1Name, IntakeField.Glp1Since, IntakeField.Glp1Effects),
    ),
    Weight("A tua história com o peso", "Conta só o que quiseres, com as tuas palavras.", listOf(IntakeField.WeightHistory)),
    Lifestyle("Sono e movimento", "Como são os teus dias e as tuas noites.", listOf(IntakeField.Sleep, IntakeField.PhysicalActivity)),
    Goals("Os teus objetivos", "Para terminar, o que é importante para ti.", listOf(IntakeField.Goals));

    val next: IntakeStep? get() = entries.getOrNull(ordinal + 1)
    val previous: IntakeStep? get() = entries.getOrNull(ordinal - 1)
}

/** What get_my_intake() returns: the draft only while [open], and only the date once submitted. */
data class IntakeStatus(val open: Boolean, val answers: IntakeAnswers, val submitted: Boolean)

// ---------------------------------------------------------------------------
// Usual day
// ---------------------------------------------------------------------------

const val MAX_INTAKE_MEALS = 12
const val MAX_INTAKE_TEXT = 1000
const val MAX_INTAKE_SHORT = 100

/** The meals offered with one tap, in the order of the day. */
val suggestedMeals = listOf("Pequeno-almoço", "Meio da manhã", "Almoço", "Lanche", "Jantar", "Ceia")

/** The suggested meals she hasn't added yet. */
fun missingMeals(meals: List<IntakeMeal>): List<String> =
    suggestedMeals.filter { name -> meals.none { it.name.trim().equals(name, ignoreCase = true) } }

/** Where a new meal called [name] goes: a suggested one before the first later one of the day, any other at the end. */
fun mealPosition(meals: List<IntakeMeal>, name: String): Int {
    val order = suggestedMeals.indexOf(name)
    if (order < 0) return meals.size
    return meals.indexOfFirst { meal -> suggestedMeals.indexOfFirst { it.equals(meal.name.trim(), ignoreCase = true) } > order }
        .takeIf { it >= 0 } ?: meals.size
}

/** The line of a closed meal: "08:00 · em casa · pão com queijo". */
fun mealLine(meal: IntakeMeal): String =
    listOf(meal.time, meal.place, meal.foods, meal.drinks).map { it.trim().replace('\n', ' ') }.filter { it.isNotEmpty() }.joinToString(" · ")

// ---------------------------------------------------------------------------
// Typed hours and dates
// ---------------------------------------------------------------------------

private val hourText = Regex("""^(\d{1,2})(?:[:h.](\d{2})?)?$""")
private val dateText = Regex("""^(\d{1,2})[/.\- ](\d{1,2})[/.\- ](\d{4})$""")

/** "7", "7h", "7h30", "7:30" → "07:30" as the database wants it; null when it is not an hour. */
fun parseHour(text: String): String? {
    val match = hourText.matchEntire(text.trim().lowercase().replace(" ", "")) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].ifEmpty { "00" }.toInt()
    if (hour > 23 || minute > 59) return null
    return "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
}

/** "15/09/2026" → the date; null when it is not one. */
fun parseDay(text: String): LocalDate? {
    val (day, month, year) = dateText.matchEntire(text.trim())?.destructured ?: return null
    if (year.toInt() < 1900) return null
    return try {
        LocalDate(year.toInt(), month.toInt(), day.toInt())
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun dayText(day: LocalDate) =
    "${day.day.toString().padStart(2, '0')}/${(day.month.ordinal + 1).toString().padStart(2, '0')}/${day.year}"

/** What to fix before saving: an hour or a date the database would refuse. */
data class IntakeProblems(val since: String? = null, val mealTimes: Set<Int> = emptySet()) {
    val any: Boolean get() = since != null || mealTimes.isNotEmpty()
}

fun intakeProblems(answers: IntakeAnswers, today: LocalDate): IntakeProblems {
    val since = answers.fields[IntakeField.Glp1Since].orEmpty()
    val day = parseDay(since)
    return IntakeProblems(
        since = when {
            since.isBlank() -> null
            day == null -> IntakeTexts.CHECK_DAY
            day > today -> IntakeTexts.FUTURE_DAY
            else -> null
        },
        mealTimes = answers.meals.indices.filter { i -> answers.meals[i].time.let { it.isNotBlank() && parseHour(it) == null } }.toSet(),
    )
}

// ---------------------------------------------------------------------------
// JSON of intake_responses.answers
// ---------------------------------------------------------------------------

private const val MEALS = "usual_day_meals"

/** Only what she filled, in the shape the database accepts. Call it after [intakeProblems] finds nothing. */
fun intakeToJson(answers: IntakeAnswers): JsonObject {
    val sections = IntakeField.entries.groupBy { it.section }.mapNotNull { (section, fields) ->
        val filled = fields.mapNotNull { field ->
            val text = answers.fields[field].orEmpty().trim()
            val value = if (field == IntakeField.Glp1Since) parseDay(text)?.toString().orEmpty() else text
            if (value.isEmpty()) null else field.key to JsonPrimitive(value)
        }
        if (filled.isEmpty()) null else section to JsonObject(filled.toMap())
    }
    val meals = answers.meals.filter { !it.isBlank }.map { meal ->
        val parts = listOf(
            "name" to meal.name.trim(), "time" to parseHour(meal.time).orEmpty(),
            "place" to meal.place.trim(), "foods" to meal.foods.trim(), "drinks" to meal.drinks.trim(),
        )
        JsonObject(parts.filter { it.second.isNotEmpty() }.associate { (key, value) -> key to JsonPrimitive(value) })
    }
    return JsonObject(sections.toMap() + if (meals.isEmpty()) emptyMap() else mapOf(MEALS to JsonArray(meals)))
}

fun intakeFromJson(json: JsonObject): IntakeAnswers {
    val fields = IntakeField.entries.mapNotNull { field ->
        val text = (json[field.section] as? JsonObject)?.text(field.key)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        field to if (field == IntakeField.Glp1Since) isoDay(text) else text
    }
    val meals = (json[MEALS] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().map {
        IntakeMeal(it.text("name"), it.text("time"), it.text("place"), it.text("foods"), it.text("drinks"))
    }
    return IntakeAnswers(fields.toMap(), meals)
}

/** The object get_my_intake() returns. */
fun intakeStatusOf(json: JsonObject): IntakeStatus = IntakeStatus(
    open = json.text("open") == "true",
    answers = (json["answers"] as? JsonObject)?.let(::intakeFromJson) ?: IntakeAnswers(),
    submitted = json.text("submitted_at").isNotEmpty(),
)

private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun isoDay(text: String): String = try {
    dayText(LocalDate.parse(text))
} catch (_: IllegalArgumentException) {
    text
}

/** Where she continues a saved draft: the last step she wrote something in. */
fun resumeStep(answers: IntakeAnswers): IntakeStep = IntakeStep.entries.lastOrNull { step ->
    step.fields.any { !answers.fields[it].isNullOrBlank() } || (step == IntakeStep.UsualDay && answers.meals.any { !it.isBlank })
} ?: IntakeStep.UsualDay

/** Patient app voice: warm, no right or wrong answers, no advice. */
object IntakeTexts {
    const val TITLE = "Antes da tua primeira consulta"
    const val CARD_NEW = "Conta-nos um pouco sobre ti. São passos curtos e podes parar e continuar quando quiseres."
    const val CARD_DRAFT = "As tuas respostas estão guardadas. Continua quando quiseres."
    const val CARD_START = "Começar"
    const val CARD_CONTINUE = "Continuar"
    const val BACK = "← Início"
    const val SAVE_AND_LEAVE = "Guardar e continuar depois"
    const val LEAVE_WITHOUT_SAVING = "Sair sem guardar"
    const val NEXT = "Continuar"
    const val PREVIOUS = "Passo anterior"
    const val SEND = "Enviar à tua nutricionista"
    const val SEND_NOTE = "Depois de enviares, as respostas já não se podem mudar aqui. O que faltar, contas na consulta."
    const val OPTIONAL = "Responde só ao que quiseres."
    const val THANKS = "Obrigada! A tua nutricionista vai ver as tuas respostas antes da consulta."
    const val TO_HOME = "Voltar ao início"
    const val RETRY = "Tentar outra vez"

    const val ADD_MEAL = "Junta as refeições que fazes num dia normal:"
    const val OTHER_MEAL = "Outra refeição"
    const val UNNAMED_MEAL = "Refeição"
    const val REMOVE_MEAL = "Tirar esta refeição"
    const val CLOSE_MEAL = "Pronto"
    const val MEAL_NAME = "Que refeição é?"
    const val MEAL_TIME = "A que horas, mais ou menos?"
    const val MEAL_PLACE = "Onde costumas comer?"
    const val MEAL_FOODS = "O que comes e em que quantidade?"
    const val MEAL_FOODS_HINT = "Mais ou menos chega: um pão, um prato de sopa, duas colheres de arroz…"
    const val MEAL_DRINKS = "O que bebes?"

    const val CHECK_HOUR = "Escreve a hora assim: 8:30."
    const val CHECK_DAY = "Escreve a data assim: 15/09/2026."
    const val FUTURE_DAY = "A data não pode ser depois de hoje."
    const val CHECK_FIELDS = "Falta só confirmar o que está assinalado."
    const val NOTHING_WRITTEN = "Escreve pelo menos uma resposta antes de enviar."
    const val LOAD_FAILED = "Não conseguimos abrir o questionário. Verifica a internet e tenta outra vez."
    const val SAVE_FAILED = "Não conseguimos guardar as tuas respostas. Verifica a internet e tenta outra vez."
    const val SEND_FAILED = "Não conseguimos enviar as tuas respostas. Verifica a internet e tenta outra vez."
    const val CLOSED = "Este questionário já não está aberto. Se precisares, fala com a tua nutricionista."

    fun progress(step: IntakeStep) = "Passo ${step.ordinal + 1} de ${IntakeStep.entries.size}"
}
