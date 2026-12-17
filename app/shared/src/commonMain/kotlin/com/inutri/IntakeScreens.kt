package com.inutri

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** On Início while her professional waits for the questionnaire: "Antes da tua primeira consulta" (INU-104). */
@Composable
internal fun IntakeHomeCard(state: IntakeUiState, onOpen: () -> Unit) {
    if (!state.open) return
    val body = LocalBody.current
    val started = !state.answers.isBlank
    Card(background = Brand.LightGreen, onClick = onOpen) {
        BasicText(IntakeTexts.TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
        BasicText(if (started) IntakeTexts.CARD_DRAFT else IntakeTexts.CARD_NEW, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        BasicText(
            "${if (started) IntakeTexts.CARD_CONTINUE else IntakeTexts.CARD_START} ›",
            style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp),
        )
    }
}

/** The questionnaire, one short step at a time. Each step is saved when she leaves it. */
@Composable
fun IntakeScreen(controller: IntakeController, onBack: () -> Unit) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { controller.open() }
    fun go(action: suspend IntakeController.() -> Unit) {
        if (!state.busy) scope.launch { controller.action() }
    }
    fun saveAndLeave() = go { if (leave()) onBack() }

    val body = LocalBody.current
    // A new page per step, so each one starts at the top.
    key(state.step, state.submitted) {
        Page {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText(
                    IntakeTexts.BACK,
                    Modifier.clickable(role = Role.Button) { if (state.open) saveAndLeave() else onBack() }.padding(vertical = 6.dp),
                    body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
                )
                BasicText(IntakeTexts.TITLE, Modifier.semantics { heading() }, body.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
            }
            when {
                state.loading -> Small("A carregar…")
                state.submitted -> {
                    Card(background = Brand.LightSalmon) { BasicText(IntakeTexts.THANKS, style = body.copy(fontSize = 17.sp, lineHeight = 24.sp)) }
                    MainButton(IntakeTexts.TO_HOME, busy = false, onClick = onBack)
                }
                !state.open -> {
                    NoticeBox(state.notice)
                    if (state.notice?.problem == true) MainButton(IntakeTexts.RETRY, state.busy) { go { open() } }
                }
                else -> StepPage(state, controller, ::go, ::saveAndLeave, onBack)
            }
        }
    }
}

@Composable
private fun ColumnScope.StepPage(
    state: IntakeUiState,
    controller: IntakeController,
    go: (suspend IntakeController.() -> Unit) -> Unit,
    leave: () -> Unit,
    onBack: () -> Unit,
) {
    val body = LocalBody.current
    val step = state.step
    // Also at the top: she may have tapped "← Início", away from the buttons below.
    if (state.canLeaveUnsaved) LeaveUnsaved(state, onBack)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Small(IntakeTexts.progress(step))
        Progress(step)
        BasicText(step.title, Modifier.padding(top = 6.dp).semantics { heading() }, body.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
        BasicText("${step.intro} ${IntakeTexts.OPTIONAL}", style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
    }
    if (step == IntakeStep.UsualDay) Meals(state, controller)
    if (step.fields.isNotEmpty()) {
        Form {
            for (field in step.fields) {
                Answer(field.label, field.hint, state.problems.since.takeIf { field == IntakeField.Glp1Since }) {
                    val value = state.answers.fields[field].orEmpty()
                    if (field == IntakeField.Glp1Since) {
                        Field(null, value, { controller.write(field, it.take(10)) }, KeyboardType.Text)
                    } else {
                        TextArea(value) { controller.write(field, it) }
                    }
                }
            }
        }
    }
    Form {
        // Next to the buttons, where she is looking after a tap.
        NoticeBox(state.notice)
        if (step.next != null) {
            MainButton(IntakeTexts.NEXT, state.busy) { go { next() } }
        } else {
            Small(IntakeTexts.SEND_NOTE)
            MainButton(IntakeTexts.SEND, state.busy) { go { send() } }
        }
        if (step.previous != null) LinkButton(IntakeTexts.PREVIOUS) { go { previous() } }
        LinkButton(IntakeTexts.SAVE_AND_LEAVE) { leave() }
        if (state.canLeaveUnsaved) LinkButton(IntakeTexts.LEAVE_WITHOUT_SAVING) { if (!state.busy) onBack() }
    }
}

@Composable
private fun LeaveUnsaved(state: IntakeUiState, onBack: () -> Unit) {
    Form {
        NoticeBox(state.notice)
        LinkButton(IntakeTexts.LEAVE_WITHOUT_SAVING) { if (!state.busy) onBack() }
    }
}

/** How far she is; the words above say the same for a screen reader. */
@Composable
private fun Progress(step: IntakeStep) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (each in IntakeStep.entries) {
            Box(Modifier.weight(1f).height(6.dp).background(if (each <= step) Brand.Rind else Brand.Border, RoundedCornerShape(99.dp)))
        }
    }
}

/** A question card: the question, a hint, the answer and what to fix. */
@Composable
private fun Answer(label: String, hint: String?, problem: String?, content: @Composable () -> Unit) {
    val body = LocalBody.current
    Card {
        BasicText(label, style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 16.sp))
        hint?.let { Small(it) }
        content()
        problem?.let { NoticeBox(Notice(it, problem = true)) }
    }
}

// ---------------------------------------------------------------------------
// The usual day, meal by meal: one open at a time.
// ---------------------------------------------------------------------------

@Composable
private fun Meals(state: IntakeUiState, controller: IntakeController) {
    val meals = state.answers.meals
    Form {
        meals.forEachIndexed { index, meal ->
            if (state.openMeal == index) {
                OpenMeal(index, meal, index in state.problems.mealTimes, controller)
            } else {
                ClosedMeal(meal) { controller.openMeal(index) }
            }
        }
        if (meals.size < MAX_INTAKE_MEALS) {
            Small(IntakeTexts.ADD_MEAL)
            AddMeal(missingMeals(meals), controller)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMeal(names: List<String>, controller: IntakeController) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (name in names) AddChip(name) { controller.addMeal(name) }
        AddChip(IntakeTexts.OTHER_MEAL) { controller.addMeal("") }
    }
}

@Composable
private fun AddChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    Box(
        Modifier.heightIn(min = 44.dp).background(Color.White, shape).border(1.dp, Brand.Border, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText("+ $label", style = LocalBody.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Brand.Rind))
    }
}

@Composable
private fun ClosedMeal(meal: IntakeMeal, onOpen: () -> Unit) {
    val body = LocalBody.current
    Card(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(meal.name.ifBlank { IntakeTexts.UNNAMED_MEAL }, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
                mealLine(meal).takeIf { it.isNotEmpty() }?.let { Small(it) }
            }
            BasicText("›", style = body.copy(fontSize = 26.sp, color = Brand.Rind, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun OpenMeal(index: Int, meal: IntakeMeal, wrongTime: Boolean, controller: IntakeController) {
    Card {
        Field(IntakeTexts.MEAL_NAME, meal.name, { text -> controller.writeMeal(index) { it.copy(name = text) } }, KeyboardType.Text)
        Field(IntakeTexts.MEAL_TIME, meal.time, { text -> controller.writeMeal(index) { it.copy(time = text) } }, KeyboardType.Text)
        if (wrongTime) NoticeBox(Notice(IntakeTexts.CHECK_HOUR, problem = true))
        Field(IntakeTexts.MEAL_PLACE, meal.place, { text -> controller.writeMeal(index) { it.copy(place = text) } }, KeyboardType.Text)
        BasicText(IntakeTexts.MEAL_FOODS, style = LocalBody.current.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
        Small(IntakeTexts.MEAL_FOODS_HINT)
        TextArea(meal.foods) { text -> controller.writeMeal(index) { it.copy(foods = text) } }
        Field(IntakeTexts.MEAL_DRINKS, meal.drinks, { text -> controller.writeMeal(index) { it.copy(drinks = text) } }, KeyboardType.Text)
        MainButton(IntakeTexts.CLOSE_MEAL, busy = false) { controller.openMeal(null) }
        LinkButton(IntakeTexts.REMOVE_MEAL) { controller.removeMeal(index) }
    }
}
