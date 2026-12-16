package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up measurements and doses only. */
class EvolutionTest {
    private fun day(text: String) = LocalDate.parse(text)
    private fun m(d: String, kind: MeasureKind, value: Double, unit: MeasureUnit, byPatient: Boolean = false, pending: Boolean = false) =
        Measurement(day(d), kind, value, unit, byPatient, pending)

    private val kg = MeasureUnit.Kg
    private val pct = MeasureUnit.Percent

    @Test
    fun fatMassConvertsWithTheSameDayWeight() {
        val all = listOf(
            m("2026-09-01", MeasureKind.Weight, 90.0, kg),
            m("2026-09-01", MeasureKind.FatMass, 36.0, kg),
            m("2026-10-01", MeasureKind.FatMass, 40.0, pct),
        )
        val shown = series(all, MeasureKind.FatMass, MassDisplay(fat = pct))
        assertEquals(Point(day("2026-09-01"), 40.0, pct, false, false), shown[0])
        assertEquals(40.0, shown[1].value)

        // In kg: the % value converts with the weight of that day; with no weight that day it stays in %.
        val inKg = series(all, MeasureKind.FatMass, MassDisplay(fat = kg))
        assertEquals(36.0 to kg, inKg[0].value to inKg[0].unit)
        assertEquals(40.0 to pct, inKg[1].value to inKg[1].unit)
    }

    @Test
    fun onePointPerDayPreferringTheConfirmedValue() {
        val all = listOf(
            m("2026-11-23", MeasureKind.Weight, 86.4, kg),
            m("2026-11-23", MeasureKind.Weight, 86.0, kg, byPatient = true, pending = true),
            m("2026-11-16", MeasureKind.Weight, 87.0, kg),
        )
        val points = series(all, MeasureKind.Weight, MassDisplay())
        assertEquals(listOf(87.0, 86.4), points.map { it.value })
    }

    @Test
    fun sinceThePlanStartAndTheChange() {
        val points = listOf(
            Point(day("2026-08-01"), 95.0, kg, false, false),
            Point(day("2026-09-01"), 92.4, kg, false, false),
            Point(day("2026-11-17"), 86.1, kg, true, true),
        )
        val since = sinceStart(points, day("2026-09-01"))
        assertEquals(2, since.size)
        assertEquals(points, sinceStart(points, null))
        assertEquals(points, sinceStart(points, day("2027-01-01")))
        val change = assertNotNull(change(since))
        assertEquals(-6.3, change.delta)
        assertEquals("−6,3 kg em 11 semanas", weightSummary(change))
        assertNull(change(since.take(1)))
    }

    @Test
    fun theChangeOnlyComparesTheSameUnit() {
        val points = listOf(
            Point(day("2026-09-01"), 30.0, pct, false, false),
            Point(day("2026-10-01"), 31.0, kg, false, false),
            Point(day("2026-11-01"), 30.5, kg, false, false),
        )
        assertEquals(-0.5, change(points)?.delta)
    }

    @Test
    fun labels() {
        assertEquals("94 cm", valueLabel(94.0, MeasureUnit.Cm))
        assertEquals("31,2 %", valueLabel(31.2, pct))
        assertEquals("−7 cm", deltaLabel(-7.0, MeasureUnit.Cm))
        assertEquals("+0,3 kg", deltaLabel(0.3, kg))
        assertEquals("0 kg", deltaLabel(0.0, kg))
        val week = Change(Point(day("2026-11-20"), 86.5, kg, false, false), Point(day("2026-11-23"), 86.1, kg, false, false))
        assertEquals("−0,4 kg desde 20 nov", weightSummary(week))
        assertEquals("Registo teu, 23 nov · por confirmar", recordedLabel(Point(day("2026-11-23"), 94.0, MeasureUnit.Cm, true, true)))
        assertEquals("Registo da tua nutricionista, 16 nov", recordedLabel(Point(day("2026-11-16"), 94.0, MeasureUnit.Cm, false, false)))
        assertEquals("Desde 1 de setembro", EvolutionTexts.since(day("2026-09-01")))
    }

    @Test
    fun doseMarksLabelOnlyWhereTheDoseChanges() {
        val doses = listOf(
            Dose(day("2026-08-25"), 2.5), Dose(day("2026-09-01"), 2.5), Dose(day("2026-09-08"), 5.0),
            Dose(day("2026-09-15"), 5.0), Dose(day("2026-12-01"), 7.5),
        )
        val marks = doseMarks(doses, day("2026-09-01"), day("2026-11-30"))
        assertEquals(listOf(null, "5 mg", null), marks.map { it.label })
        assertEquals(day("2026-09-01"), marks.first().day)
    }

    // Form -----------------------------------------------------------------

    private val today = day("2026-12-04")

    @Test
    fun onlyWhatSheMeasuredGoesInAsPendingAndHers() {
        val result = formEntries(MeasurementForm(today, weight = "86,1", fat = "31,24", massUnit = pct), today)
        val entries = assertIs<FormResult.Entries>(result).entries
        assertEquals(
            listOf(
                Measurement(today, MeasureKind.Weight, 86.1, kg, byPatient = true, pending = true),
                Measurement(today, MeasureKind.FatMass, 31.2, pct, byPatient = true, pending = true),
            ),
            entries,
        )
    }

    @Test
    fun formProblems() {
        val empty = assertIs<FormResult.Problems>(formEntries(MeasurementForm(today), today)).problems
        assertEquals(setOf(FormField.All), empty.keys)

        val bad = assertIs<FormResult.Problems>(formEntries(MeasurementForm(today, weight = "8,61", waist = "abc", fat = "95", massUnit = pct), today)).problems
        assertEquals(setOf(FormField.Weight, FormField.Waist, FormField.Fat), bad.keys)

        val future = assertIs<FormResult.Problems>(formEntries(MeasurementForm(day("2026-12-05"), weight = "86"), today)).problems
        assertEquals(setOf(FormField.Day), future.keys)

        // 95 kg of fat mass is a value in kg, not a typo.
        assertIs<FormResult.Entries>(formEntries(MeasurementForm(today, fat = "95"), today))
    }

    // Rows -----------------------------------------------------------------

    @Test
    fun readsAndWritesRows() {
        val row = Json.parseToJsonElement(
            """{"measured_on":"2026-11-23","kind":"fat_mass","value":"31.2","unit":"percent","recorded_by":"patient","status":"pending"}""",
        ).jsonObject
        assertEquals(Measurement(day("2026-11-23"), MeasureKind.FatMass, 31.2, pct, byPatient = true, pending = true), measurementOf(row))
        assertNull(measurementOf(Json.parseToJsonElement("""{"measured_on":"2026-11-23","kind":"bmi","value":1,"unit":"kg"}""").jsonObject))

        val out = newMeasurementRow("p1", Measurement(today, MeasureKind.Waist, 94.0, MeasureUnit.Cm, byPatient = true, pending = true))
        assertEquals("patient", (out["recorded_by"] as JsonPrimitive).content)
        assertEquals("pending", (out["status"] as JsonPrimitive).content)
        assertEquals("cm", (out["unit"] as JsonPrimitive).content)
        assertTrue("confirmed_at" !in out)
    }

    @Test
    fun measuresUseTheirFullNamesAndKeepTheirKeys() {
        assertEquals(
            listOf(
                "weight" to "Peso", "waist" to "Perímetro da cintura", "hip" to "Perímetro da anca",
                "fat_mass" to "Massa gorda", "muscle_mass" to "Massa muscular",
            ),
            MeasureKind.entries.map { it.db to it.label },
        )
    }

    @Test
    fun aRecordIsAMedicaoAndTheBodyHasMedidas() {
        assertEquals("+ Registar medição", EvolutionTexts.RECORD)
        assertEquals("Ainda não há medições. Quando tu ou a tua nutricionista registarem uma, aparece aqui.", EvolutionTexts.NO_DATA)
    }
}
