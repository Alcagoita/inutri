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
import kotlinx.datetime.TimeZone

/** Signed in: the four tabs (INU-75). The weekly feedback (INU-17), the full plan and the privacy screen open over them. */
@Composable
fun MainScreen(
    home: HomeController,
    feedback: FeedbackController,
    evolution: EvolutionController,
    privacy: PrivacyController,
    booking: BookingController,
    intake: IntakeController,
    today: LocalDate,
    onSignOut: () -> Unit,
) {
    val state by home.state.collectAsState()
    val evolutionState by evolution.state.collectAsState()
    val feedbackState by feedback.state.collectAsState()
    val bookingState by booking.state.collectAsState()
    val intakeState by intake.state.collectAsState()
    val zone = TimeZone.currentSystemDefault()
    val scope = rememberCoroutineScope()
    var inFeedback by rememberSaveable { mutableStateOf(false) }
    var inPrivacy by rememberSaveable { mutableStateOf(false) }
    var inPlan by rememberSaveable { mutableStateOf(false) }
    var inBooking by rememberSaveable { mutableStateOf(false) }
    var inIntake by rememberSaveable { mutableStateOf(false) }
    if (inFeedback) return FeedbackScreen(feedback, onBack = { inFeedback = false })
    if (inPrivacy) return PrivacyScreen(privacy, onBack = { inPrivacy = false })
    if (inBooking) return BookingScreen(booking, zone, onBack = { inBooking = false })
    if (inIntake) return IntakeScreen(intake, onBack = { inIntake = false })
    fun openFeedback(page: FeedbackPage) {
        inFeedback = true
        scope.launch { feedback.open(page) }
    }
    val openDocument: (PatientDocument) -> Unit = { scope.launch { home.open(it) } }

    // The questionnaire her professional may have asked for since (INU-104).
    LaunchedEffect(state.tab) { if (state.tab == Tab.Home) intake.load() }
    // Fresh every time she opens Progresso (the professional may have confirmed or added values)
    // or Hábitos (her latest feedback gives "O que estás a manter").
    LaunchedEffect(state.tab) {
        when (state.tab) {
            // Her appointments: the notices of decided requests and her next consult (INU-96).
            Tab.Home -> booking.loadAppointments()
            Tab.Progress -> evolution.load()
            Tab.Habits -> feedback.load()
            else -> Unit
        }
    }

    Column(Modifier.fillMaxSize().background(Brand.Cream)) {
        Box(Modifier.weight(1f)) {
            TabPage {
                NoticeBox(state.notice)
                when (state.tab) {
                    Tab.Home -> HomeTab(state, today, ::openFeedback, { on -> scope.launch { home.setReminders(on) } }, { inPrivacy = true }, onSignOut) {
                        IntakeHomeCard(intakeState, onOpen = { inIntake = true })
                        BookingHomeCards(bookingState, zone, onOpen = { inBooking = true }, onSeen = { scope.launch { booking.dismissNotices() } })
                    }
                    Tab.Nutrition ->
                        if (inPlan) {
                            LinkButton(HomeTexts.NUTRITION_BACK) { inPlan = false }
                            PlanTab(state, today)
                        } else {
                            NutritionTab(state, today, { inPlan = true }, openDocument)
                        }
                    Tab.Progress -> EvolutionTab(evolutionState, state.plan?.start, today, evolution) { scope.launch { evolution.send() } }
                    Tab.Habits -> HabitsTab(state, feedbackState, { openFeedback(FeedbackPage.Keeping) }, openDocument)
                }
            }
        }
        TabBar(state.tab) {
            inPlan = false
            home.select(it)
        }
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
        Modifier.fillMaxWidth().background(Color.White).border(1.dp, Brand.Border).navigationBarsPadding()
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
            .then(if (background == Color.White) Modifier.border(1.dp, Brand.Border, shape) else Modifier)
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
    cards: @Composable () -> Unit,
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
    cards()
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
            Modifier.background(if (on) Brand.Rind else Brand.Cream, RoundedCornerShape(99.dp))
                .border(1.dp, if (on) Brand.Rind else Brand.Border, RoundedCornerShape(99.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) Brand.Cream else Brand.Seed),
        )
    }
}

// ---------------------------------------------------------------------------
// Nutrição: what the professional gives her, read only (INU-75).
// ---------------------------------------------------------------------------

@Composable
private fun NutritionTab(state: HomeUiState, today: LocalDate, openPlan: () -> Unit, open: (PatientDocument) -> Unit) {
    val body = LocalBody.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Title(Tab.Nutrition.label)
        Small(HomeTexts.NUTRITION_SUBTITLE)
    }
    if (state.loading) return Small("A carregar…")
    val plan = state.plan
    if (plan == null) {
        Card(background = Brand.LightGreen) {
            BasicText(HomeTexts.WAITING_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            BasicText(HomeTexts.WAITING_TEXT, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        }
    } else {
        Card(onClick = openPlan) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(HomeTexts.PLAN_TITLE, Modifier.weight(1f), body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
                val week = planWeek(plan.start, plan.end, today)
                Small("semana ${week.current} de ${week.total}")
            }
            for (meal in plan.meals) {
                Column(Modifier.padding(vertical = 2.dp)) {
                    BasicText(mealHeading(meal), style = body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
                    mealSummary(meal).takeIf { it.isNotEmpty() }?.let { Small(it) }
                }
            }
            BasicText("${HomeTexts.FULL_PLAN} ›", style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp))
        }
    }
    val shelves = state.shelves
    // A section with nothing in it does not show. The shopping guide comes with INU-20.
    DocumentSection(HomeTexts.RECIPES_TITLE, shelves.recipes, state.opening, open)
    DocumentSection(HomeTexts.DOCUMENTS_TITLE, shelves.documents, state.opening, open)
}

/** The full plan, opened from Nutrição. */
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
            // Her plan as the professional wrote it (INU-84): never the foods and grams of the calculations.
            BasicText(mealHeading(meal), Modifier.semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            mealText(meal).takeIf { it.isNotEmpty() }?.let { text ->
                BasicText(text, style = body.copy(fontSize = 15.sp, lineHeight = 22.sp))
            }
            shownValues(meal)?.let { values -> Small(mealValuesLabel(values)) }
        }
    }
    if (showsInsaSource(plan.meals)) Small(INSA_SOURCE)
    BasicText(HomeTexts.PLAN_FOOTER, Modifier.fillMaxWidth(), body.copy(fontSize = 14.sp, textAlign = TextAlign.Center, color = Brand.Rind))
}

// ---------------------------------------------------------------------------
// Hábitos: what she does (INU-75). Physical activity and the food diary come after the first version.
// ---------------------------------------------------------------------------

@Composable
private fun HabitsTab(state: HomeUiState, feedback: FeedbackUiState, openKeeping: () -> Unit, open: (PatientDocument) -> Unit) {
    val body = LocalBody.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Title(Tab.Habits.label)
        Small(HomeTexts.HABITS_SUBTITLE)
    }
    if (state.loading) return Small("A carregar…")
    GoalsSection(state.goals)
    val keeping = feedback.keeping + feedback.choices
    val tools = state.shelves.tools
    if (habitsEmpty(keeping, tools)) {
        if (feedback.loading) return Small("A carregar…")
        return Card(background = Brand.LightGreen) {
            BasicText(HomeTexts.NO_HABITS, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        }
    }
    if (keeping.isNotEmpty()) {
        Card(onClick = openKeeping) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(HomeTexts.KEEPING_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
                    Small(HomeTexts.KEEPING_SUBTITLE)
                }
                BasicText("›", style = body.copy(fontSize = 26.sp, color = Brand.Rind, fontWeight = FontWeight.Bold))
            }
            for (row in keeping) {
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicText(row.label, Modifier.weight(1f), body.copy(fontSize = 15.sp))
                    row.state?.let { StateChip(it) }
                }
            }
        }
    }
    DocumentSection(HomeTexts.TOOLS_TITLE, tools, state.opening, open)
}

/** "Os teus objetivos" (INU-92): the open goals of the latest consult on top, then the earlier ones with how they went. Read only. */
@Composable
private fun GoalsSection(goals: GoalsView) {
    val body = LocalBody.current
    BasicText(GoalTexts.TITLE, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    if (goals.isEmpty) {
        return Card(background = Brand.LightGreen) {
            BasicText(GoalTexts.EMPTY, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        }
    }
    goals.current?.let { group ->
        Card(background = Brand.LightGreen) {
            Small(GoalTexts.agreedOn(group.consultDate))
            for (goal in group.goals) {
                BasicText("• ${goal.text}", Modifier.padding(vertical = 2.dp), body.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brand.Rind))
            }
        }
    }
    if (goals.earlier.isNotEmpty()) {
        BasicText(GoalTexts.EARLIER, Modifier.semantics { heading() }, body.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
        for (group in goals.earlier) {
            Card {
                Small(GoalTexts.fromConsult(group.consultDate))
                for (goal in group.goals) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText(goal.text, Modifier.weight(1f), body.copy(fontSize = 15.sp))
                        goal.review?.let { StateChip(it) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Recipes, support documents and tools: the library documents ticked for her, read only.
// ---------------------------------------------------------------------------

@Composable
private fun DocumentSection(title: String, documents: List<PatientDocument>, opening: String?, open: (PatientDocument) -> Unit) {
    if (documents.isEmpty()) return
    val body = LocalBody.current
    BasicText(title, Modifier.semantics { heading() }, body.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
    for (document in documents) {
        Card(onClick = { open(document) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(document.name, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                    Small(if (opening == document.id) "A abrir…" else documentKind(document.storagePath))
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
