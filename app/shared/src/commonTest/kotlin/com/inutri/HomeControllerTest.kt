package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Made-up patient, plan and documents only. */
private class FakeHome : HomeRepository {
    var name: String? = "Ana Martins"
    var onGlp1 = false
    var doses = listOf(Dose(LocalDate.parse("2026-11-16"), 2.5), Dose(LocalDate.parse("2026-11-09"), 2.5))
    var plans = listOf(
        PlanRecord(
            LocalDate.parse("2026-09-01"), LocalDate.parse("2026-12-15"), null,
            listOf(PlanVersion(1, "Um passo de cada vez.", listOf(PlanMeal("Almoço", 0, listOf(PlanItem("Arroz integral cozido", 100.0)))))),
        ),
    )
    var documents = listOf(
        PatientDocument("pd1", "Guia do prato", "prof/guia.pdf", Instant.parse("2026-11-20T10:00:00Z"), null, null),
        PatientDocument(
            "pd2", "Lista de compras", "prof/lista.pdf", Instant.parse("2026-11-10T10:00:00Z"),
            Instant.parse("2026-11-11T10:00:00Z"), null,
        ),
    )
    var goals = listOf(
        ConsultGoal(LocalDate.parse("2026-11-09"), "Beber água ao acordar", 0, FeedbackState.CorreuBem, LocalDate.parse("2026-11-23")),
        ConsultGoal(LocalDate.parse("2026-11-23"), "Comer devagar", 0),
    )
    var fail = false
    var failDownload = false
    val seen = mutableListOf<String>()
    var plansAsked: LocalDate? = null

    override suspend fun profile(): HomeProfile? {
        if (fail) throw HomeException()
        return HomeProfile(name, onGlp1)
    }
    override suspend fun doses() = doses
    override suspend fun plans(today: LocalDate): List<PlanRecord> {
        plansAsked = today
        return plans
    }
    override suspend fun documents() = documents
    override suspend fun goals() = goals
    override suspend fun download(storagePath: String): ByteArray {
        if (failDownload) throw HomeException()
        return byteArrayOf(1, 2, 3)
    }
    override suspend fun markSeen(documentId: String, at: Instant) {
        seen += documentId
    }
}

private class FakeViewer(var opens: Boolean = true) : DocumentViewer {
    val opened = mutableListOf<Pair<String, String>>()
    var cleared = 0
    override suspend fun open(fileName: String, mimeType: String, bytes: ByteArray): Boolean {
        opened += fileName to mimeType
        return opens
    }
    override fun clear() {
        cleared++
    }
}

private class FakeReminders : Reminders {
    override var medicationEnabled = true
    var scheduled: List<LocalDateTime>? = null
    var texts: Pair<String, String>? = null
    var cancelled = 0
    override suspend fun scheduleMedication(times: List<LocalDateTime>, title: String, text: String) {
        scheduled = times
        texts = title to text
    }
    override fun cancelMedication() {
        scheduled = null
        cancelled++
    }
}

class HomeControllerTest {
    private val today = LocalDate.parse("2026-11-23")
    private val now = Instant.parse("2026-11-23T09:00:00Z")

    private val localNow = LocalDateTime.parse("2026-11-23T08:00:00")

    private fun controller(
        repository: HomeRepository? = FakeHome(),
        viewer: DocumentViewer = FakeViewer(),
        reminders: Reminders = FakeReminders(),
    ) = HomeController(repository, viewer, reminders, { today }, { now }, { localNow })

    // 2026-11-23 is a Monday (weekday 0); the plan ends on 2026-12-15.
    private fun glp1Home(weekday: Int? = 0) = FakeHome().apply {
        onGlp1 = true
        plans = plans.map { it.copy(medicationWeekday = weekday) }
    }

    @Test
    fun aGlp1PatientGetsRemindersUpToThePlanEndWithoutHealthData() = runTest {
        val reminders = FakeReminders()
        val home = controller(glp1Home(), reminders = reminders)
        home.load()
        val times = assertNotNull(reminders.scheduled)
        assertEquals(LocalDateTime.parse("2026-11-23T09:00:00"), times.first())
        assertEquals(LocalDateTime.parse("2026-12-14T09:00:00"), times.last())
        assertEquals(4, times.size)
        assertEquals(ReminderTexts.TEXT, reminders.texts?.second)
        assertEquals(Dose(LocalDate.parse("2026-11-16"), 2.5), home.state.value.dose)
        assertTrue(home.state.value.onGlp1)
    }

    @Test
    fun noRemindersWithoutGlp1OrWithoutAMedicationDay() = runTest {
        val withoutGlp1 = FakeReminders()
        val plain = controller(FakeHome().apply { plans = plans.map { it.copy(medicationWeekday = 0) } }, reminders = withoutGlp1)
        plain.load()
        assertNull(withoutGlp1.scheduled)
        assertNull(plain.state.value.dose)

        val noDay = FakeReminders()
        controller(glp1Home(weekday = null), reminders = noDay).load()
        assertNull(noDay.scheduled)
        assertEquals(1, noDay.cancelled)
    }

    @Test
    fun switchingRemindersOffCancelsThemAndOnSetsThemAgain() = runTest {
        val reminders = FakeReminders()
        val home = controller(glp1Home(), reminders = reminders)
        home.load()
        home.setReminders(false)
        assertFalse(reminders.medicationEnabled)
        assertFalse(home.state.value.remindersOn)
        assertNull(reminders.scheduled)
        home.setReminders(true)
        assertNotNull(reminders.scheduled)
    }

    @Test
    fun herChoiceIsKeptOnThePhone() = runTest {
        val reminders = FakeReminders().apply { medicationEnabled = false }
        val home = controller(glp1Home(), reminders = reminders)
        home.load()
        assertFalse(home.state.value.remindersOn)
        assertNull(reminders.scheduled)
    }

    @Test
    fun loadsHerFirstNamePlanAndDocuments() = runTest {
        val repository = FakeHome()
        val home = controller(repository)
        home.load()
        val state = home.state.value
        assertFalse(state.loading)
        assertEquals("Ana", state.name)
        assertEquals(today, repository.plansAsked)
        assertEquals("Um passo de cada vez.", state.plan?.note)
        assertEquals(listOf("pd1", "pd2"), state.documents.map { it.id })
        assertNull(state.notice)
    }

    @Test
    fun noPlanTodayShowsTheWaitingScreen() = runTest {
        val repository = FakeHome().apply { plans = emptyList() }
        val home = controller(repository)
        home.load()
        assertNull(home.state.value.plan)
        assertNull(home.state.value.notice)
    }

    @Test
    fun aNetworkProblemIsExplained() = runTest {
        val home = controller(FakeHome().apply { fail = true })
        home.load()
        assertFalse(home.state.value.loading)
        assertEquals(HomeTexts.LOAD_FAILED, home.state.value.notice?.text)
    }

    @Test
    fun noServerConfigured() = runTest {
        val home = controller(repository = null)
        home.load()
        assertEquals(Texts.NOT_CONFIGURED, home.state.value.notice?.text)
    }

    @Test
    fun openingANewDocumentMarksItSeen() = runTest {
        val repository = FakeHome()
        val viewer = FakeViewer()
        val home = controller(repository, viewer)
        home.load()
        val document = home.state.value.documents.first { it.id == "pd1" }
        home.open(document)
        assertEquals(listOf("Guia do prato.pdf" to "application/pdf"), viewer.opened)
        assertEquals(listOf("pd1"), repository.seen)
        val after = home.state.value.documents.first { it.id == "pd1" }
        assertEquals(now, after.seenAt)
        assertNull(documentBadge(after))
        assertNull(home.state.value.opening)
    }

    @Test
    fun openingASeenDocumentDoesNotWriteAgain() = runTest {
        val repository = FakeHome()
        val home = controller(repository)
        home.load()
        home.open(home.state.value.documents.first { it.id == "pd2" })
        assertTrue(repository.seen.isEmpty())
    }

    @Test
    fun aDownloadProblemOrNoViewerIsExplainedAndNothingIsMarkedSeen() = runTest {
        val repository = FakeHome().apply { failDownload = true }
        val home = controller(repository)
        home.load()
        home.open(home.state.value.documents.first())
        assertEquals(HomeTexts.OPEN_FAILED, home.state.value.notice?.text)
        assertTrue(repository.seen.isEmpty())

        val noViewer = controller(FakeHome(), FakeViewer(opens = false))
        noViewer.load()
        noViewer.open(noViewer.state.value.documents.first())
        assertEquals(HomeTexts.NO_VIEWER, noViewer.state.value.notice?.text)
        assertNotNull(documentBadge(noViewer.state.value.documents.first()))
    }

    @Test
    fun tabsAndSignOutWipeHerData() = runTest {
        val viewer = FakeViewer()
        val reminders = FakeReminders()
        val home = controller(glp1Home(), viewer, reminders)
        home.load()
        home.select(Tab.Habits)
        assertEquals(Tab.Habits, home.state.value.tab)
        home.reset()
        assertEquals(1, viewer.cleared)
        assertNull(reminders.scheduled)
        assertEquals(HomeUiState(), home.state.value)
    }

    @Test
    fun theBarHasFourTabs() {
        assertEquals(listOf("Início", "Nutrição", "Progresso", "Hábitos"), Tab.entries.map { it.label })
    }

    @Test
    fun nutritionAndHabitsGetOnlyTheDocumentsTickedForHer() = runTest {
        val fake = FakeHome().apply {
            documents = listOf(
                PatientDocument("pd1", "Guia do prato", "prof/guia.pdf", Instant.parse("2026-11-20T10:00:00Z"), null, null),
                PatientDocument("pd2", "Creme de abóbora", "prof/creme.pdf", Instant.parse("2026-11-19T10:00:00Z"), null, null, DocumentCategory.Recipe),
                PatientDocument("pd3", "Sinais de fome", "prof/fome.pdf", Instant.parse("2026-11-18T10:00:00Z"), null, null, DocumentCategory.Tool),
            )
        }
        val home = controller(fake, FakeViewer(), FakeReminders())
        home.load()
        val shelves = home.state.value.shelves
        assertEquals(listOf("pd2"), shelves.recipes.map { it.id })
        assertEquals(listOf("pd1"), shelves.documents.map { it.id })
        assertEquals(listOf("pd3"), shelves.tools.map { it.id })
        home.open(shelves.tools.single())
        assertEquals(listOf("pd3"), fake.seen)
        assertNull(documentBadge(home.state.value.shelves.tools.single()))
    }

    @Test
    fun habitsIsEmptyOnlyWithNothingKeptAndNoTools() {
        val tool = PatientDocument("pd3", "Sinais de fome", "prof/fome.pdf", Instant.parse("2026-11-18T10:00:00Z"), null, null, DocumentCategory.Tool)
        val kept = KeepingRow("water", "Água", "4 dias", FeedbackState.CorreuBem)
        assertTrue(habitsEmpty(emptyList(), emptyList()))
        assertFalse(habitsEmpty(listOf(kept), emptyList()))
        assertFalse(habitsEmpty(emptyList(), listOf(tool)))
    }

    @Test
    fun loadsHerGoalsWithTheOpenOnesOnTop() = runTest {
        val home = controller()
        home.load()
        val goals = home.state.value.goals
        assertEquals(listOf("Comer devagar"), goals.current?.goals?.map { it.text })
        assertEquals(LocalDate.parse("2026-11-23"), goals.current?.consultDate)
        assertEquals(FeedbackState.CorreuBem, goals.earlier.single().goals.single().review)
    }

    @Test
    fun resetForgetsHerGoals() = runTest {
        val home = controller()
        home.load()
        home.reset()
        assertTrue(home.state.value.goals.isEmpty)
    }
}
