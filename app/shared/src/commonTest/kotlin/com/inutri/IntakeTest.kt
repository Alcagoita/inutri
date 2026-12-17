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
class IntakeTest {
    private val today = LocalDate.parse("2026-12-14")

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun asksExactlyTheQuestionsOfTheDataModel() {
        // intake_keys() in the INU-101 migration: any other key is refused by the database.
        val expected = mapOf(
            "medication" to setOf("medication", "supplements", "glp1_name", "glp1_since", "glp1_effects"),
            "allergies" to setOf("allergies", "intolerances"),
            "weight_history" to setOf("history"),
            "eating_habits" to setOf("meal_times", "appetite", "preferences", "aversions"),
            "usual_day" to setOf("snacks", "weekend"),
            "lifestyle" to setOf("sleep", "physical_activity"),
            "motivation_goals" to setOf("goals"),
        )
        assertEquals(expected, IntakeField.entries.groupBy({ it.section }, { it.key }).mapValues { it.value.toSet() })
    }

    @Test
    fun everyQuestionIsInOneStep() {
        assertEquals(IntakeField.entries.toList(), IntakeStep.entries.flatMap { it.fields }.sortedBy { it.ordinal })
    }

    @Test
    fun writesOnlyWhatSheFilledInTheDatabaseShape() {
        val answers = IntakeAnswers(
            mapOf(
                IntakeField.Sleep to " Sete horas ", IntakeField.PhysicalActivity to "  ",
                IntakeField.Glp1Since to "5/9/2026", IntakeField.Goals to "Mais energia",
            ),
            listOf(IntakeMeal("Almoço", "13h", "Trabalho", "Sopa e arroz"), IntakeMeal()),
        )
        assertEquals(
            json(
                """{"medication":{"glp1_since":"2026-09-05"},"lifestyle":{"sleep":"Sete horas"},"motivation_goals":{"goals":"Mais energia"},
                "usual_day_meals":[{"name":"Almoço","time":"13:00","place":"Trabalho","foods":"Sopa e arroz"}]}""",
            ),
            intakeToJson(answers),
        )
        assertEquals(JsonObject(emptyMap()), intakeToJson(IntakeAnswers()))
    }

    @Test
    fun readsHerDraftBackTheSame() {
        val draft = json(
            """{"medication":{"glp1_since":"2026-09-05"},"usual_day":{"snacks":"Fruta"},"usual_day_meals":[{"name":"Jantar","time":"20:30","drinks":"Água"}]}""",
        )
        val answers = intakeFromJson(draft)
        assertEquals("05/09/2026", answers.fields[IntakeField.Glp1Since])
        assertEquals(IntakeMeal("Jantar", "20:30", drinks = "Água"), answers.meals.single())
        assertEquals(draft, intakeToJson(answers))
    }

    @Test
    fun readsTheServerStatus() {
        assertEquals(IntakeStatus(false, IntakeAnswers(), false), intakeStatusOf(json("""{"open":false,"answers":null,"submitted_at":null}""")))
        assertEquals(IntakeStatus(false, IntakeAnswers(), true), intakeStatusOf(json("""{"open":false,"answers":null,"submitted_at":"2026-12-14T10:00:00+00:00"}""")))
        val open = intakeStatusOf(json("""{"open":true,"answers":{"lifestyle":{"sleep":"Bem"}},"submitted_at":null}"""))
        assertTrue(open.open)
        assertEquals("Bem", open.answers.fields[IntakeField.Sleep])
    }

    @Test
    fun understandsHoursAsPeopleWriteThem() {
        for (text in listOf("7:30", "07:30", "7h30", "7.30", " 7 h 30 ", "7H30")) assertEquals("07:30", parseHour(text), text)
        assertEquals("07:00", parseHour("7"))
        assertEquals("07:00", parseHour("7h"))
        for (text in listOf("", "24:00", "7:60", "de manhã", "7:3")) assertNull(parseHour(text), text)
    }

    @Test
    fun understandsDates() {
        for (text in listOf("5/9/2026", "05-09-2026", "05.09.2026", "5 9 2026")) assertEquals(LocalDate.parse("2026-09-05"), parseDay(text), text)
        for (text in listOf("", "31/02/2026", "09/2026", "2026-09-05", "5/13/2026", "5/9/26", "1/1/0001")) assertNull(parseDay(text), text)
    }

    @Test
    fun pointsAtWhatTheDatabaseWouldRefuse() {
        fun since(text: String) = intakeProblems(IntakeAnswers(mapOf(IntakeField.Glp1Since to text)), today).since
        assertNull(since(""))
        assertNull(since("14/12/2026"))
        assertEquals(IntakeTexts.CHECK_DAY, since("setembro"))
        assertEquals(IntakeTexts.FUTURE_DAY, since("15/12/2026"))
        val meals = IntakeAnswers(meals = listOf(IntakeMeal("Almoço", "13h"), IntakeMeal("Jantar", "tarde"), IntakeMeal("Ceia")))
        assertEquals(setOf(1), intakeProblems(meals, today).mealTimes)
        assertFalse(intakeProblems(IntakeAnswers(), today).any)
    }

    @Test
    fun mealsGoToTheirPlaceInTheDay() {
        val meals = listOf(IntakeMeal("pequeno-almoço"), IntakeMeal("Almoço"), IntakeMeal("Jantar"))
        assertEquals(listOf("Meio da manhã", "Lanche", "Ceia"), missingMeals(meals))
        assertEquals(1, mealPosition(meals, "Meio da manhã"))
        assertEquals(2, mealPosition(meals, "Lanche"))
        assertEquals(3, mealPosition(meals, "Ceia"))
        assertEquals(3, mealPosition(meals, ""))
        assertEquals(0, mealPosition(emptyList(), "Almoço"))
    }

    @Test
    fun aClosedMealShowsWhatSheWrote() {
        assertEquals("8:00 · Em casa · Pão com queijo", mealLine(IntakeMeal("Pequeno-almoço", "8:00", "Em casa", "Pão\ncom queijo")))
        assertEquals("", mealLine(IntakeMeal("Ceia")))
    }

    @Test
    fun continuesAtTheLastStepSheWroteIn() {
        assertEquals(IntakeStep.UsualDay, resumeStep(IntakeAnswers()))
        assertEquals(IntakeStep.UsualDay, resumeStep(IntakeAnswers(meals = listOf(IntakeMeal("Almoço")))))
        assertEquals(IntakeStep.Tastes, resumeStep(IntakeAnswers(mapOf(IntakeField.Snacks to "Fruta", IntakeField.Aversions to "Fígado"))))
    }

    @Test
    fun theLongestQuestionnaireFitsTheDatabaseLimit() {
        // intake_answers_ok refuses more than 100 000 bytes; "€" takes three, the most a character can take here.
        val long = "€".repeat(MAX_INTAKE_TEXT)
        val short = "€".repeat(MAX_INTAKE_SHORT)
        val answers = IntakeAnswers(
            IntakeField.entries.associateWith { if (it == IntakeField.Glp1Since) "05/09/2026" else long },
            List(MAX_INTAKE_MEALS) { IntakeMeal(short, "13:00", short, long, short) },
        )
        assertTrue(intakeToJson(answers).toString().encodeToByteArray().size < 100_000)
    }
}
