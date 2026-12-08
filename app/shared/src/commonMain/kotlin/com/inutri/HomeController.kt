package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

class HomeException(cause: Throwable? = null) : Exception("Network", cause)

/** The server side of the home, plan and documents (read only, except marking a document as seen). Throws [HomeException]. */
interface HomeRepository {
    /** Her own name and group; null when she has no patients row she can read. */
    suspend fun profile(): HomeProfile?

    /** The doses the professional recorded for her (GLP-1 only). */
    suspend fun doses(): List<Dose>

    /** Her plans whose dates include [today], each with its published versions. */
    suspend fun plans(today: LocalDate): List<PlanRecord>

    /** The library documents ticked for her. */
    suspend fun documents(): List<PatientDocument>

    /** The goals her professional set at each consult (INU-92). Never the consult notes. */
    suspend fun goals(): List<ConsultGoal>

    /** The file of a document ticked for her. */
    suspend fun download(storagePath: String): ByteArray

    /** Sets seen_at on her patient_documents row (the only column she may change). */
    suspend fun markSeen(documentId: String, at: Instant)
}

/** Opens a document file with the phone's own viewer, and wipes the opened files on sign out. */
interface DocumentViewer {
    suspend fun open(fileName: String, mimeType: String, bytes: ByteArray): Boolean
    fun clear()
}

data class HomeProfile(val name: String?, val onGlp1: Boolean)

/** The four tabs (INU-70, INU-75): Nutrição is what the professional gives, Hábitos what she does, Progresso the results. */
enum class Tab(val label: String) {
    Home("Início"), Nutrition("Nutrição"), Progress("Progresso"), Habits("Hábitos"),
}

data class HomeUiState(
    val loading: Boolean = true,
    val tab: Tab = Tab.Home,
    val name: String? = null,
    /** Null: no plan includes today, or none is published ("À espera do teu novo plano"). */
    val plan: ActivePlan? = null,
    val documents: List<PatientDocument> = emptyList(),
    /** "Os teus objetivos" in Hábitos (INU-92). */
    val goals: GoalsView = GoalsView(null, emptyList()),
    val onGlp1: Boolean = false,
    /** The latest dose recorded by the professional, shown on the medication day. */
    val dose: Dose? = null,
    /** Her choice: the medication-day notification is on (INU-19). */
    val remindersOn: Boolean = true,
    /** The document being downloaded, to show "A abrir…". */
    val opening: String? = null,
    val notice: Notice? = null,
) {
    /** Recipes and support documents for Nutrição, tools for Hábitos. */
    val shelves: DocumentShelves get() = documentShelves(documents)
}

/** Home, plan and documents (INU-16). [repository] is null when this build has no server. */
class HomeController(
    private val repository: HomeRepository?,
    private val viewer: DocumentViewer,
    private val reminders: Reminders,
    private val today: () -> LocalDate,
    private val now: () -> Instant = { Clock.System.now() },
    private val localNow: () -> LocalDateTime = { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()) },
) {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun select(tab: Tab) = _state.update { it.copy(tab = tab, notice = null) }

    suspend fun load() {
        val repository = repository ?: return _state.update { it.copy(loading = false, notice = Notice(Texts.NOT_CONFIGURED, true)) }
        _state.update { it.copy(loading = true, notice = null) }
        try {
            val day = today()
            val profile = repository.profile()
            val onGlp1 = profile?.onGlp1 == true
            val plan = activePlan(repository.plans(day), day)
            val documents = sortDocuments(repository.documents())
            val goals = goalsView(repository.goals())
            val dose = if (onGlp1) latestDose(repository.doses(), day) else null
            _state.update {
                it.copy(
                    loading = false, name = firstName(profile?.name), plan = plan, documents = documents, goals = goals,
                    onGlp1 = onGlp1, dose = dose, remindersOn = reminders.medicationEnabled,
                )
            }
            syncReminders()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, notice = Notice(HomeTexts.LOAD_FAILED, true)) }
        }
    }

    /** Downloads the file, opens it on the phone and, once opened, marks it as seen. */
    suspend fun open(document: PatientDocument) {
        val repository = repository ?: return
        if (_state.value.opening != null) return
        _state.update { it.copy(opening = document.id, notice = null) }
        try {
            val bytes = repository.download(document.storagePath)
            val opened = viewer.open(documentFileName(document), documentMimeType(document.storagePath), bytes)
            if (!opened) {
                _state.update { it.copy(opening = null, notice = Notice(HomeTexts.NO_VIEWER, true)) }
                return
            }
            if (documentBadge(document) != null) {
                val at = now()
                repository.markSeen(document.id, at)
                _state.update { state ->
                    state.copy(documents = state.documents.map { if (it.id == document.id) it.copy(seenAt = at) else it })
                }
            }
            _state.update { it.copy(opening = null) }
        } catch (e: CancellationException) {
            _state.update { it.copy(opening = null) }
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(opening = null, notice = Notice(HomeTexts.OPEN_FAILED, true)) }
        }
    }

    /** Turns the medication-day notification on or off (INU-19). */
    suspend fun setReminders(on: Boolean) {
        reminders.medicationEnabled = on
        _state.update { it.copy(remindersOn = on) }
        syncReminders()
    }

    /** Sets the next medication-day notifications from the plan, or cancels them. Text without health data. */
    private suspend fun syncReminders() {
        val state = _state.value
        val times = if (state.remindersOn) medicationReminderTimes(state.plan, state.onGlp1, localNow()) else emptyList()
        if (times.isEmpty()) reminders.cancelMedication() else reminders.scheduleMedication(times, ReminderTexts.TITLE, ReminderTexts.TEXT)
    }

    /** On sign out: forget her data, wipe the files opened on the phone and cancel her reminders. */
    fun reset() {
        viewer.clear()
        reminders.cancelMedication()
        _state.value = HomeUiState()
    }
}

/** Hábitos shows the warm empty message when she has nothing she is keeping and no tools. */
fun habitsEmpty(keeping: List<KeepingRow>, tools: List<PatientDocument>): Boolean = keeping.isEmpty() && tools.isEmpty()

/** Patient app voice: warm and clear. No health data and no advice. */
object HomeTexts {
    const val LOAD_FAILED = "Não conseguimos carregar os teus dados. Verifica a internet e tenta outra vez."
    const val OPEN_FAILED = "Não conseguimos abrir este documento. Verifica a internet e tenta outra vez."
    const val NO_VIEWER = "O telemóvel não tem uma app para abrir este tipo de documento."
    const val PLAN_TITLE = "O teu plano"
    const val NOTE_TITLE = "Nota da tua nutricionista"
    const val PLAN_FOOTER = "O teu plano foi feito pela tua nutricionista, só para ti."
    const val WAITING_TITLE = "À espera do teu novo plano"
    const val WAITING_TEXT = "A tua nutricionista está a preparar o teu plano. Assim que estiver pronto, aparece aqui."
    const val NUTRITION_SUBTITLE = "O que a tua nutricionista preparou para ti."
    const val FULL_PLAN = "Ver o plano completo"
    const val NUTRITION_BACK = "‹ Nutrição"
    const val RECIPES_TITLE = "Receitas"
    const val DOCUMENTS_TITLE = "Documentos de apoio"
    const val HABITS_SUBTITLE = "O que fazes no dia a dia, ao teu ritmo."
    const val KEEPING_TITLE = "O que estás a manter"
    const val KEEPING_SUBTITLE = "Do teu feedback semanal"
    const val TOOLS_TITLE = "Ferramentas"
    const val NO_HABITS = "Quando a tua nutricionista te der uma ferramenta, aparece aqui. " +
        "Depois do teu primeiro feedback semanal, também vês aqui o que estás a manter."
}
