package com.inutri

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Progresso (INU-18, INU-75): weight with the doses, measures since the start, and the form to record. */
@Composable
internal fun ColumnScope.EvolutionTab(
    state: EvolutionUiState,
    planStart: LocalDate?,
    today: LocalDate,
    controller: EvolutionController,
    send: () -> Unit,
) {
    val form = state.form
    if (form != null) return RecordForm(form, state, today, controller, send)
    val body = LocalBody.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        planStart?.let { Small(EvolutionTexts.since(it)) }
        Title(EvolutionTexts.TITLE)
        Small(EvolutionTexts.SUBTITLE)
    }
    NoticeBox(state.notice)
    if (state.loading) return Small("A carregar…")
    val data = state.data ?: return
    val weights = sinceStart(series(data.measurements, MeasureKind.Weight, data.display), planStart)
    val others = listOf(MeasureKind.Waist, MeasureKind.Hip, MeasureKind.FatMass, MeasureKind.MuscleMass)
        .map { it to sinceStart(series(data.measurements, it, data.display), planStart) }
        .filter { it.second.isNotEmpty() }

    if (weights.isEmpty() && others.isEmpty()) {
        BasicText(EvolutionTexts.NO_DATA, style = body.copy(lineHeight = 22.sp))
    }
    if (weights.isNotEmpty()) WeightCard(weights, data.doses)
    if (others.isNotEmpty()) {
        BasicText(EvolutionTexts.MEASURES, Modifier.semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 18.sp))
        others.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (kind, points) -> Box(Modifier.weight(1f)) { MeasureCard(kind, points) } }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
    MainButton(EvolutionTexts.RECORD, busy = false) { controller.startRecording() }
}

@Composable
private fun WeightCard(points: List<Point>, doses: List<Dose>) {
    val body = LocalBody.current
    val last = points.last()
    val to = maxOf(last.day, doses.maxOfOrNull { it.takenOn } ?: last.day)
    val marks = doseMarks(doses, points.first().day, to)
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(EvolutionTexts.WEIGHT, Modifier.weight(1f).semantics { heading() }, body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 17.sp))
            BasicText(valueLabel(last.value, last.unit), style = body.copy(fontWeight = FontWeight.ExtraBold, fontSize = 17.sp))
        }
        change(points)?.let { Small(weightSummary(it)) }
        WeightChart(points, marks, to)
        Small(recordedLabel(last))
        if (marks.isNotEmpty()) Caption(EvolutionTexts.DOSES_CAPTION)
        if (points.any { it.pending }) Caption(EvolutionTexts.PENDING_CAPTION)
    }
}

@Composable
private fun Caption(text: String) {
    BasicText(text, style = LocalBody.current.copy(fontSize = 12.sp, color = Brand.Rind))
}

/** Weight line; her values still to confirm are hollow; doses as dashed lines with the dose where it changes. */
@Composable
private fun WeightChart(points: List<Point>, marks: List<DoseMark>, to: LocalDate) {
    val measurer = rememberTextMeasurer()
    val body = LocalBody.current
    val doseStyle = body.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Brand.Rind)
    val valueStyle = body.copy(fontSize = 11.sp, color = Brand.Seed)
    val from = points.first().day
    val span = maxOf(1, from.daysUntil(to)).toFloat()
    val low = points.minOf { it.value }
    val high = points.maxOf { it.value }
    val range = maxOf(high - low, 1.0)
    val description = if (points.size == 1) {
        "${EvolutionTexts.WEIGHT}: ${valueLabel(points.first().value, points.first().unit)}"
    } else {
        "${EvolutionTexts.WEIGHT}: de ${valueLabel(points.first().value, points.first().unit)} a ${valueLabel(points.last().value, points.last().unit)}"
    }
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = description }) {
        val padX = 22.dp.toPx()
        val top = 24.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        fun x(day: LocalDate) = padX + from.daysUntil(day) / span * (size.width - 2 * padX)
        fun y(value: Double) = (bottom - (value - low) / range * (bottom - top)).toFloat()

        for (mark in marks) {
            val mx = x(mark.day)
            drawLine(Brand.Lime, Offset(mx, top - 4.dp.toPx()), Offset(mx, bottom), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            mark.label?.let { label ->
                val text = measurer.measure(label, doseStyle)
                val lx = (mx - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(lx, 0f))
            }
        }
        if (points.size > 1) {
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.day), y(p.value)) else path.lineTo(x(p.day), y(p.value)) }
            drawPath(path, Brand.Rind, style = Stroke(width = 3.dp.toPx()))
        }
        val radius = 5.dp.toPx()
        for (p in points) {
            val c = Offset(x(p.day), y(p.value))
            if (p.pending) {
                drawCircle(Color.White, radius, c)
                drawCircle(Brand.Rind, radius, c, style = Stroke(width = 2.dp.toPx()))
            } else {
                drawCircle(Brand.Rind, radius, c)
            }
        }
        listOf(points.first(), points.last()).distinct().forEach { p ->
            val text = measurer.measure(measurementText(p.value), valueStyle)
            val lx = (x(p.day) - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
            drawText(text, topLeft = Offset(lx, (y(p.value) + radius + 2.dp.toPx()).coerceAtMost(size.height - text.size.height)))
        }
    }
}

@Composable
private fun MeasureCard(kind: MeasureKind, points: List<Point>) {
    val body = LocalBody.current
    val last = points.last()
    Card {
        BasicText(kind.label, style = body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
        BasicText(valueLabel(last.value, last.unit), style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 20.sp))
        change(points)?.let { BasicText(deltaLabel(it.delta, last.unit), style = body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)) }
        BasicText(recordedLabel(last), style = body.copy(fontSize = 12.sp, lineHeight = 16.sp))
    }
}

// ---------------------------------------------------------------------------
// Registar medição
// ---------------------------------------------------------------------------

@Composable
private fun ColumnScope.RecordForm(form: MeasurementForm, state: EvolutionUiState, today: LocalDate, controller: EvolutionController, send: () -> Unit) {
    val body = LocalBody.current
    BasicText(
        EvolutionTexts.FORM_BACK,
        Modifier.clickable(role = Role.Button) { controller.cancelRecording() }.padding(vertical = 6.dp),
        body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind, fontSize = 15.sp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Title(EvolutionTexts.FORM_TITLE)
        Small(EvolutionTexts.FORM_SUBTITLE)
    }
    NoticeBox(state.notice)

    BasicText(EvolutionTexts.DAY, style = body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        DayButton(EvolutionTexts.PREVIOUS_DAY, enabled = true) { controller.moveDay(-1) }
        BasicText(
            if (form.day == today) "Hoje, ${dayLabel(form.day)}" else dayLabel(form.day),
            Modifier.weight(1f),
            body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
        )
        DayButton(EvolutionTexts.NEXT_DAY, enabled = form.day < today) { controller.moveDay(1) }
    }
    Problem(state.problems[FormField.Day])

    NumberField("Peso (kg)", form.weight, state.problems[FormField.Weight]) { v -> controller.edit { it.copy(weight = v) } }
    NumberField("Perímetro da cintura (cm)", form.waist, state.problems[FormField.Waist]) { v -> controller.edit { it.copy(waist = v) } }
    NumberField("Perímetro da anca (cm)", form.hip, state.problems[FormField.Hip]) { v -> controller.edit { it.copy(hip = v) } }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(EvolutionTexts.MASS_TITLE, style = body.copy(fontWeight = FontWeight.ExtraBold, color = Brand.Rind, fontSize = 16.sp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (unit in listOf(MeasureUnit.Kg, MeasureUnit.Percent)) {
                val on = form.massUnit == unit
                BasicText(
                    unit.label,
                    Modifier.heightIn(min = 44.dp)
                        .background(if (on) Brand.LightGreen else Color.White, RoundedCornerShape(99.dp))
                        .border(1.dp, if (on) Brand.Rind else Brand.Border, RoundedCornerShape(99.dp))
                        .clickable(role = Role.RadioButton) { controller.edit { it.copy(massUnit = unit) } }
                        .semantics { selected = on }
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                    body.copy(fontWeight = FontWeight.Bold, color = Brand.Rind),
                )
            }
            Small(EvolutionTexts.MASS_HINT)
        }
    }
    val unit = form.massUnit.label
    NumberField("Massa gorda ($unit)", form.fat, state.problems[FormField.Fat]) { v -> controller.edit { it.copy(fat = v) } }
    NumberField("Massa muscular ($unit)", form.muscle, state.problems[FormField.Muscle]) { v -> controller.edit { it.copy(muscle = v) } }

    Problem(state.problems[FormField.All])
    MainButton(EvolutionTexts.SEND, state.busy, send)
    BasicText(EvolutionTexts.SEND_NOTE, Modifier.fillMaxWidth(), body.copy(fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
}

@Composable
private fun NumberField(label: String, value: String, problem: String?, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Field(label, value, { onChange(it.take(6)) }, KeyboardType.Decimal)
        Problem(problem)
    }
}

/** What to fix, in rind green on cream: never red (brand tone). */
@Composable
private fun Problem(text: String?) {
    if (text == null) return
    BasicText(text, style = LocalBody.current.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Brand.Rind))
}

@Composable
private fun DayButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier.heightIn(min = 44.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 12.dp),
        LocalBody.current.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (enabled) Brand.Rind else Brand.SoftSeed),
    )
}
