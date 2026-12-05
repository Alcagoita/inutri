package com.inutri

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Signed in: the five tabs (INU-16). The weekly feedback (INU-17) opens over them. */
@Composable
fun MainScreen(
    home: HomeController,
    feedback: FeedbackController,
    evolution: EvolutionController,
    privacy: PrivacyController,
    today: LocalDate,
    onSignOut: () -> Unit,
) {
    val state by home.state.collectAsState()
    val evolutionState by evolution.state.collectAsState()
    val scope = rememberCoroutineScope()
    var inFeedback by rememberSaveable { mutableStateOf(false) }
    var inPrivacy by rememberSaveable { mutableStateOf(false) }
    if (inFeedback) return FeedbackScreen(feedback, onBack = { inFeedback = false })
    if (inPrivacy) return PrivacyScreen(privacy, onBack = { inPrivacy = false })
    fun openFeedback(page: FeedbackPage) {
        inFeedback = true
        scope.launch { feedback.open(page) }
    }

    // Fresh every time she opens Evolução: the professional may have confirmed or added values.
    LaunchedEffect(state.tab) { if (state.tab == Tab.Evolution) evolution.load() }

    Column(Modifier.fillMaxSize().background(Brand.Cream)) {
        Box(Modifier.weight(1f)) {
            TabPage {
                NoticeBox(state.notice)
                when (state.tab) {
                    Tab.Home -> HomeTab(state, today, ::openFeedback, { on -> scope.launch { home.setReminders(on) } }, { inPrivacy = true }, onSignOut)
                    Tab.Plan -> PlanTab(state, today)
                    Tab.Documents -> DocumentsTab(state) { scope.launch { home.open(it) } }
                    Tab.Evolution -> EvolutionTab(evolutionState, state.plan?.start, today, evolution) { scope.launch { evolution.send() } }
                    Tab.Shopping -> ComingSoonTab(state.tab)
                }
            }
        }
        TabBar(state.tab) { home.select(it) }
    }
}

@Composable
private fun TabPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}

@Composable
private fun TabBar(current: Tab, onSelect: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White).border(1.dp, Brand.Line).navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        for (tab in Tab.entries) {
            val on = tab == current
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable(role = Role.Tab) { onSelect(tab) }
                    .semantics { selected = on },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    tab.label,
                    Modifier.background(if (on) Brand.LightGreen else Color.Transparent, RoundedCornerShape(99.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    LocalBody.current.copy(
                        fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (on) Brand.Rind else Brand.Seed,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun Title(text: String) {
    BasicText(text, Modifier.semantics { heading() }, LocalBody.current.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
}

@Composable
internal fun Small(text: String) {
    BasicText(text, style = LocalBody.current.copy(fontSize = 14.sp))
}

@Composable
internal fun Card(background: Color = Color.White, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(background, shape)
            .then(if (background == Color.White) Modifier.border(1.dp, Brand.Line, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** A card that opens something: title, a line under it, and an arrow. */
@Composable
private fun LinkCard(title: String, subtitle: String?, onClick: () -> Unit) {
    Card(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(title, style = LocalBody.current.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
                subtitle?.let { Small(it) }
            }
            BasicText("›", style = LocalBody.current.copy(fontSize = 26.sp, color = Brand.Rind, fontWeight = FontWeight.Bold))
        }
    }
}

// ---------------------------------------------------------------------------
// Início
// ---------------------------------------------------------------------------

@Composable
private fun ColumnScope.HomeTab(
    state: HomeUiState,
    today: LocalDate,
    openFeedback: (FeedbackPage) -> Unit,
    setReminders: (Boolean) -> Unit,
    openPrivacy: () -> Unit,
    onSignOut: () -> Unit,
) {
    val body = LocalBody.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Small(longDayLabel(today))
        Title(state.name?.let { "Olá, $it" } ?: "Olá!")
    }
    // Medication day (INU-19): only the dose the professional recorded, never advice.
    if (isMedicationDay(state.plan, state.onGlp1, today)) {
        Card(background = Brand.LightGreen) {
            BasicText(ReminderTexts.CARD_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            BasicText(state.dose?.let(ReminderTexts::cardDose) ?: ReminderTexts.CARD_NO_DOSE, style = body.copy(fontSize = 15.sp))
        }
    }
    LinkCard("Como correu a tua semana?", "Feedback da semana") { openFeedback(FeedbackPage.Form) }
    LinkCard("O que estás a manter", "Os comportamentos que estás a conseguir manter") { openFeedback(FeedbackPage.Keeping) }
    if (state.onGlp1 && state.plan?.medicationWeekday != null) {
        ReminderSwitch(state.remindersOn, setReminders)
    }
    // Settings (INU-22): the privacy policy and the requests about her data.
    BasicText(PrivacyTexts.SETTINGS_TITLE, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    LinkCard(PrivacyTexts.PRIVACY_LINK, PrivacyTexts.PRIVACY_LINK_SUBTITLE, openPrivacy)
    LinkButton("Sair", onSignOut)
}

/** On or off for the medication-day notification, kept on the phone. */
@Composable
private fun ReminderSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val body = LocalBody.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Switch) { onChange(!on) }
            .semantics { selected = on }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(ReminderTexts.SWITCH_LABEL, Modifier.weight(1f), body.copy(fontSize = 15.sp))
        BasicText(
            if (on) ReminderTexts.ON else ReminderTexts.OFF,
            Modifier.background(if (on) Brand.Rind else Brand.Line, RoundedCornerShape(99.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Brand.Cream else Brand.Seed),
        )
    }
}

// ---------------------------------------------------------------------------
// Plano
// ---------------------------------------------------------------------------

@Composable
private fun PlanTab(state: HomeUiState, today: LocalDate) {
    val body = LocalBody.current
    if (state.loading) return Small("A carregar…")
    val plan = state.plan
    if (plan == null) {
        Title(HomeTexts.WAITING_TITLE)
        BasicText(HomeTexts.WAITING_TEXT, style = body.copy(lineHeight = 22.sp))
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Small(planPeriodLabel(plan, today))
        Title(HomeTexts.PLAN_TITLE)
    }
    plan.note?.let { note ->
        Card(background = Brand.LightSalmon) {
            BasicText(HomeTexts.NOTE_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp))
            BasicText(note, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        }
    }
    for (meal in plan.meals) {
        Card {
            BasicText(meal.name, Modifier.semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            for (item in meal.items) {
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(item.food, Modifier.weight(1f), body.copy(fontSize = 15.sp))
                    BasicText(gramsLabel(item.grams), style = body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
    BasicText(HomeTexts.PLAN_FOOTER, Modifier.fillMaxWidth(), body.copy(fontSize = 14.sp, textAlign = TextAlign.Center, color = Brand.Rind))
}

// ---------------------------------------------------------------------------
// Documentos
// ---------------------------------------------------------------------------

@Composable
private fun DocumentsTab(state: HomeUiState, open: (PatientDocument) -> Unit) {
    val body = LocalBody.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Title(HomeTexts.DOCUMENTS_TITLE)
        Small(HomeTexts.DOCUMENTS_SUBTITLE)
    }
    if (state.loading) return Small("A carregar…")
    if (state.documents.isEmpty()) return BasicText(HomeTexts.NO_DOCUMENTS, style = body.copy(lineHeight = 22.sp))
    for (document in state.documents) {
        Card(onClick = { open(document) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(document.name, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                    val detail = if (state.opening == document.id) "A abrir…" else documentKind(document.storagePath)
                    Small(detail)
                }
                documentBadge(document)?.let { badge ->
                    BasicText(
                        badge.label,
                        Modifier.background(Brand.LightGreen, RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                        body.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand.Rind),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Compras comes in its own task (INU-20).
// ---------------------------------------------------------------------------

@Composable
private fun ComingSoonTab(tab: Tab) {
    Title(tab.label)
    BasicText(HomeTexts.COMING_SOON, style = LocalBody.current.copy(lineHeight = 22.sp))
}
