package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/*
 * "Os teus objetivos" in Hábitos (INU-92, decided in INU-89). The goals the professional set at each consult
 * (table consult_goals), read only. The consult notes (clinical_notes) are never read by the app.
 */

/** One goal of one consult. [review] and [reviewedOn] stay empty until the professional reviews it at a later consult. */
data class ConsultGoal(
    val consultDate: LocalDate,
    val text: String,
    val position: Int,
    val review: FeedbackState? = null,
    val reviewedOn: LocalDate? = null,
)

/** The goals of one consult, in the professional's order. */
data class GoalGroup(val consultDate: LocalDate, val goals: List<ConsultGoal>)

/**
 * What the app shows: [current] are the goals of the latest consult still open (not reviewed yet), on top;
 * [earlier] are every other goal, by consult from the newest, each with how it went when reviewed.
 */
data class GoalsView(val current: GoalGroup?, val earlier: List<GoalGroup>) {
    val isEmpty: Boolean get() = current == null && earlier.isEmpty()
}

fun goalsView(goals: List<ConsultGoal>): GoalsView {
    val latest = goals.maxOfOrNull { it.consultDate } ?: return GoalsView(null, emptyList())
    val open = goals.filter { it.consultDate == latest && it.review == null }
    val rest = goals - open.toSet()
    val current = open.takeIf { it.isNotEmpty() }?.let { GoalGroup(latest, it.sortedBy(ConsultGoal::position)) }
    val earlier = rest.groupBy { it.consultDate }.entries.sortedByDescending { it.key }
        .map { (date, list) -> GoalGroup(date, list.sortedBy(ConsultGoal::position)) }
    return GoalsView(current, earlier)
}

/** What consult_goals.review holds: went_well, building or next_time. Any other value is no review. */
fun goalReviewOf(value: String?): FeedbackState? = when (value) {
    "went_well" -> FeedbackState.CorreuBem
    "building" -> FeedbackState.AConstruir
    "next_time" -> FeedbackState.FicouParaAProxima
    else -> null
}

/** A consult_goals row (text, consult_date, position, review, reviewed_on). */
fun consultGoalOf(row: JsonObject): ConsultGoal? {
    fun string(key: String) = (row[key] as? JsonPrimitive)?.contentOrNull
    val date = string("consult_date")?.let(LocalDate::parse) ?: return null
    val text = string("text")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val review = goalReviewOf(string("review"))
    return ConsultGoal(
        consultDate = date,
        text = text,
        position = (row["position"] as? JsonPrimitive)?.intOrNull ?: 0,
        review = review,
        reviewedOn = if (review == null) null else string("reviewed_on")?.let(LocalDate::parse),
    )
}

/** Patient app voice: warm and encouraging. Never advice. */
object GoalTexts {
    const val TITLE = "Os teus objetivos"
    const val EARLIER = "Objetivos anteriores"
    const val EMPTY = "Na próxima consulta vamos definir juntas os teus objetivos."

    /** "Combinámos na consulta de 7 de dezembro". */
    fun agreedOn(day: LocalDate) = "Combinámos na consulta de ${dayMonthLabel(day)}"

    /** "Da consulta de 23 de novembro". */
    fun fromConsult(day: LocalDate) = "Da consulta de ${dayMonthLabel(day)}"
}
