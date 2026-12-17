package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up answers only. */
class FeedbackTest {
    private fun date(text: String) = LocalDate.parse(text)
    private fun week(start: String, end: String) = FeedbackWeek(date(start), date(end))

    // --- Questions ---------------------------------------------------------

    @Test
    fun glp1GroupHasProteinAndSymptomsInTheDecidedOrder() {
        val keys = questionsFor(onGlp1 = true).map { it.key }
        assertEquals(
            listOf("fome", "energia", "sono", "agua_dias", "atividade_dias", "adesao_dias", "proteina_dias", "sintomas",
                "dificuldade", "o_que_correu_bem", "melhorar", "peso", "perimetro", "mensagem"),
            keys,
        )
    }

    @Test
    fun otherGroupHasOffPlanAndStressNotSymptoms() {
        val keys = questionsFor(onGlp1 = false).map { it.key }
        assertTrue("fora_plano_dias" in keys && "stress" in keys)
        assertFalse("sintomas" in keys || "proteina_dias" in keys)
    }

    @Test
    fun weightAndWaistComeLastBeforeTheMessage() {
        val keys = questionsFor(onGlp1 = false).map { it.key }
        assertEquals(listOf("peso", "perimetro", "mensagem"), keys.takeLast(3))
    }

    @Test
    fun theWaistQuestionIsCalledPerimetroDaCinturaAndKeepsItsKey() {
        for (onGlp1 in listOf(true, false)) {
            val waist = questionsFor(onGlp1).single { it.key == "perimetro" }
            assertEquals("Perímetro da cintura", waist.label)
        }
        assertEquals("Não encontrámos a tua conta. Fala com a tua nutricionista.", FeedbackTexts.NO_PROFILE)
    }

    // --- Week --------------------------------------------------------------

    @Test
    fun theFirstFeedbackDayIsEightDaysAfterTheFirstConsult() {
        assertEquals(date("2026-12-10"), firstFeedbackDay(date("2026-12-02")))
    }

    @Test
    fun beforeTheFirstFeedbackDayNothingIsOpen() {
        assertNull(openFeedbackWeek(date("2026-12-02"), date("2026-12-02")))
        assertNull(openFeedbackWeek(date("2026-12-09"), date("2026-12-02")))
    }

    @Test
    fun aWeekOpensOnItsFeedbackDayAndStaysOpenUntilTheNext() {
        // First consult 2 Dec: week 3–9 Dec, open 10–16 Dec; then week 10–16 Dec, open from 17 Dec.
        assertEquals(week("2026-12-03", "2026-12-09"), openFeedbackWeek(date("2026-12-10"), date("2026-12-02")))
        assertEquals(week("2026-12-03", "2026-12-09"), openFeedbackWeek(date("2026-12-16"), date("2026-12-02")))
        assertEquals(week("2026-12-10", "2026-12-16"), openFeedbackWeek(date("2026-12-17"), date("2026-12-02")))
    }

    @Test
    fun weeksKeepCountingFromTheFirstConsultAcrossMonthsAndYears() {
        // 20 weeks later, across the new year.
        assertEquals(week("2027-04-22", "2027-04-28"), openFeedbackWeek(date("2027-04-30"), date("2026-12-02")))
    }

    @Test
    fun onlyNewWeightAndWaistGoToTheMeasurements() {
        val answers = mapOf("peso" to Answer.Number(81.5), "perimetro" to Answer.Number(92.0), "agua_dias" to Answer.Days(4))
        assertEquals(mapOf("peso" to 81.5, "perimetro" to 92.0), newMeasurements(answers, emptyMap()))
        assertEquals(mapOf("perimetro" to 92.0), newMeasurements(answers, mapOf("peso" to 81.5, "perimetro" to 93.0)))
        assertEquals(emptyMap(), newMeasurements(mapOf("agua_dias" to Answer.Days(4)), emptyMap()))
    }

    @Test
    fun measurementRowsArePendingAndHers() {
        val rows = measurementRows("p1", date("2026-12-10"), mapOf("peso" to 81.5, "perimetro" to 92.0))
        assertEquals(
            listOf(
                """{"patient_id":"p1","measured_on":"2026-12-10","kind":"weight","value":81.5,"unit":"kg","recorded_by":"patient","status":"pending"}""",
                """{"patient_id":"p1","measured_on":"2026-12-10","kind":"waist","value":92.0,"unit":"cm","recorded_by":"patient","status":"pending"}""",
            ),
            rows.map { it.toString() },
        )
    }

    // --- Trends ------------------------------------------------------------

    @Test
    fun aBetterWeekSaysByHowMuch() {
        assertEquals("Mantiveste 4 dias, mais 1 do que na semana passada.", trendText("agua_dias", 4, 3))
    }

    @Test
    fun theSameWeekSaysSo() {
        assertEquals("Mantiveste 5 dias, tal como na semana passada.", trendText("adesao_dias", 5, 5))
    }

    @Test
    fun aHarderWeekOnlyRecallsLastWeekNeverFailed() {
        val text = trendText("atividade_dias", 2, 4)
        assertEquals("Mantiveste 2 dias (na semana passada: 4 dias).", text)
        assertFalse(text.contains("falh", ignoreCase = true) || text.contains("menos"))
    }

    @Test
    fun theFirstWeekHasNoComparison() {
        assertEquals("Mantiveste 1 dia.", trendText("agua_dias", 1, null))
        assertEquals("Esta semana ficou para a próxima.", trendText("agua_dias", 0, null))
    }

    @Test
    fun offPlanIsBetterWithFewerDays() {
        assertEquals("Fora do plano em 2 dias, menos 1 do que na semana passada.", trendText("fora_plano_dias", 2, 3))
        assertEquals("Fora do plano em 3 dias (na semana passada: 1 dia).", trendText("fora_plano_dias", 3, 1))
        assertEquals("Nenhum dia fora do plano, tal como na semana passada.", trendText("fora_plano_dias", 0, 0))
    }

    @Test
    fun keepingComparesOnlyWithTheWeekRightBefore() {
        val latest = SentFeedback(week("2026-11-23", "2026-11-29"), false, mapOf("agua_dias" to Answer.Days(4)), null)
        val lastWeek = SentFeedback(week("2026-11-16", "2026-11-22"), false, mapOf("agua_dias" to Answer.Days(3)), null)
        val longAgo = SentFeedback(week("2026-11-02", "2026-11-08"), false, mapOf("agua_dias" to Answer.Days(3)), null)

        val rows = keepingRows(latest, lastWeek, mapOf("agua_dias" to FeedbackState.AConstruir))
        assertEquals("Mantiveste 4 dias, mais 1 do que na semana passada.", rows.single().text)
        assertEquals(FeedbackState.AConstruir, rows.single().state)

        assertEquals("Mantiveste 4 dias.", keepingRows(latest, longAgo, emptyMap()).single().text)
    }

    @Test
    fun choiceRowsShowTheAnswerWithItsState() {
        val latest = SentFeedback(
            week("2026-11-23", "2026-11-29"), true,
            mapOf("energia" to Answer.Choice("boa"), "fome" to Answer.Choice("alto")), null,
        )
        val rows = choiceRows(latest, mapOf("energia" to FeedbackState.CorreuBem, "fome" to null))
        // Hunger has no state in the database (no "worse" end decided), so it is not shown.
        assertEquals(listOf("Energia" to "Boa"), rows.map { it.label to it.text })
    }

    // --- Answers -----------------------------------------------------------

    @Test
    fun behavioursAreRequiredTextsAndMeasurementsAreNot() {
        val questions = questionsFor(onGlp1 = true)
        val problems = answerProblems(questions, mapOf("fome" to Answer.Choice("baixo"), "agua_dias" to Answer.Days(9)))
        assertEquals(FeedbackTexts.PICK_DAYS, problems["agua_dias"])
        assertEquals(FeedbackTexts.PICK_MANY, problems["sintomas"])
        assertNull(problems["fome"])
        assertNull(problems["dificuldade"])
        assertNull(problems["peso"])
    }

    @Test
    fun aWeightOutsideTheRangeIsChecked() {
        val questions = questionsFor(onGlp1 = false)
        assertEquals(FeedbackTexts.CHECK_NUMBER, answerProblems(questions, mapOf("peso" to Answer.Number(824.0)))["peso"])
    }

    @Test
    fun noneOfTheseClearsTheOtherSymptoms() {
        val symptoms = questionsFor(onGlp1 = true).filterIsInstance<Question.Many>().single()
        assertEquals(setOf("nenhum"), toggle(symptoms, setOf("nauseas", "refluxo"), "nenhum"))
        assertEquals(setOf("refluxo"), toggle(symptoms, setOf("nenhum"), "refluxo"))
        assertEquals(setOf("refluxo"), toggle(symptoms, setOf("nauseas", "refluxo"), "nauseas"))
    }

    @Test
    fun measurementsAcceptACommaAndKeepOneDecimal() {
        assertEquals(82.4, parseMeasurement(" 82,43 "))
        assertNull(parseMeasurement("oitenta"))
        assertEquals("82,4", measurementText(82.4))
        assertEquals("95", measurementText(95.0))
    }

    @Test
    fun answersGoToJsonAndBack() {
        val answers = mapOf(
            "energia" to Answer.Choice("media"),
            "agua_dias" to Answer.Days(5),
            "sintomas" to Answer.Many(setOf("refluxo", "nauseas")),
            "dificuldade" to Answer.Text("  Jantares fora  "),
            "melhorar" to Answer.Text("   "),
            "peso" to Answer.Number(82.4),
        )
        val json = answersToJson(answers)
        assertEquals(
            """{"energia":"media","agua_dias":5,"sintomas":["nauseas","refluxo"],"dificuldade":"Jantares fora","peso":82.4}""",
            json.toString(),
        )
        val back = answersFromJson(json, questionsFor(onGlp1 = true))
        assertEquals(Answer.Days(5), back["agua_dias"])
        assertEquals(Answer.Many(setOf("nauseas", "refluxo")), back["sintomas"])
        assertEquals(Answer.Text("Jantares fora"), back["dificuldade"])
        assertNull(back["melhorar"])
    }

    @Test
    fun onlyDaysAndChoicesGoToFeedbackState() {
        assertEquals("4", stateInput(Answer.Days(4)))
        assertEquals("bem", stateInput(Answer.Choice("bem")))
        assertNull(stateInput(Answer.Text("x")))
    }

    @Test
    fun readsTheStatesTheDatabaseReturns() {
        assertEquals(FeedbackState.CorreuBem, feedbackStateOf("\"correu_bem\""))
        assertEquals(FeedbackState.FicouParaAProxima, feedbackStateOf("ficou_para_a_proxima"))
        assertNull(feedbackStateOf("null"))
    }

    // --- Rows from the server -----------------------------------------------

    private fun row(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

    @Test
    fun aDraftWithoutSubmittedAtIsNotASentFeedback() {
        assertNull(sentFeedbackOf(row("""{"week_start":"2026-11-23","week_end":"2026-11-29","on_glp1":false,"answers":{},"submitted_at":null}""")))
        val sent = sentFeedbackOf(
            row("""{"week_start":"2026-11-23","week_end":"2026-11-29","on_glp1":false,"answers":{"agua_dias":4},"submitted_at":"2026-11-29T10:00:00Z","reply":"Boa semana!"}"""),
        )
        assertEquals(Answer.Days(4), sent?.answers?.get("agua_dias"))
        assertEquals("Boa semana!", sent?.reply)
    }

    @Test
    fun prefillTakesTheNewestWeightAndWaist() {
        val rows = listOf(
            row("""{"kind":"weight","value":81.9,"measured_on":"2026-12-02"}"""),
            row("""{"kind":"weight","value":82.4,"measured_on":"2026-11-30"}"""),
            row("""{"kind":"waist","value":"94.0","measured_on":"2026-11-30"}"""),
        )
        assertEquals(mapOf("peso" to 81.9, "perimetro" to 94.0), latestMeasurements(rows))
    }

    @Test
    fun weekLabelIsShortPortuguese() {
        assertEquals("Semana de 30 nov a 6 dez", weekLabel(week("2026-11-30", "2026-12-06")))
    }
}
