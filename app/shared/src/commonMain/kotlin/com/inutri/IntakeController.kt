package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject

/** The server side of the questionnaire: three database functions on her own answers. Throws [HomeException]. */
interface IntakeRepository {
    suspend fun status(): IntakeStatus

    /** Saves the draft; false when the questionnaire is no longer open. */
    suspend fun save(answers: JsonObject): Boolean

    /** Submits the saved draft, once; false when the questionnaire is no longer open. */
    suspend fun submit(): Boolean
}

data class IntakeUiState(
    /** True while the questionnaire screen waits for the server. */
    val loading: Boolean = false,
    /** Her professional asked for it and she has not sent it: the card on Início shows. */
    val open: Boolean = false,
    val submitted: Boolean = false,
    val answers: IntakeAnswers = IntakeAnswers(),
    val step: IntakeStep = IntakeStep.UsualDay,
    /** The meal whose fields are showing; the others show one line. */
    val openMeal: Int? = null,
    val problems: IntakeProblems = IntakeProblems(),
    /** Saving failed when she wanted to leave: "Sair sem guardar" shows. */
    val canLeaveUnsaved: Boolean = false,
    val busy: Boolean = false,
    val notice: Notice? = null,
)

/** The questionnaire before the first consult (INU-104). [repository] is null when this build has no server. */
class IntakeController(
    private val repository: IntakeRepository?,
    private val today: () -> LocalDate,
) {
    private val _state = MutableStateFlow(IntakeUiState())
    val state: StateFlow<IntakeUiState> = _state.asStateFlow()

    /** What the server has, so an unchanged step is not saved again. */
    private var saved = JsonObject(emptyMap())

    /** For the card on Início. A failure hides nothing she needs there: it just shows no new card. */
    suspend fun load() {
        val repository = repository ?: return
        try {
            show(repository.status())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Início still works without it; she gets the card next time.
        }
    }

    /** Opens the questionnaire at the last step she wrote in. */
    suspend fun open() {
        val repository = repository ?: return _state.update { it.copy(notice = Notice(Texts.NOT_CONFIGURED, true)) }
        _state.update { it.copy(loading = true, open = false, notice = null) }
        try {
            show(repository.status())
            _state.update { it.copy(notice = if (it.open || it.submitted) null else Notice(IntakeTexts.CLOSED, false)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(notice = Notice(IntakeTexts.LOAD_FAILED, true)) }
        } finally {
            _state.update { it.copy(loading = false) }
        }
    }

    private fun show(status: IntakeStatus) {
        saved = intakeToJson(status.answers)
        _state.value = IntakeUiState(
            open = status.open, submitted = status.submitted, answers = status.answers, step = resumeStep(status.answers),
            loading = _state.value.loading,
        )
    }

    fun write(field: IntakeField, text: String) = edit { it.copy(fields = it.fields + (field to text.take(MAX_INTAKE_TEXT))) }

    fun writeMeal(index: Int, change: (IntakeMeal) -> IntakeMeal) = edit { answers ->
        answers.copy(meals = answers.meals.mapIndexed { i, meal -> if (i == index) limited(change(meal)) else meal })
    }

    /** Adds a meal in its place in the day and opens it. */
    fun addMeal(name: String) {
        val meals = _state.value.answers.meals
        if (_state.value.busy || meals.size >= MAX_INTAKE_MEALS) return
        val position = mealPosition(meals, name)
        edit { it.copy(meals = meals.take(position) + IntakeMeal(name) + meals.drop(position)) }
        _state.update { it.copy(openMeal = position) }
    }

    fun removeMeal(index: Int) {
        if (_state.value.busy) return
        edit { it.copy(meals = it.meals.filterIndexed { i, _ -> i != index }) }
        _state.update { it.copy(openMeal = null) }
    }

    fun openMeal(index: Int?) = _state.update { it.copy(openMeal = index) }

    /** Her texts don't change while they are being saved or sent: what is on the screen is what goes. */
    private fun edit(change: (IntakeAnswers) -> IntakeAnswers) = _state.update {
        if (it.busy) it else it.copy(answers = change(it.answers), problems = IntakeProblems(), notice = null, canLeaveUnsaved = false)
    }

    /** "Continuar": saves and goes to the next step. */
    suspend fun next() = move(_state.value.step.next)

    suspend fun previous() = move(_state.value.step.previous)

    private suspend fun move(to: IntakeStep?) {
        if (to == null) return
        if (save(IntakeTexts.SAVE_FAILED)) _state.update { it.copy(step = to, openMeal = null) }
    }

    /** "Guardar e continuar depois": true when the draft is saved and she can leave. */
    suspend fun leave(): Boolean {
        val done = save(IntakeTexts.SAVE_FAILED)
        if (!done) _state.update { it.copy(canLeaveUnsaved = it.open) }
        return done
    }

    /** Saves the last step and submits everything, once. */
    suspend fun send() {
        val repository = repository ?: return
        if (_state.value.answers.isBlank) {
            return _state.update { it.copy(notice = Notice(IntakeTexts.NOTHING_WRITTEN, true)) }
        }
        if (!save(IntakeTexts.SEND_FAILED)) return
        working(IntakeTexts.SEND_FAILED) {
            if (repository.submit()) {
                finished()
                true
            } else {
                closed(repository)
            }
        }
    }

    private suspend fun save(failed: String): Boolean {
        val repository = repository ?: return false
        val state = _state.value
        if (state.busy || !state.open) return false
        val problems = intakeProblems(state.answers, today())
        if (problems.any) {
            _state.update {
                it.copy(problems = problems, openMeal = problems.mealTimes.firstOrNull() ?: it.openMeal, notice = Notice(IntakeTexts.CHECK_FIELDS, true))
            }
            return false
        }
        val json = intakeToJson(state.answers)
        if (json == saved) {
            _state.update { it.copy(notice = null) }
            return true
        }
        return working(failed) {
            if (repository.save(json)) {
                saved = json
                true
            } else {
                closed(repository)
            }
        }
    }

    private suspend fun working(failed: String, block: suspend () -> Boolean): Boolean {
        _state.update { it.copy(busy = true, notice = null) }
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(notice = Notice(failed, true)) }
            false
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    /** The server says it is no longer open: already sent (from another phone, or a lost reply), or replaced by a link. */
    private suspend fun closed(repository: IntakeRepository): Boolean {
        if (repository.status().submitted) {
            finished()
        } else {
            _state.update { it.copy(open = false, notice = Notice(IntakeTexts.CLOSED, false)) }
        }
        return false
    }

    /** Sent: the answers leave the phone, she does not see them again. */
    private fun finished() {
        saved = JsonObject(emptyMap())
        _state.value = IntakeUiState(submitted = true)
    }

    /** On sign out: forget her answers. */
    fun reset() {
        saved = JsonObject(emptyMap())
        _state.value = IntakeUiState()
    }

    private fun limited(meal: IntakeMeal) = meal.copy(
        name = meal.name.take(MAX_INTAKE_SHORT), time = meal.time.take(6), place = meal.place.take(MAX_INTAKE_SHORT),
        foods = meal.foods.take(MAX_INTAKE_TEXT), drinks = meal.drinks.take(MAX_INTAKE_SHORT),
    )
}
