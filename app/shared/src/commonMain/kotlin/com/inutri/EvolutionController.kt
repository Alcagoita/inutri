package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Her measurements, the doses and her display units. */
data class EvolutionData(
    val patientId: String,
    val display: MassDisplay,
    /** Ordered by day, then by when they were recorded. */
    val measurements: List<Measurement>,
    val doses: List<Dose>,
)

/** The server side of the evolution. Throws [HomeException]. */
interface EvolutionRepository {
    /** Null when she has no patients row she can read. */
    suspend fun evolution(): EvolutionData?

    /** Adds her values as pending measurements recorded by her. */
    suspend fun record(patientId: String, entries: List<Measurement>)
}

data class EvolutionUiState(
    val loading: Boolean = true,
    val data: EvolutionData? = null,
    /** Non-null while "Registar medição" is open. */
    val form: MeasurementForm? = null,
    val problems: Map<FormField, String> = emptyMap(),
    val busy: Boolean = false,
    val notice: Notice? = null,
)

/** Evolução and Registar medição (INU-18). [repository] is null when this build has no server. */
class EvolutionController(private val repository: EvolutionRepository?, private val today: () -> LocalDate) {
    private val _state = MutableStateFlow(EvolutionUiState())
    val state: StateFlow<EvolutionUiState> = _state.asStateFlow()

    suspend fun load() {
        val repository = repository ?: return _state.update { it.copy(loading = false, notice = Notice(Texts.NOT_CONFIGURED, true)) }
        _state.update { it.copy(loading = true, notice = null) }
        try {
            val data = repository.evolution()
            _state.update { it.copy(loading = false, data = data) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, notice = Notice(EvolutionTexts.LOAD_FAILED, true)) }
        }
    }

    /** Opens the form for today, fat and muscle mass in her display unit for fat mass. */
    fun startRecording() = _state.update {
        val unit = it.data?.display?.fat ?: MeasureUnit.Kg
        it.copy(form = MeasurementForm(today(), massUnit = unit), problems = emptyMap(), notice = null)
    }

    fun edit(change: (MeasurementForm) -> MeasurementForm) = _state.update { state ->
        state.form?.let { state.copy(form = change(it), problems = emptyMap()) } ?: state
    }

    /** One day back or forward, never after today. */
    fun moveDay(days: Int) = edit { form ->
        val day = if (days < 0) form.day.minus(DatePeriod(days = -days)) else form.day.plus(DatePeriod(days = days))
        form.copy(day = minOf(day, today()))
    }

    fun cancelRecording() = _state.update { it.copy(form = null, problems = emptyMap()) }

    /** Sends her values; they show at once on her charts as "por confirmar". */
    suspend fun send() {
        val repository = repository ?: return
        val state = _state.value
        val form = state.form ?: return
        val data = state.data ?: return
        if (state.busy) return
        val entries = when (val result = formEntries(form, today())) {
            is FormResult.Problems -> return _state.update { it.copy(problems = result.problems) }
            is FormResult.Entries -> result.entries
        }
        _state.update { it.copy(busy = true, notice = null) }
        try {
            repository.record(data.patientId, entries)
            val measurements = (data.measurements + entries).sortedBy { it.day } // stable: hers come last on their day
            _state.update {
                it.copy(
                    busy = false, form = null, data = data.copy(measurements = measurements),
                    notice = Notice(EvolutionTexts.SENT, false),
                )
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(busy = false) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(busy = false, notice = Notice(EvolutionTexts.SEND_FAILED, true)) }
        }
    }

    /** On sign out: forget her data. */
    fun reset() {
        _state.value = EvolutionUiState()
    }
}
