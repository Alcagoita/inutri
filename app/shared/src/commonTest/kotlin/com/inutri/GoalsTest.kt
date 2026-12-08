package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up goals only (INU-92). */
class GoalsTest {
    private fun day(text: String) = LocalDate.parse(text)
    private fun goal(date: String, text: String, position: Int = 0, review: FeedbackState? = null, reviewedOn: String? = null) =
        ConsultGoal(day(date), text, position, review, reviewedOn?.let(::day))

    @Test
    fun noGoalsIsEmpty() {
        val view = goalsView(emptyList())
        assertTrue(view.isEmpty)
        assertNull(view.current)
    }

    @Test
    fun theLatestConsultsOpenGoalsAreOnTopInTheProfessionalsOrder() {
        val view = goalsView(
            listOf(
                goal("2026-12-07", "Caminhar 20 minutos", position = 1),
                goal("2026-12-07", "Comer devagar", position = 0),
                goal("2026-11-23", "Beber água ao acordar", review = FeedbackState.CorreuBem, reviewedOn = "2026-12-07"),
            ),
        )
        assertEquals(day("2026-12-07"), view.current?.consultDate)
        assertEquals(listOf("Comer devagar", "Caminhar 20 minutos"), view.current?.goals?.map { it.text })
        assertEquals(listOf(day("2026-11-23")), view.earlier.map { it.consultDate })
    }

    @Test
    fun earlierGoalsGoByConsultFromTheNewestWithTheirReview() {
        val view = goalsView(
            listOf(
                goal("2026-10-26", "Pequeno-almoço todos os dias", review = FeedbackState.AConstruir, reviewedOn = "2026-11-09"),
                goal("2026-11-09", "Fruta ao lanche", review = FeedbackState.FicouParaAProxima, reviewedOn = "2026-11-23"),
                goal("2026-11-23", "Comer devagar"),
            ),
        )
        assertEquals(listOf(day("2026-11-09"), day("2026-10-26")), view.earlier.map { it.consultDate })
        assertEquals(FeedbackState.FicouParaAProxima, view.earlier.first().goals.single().review)
    }

    @Test
    fun whenTheLatestGoalsAreAllReviewedNothingIsCurrent() {
        val view = goalsView(listOf(goal("2026-11-23", "Comer devagar", review = FeedbackState.CorreuBem, reviewedOn = "2026-12-07")))
        assertNull(view.current)
        assertEquals("Comer devagar", view.earlier.single().goals.single().text)
    }

    @Test
    fun reviewValuesFromTheDatabase() {
        assertEquals(FeedbackState.CorreuBem, goalReviewOf("went_well"))
        assertEquals(FeedbackState.AConstruir, goalReviewOf("building"))
        assertEquals(FeedbackState.FicouParaAProxima, goalReviewOf("next_time"))
        assertNull(goalReviewOf(null))
        assertNull(goalReviewOf("failed"))
    }

    @Test
    fun readsAConsultGoalsRow() {
        val row = Json.parseToJsonElement(
            """{"consult_date":"2026-11-23","text":" Comer devagar ","position":2,"review":"building","reviewed_on":"2026-12-07"}""",
        ).jsonObject
        assertEquals(goal("2026-11-23", "Comer devagar", 2, FeedbackState.AConstruir, "2026-12-07"), consultGoalOf(row))
    }

    @Test
    fun aRowWithoutTextOrDateIsLeftOut() {
        assertNull(consultGoalOf(Json.parseToJsonElement("""{"consult_date":"2026-11-23","text":"  "}""").jsonObject))
        assertNull(consultGoalOf(Json.parseToJsonElement("""{"text":"Comer devagar"}""").jsonObject))
    }

    @Test
    fun warmDateLines() {
        assertEquals("Combinámos na consulta de 7 de dezembro", GoalTexts.agreedOn(day("2026-12-07")))
        assertEquals("Da consulta de 23 de novembro", GoalTexts.fromConsult(day("2026-11-23")))
    }
}
