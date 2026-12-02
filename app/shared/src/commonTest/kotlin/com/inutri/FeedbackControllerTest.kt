package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up patient and answers only. */
private class FakeFeedback : FeedbackRepository {
    var profile: PatientProfile? = PatientProfile("p1", onGlp1 = false, feedbackWeekday = 0)
    val sent = mutableListOf<SentFeedback>()
    var measurements = mapOf<String, Double>()
    var failSend: FeedbackFailure? = null
    var sends = 0

    override suspend fun profile() = profile
    override suspend fun sent(patientId: String) = sent.sortedByDescending { it.week.start }
    override suspend fun measurements(patientId: String, week: FeedbackWeek) = measurements
    override suspend fun send(patientId: String, week: FeedbackWeek, onGlp1: Boolean, answers: Map<String, Answer>) {
        sends++
        failSend?.let { throw FeedbackException(it) }
        sent += SentFeedback(week, onGlp1, answers, null)
    }
    override suspend fun states(inputs: Map<String, String>) = inputs.mapValues { (_, v) ->
        when (v.toIntOrNull()) {
            null -> null
            in 5..7 -> FeedbackState.CorreuBem
            in 3..4 -> FeedbackState.AConstruir
            else -> FeedbackState.FicouParaAProxima
        }
    }
}

class FeedbackControllerTest {
    private val repository = FakeFeedback()
    // Wednesday 2 December 2026; feedback day Sunday → week 30 Nov – 6 Dec.
    private val controller = FeedbackController(repository) { LocalDate.parse("2026-12-02") }
    private val state get() = controller.state.value
    private val thisWeek = FeedbackWeek(LocalDate.parse("2026-11-30"), LocalDate.parse("2026-12-06"))

    private fun answerBehaviours() {
        controller.choose("fome", "equilibrado")
        controller.choose("energia", "boa")
        controller.choose("sono", "bem")
        controller.setDays("agua_dias", 4)
        controller.setDays("atividade_dias", 3)
        controller.setDays("adesao_dias", 5)
        controller.setDays("fora_plano_dias", 2)
        controller.choose("stress", "as_vezes")
    }

    @Test
    fun opensTheFormForHerGroupAndWeek() = runTest {
        controller.open(FeedbackPage.Form)
        assertEquals(thisWeek, state.week)
        assertTrue(state.questions.any { it.key == "fora_plano_dias" })
        assertFalse(state.sentThisWeek)
    }

    @Test
    fun prefillsWeightAndWaistRecordedThisWeek() = runTest {
        repository.measurements = mapOf("peso" to 82.4)
        controller.open(FeedbackPage.Form)
        assertEquals(Answer.Number(82.4), state.answers["peso"])
        assertEquals("82,4", state.numberTexts["peso"])
    }

    @Test
    fun doesNotSendWithMissingBehaviours() = runTest {
        controller.open(FeedbackPage.Form)
        controller.choose("energia", "boa")
        controller.send()
        assertEquals(0, repository.sends)
        assertEquals(FeedbackTexts.PICK_ONE, state.problems["fome"])
        assertTrue(state.notice!!.problem)
    }

    @Test
    fun aMistypedWeightIsCheckedBeforeSending() = runTest {
        controller.open(FeedbackPage.Form)
        answerBehaviours()
        controller.writeNumber("peso", "oitenta")
        controller.send()
        assertEquals(0, repository.sends)
        assertEquals(FeedbackTexts.CHECK_NUMBER, state.problems["peso"])
    }

    @Test
    fun sendingShowsWhatSheIsKeeping() = runTest {
        repository.sent += SentFeedback(
            FeedbackWeek(LocalDate.parse("2026-11-23"), LocalDate.parse("2026-11-29")), false,
            mapOf("agua_dias" to Answer.Days(3)), "Que bom ver a água a subir!",
        )
        controller.open(FeedbackPage.Form)
        answerBehaviours()
        controller.send()

        assertEquals(1, repository.sends)
        assertEquals(FeedbackPage.Keeping, state.page)
        assertTrue(state.sentThisWeek)
        assertEquals(FeedbackTexts.SENT, state.notice?.text)
        val water = state.keeping.first { it.key == "agua_dias" }
        assertEquals("Mantiveste 4 dias, mais 1 do que na semana passada.", water.text)
        assertEquals(FeedbackState.AConstruir, water.state)
        assertEquals("Que bom ver a água a subir!", state.reply)
    }

    @Test
    fun oneFeedbackPerWeek() = runTest {
        repository.sent += SentFeedback(thisWeek, false, mapOf("agua_dias" to Answer.Days(6)), null)
        controller.open(FeedbackPage.Form)
        assertTrue(state.sentThisWeek)
        assertEquals(FeedbackTexts.ALREADY_SENT, state.notice?.text)
        controller.send()
        assertEquals(0, repository.sends)
    }

    @Test
    fun aSecondSendFromAnotherPhoneIsTakenAsAlreadySent() = runTest {
        controller.open(FeedbackPage.Form)
        answerBehaviours()
        repository.failSend = FeedbackFailure.AlreadySent
        controller.send()
        assertTrue(state.sentThisWeek)
        assertEquals(FeedbackTexts.ALREADY_SENT, state.notice?.text)
    }

    @Test
    fun withoutInternetTheAnswersStay() = runTest {
        controller.open(FeedbackPage.Form)
        answerBehaviours()
        repository.failSend = FeedbackFailure.Network
        controller.send()
        assertEquals(Texts.NETWORK, state.notice?.text)
        assertEquals(Answer.Days(4), state.answers["agua_dias"])
        assertFalse(state.busy)
    }

    @Test
    fun keepingBeforeAnyFeedbackIsEmpty() = runTest {
        controller.open(FeedbackPage.Keeping)
        assertTrue(state.keeping.isEmpty())
        assertNull(state.reply)
    }

    @Test
    fun withoutHerRowSheIsToldWhoToAsk() = runTest {
        repository.profile = null
        controller.open(FeedbackPage.Form)
        assertEquals(FeedbackTexts.NO_PROFILE, state.notice?.text)
        assertFalse(state.loading)
    }

    @Test
    fun withoutAServerItSaysSo() = runTest {
        val offline = FeedbackController(null) { LocalDate.parse("2026-12-02") }
        offline.open(FeedbackPage.Form)
        assertEquals(Texts.NOT_CONFIGURED, offline.state.value.notice?.text)
    }
}
