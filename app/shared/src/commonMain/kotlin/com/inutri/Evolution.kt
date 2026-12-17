package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlin.math.abs
import kotlin.math.round

// ---------------------------------------------------------------------------
// Progresso: evolution and recording measurements (INU-18; the tab is Progresso since INU-75). She is compared only with herself.
// Units and display rules: docs/modelo-de-dados.md, "Measurements and doses".
// ---------------------------------------------------------------------------

enum class MeasureUnit(val db: String, val label: String) { Kg("kg", "kg"), Cm("cm", "cm"), Percent("percent", "%") }

enum class MeasureKind(val db: String, val label: String) {
    Weight("weight", "Peso"), Waist("waist", "Perímetro da cintura"), Hip("hip", "Perímetro da anca"),
    FatMass("fat_mass", "Massa gorda"), MuscleMass("muscle_mass", "Massa muscular"),
}

/** A measurements row. [pending] until the professional confirms it. */
data class Measurement(
    val day: LocalDate,
    val kind: MeasureKind,
    val value: Double,
    val unit: MeasureUnit,
    val byPatient: Boolean,
    val pending: Boolean,
)

/** How the professional chose to show fat and muscle mass for her (patients.fat_mass_display, muscle_mass_display). */
data class MassDisplay(val fat: MeasureUnit = MeasureUnit.Kg, val muscle: MeasureUnit = MeasureUnit.Kg)

/** One value on a chart or card, in the unit it is shown in. */
data class Point(val day: LocalDate, val value: Double, val unit: MeasureUnit, val byPatient: Boolean, val pending: Boolean)

private fun round1(value: Double) = round(value * 10) / 10

/**
 * The value in her display unit. Fat and muscle mass convert with the weight of the same day;
 * with no weight that day, the value stays in the unit it was recorded in.
 */
fun displayed(m: Measurement, display: MassDisplay, all: List<Measurement>): Point {
    val asRecorded = Point(m.day, m.value, m.unit, m.byPatient, m.pending)
    val target = when (m.kind) {
        MeasureKind.FatMass -> display.fat
        MeasureKind.MuscleMass -> display.muscle
        else -> m.unit
    }
    if (target == m.unit) return asRecorded
    val weight = preferred(all.filter { it.kind == MeasureKind.Weight && it.day == m.day })?.value ?: return asRecorded
    val value = if (target == MeasureUnit.Percent) m.value / weight * 100 else m.value * weight / 100
    return asRecorded.copy(value = round1(value), unit = target)
}

/** Of several values on one day: the confirmed one first, then the latest. */
private fun preferred(sameDay: List<Measurement>): Measurement? = sameDay.lastOrNull { !it.pending } ?: sameDay.lastOrNull()

/** One point per day for [kind], oldest first. [all] comes ordered by day and creation time. */
fun series(all: List<Measurement>, kind: MeasureKind, display: MassDisplay): List<Point> =
    all.filter { it.kind == kind }.groupBy { it.day }.entries.sortedBy { it.key }
        .mapNotNull { preferred(it.value) }.map { displayed(it, display, all) }

/** The points from the plan start on; all of them when there is no plan or nothing since it started. */
fun sinceStart(points: List<Point>, start: LocalDate?): List<Point> {
    if (start == null) return points
    val since = points.filter { it.day >= start }
    return since.ifEmpty { points }
}

/** First and last value in the same unit as the last one; null with fewer than two. */
data class Change(val first: Point, val last: Point) {
    val delta get() = round1(last.value - first.value)
}

fun change(points: List<Point>): Change? {
    val last = points.lastOrNull() ?: return null
    val first = points.firstOrNull { it.unit == last.unit } ?: return null
    return if (first == last) null else Change(first, last)
}

/** "86,1 kg", "31,2 %". */
fun valueLabel(value: Double, unit: MeasureUnit) = "${measurementText(value)} ${unit.label}"

/** "−6,3 kg", "+0,3 kg", "0 kg" (a real minus sign). */
fun deltaLabel(delta: Double, unit: MeasureUnit): String {
    val sign = when {
        delta < 0 -> "−"
        delta > 0 -> "+"
        else -> ""
    }
    return "$sign${valueLabel(abs(delta), unit)}"
}

/** "−6,3 kg em 11 semanas"; under a week, "−0,4 kg desde 20 nov". */
fun weightSummary(change: Change): String {
    val weeks = change.first.day.daysUntil(change.last.day) / 7
    val delta = deltaLabel(change.delta, change.last.unit)
    return when {
        weeks == 0 -> "$delta desde ${dayLabel(change.first.day)}"
        weeks == 1 -> "$delta em 1 semana"
        else -> "$delta em $weeks semanas"
    }
}

/** Who recorded it: "Registo teu, 23 nov · por confirmar" or "Registo da tua nutricionista, 16 nov". */
fun recordedLabel(point: Point): String {
    val who = if (point.byPatient) EvolutionTexts.BY_YOU else EvolutionTexts.BY_PROFESSIONAL
    val pending = if (point.pending) " · ${EvolutionTexts.PENDING}" else ""
    return "$who, ${dayLabel(point.day)}$pending"
}

/** A dose on the weight chart; [label] only where the dose changes, so the chart stays readable. */
data class DoseMark(val day: LocalDate, val label: String?)

fun doseMarks(doses: List<Dose>, from: LocalDate, to: LocalDate): List<DoseMark> {
    var previous: Double? = null
    return doses.sortedBy { it.takenOn }.mapNotNull { dose ->
        val changed = dose.mg != previous
        previous = dose.mg
        if (dose.takenOn < from || dose.takenOn > to) null else DoseMark(dose.takenOn, if (changed) doseLabel(dose.mg) else null)
    }
}

// ---------------------------------------------------------------------------
// Recording (App · Registar medição): only what she measured.
// ---------------------------------------------------------------------------

enum class FormField { Day, Weight, Waist, Hip, Fat, Muscle, All }

data class MeasurementForm(
    val day: LocalDate,
    val weight: String = "",
    val waist: String = "",
    val hip: String = "",
    val fat: String = "",
    val muscle: String = "",
    /** Fat and muscle mass as her scale shows them: kg or %. */
    val massUnit: MeasureUnit = MeasureUnit.Kg,
)

sealed interface FormResult {
    data class Problems(val problems: Map<FormField, String>) : FormResult
    data class Entries(val entries: List<Measurement>) : FormResult
}

/** Plausible ranges, to catch a typo; never a judgement on the value. */
private fun rangeOf(field: FormField, massUnit: MeasureUnit): ClosedFloatingPointRange<Double> = when (field) {
    FormField.Weight -> 20.0..400.0
    FormField.Waist, FormField.Hip -> 30.0..250.0
    else -> if (massUnit == MeasureUnit.Percent) 1.0..90.0 else 1.0..300.0
}

/** Her filled values as pending measurements recorded by her, or what to fix. */
fun formEntries(form: MeasurementForm, today: LocalDate): FormResult {
    val fields = listOf(
        Triple(FormField.Weight, form.weight, MeasureKind.Weight to MeasureUnit.Kg),
        Triple(FormField.Waist, form.waist, MeasureKind.Waist to MeasureUnit.Cm),
        Triple(FormField.Hip, form.hip, MeasureKind.Hip to MeasureUnit.Cm),
        Triple(FormField.Fat, form.fat, MeasureKind.FatMass to form.massUnit),
        Triple(FormField.Muscle, form.muscle, MeasureKind.MuscleMass to form.massUnit),
    )
    val problems = mutableMapOf<FormField, String>()
    if (form.day > today) problems[FormField.Day] = EvolutionTexts.FUTURE_DAY
    val entries = fields.filter { it.second.isNotBlank() }.mapNotNull { (field, text, kindUnit) ->
        val value = parseMeasurement(text)
        if (value == null || value !in rangeOf(field, form.massUnit)) {
            problems[field] = EvolutionTexts.CHECK_VALUE
            null
        } else {
            Measurement(form.day, kindUnit.first, value, kindUnit.second, byPatient = true, pending = true)
        }
    }
    if (entries.isEmpty() && problems.keys.none { it != FormField.Day }) problems[FormField.All] = EvolutionTexts.FILL_ONE
    return if (problems.isEmpty()) FormResult.Entries(entries) else FormResult.Problems(problems)
}

/** Patient app voice: warm, about her own path only. No advice. */
object EvolutionTexts {
    const val TITLE = "O teu caminho"
    const val SUBTITLE = "Comparado só contigo, semana a semana."
    fun since(day: LocalDate) = "Desde ${day.day} de ${longMonths[day.month.ordinal]}"
    const val WEIGHT = "Peso"
    const val DOSES_CAPTION = "Doses de medicação registadas pela tua nutricionista"
    const val PENDING_CAPTION = "Círculo vazio: valor teu, por confirmar."
    const val MEASURES = "Medidas desde o início"
    const val NO_DATA = "Ainda não há medições. Quando tu ou a tua nutricionista registarem uma, aparece aqui."
    const val RECORD = "+ Registar medição"
    const val BY_YOU = "Registo teu"
    const val BY_PROFESSIONAL = "Registo da tua nutricionista"
    const val PENDING = "por confirmar"
    const val LOAD_FAILED = "Não conseguimos carregar o teu progresso. Verifica a internet e tenta outra vez."

    const val FORM_TITLE = "Registar medição"
    const val FORM_BACK = "‹ Progresso"
    const val FORM_SUBTITLE = "Preenche só o que mediste. A tua nutricionista recebe os valores."
    const val DAY = "Data"
    const val MASS_TITLE = "Massa gorda e massa muscular"
    const val MASS_HINT = "como aparece na tua balança"
    const val SEND = "Enviar à tua nutricionista"
    const val SEND_NOTE = "Aparece no teu gráfico logo a seguir. A tua nutricionista confirma os valores."
    const val SENT = "Enviado. Já está no teu gráfico, por confirmar."
    const val SEND_FAILED = "Não conseguimos enviar. Verifica a internet e tenta outra vez."
    const val FUTURE_DAY = "A data não pode ser depois de hoje."
    const val CHECK_VALUE = "Confirma este valor."
    const val FILL_ONE = "Preenche pelo menos um valor."
    const val PREVIOUS_DAY = "‹ Dia anterior"
    const val NEXT_DAY = "Dia seguinte ›"
}

private val longMonths = listOf(
    "janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro",
)
