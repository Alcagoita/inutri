package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up patient and values only. */
private class FakeEvolution : EvolutionRepository {
    var fail = false
    var failRecord = false
    val recorded = mutableListOf<Measurement>()
    var data = EvolutionData(
        "p1",
        MassDisplay(fat = MeasureUnit.Percent),
        listOf(Measurement(LocalDate.parse("2026-11-16"), MeasureKind.Weight, 87.0, MeasureUnit.Kg, byPatient = false, pending = false)),
        listOf(Dose(LocalDate.parse("2026-11-16"), 5.0)),
    )

    override suspend fun evolution(): EvolutionData? {
        if (fail) throw HomeException()
        return data
    }
    override suspend fun record(patientId: String, entries: List<Measurement>) {
        if (failRecord) throw HomeException()
        recorded += entries
    }
}

class EvolutionControllerTest {
    private val today = LocalDate.parse("2026-12-04")
    private fun controller(repository: EvolutionRepository? = FakeEvolution()) = EvolutionController(repository, { today })

    @Test
    fun loadsHerData() = runTest {
        val evolution = controller()
        evolution.load()
        assertFalse(evolution.state.value.loading)
        assertEquals("p1", evolution.state.value.data?.patientId)
    }

    @Test
    fun problemsAreExplained() = runTest {
        val failing = controller(FakeEvolution().apply { fail = true })
        failing.load()
        assertEquals(EvolutionTexts.LOAD_FAILED, failing.state.value.notice?.text)
        val none = controller(null)
        none.load()
        assertEquals(Texts.NOT_CONFIGURED, none.state.value.notice?.text)
    }

    @Test
    fun theFormStartsTodayInHerUnitAndNeverGoesPastToday() = runTest {
        val evolution = controller()
        evolution.load()
        evolution.startRecording()
        val form = assertNotNull(evolution.state.value.form)
        assertEquals(today, form.day)
        assertEquals(MeasureUnit.Percent, form.massUnit)
        evolution.moveDay(1)
        assertEquals(today, evolution.state.value.form?.day)
        evolution.moveDay(-2)
        assertEquals(LocalDate.parse("2026-12-02"), evolution.state.value.form?.day)
        evolution.cancelRecording()
        assertNull(evolution.state.value.form)
    }

    @Test
    fun sendingShowsTheValueAtOnceAsPending() = runTest {
        val repository = FakeEvolution()
        val evolution = controller(repository)
        evolution.load()
        evolution.startRecording()
        evolution.edit { it.copy(weight = "86,1") }
        evolution.send()
        assertEquals(listOf(86.1), repository.recorded.map { it.value })
        val state = evolution.state.value
        assertNull(state.form)
        assertEquals(EvolutionTexts.SENT, state.notice?.text)
        val last = series(state.data!!.measurements, MeasureKind.Weight, state.data.display).last()
        assertTrue(last.pending && last.byPatient)
        assertEquals(today, last.day)
    }

    @Test
    fun anInvalidFormOrANetworkProblemKeepsTheForm() = runTest {
        val repository = FakeEvolution().apply { failRecord = true }
        val evolution = controller(repository)
        evolution.load()
        evolution.startRecording()
        evolution.send()
        assertEquals(setOf(FormField.All), evolution.state.value.problems.keys)
        evolution.edit { it.copy(waist = "94") }
        assertTrue(evolution.state.value.problems.isEmpty())
        evolution.send()
        assertNotNull(evolution.state.value.form)
        assertEquals(EvolutionTexts.SEND_FAILED, evolution.state.value.notice?.text)
        assertEquals(1, evolution.state.value.data?.measurements?.size)
    }

    @Test
    fun signOutForgetsHerData() = runTest {
        val evolution = controller()
        evolution.load()
        evolution.reset()
        assertEquals(EvolutionUiState(), evolution.state.value)
    }
}
