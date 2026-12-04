package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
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
    var fail = false
    var failDownload = false
    val seen = mutableListOf<String>()
    var plansAsked: LocalDate? = null

    override suspend fun name(): String? {
        if (fail) throw HomeException()
        return name
    }
    override suspend fun plans(today: LocalDate): List<PlanRecord> {
        plansAsked = today
        return plans
    }
    override suspend fun documents() = documents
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

class HomeControllerTest {
    private val today = LocalDate.parse("2026-11-23")
    private val now = Instant.parse("2026-11-23T09:00:00Z")

    private fun controller(repository: HomeRepository? = FakeHome(), viewer: DocumentViewer = FakeViewer()) =
        HomeController(repository, viewer, { today }, { now })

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
        val home = controller(FakeHome(), viewer)
        home.load()
        home.select(Tab.Documents)
        assertEquals(Tab.Documents, home.state.value.tab)
        home.reset()
        assertEquals(1, viewer.cleared)
        assertEquals(HomeUiState(), home.state.value)
    }
}
