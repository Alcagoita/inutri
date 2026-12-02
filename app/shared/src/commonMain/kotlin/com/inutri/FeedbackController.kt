package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

/** The signed-in patient's own row: what the feedback needs to know. */
data class PatientProfile(val id: String, val onGlp1: Boolean, val feedbackWeekday: Int)

enum class FeedbackFailure { Network, AlreadySent, NoProfile }

class FeedbackException(val failure: FeedbackFailure, cause: Throwable? = null) : Exception(failure.name, cause)

/** The server side of the weekly feedback. Throws [FeedbackException]. */
interface FeedbackRepository {
    /** Her own patients row; null when she has none she can read. */
    suspend fun profile(): PatientProfile?

    /** Her sent feedback, newest week first (a few weeks are enough for the trends). */
    suspend fun sent(patientId: String): List<SentFeedback>

    /** Her latest weight (kg) and waist (cm) measured within [week], to prefill the last questions. */
    suspend fun measurements(patientId: String, week: FeedbackWeek): Map<String, Double>

    suspend fun send(patientId: String, week: FeedbackWeek, onGlp1: Boolean, answers: Map<String, Answer>)

    /** feedback_state() for each question key and answer text. */
    suspend fun states(inputs: Map<String, String>): Map<String, FeedbackState?>
}

enum class FeedbackPage { Form, Keeping }

data class FeedbackUiState(
    val loading: Boolean = true,
    val page: FeedbackPage = FeedbackPage.Form,
    val week: FeedbackWeek? = null,
    val questions: List<Question> = emptyList(),
    val answers: Map<String, Answer> = emptyMap(),
    /** The texts typed in the number fields, kept as typed. */
    val numberTexts: Map<String, String> = emptyMap(),
    val problems: Map<String, String> = emptyMap(),
    /** True when this week's feedback is already sent: the form doesn't open again. */
    val sentThisWeek: Boolean = false,
    val keeping: List<KeepingRow> = emptyList(),
    val choices: List<KeepingRow> = emptyList(),
    val reply: String? = null,
    val notice: Notice? = null,
    val busy: Boolean = false,
)

/**
 * Weekly feedback and "o que estás a manter" (INU-17). [repository] is null when this build has no server.
 * [today] is the phone's date: the week closes on her feedback day.
 */
class FeedbackController(
    private val repository: FeedbackRepository?,
    private val today: () -> LocalDate,
) {
    private val _state = MutableStateFlow(FeedbackUiState())
    val state: StateFlow<FeedbackUiState> = _state.asStateFlow()

    private var profile: PatientProfile? = null

    suspend fun open(page: FeedbackPage) {
        _state.update { it.copy(page = page, notice = null) }
        load()
    }

    /** Loads her group, this week, what she already sent and this week's measurements. */
    suspend fun load() {
        val repository = repository ?: return fail(Texts.NOT_CONFIGURED)
        _state.update { it.copy(loading = true, notice = null) }
        guarded {
            val me = repository.profile() ?: throw FeedbackException(FeedbackFailure.NoProfile)
            profile = me
            val week = weekFor(today(), me.feedbackWeekday)
            val history = repository.sent(me.id)
            val sentThisWeek = history.any { it.week.start == week.start }
            val questions = questionsFor(me.onGlp1)
            val prefill = if (sentThisWeek) emptyMap() else repository.measurements(me.id, week)
            val latest = history.firstOrNull()
            val states = latest?.let { sent -> repository.states(sent.answers.mapNotNull { (k, a) -> stateInput(a)?.let { k to it } }.toMap()) }
                .orEmpty()
            _state.update { s ->
                val answers = s.answers.takeIf { s.week == week } ?: prefill.mapValues { Answer.Number(it.value) }
                s.copy(
                    loading = false,
                    week = week,
                    questions = questions,
                    answers = answers,
                    numberTexts = s.numberTexts.takeIf { s.week == week } ?: prefill.mapValues { measurementText(it.value) },
                    sentThisWeek = sentThisWeek,
                    keeping = latest?.let { keepingRows(it, history.getOrNull(1), states) }.orEmpty(),
                    choices = latest?.let { choiceRows(it, states) }.orEmpty(),
                    reply = history.firstOrNull { !it.reply.isNullOrBlank() }?.reply,
                    notice = if (sentThisWeek && s.page == FeedbackPage.Form) Notice(FeedbackTexts.ALREADY_SENT, problem = false) else s.notice,
                )
            }
        }
        _state.update { it.copy(loading = false) }
    }

    fun choose(key: String, value: String) = set(key, Answer.Choice(value))

    fun setDays(key: String, days: Int) = set(key, Answer.Days(days.coerceIn(0, 7)))

    fun toggleMany(question: Question.Many, value: String) {
        val current = (_state.value.answers[question.key] as? Answer.Many)?.values.orEmpty()
        set(question.key, Answer.Many(toggle(question, current, value)))
    }

    fun write(key: String, text: String) = set(key, Answer.Text(text))

    fun writeNumber(key: String, text: String) {
        _state.update { s ->
            val value = parseMeasurement(text)
            val answers = if (value == null) s.answers - key else s.answers + (key to Answer.Number(value))
            s.copy(answers = answers, numberTexts = s.numberTexts + (key to text), problems = s.problems - key)
        }
    }

    suspend fun send() {
        val repository = repository ?: return fail(Texts.NOT_CONFIGURED)
        val me = profile ?: return
        val s = _state.value
        val week = s.week ?: return
        if (s.sentThisWeek) return
        val typedButWrong = s.numberTexts.filter { (key, text) -> text.isNotBlank() && parseMeasurement(text) == null }
            .mapValues { FeedbackTexts.CHECK_NUMBER }
        val problems = answerProblems(s.questions, s.answers) + typedButWrong
        if (problems.isNotEmpty()) {
            _state.update { it.copy(problems = problems, notice = Notice(FeedbackTexts.FORM_PROBLEMS, problem = true)) }
            return
        }
        _state.update { it.copy(busy = true, notice = null) }
        try {
            guarded {
                repository.send(me.id, week, me.onGlp1, s.answers)
                _state.update { it.copy(sentThisWeek = true, page = FeedbackPage.Keeping) }
                load()
                _state.update { it.copy(notice = Notice(FeedbackTexts.SENT, problem = false)) }
            }
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private fun set(key: String, answer: Answer) {
        _state.update { it.copy(answers = it.answers + (key to answer), problems = it.problems - key) }
    }

    private suspend fun guarded(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FeedbackException) {
            when (e.failure) {
                FeedbackFailure.Network -> fail(Texts.NETWORK)
                FeedbackFailure.NoProfile -> fail(FeedbackTexts.NO_PROFILE)
                FeedbackFailure.AlreadySent -> _state.update {
                    it.copy(sentThisWeek = true, notice = Notice(FeedbackTexts.ALREADY_SENT, problem = false))
                }
            }
        }
    }

    private fun fail(text: String) {
        _state.update { it.copy(loading = false, notice = Notice(text, problem = true)) }
    }
}
