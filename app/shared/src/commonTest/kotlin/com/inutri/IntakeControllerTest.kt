package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Behaves like the INU-101 functions: a draft while open, submitted once. Made-up answers only. */
private class FakeIntake : IntakeRepository {
    var open = true
    var submitted = false
    var draft = JsonObject(emptyMap())
    var fail = false
    /** The server submits but the reply is lost on the way. */
    var loseReply = false
    var saves = 0

    override suspend fun status(): IntakeStatus {
        if (fail) throw HomeException()
        val isOpen = open && !submitted
        return IntakeStatus(isOpen, if (isOpen) intakeFromJson(draft) else IntakeAnswers(), submitted)
    }

    override suspend fun save(answers: JsonObject): Boolean {
        if (fail) throw HomeException()
        if (!open || submitted) return false
        saves++
        draft = answers
        return true
    }

    override suspend fun submit(): Boolean {
        if (fail) throw HomeException()
        if (!open || submitted) return false
        submitted = true
        if (loseReply) throw HomeException()
        return true
    }
}

class IntakeControllerTest {
    private val repository = FakeIntake()
    private val controller = newController()
    private val state get() = controller.state.value

    private fun newController() = IntakeController(repository) { LocalDate.parse("2026-12-14") }

    @Test
    fun theCardShowsOnlyWhileTheQuestionnaireIsOpen() = runTest {
        controller.load()
        assertTrue(state.open)
        repository.open = false
        controller.load()
        assertFalse(state.open)
    }

    @Test
    fun inicioStaysQuietWhenItFails() = runTest {
        repository.fail = true
        controller.load()
        assertFalse(state.open)
        assertNull(state.notice)
    }

    @Test
    fun savesHalfwayAndContinuesLater() = runTest {
        controller.open()
        controller.addMeal("Almoço")
        controller.writeMeal(0) { it.copy(time = "13h", foods = "Sopa") }
        controller.next()
        controller.write(IntakeField.Snacks, "Fruta")
        assertTrue(controller.leave())

        val later = newController()
        later.open()
        assertEquals(IntakeStep.BetweenMeals, later.state.value.step)
        assertEquals("Fruta", later.state.value.answers.fields[IntakeField.Snacks])
        assertEquals(IntakeMeal("Almoço", "13:00", foods = "Sopa"), later.state.value.answers.meals.single())
    }

    @Test
    fun anUnchangedStepIsNotSavedAgain() = runTest {
        controller.open()
        controller.next()
        controller.next()
        controller.previous()
        assertEquals(0, repository.saves)
        assertEquals(IntakeStep.BetweenMeals, state.step)
    }

    @Test
    fun whenSavingFailsSheStaysWithHerAnswers() = runTest {
        controller.open()
        controller.addMeal("Jantar")
        repository.fail = true
        controller.next()
        assertEquals(IntakeStep.UsualDay, state.step)
        assertEquals(IntakeTexts.SAVE_FAILED, state.notice?.text)
        assertFalse(state.canLeaveUnsaved)
        assertFalse(controller.leave())
        assertTrue(state.canLeaveUnsaved)
        assertEquals("Jantar", state.answers.meals.single().name)
        repository.fail = false
        assertTrue(controller.leave())
    }

    @Test
    fun aWrongHourIsAskedAgainBeforeSaving() = runTest {
        controller.open()
        controller.addMeal("Almoço")
        controller.writeMeal(0) { it.copy(time = "tarde") }
        controller.openMeal(null)
        controller.next()
        assertEquals(IntakeStep.UsualDay, state.step)
        assertEquals(0, state.openMeal)
        assertEquals(setOf(0), state.problems.mealTimes)
        assertEquals(0, repository.saves)
        controller.writeMeal(0) { it.copy(time = "13:30") }
        assertFalse(state.problems.any)
        controller.next()
        assertEquals(IntakeStep.BetweenMeals, state.step)
    }

    @Test
    fun mealsAreAddedInOrderAndRemoved() = runTest {
        controller.open()
        controller.addMeal("Jantar")
        controller.addMeal("Almoço")
        assertEquals(listOf("Almoço", "Jantar"), state.answers.meals.map { it.name })
        assertEquals(0, state.openMeal)
        controller.removeMeal(0)
        assertEquals(listOf("Jantar"), state.answers.meals.map { it.name })
        repeat(20) { controller.addMeal("") }
        assertEquals(MAX_INTAKE_MEALS, state.answers.meals.size)
    }

    @Test
    fun sendsOnceAndForgetsTheAnswers() = runTest {
        controller.open()
        controller.write(IntakeField.Goals, "Mais energia")
        controller.send()
        assertTrue(repository.submitted)
        assertEquals("""{"motivation_goals":{"goals":"Mais energia"}}""", repository.draft.toString())
        assertTrue(state.submitted)
        assertFalse(state.open)
        assertTrue(state.answers.isBlank)
        controller.load()
        assertFalse(state.open)
    }

    @Test
    fun anEmptyQuestionnaireIsNotSent() = runTest {
        controller.open()
        controller.write(IntakeField.Goals, "  ")
        controller.send()
        assertFalse(repository.submitted)
        assertEquals(IntakeTexts.NOTHING_WRITTEN, state.notice?.text)
    }

    @Test
    fun aLostReplyStillEndsAsSent() = runTest {
        controller.open()
        controller.write(IntakeField.Goals, "Mais energia")
        repository.loseReply = true
        controller.send()
        assertEquals(IntakeTexts.SEND_FAILED, state.notice?.text)
        assertFalse(state.busy)
        controller.send()
        assertTrue(state.submitted)
    }

    @Test
    fun aQuestionnaireClosedMeanwhileSaysSo() = runTest {
        controller.open()
        controller.write(IntakeField.Goals, "Mais energia")
        repository.open = false
        controller.next()
        controller.send()
        assertFalse(state.open)
        assertEquals(IntakeTexts.CLOSED, state.notice?.text)
    }

    @Test
    fun withoutInternetItOffersToTryAgain() = runTest {
        repository.fail = true
        controller.open()
        assertEquals(Notice(IntakeTexts.LOAD_FAILED, true), state.notice)
        assertFalse(state.loading)
        repository.fail = false
        controller.open()
        assertTrue(state.open)
        assertNull(state.notice)
    }

    @Test
    fun signingOutForgetsHerAnswers() = runTest {
        controller.open()
        controller.write(IntakeField.Goals, "Mais energia")
        controller.reset()
        assertEquals(IntakeUiState(), state)
    }
}
