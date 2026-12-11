package com.inutri

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

/** Made-up plans, foods and documents only. */
class PlanTest {
    private fun day(text: String) = LocalDate.parse(text)

    private fun version(number: Int, note: String? = null, vararg meals: PlanMeal) = PlanVersion(number, note, meals.toList())

    private val breakfast = PlanMeal("Pequeno-almoço", 0, listOf(PlanItem("Iogurte natural", 125.0), PlanItem("Flocos de aveia", 30.0)))
    private val lunch = PlanMeal("Almoço", 1, listOf(PlanItem("Peito de frango grelhado", 120.0)))

    @Test
    fun showsTheLatestPublishedVersionOfThePlanThatIncludesToday() {
        val plans = listOf(
            PlanRecord(day("2026-06-01"), day("2026-08-31"), null, listOf(version(1, "Antigo", breakfast))),
            PlanRecord(day("2026-09-01"), day("2026-12-15"), 3, listOf(version(1, "Primeira", breakfast), version(2, "Segunda", lunch, breakfast))),
        )
        val plan = assertNotNull(activePlan(plans, day("2026-11-23")))
        assertEquals("Segunda", plan.note)
        assertEquals(listOf("Pequeno-almoço", "Almoço"), plan.meals.map { it.name })
        assertEquals(3, plan.medicationWeekday)
    }

    @Test
    fun noPlanAfterTheEndDateOrWithNothingPublished() {
        val plans = listOf(PlanRecord(day("2026-09-01"), day("2026-12-15"), null, listOf(version(1, null, breakfast))))
        assertNull(activePlan(plans, day("2026-12-16")))
        assertNull(activePlan(plans, day("2026-08-31")))
        assertNull(activePlan(listOf(PlanRecord(day("2026-09-01"), day("2026-12-15"), null, emptyList())), day("2026-10-01")))
        assertNotNull(activePlan(plans, day("2026-12-15")))
    }

    @Test
    fun aBlankNoteIsNoNote() {
        val plans = listOf(PlanRecord(day("2026-09-01"), day("2026-12-15"), null, listOf(version(1, "   ", breakfast))))
        assertNull(activePlan(plans, day("2026-10-01"))?.note)
    }

    @Test
    fun weeksCountFromTheStartDate() {
        val start = day("2026-09-01")
        val end = day("2026-12-14") // 105 days: exactly 15 weeks
        assertEquals(PlanWeek(1, 15), planWeek(start, end, start))
        assertEquals(PlanWeek(1, 15), planWeek(start, end, day("2026-09-07")))
        assertEquals(PlanWeek(2, 15), planWeek(start, end, day("2026-09-08")))
        assertEquals(PlanWeek(13, 15), planWeek(start, end, day("2026-11-30")))
        assertEquals(PlanWeek(15, 15), planWeek(start, end, end))
        // A last, shorter week still counts as a week.
        assertEquals(PlanWeek(16, 16), planWeek(start, day("2026-12-15"), day("2026-12-15")))
    }

    @Test
    fun periodLabelAsInTheMockup() {
        val plan = ActivePlan(day("2026-09-01"), day("2026-12-14"), null, null, emptyList())
        assertEquals("1 set – 14 dez · semana 13 de 15", planPeriodLabel(plan, day("2026-11-30")))
    }

    @Test
    fun gramsWithADecimalComma() {
        assertEquals("125 g", gramsLabel(125.0))
        assertEquals("12,5 g", gramsLabel(12.5))
        assertEquals("80 g", gramsLabel(80.04))
    }

    @Test
    fun longDayAndFirstName() {
        assertEquals("Segunda, 23 de novembro", longDayLabel(day("2026-11-23")))
        assertEquals("Domingo, 6 de dezembro", longDayLabel(day("2026-12-06")))
        assertEquals(0, weekdayIndex(day("2026-11-23")))
        assertEquals(6, weekdayIndex(day("2026-12-06")))
        assertEquals("Ana", firstName("  Ana Martins "))
        assertNull(firstName(" "))
        assertNull(firstName(null))
    }

    // Documents ------------------------------------------------------------

    private val shared = Instant.parse("2026-11-20T10:00:00Z")

    private fun document(seen: String? = null, updated: String? = null, name: String = "Guia do prato", path: String = "prof/guia.pdf") =
        PatientDocument("d-$name", name, path, shared, seen?.let(Instant::parse), updated?.let(Instant::parse))

    @Test
    fun newUntilOpenedUpdatedWhenReplacedAfterwards() {
        assertEquals(DocumentBadge.New, documentBadge(document()))
        assertEquals(DocumentBadge.New, documentBadge(document(updated = "2026-11-25T10:00:00Z")))
        assertNull(documentBadge(document(seen = "2026-11-21T10:00:00Z")))
        assertNull(documentBadge(document(seen = "2026-11-26T10:00:00Z", updated = "2026-11-25T10:00:00Z")))
        assertEquals(DocumentBadge.Updated, documentBadge(document(seen = "2026-11-21T10:00:00Z", updated = "2026-11-25T10:00:00Z")))
    }

    @Test
    fun badgedDocumentsComeFirst() {
        val old = document(seen = "2026-11-21T10:00:00Z", name = "Antigo")
        val fresh = document(name = "Novo")
        assertEquals(listOf("Novo", "Antigo"), sortDocuments(listOf(old, fresh)).map { it.name })
    }

    @Test
    fun fileKindTypeAndSafeName() {
        assertEquals("PDF", documentKind("prof/a.PDF"))
        assertEquals("Imagem", documentKind("prof/a.jpg"))
        assertEquals("Documento", documentKind("prof/a"))
        assertEquals("application/pdf", documentMimeType("prof/a.pdf"))
        assertEquals("Guia_ do prato.pdf", documentFileName(document(name = "Guia/ do prato")))
        assertEquals("documento", documentFileName(document(name = "   ", path = "prof/x")))
    }

    // Rows from the server -------------------------------------------------

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun readsAPlanRowWithEmbeddedVersionsAndLeavesDraftsOut() {
        val row = json(
            """
            {"start_date":"2026-09-01","end_date":"2026-12-15","medication_weekday":2,
             "plan_versions":[
               {"version":1,"status":"published","note_to_patient":"Um passo de cada vez.",
                "plan_meals":[{"name":"Lanche","position":2,"plan_items":[{"grams":150,"foods":{"name":"Maçã"}}]}]},
               {"version":2,"status":"draft","note_to_patient":"Rascunho","plan_meals":[]}
             ]}
            """,
        )
        val record = assertNotNull(planRecordOf(row))
        assertEquals(2, record.medicationWeekday)
        assertEquals(1, record.versions.size)
        assertEquals(PlanItem("Maçã", 150.0), record.versions.single().meals.single().items.single())
    }

    @Test
    fun readsAPatientDocumentRow() {
        val row = json(
            """
            {"id":"pd1","shared_at":"2026-11-20T10:00:00+00:00","seen_at":null,
             "library_documents":{"name":"Como medir a cintura","storage_path":"prof/cintura.pdf","updated_at":"2026-11-22T09:30:00.123+00:00"}}
            """,
        )
        val document = assertNotNull(patientDocumentOf(row))
        assertEquals("Como medir a cintura", document.name)
        assertNull(document.seenAt)
        assertEquals(Instant.parse("2026-11-22T09:30:00.123Z"), document.updatedAt)
        assertEquals(DocumentCategory.Document, document.category)
        assertNull(patientDocumentOf(json("""{"id":"pd2","shared_at":"2026-11-20T10:00:00Z"}""")))
    }

    // Categories (INU-75) ---------------------------------------------------

    @Test
    fun readsTheCategoryOfARow() {
        val row = json(
            """
            {"id":"pd3","shared_at":"2026-11-20T10:00:00Z","seen_at":null,
             "library_documents":{"name":"Creme de abóbora","category":"recipe","storage_path":"prof/creme.pdf","updated_at":null}}
            """,
        )
        assertEquals(DocumentCategory.Recipe, assertNotNull(patientDocumentOf(row)).category)
    }

    @Test
    fun anUnknownOrMissingCategoryIsASupportDocument() {
        assertEquals(DocumentCategory.Recipe, DocumentCategory.of("recipe"))
        assertEquals(DocumentCategory.Tool, DocumentCategory.of("tool"))
        assertEquals(DocumentCategory.Document, DocumentCategory.of("document"))
        assertEquals(DocumentCategory.Document, DocumentCategory.of(null))
        assertEquals(DocumentCategory.Document, DocumentCategory.of("coaching"))
    }

    @Test
    fun splitsHerDocumentsByCategoryEachInItsOwnOrder() {
        val recipeSeen = document(seen = "2026-11-21T10:00:00Z", name = "Salada de grão").copy(category = DocumentCategory.Recipe)
        val recipeNew = document(name = "Panquecas de aveia").copy(category = DocumentCategory.Recipe, sharedAt = Instant.parse("2026-11-01T10:00:00Z"))
        val tool = document(name = "Registo de sinais de fome").copy(category = DocumentCategory.Tool)
        val guide = document(seen = "2026-11-21T10:00:00Z", name = "Guia do prato")
        val shelves = documentShelves(listOf(recipeSeen, guide, tool, recipeNew))
        assertEquals(listOf(recipeNew, recipeSeen), shelves.recipes)
        assertEquals(listOf(guide), shelves.documents)
        assertEquals(listOf(tool), shelves.tools)
        assertEquals(DocumentShelves(emptyList(), emptyList(), emptyList()), documentShelves(emptyList()))
    }

    @Test
    fun aToolKeepsItsUpdatedBadge() {
        val tool = document(seen = "2026-11-21T10:00:00Z", updated = "2026-11-25T10:00:00Z", name = "Ficha de registo").copy(category = DocumentCategory.Tool)
        assertEquals(DocumentBadge.Updated, documentBadge(documentShelves(listOf(tool)).tools.single()))
    }

    // The patient plan (INU-84) ------------------------------------------

    private val values = MealValues(kcal = 452.4, proteinG = 20.0, carbsG = 50.04, fatG = 12.55, insaSource = true)

    @Test
    fun theTextIsTheProfessionalsTextWhenSheWroteOne() {
        val meal = PlanMeal("Almoço", 1, listOf(PlanItem("Peito de frango", 120.0)), patientText = "  Salada de grão com atum\nUma peça de fruta \n")
        assertEquals("Salada de grão com atum\nUma peça de fruta", mealText(meal))
        assertEquals("Salada de grão com atum, Uma peça de fruta", mealSummary(meal))
    }

    @Test
    fun aMealThatFollowsTheCalculationsReadsQuantityBeforeTheFood() {
        val meal = PlanMeal("Almoço", 1, listOf(PlanItem("Peito de frango", 120.0), PlanItem("Azeite", 12.5), PlanItem("Leite UHT meio-gordo", 200.0)))
        assertEquals("120 g de peito de frango\n12,5 g de azeite\n200 g de leite UHT meio-gordo", mealText(meal))
        assertEquals("120 g de peito de frango, 12,5 g de azeite, 200 g de leite UHT meio-gordo", mealSummary(meal))
        assertEquals("100 g de UHT magro", calculationsText(listOf(PlanItem("UHT magro", 100.0))))
        assertEquals("", mealSummary(PlanMeal("Lanche", 2, emptyList())))
    }

    @Test
    fun timeAndNameAsTheHeadingOfAMeal() {
        assertEquals("8h", timeLabel(LocalTime(8, 0)))
        assertEquals("10h30", timeLabel(LocalTime(10, 30)))
        assertEquals("13h05", timeLabel(LocalTime(13, 5)))
        assertNull(timeLabel(null))
        assertEquals("8h · Pequeno-almoço", mealHeading(breakfast.copy(time = LocalTime(8, 0))))
        assertEquals("Pequeno-almoço", mealHeading(breakfast))
    }

    @Test
    fun valuesOnlyWhenTheProfessionalLeftThemOn() {
        val on = lunch.copy(values = values)
        assertEquals(values, shownValues(on))
        assertNull(shownValues(on.copy(showNutrition = false)))
        assertNull(shownValues(lunch))
        assertEquals("452 kcal · proteína 20,0 g · hidratos 50,0 g · gordura 12,6 g", mealValuesLabel(values))
    }

    @Test
    fun theInsaLineGoesWithTheValuesShown() {
        val insa = lunch.copy(values = values)
        val own = breakfast.copy(values = values.copy(insaSource = false))
        assertEquals(true, showsInsaSource(listOf(own, insa)))
        assertEquals(false, showsInsaSource(listOf(own, insa.copy(showNutrition = false))))
        assertEquals(false, showsInsaSource(listOf(own)))
        assertEquals(false, showsInsaSource(emptyList()))
    }

    @Test
    fun readsThePatientPlanOfAMeal() {
        val row = json(
            """
            {"start_date":"2026-09-01","end_date":"2026-12-15","medication_weekday":null,
             "plan_versions":[{"version":1,"status":"published","note_to_patient":null,
               "plan_meals":[
                 {"id":"m1","name":"Pequeno-almoço","position":0,"time":"08:00:00","patient_text":"Papas de aveia","show_nutrition":true,
                  "plan_items":[{"grams":30,"foods":{"name":"Flocos de aveia"}}]},
                 {"id":"m2","name":"Lanche","position":1,"time":null,"patient_text":null,"show_nutrition":false,"plan_items":[]}
               ]}]}
            """,
        )
        val meals = assertNotNull(planRecordOf(row)).versions.single().meals
        assertEquals(PlanMeal("Pequeno-almoço", 0, listOf(PlanItem("Flocos de aveia", 30.0)), "m1", LocalTime(8, 0), "Papas de aveia", true), meals[0])
        assertEquals(PlanMeal("Lanche", 1, emptyList(), "m2", null, null, false), meals[1])
    }

    @Test
    fun readsStoredValuesAndPutsThemOnlyOnMealsWithValuesOn() {
        val read = assertNotNull(
            mealValuesOf(json("""{"plan_meal_id":"m1","kcal":452.4,"protein_g":"20.0","carbs_g":50.04,"fat_g":12.55,"insa_source":true}""")),
        )
        assertEquals("m1" to values, read)
        assertNull(mealValuesOf(json("""{"plan_meal_id":"m3","kcal":null,"protein_g":null,"carbs_g":null,"fat_g":null,"insa_source":null}""")))
        val record = PlanRecord(
            day("2026-09-01"), day("2026-12-15"), null,
            listOf(version(1, null, breakfast.copy(id = "m1"), lunch.copy(id = "m2", showNutrition = false))),
        )
        val meals = withMealValues(listOf(record), mapOf("m1" to values, "m2" to values)).single().versions.single().meals
        assertEquals(values, meals[0].values)
        assertNull(meals[1].values)
    }
}
