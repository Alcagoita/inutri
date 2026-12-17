package com.inutri

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** "Semana de 24 nov a 30 nov". */
fun weekLabel(week: FeedbackWeek): String = "Semana de ${dayLabel(week.start)} a ${dayLabel(week.end)}"

/** Weekly feedback and "o que estás a manter" (INU-17). */
@Composable
fun FeedbackScreen(controller: FeedbackController, onBack: () -> Unit) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    fun go(action: suspend FeedbackController.() -> Unit) {
        if (!state.busy) scope.launch { controller.action() }
    }
    Page {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BackLink(onBack)
            val title = if (state.page == FeedbackPage.Form) "Feedback da semana" else "O que estás a manter"
            BasicText(title, Modifier.semantics { heading() }, LocalBody.current.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Brand.Rind))
            state.week?.let { BasicText(weekLabel(it), style = LocalBody.current.copy(fontSize = 14.sp)) }
        }
        NoticeBox(state.notice)
        when {
            state.loading -> BasicText("A carregar…", style = LocalBody.current)
            state.page == FeedbackPage.Form -> FormPage(state, controller, ::go)
            else -> KeepingPage(state, ::go)
        }
    }
}

@Composable
private fun BackLink(onBack: () -> Unit) {
    BasicText(
        "← Início",
        modifier = Modifier.clickable(role = Role.Button, onClick = onBack).padding(vertical = 6.dp),
        style = LocalBody.current.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
    )
}

@Composable
private fun ColumnScope.FormPage(state: FeedbackUiState, controller: FeedbackController, go: (suspend FeedbackController.() -> Unit) -> Unit) {
    if (state.week == null) return
    if (state.sentThisWeek) {
        MainButton("Ver o que estás a manter", state.busy) { go { open(FeedbackPage.Keeping) } }
        return
    }
    BasicText(
        "Responde com calma. Não há respostas certas nem erradas: serve para veres o que estás a conseguir manter.",
        style = LocalBody.current.copy(fontSize = 15.sp, lineHeight = 21.sp),
    )
    for (question in state.questions) {
        QuestionCard(question, state, controller)
    }
    MainButton("Enviar feedback", state.busy) { go { send() } }
}

@Composable
private fun QuestionCard(question: Question, state: FeedbackUiState, controller: FeedbackController) {
    val body = LocalBody.current
    val answer = state.answers[question.key]
    Column(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).border(1.dp, Brand.Border, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val optional = question is Question.Text || question is Question.Number
        BasicText(
            question.label + if (optional) " (opcional)" else "",
            style = body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 16.sp),
        )
        when (question) {
            is Question.Choice -> ChipRow(question.options.map { it.value to it.label }, setOfNotNull((answer as? Answer.Choice)?.value)) {
                controller.choose(question.key, it)
            }
            is Question.Days -> {
                BasicText(question.hint, style = body.copy(fontSize = 14.sp))
                ChipRow((0..7).map { "$it" to "$it" }, setOfNotNull((answer as? Answer.Days)?.days?.toString()), small = true) {
                    controller.setDays(question.key, it.toInt())
                }
            }
            is Question.Many -> {
                BasicText(question.hint, style = body.copy(fontSize = 14.sp))
                val picked = (answer as? Answer.Many)?.values.orEmpty()
                question.options.chunked(2).forEach { row ->
                    ChipRow(row.map { it.value to it.label }, picked) { controller.toggleMany(question, it) }
                }
            }
            is Question.Text -> TextArea((answer as? Answer.Text)?.text.orEmpty()) { controller.write(question.key, it) }
            is Question.Number -> {
                if (answer != null && state.numberTexts[question.key] != null) {
                    BasicText("Já registado esta semana. Podes alterar.", style = body.copy(fontSize = 13.sp))
                }
                Field(question.unit, state.numberTexts[question.key].orEmpty(), { controller.writeNumber(question.key, it) }, KeyboardType.Decimal)
            }
        }
        state.problems[question.key]?.let {
            BasicText(
                it,
                Modifier.fillMaxWidth().background(Brand.LightSalmon, RoundedCornerShape(10.dp)).padding(8.dp),
                body.copy(fontSize = 13.sp),
            )
        }
    }
}

@Composable
private fun ChipRow(options: List<Pair<String, String>>, picked: Set<String>, small: Boolean = false, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (small) 4.dp else 8.dp)) {
        for ((value, label) in options) {
            val on = value in picked
            Box(
                Modifier
                    .then(if (small) Modifier.size(30.dp) else Modifier.weight(1f).heightIn(min = 40.dp))
                    .background(if (on) Brand.Rind else Brand.Cream, if (small) CircleShape else RoundedCornerShape(99.dp))
                    .border(1.dp, if (on) Brand.Rind else Brand.Border, if (small) CircleShape else RoundedCornerShape(99.dp))
                    .clickable(role = Role.RadioButton) { onPick(value) }
                    .semantics { selected = on }
                    .padding(horizontal = if (small) 0.dp else 8.dp, vertical = if (small) 0.dp else 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    label,
                    style = LocalBody.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Brand.Cream else Brand.Seed),
                )
            }
        }
    }
}

@Composable
internal fun TextArea(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(1000)) },
        textStyle = LocalBody.current,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp)
            .background(Brand.Cream, RoundedCornerShape(14.dp))
            .border(1.dp, Brand.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
    )
}

@Composable
private fun ColumnScope.KeepingPage(state: FeedbackUiState, go: (suspend FeedbackController.() -> Unit) -> Unit) {
    val body = LocalBody.current
    state.reply?.let { reply ->
        Column(
            Modifier.fillMaxWidth().background(Brand.LightSalmon, RoundedCornerShape(18.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText(FeedbackTexts.REPLY_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 15.sp))
            BasicText(reply, style = body.copy(fontSize = 15.sp, lineHeight = 21.sp))
        }
    }
    if (state.keeping.isEmpty() && state.choices.isEmpty()) {
        BasicText(FeedbackTexts.NO_FEEDBACK_YET, style = body)
    }
    for (row in state.keeping + state.choices) {
        Column(
            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).border(1.dp, Brand.Border, RoundedCornerShape(18.dp)).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText(row.label, Modifier.weight(1f), body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind))
                row.state?.let { StateChip(it) }
            }
            BasicText(row.text, style = body.copy(fontSize = 15.sp))
        }
    }
    if (state.week != null && !state.sentThisWeek) {
        MainButton("Feedback da semana", state.busy) { go { open(FeedbackPage.Form) } }
    }
}

/** Light green, honey or cream with a border: three states, never red (brand tone). */
@Composable
internal fun StateChip(state: FeedbackState) {
    val background = when (state) {
        FeedbackState.CorreuBem -> Brand.LightGreen
        FeedbackState.AConstruir -> Brand.Honey
        FeedbackState.FicouParaAProxima -> Brand.Cream
    }
    BasicText(
        state.label,
        Modifier.background(background, RoundedCornerShape(99.dp))
            .then(if (state == FeedbackState.FicouParaAProxima) Modifier.border(1.dp, Brand.Border, RoundedCornerShape(99.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        LocalBody.current.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand.Seed),
    )
}
