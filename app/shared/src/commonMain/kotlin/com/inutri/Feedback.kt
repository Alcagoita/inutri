package com.inutri

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/*
 * Weekly feedback (INU-17). The questions are decided in docs/decisoes.md ("Perguntas do feedback semanal").
 * Behaviours come first; weight and abdominal perimeter come last, optional, and prefilled when recorded that week.
 * The keys below are the ones the database function feedback_state() and the website reports read.
 */

/** The three states of the brand tone (INU-3). Never red, never a score. */
enum class FeedbackState(val label: String) {
    CorreuBem("Correu bem"),
    AConstruir("A construir"),
    FicouParaAProxima("Ficou para a próxima"),
}

/** What feedback_state() returns, as JSON text: "correu_bem", "a_construir", "ficou_para_a_proxima" or null. */
fun feedbackStateOf(json: String?): FeedbackState? = when (json?.trim()?.trim('"')) {
    "correu_bem" -> FeedbackState.CorreuBem
    "a_construir" -> FeedbackState.AConstruir
    "ficou_para_a_proxima" -> FeedbackState.FicouParaAProxima
    else -> null
}

data class Option(val value: String, val label: String)

sealed interface Question {
    val key: String
    val label: String

    /** One of three options, best / middle / worst (or no order, for hunger). */
    data class Choice(override val key: String, override val label: String, val options: List<Option>) : Question

    /** Days out of 7. */
    data class Days(override val key: String, override val label: String, val hint: String) : Question

    /** Pick every option that applies; [none] clears the others. */
    data class Many(override val key: String, override val label: String, val hint: String, val options: List<Option>, val none: String) :
        Question

    /** Free text, optional. */
    data class Text(override val key: String, override val label: String) : Question

    /** A measurement, optional. */
    data class Number(override val key: String, override val label: String, val unit: String, val min: Double, val max: Double) : Question
}

sealed interface Answer {
    data class Choice(val value: String) : Answer
    data class Days(val days: Int) : Answer
    data class Many(val values: Set<String>) : Answer
    data class Text(val text: String) : Answer
    data class Number(val value: Double) : Answer
}

object FeedbackKeys {
    const val HUNGER = "fome"
    const val ENERGY = "energia"
    const val SLEEP = "sono"
    const val WATER = "agua_dias"
    const val ACTIVITY = "atividade_dias"
    const val PLAN = "adesao_dias"
    const val PROTEIN = "proteina_dias"
    const val SYMPTOMS = "sintomas"
    const val OFF_PLAN = "fora_plano_dias"
    const val STRESS = "stress"
    const val DIFFICULTY = "dificuldade"
    const val WENT_WELL = "o_que_correu_bem"
    const val IMPROVE = "melhorar"
    const val WEIGHT = "peso"
    const val WAIST = "perimetro"
    const val MESSAGE = "mensagem"
}

private val commonBehaviours = listOf(
    Question.Choice(FeedbackKeys.HUNGER, "Fome e apetite", listOf(Option("baixo", "Baixo"), Option("equilibrado", "Equilibrado"), Option("alto", "Alto"))),
    Question.Choice(FeedbackKeys.ENERGY, "Energia", listOf(Option("baixa", "Baixa"), Option("media", "Média"), Option("boa", "Boa"))),
    Question.Choice(FeedbackKeys.SLEEP, "Sono", listOf(Option("mal", "Mal"), Option("razoavel", "Razoável"), Option("bem", "Bem"))),
    Question.Days(FeedbackKeys.WATER, "Água ao longo do dia", "Em quantos dias conseguiste?"),
    Question.Days(FeedbackKeys.ACTIVITY, "Atividade física", "Em quantos dias fizeste pelo menos 30 minutos?"),
    Question.Days(FeedbackKeys.PLAN, "Seguir o plano", "Em quantos dias seguiste o plano?"),
)

private val glp1Behaviours = listOf(
    Question.Days(FeedbackKeys.PROTEIN, "Proteína de acordo com o plano", "Em quantos dias conseguiste?"),
    Question.Many(
        FeedbackKeys.SYMPTOMS,
        "Sintomas que sentiste com frequência esta semana",
        "Escolhe os que se aplicam. Serve para a tua nutricionista ajustar o plano.",
        listOf(
            Option("nauseas", "Náuseas"),
            Option("vomitos", "Vómitos"),
            Option("enfartamento", "Enfartamento"),
            Option("obstipacao", "Obstipação"),
            Option("diarreia", "Diarreia"),
            Option("refluxo", "Refluxo"),
            Option("nenhum", "Nenhum destes"),
        ),
        none = "nenhum",
    ),
)

private val noGlp1Behaviours = listOf(
    Question.Days(FeedbackKeys.OFF_PLAN, "Comer entre refeições, fora do plano", "Em quantos dias?"),
    Question.Choice(
        FeedbackKeys.STRESS,
        "Houve momentos em que comeste por stress ou cansaço?",
        listOf(Option("nunca", "Nunca"), Option("as_vezes", "Às vezes"), Option("varias_vezes", "Várias vezes")),
    ),
)

private val closing = listOf(
    Question.Text(FeedbackKeys.DIFFICULTY, "Principal dificuldade desta semana"),
    Question.Text(FeedbackKeys.WENT_WELL, "O que correu bem?"),
    Question.Text(FeedbackKeys.IMPROVE, "O que queres melhorar na próxima semana?"),
    Question.Number(FeedbackKeys.WEIGHT, "Peso", "kg", 20.0, 400.0),
    Question.Number(FeedbackKeys.WAIST, "Perímetro da cintura", "cm", 30.0, 250.0),
    Question.Text(FeedbackKeys.MESSAGE, "Queres dizer alguma coisa à tua nutricionista?"),
)

/** The fixed questions of each group, in the decided order. */
fun questionsFor(onGlp1: Boolean): List<Question> =
    commonBehaviours + (if (onGlp1) glp1Behaviours else noGlp1Behaviours) + closing

/** A feedback week: seven days counted from the first consult (INU-54). */
data class FeedbackWeek(val start: LocalDate, val end: LocalDate)

/** The first feedback day: 8 days after the first consult. */
fun firstFeedbackDay(firstConsult: LocalDate): LocalDate = firstConsult.plus(DatePeriod(days = 8))

/**
 * Weeks count from the first consult C only (later consults don't restart them): week n runs from C+1+7n to C+7+7n,
 * and its feedback day is the day after it ends (C+8, then every 7 days). A week's feedback stays open from its
 * feedback day until the next one. Returns the week open on [today], or null before the first feedback day.
 */
fun openFeedbackWeek(today: LocalDate, firstConsult: LocalDate): FeedbackWeek? {
    val sinceFirstFeedbackDay = firstConsult.daysUntil(today) - 8
    if (sinceFirstFeedbackDay < 0) return null
    val start = firstConsult.plus(DatePeriod(days = 1 + 7 * (sinceFirstFeedbackDay / 7)))
    return FeedbackWeek(start, start.plus(DatePeriod(days = 6)))
}

private val months = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

/** "10 dez". */
fun dayLabel(day: LocalDate): String = "${day.day} ${months[day.month.ordinal]}"

/**
 * Weight and waist from the answers that go into her measurements as pending (INU-54): those she answered,
 * unless the same value was already recorded that week ([recorded], under the feedback keys).
 */
fun newMeasurements(answers: Map<String, Answer>, recorded: Map<String, Double>): Map<String, Double> =
    listOf(FeedbackKeys.WEIGHT, FeedbackKeys.WAIST).mapNotNull { key ->
        val value = (answers[key] as? Answer.Number)?.value ?: return@mapNotNull null
        if (recorded[key] == value) null else key to value
    }.toMap()

/** Picking "Nenhum destes" clears the others; picking another clears "Nenhum destes". */
fun toggle(question: Question.Many, current: Set<String>, value: String): Set<String> = when {
    value in current -> current - value
    value == question.none -> setOf(value)
    else -> current - question.none + value
}

/** Behaviours are required; texts and measurements are optional. Key → what to tell her. */
fun answerProblems(questions: List<Question>, answers: Map<String, Answer>): Map<String, String> =
    questions.mapNotNull { q ->
        val answer = answers[q.key]
        val problem = when (q) {
            is Question.Choice -> if (answer !is Answer.Choice) FeedbackTexts.PICK_ONE else null
            is Question.Days -> if (answer !is Answer.Days || answer.days !in 0..7) FeedbackTexts.PICK_DAYS else null
            is Question.Many -> if (answer !is Answer.Many || answer.values.isEmpty()) FeedbackTexts.PICK_MANY else null
            is Question.Text -> null
            is Question.Number -> if (answer is Answer.Number && answer.value !in q.min..q.max) FeedbackTexts.CHECK_NUMBER else null
        }
        problem?.let { q.key to it }
    }.toMap()

/** A typed number: comma or point, at most one decimal place kept. Null when it is not a number. */
fun parseMeasurement(text: String): Double? {
    val clean = text.trim().replace(',', '.')
    if (clean.isEmpty()) return null
    val value = clean.toDoubleOrNull() ?: return null
    return kotlin.math.round(value * 10) / 10
}

/** How a measurement is shown back in a field: "82,4". */
fun measurementText(value: Double): String {
    val tenths = kotlin.math.round(value * 10).toLong()
    val whole = tenths / 10
    val decimal = kotlin.math.abs(tenths % 10)
    return if (decimal == 0L) "$whole" else "$whole,$decimal"
}

// ---------------------------------------------------------------------------
// Answers ↔ JSON (feedback.answers)
// ---------------------------------------------------------------------------

/** Only the answered questions go in; empty texts are left out. */
fun answersToJson(answers: Map<String, Answer>): JsonObject = JsonObject(
    answers.mapNotNull { (key, answer) ->
        val json: JsonElement = when (answer) {
            is Answer.Choice -> JsonPrimitive(answer.value)
            is Answer.Days -> JsonPrimitive(answer.days)
            is Answer.Many -> JsonArray(answer.values.sorted().map { JsonPrimitive(it) })
            is Answer.Text -> answer.text.trim().takeIf { it.isNotEmpty() }?.let { JsonPrimitive(it) } ?: return@mapNotNull null
            is Answer.Number -> JsonPrimitive(answer.value)
        }
        key to json
    }.toMap(),
)

/** Reads a sent feedback back with the shape of each question. Unknown keys are ignored. */
fun answersFromJson(json: JsonObject, questions: List<Question>): Map<String, Answer> =
    questions.mapNotNull { q ->
        val element = json[q.key] ?: return@mapNotNull null
        val answer: Answer? = when (q) {
            is Question.Choice -> (element as? JsonPrimitive)?.contentOrNull?.let { Answer.Choice(it) }
            is Question.Days -> (element as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }?.let { Answer.Days(it) }
            is Question.Many -> (element as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.toSet()?.let { Answer.Many(it) }
            is Question.Text -> (element as? JsonPrimitive)?.contentOrNull?.let { Answer.Text(it) }
            is Question.Number -> (element as? JsonPrimitive)?.doubleOrNull?.let { Answer.Number(it) }
        }
        answer?.let { q.key to it }
    }.toMap()

/** The text feedback_state() receives for an answer that can have a state, else null. */
fun stateInput(answer: Answer): String? = when (answer) {
    is Answer.Choice -> answer.value
    is Answer.Days -> answer.days.toString()
    else -> null
}

// ---------------------------------------------------------------------------
// "O que estás a manter": trends, only against her own weeks
// ---------------------------------------------------------------------------

data class SentFeedback(
    val week: FeedbackWeek,
    val onGlp1: Boolean,
    val answers: Map<String, Answer>,
    val reply: String?,
)

data class KeepingRow(val key: String, val label: String, val text: String, val state: FeedbackState?)

private fun days(n: Int) = if (n == 1) "1 dia" else "$n dias"

/**
 * One behaviour's trend, compared only with her previous week. Never a score and never "falhaste":
 * a better week says how much better; a harder week only recalls last week's number.
 */
fun trendText(key: String, days: Int, previous: Int?): String {
    val fewerIsBetter = key == FeedbackKeys.OFF_PLAN
    val base = when {
        fewerIsBetter && days == 0 -> "Nenhum dia fora do plano"
        fewerIsBetter -> "Fora do plano em ${days(days)}"
        days == 0 -> "Esta semana ficou para a próxima"
        else -> "Mantiveste ${days(days)}"
    }
    if (previous == null) return "$base."
    val change = days - previous
    val better = if (fewerIsBetter) -change else change
    return when {
        change == 0 -> "$base, tal como na semana passada."
        better > 0 -> "$base, ${if (fewerIsBetter) "menos" else "mais"} ${kotlin.math.abs(change)} do que na semana passada."
        else -> "$base (na semana passada: ${days(previous)})."
    }
}

/** The day-count behaviours of her group, in question order, with the trend against the week before. */
fun keepingRows(latest: SentFeedback, previous: SentFeedback?, states: Map<String, FeedbackState?>): List<KeepingRow> {
    val lastWeek = previous?.takeIf { it.week.end == latest.week.start.minus(DatePeriod(days = 1)) }
    return questionsFor(latest.onGlp1).filterIsInstance<Question.Days>().mapNotNull { q ->
        val now = (latest.answers[q.key] as? Answer.Days)?.days ?: return@mapNotNull null
        val before = (lastWeek?.answers?.get(q.key) as? Answer.Days)?.days
        KeepingRow(q.key, q.label, trendText(q.key, now, before), states[q.key])
    }
}

/** The three-option answers with a state (energy, sleep, stress), as "Energia · Boa". */
fun choiceRows(latest: SentFeedback, states: Map<String, FeedbackState?>): List<KeepingRow> =
    questionsFor(latest.onGlp1).filterIsInstance<Question.Choice>().mapNotNull { q ->
        val answer = latest.answers[q.key] as? Answer.Choice ?: return@mapNotNull null
        val state = states[q.key] ?: return@mapNotNull null
        val label = q.options.firstOrNull { it.value == answer.value }?.label ?: return@mapNotNull null
        KeepingRow(q.key, q.label, label, state)
    }

/** Patient app voice: warm, curious, never judging. No advice on symptoms or doses. */
object FeedbackTexts {
    const val PICK_ONE = "Escolhe uma opção."
    const val PICK_DAYS = "Escolhe de 0 a 7 dias."
    const val PICK_MANY = "Escolhe pelo menos uma opção."
    const val CHECK_NUMBER = "Confirma este valor."
    const val FORM_PROBLEMS = "Falta responder a algumas perguntas. Estão assinaladas em baixo."
    const val SENT = "Enviado! O teu feedback chegou à tua nutricionista."
    const val ALREADY_SENT = "Já enviaste o feedback desta semana. O próximo abre no teu próximo dia de feedback."
    const val NO_FIRST_CONSULT = "O teu feedback abre oito dias depois da primeira consulta. A tua nutricionista ainda não registou essa data."
    const val MEASUREMENTS_NOT_SAVED = "O teu feedback foi enviado. O peso e o perímetro não chegaram às tuas medições, mas a tua nutricionista vê-os no feedback."
    fun opensOn(day: LocalDate) = "O teu primeiro feedback abre a ${dayLabel(day)}, oito dias depois da primeira consulta."
    const val NO_FEEDBACK_YET = "Quando enviares o teu primeiro feedback, vês aqui os comportamentos que estás a manter."
    const val REPLY_TITLE = "A resposta da tua nutricionista"
    const val NO_PROFILE = "Não encontrámos a tua conta. Fala com a tua nutricionista."
}
