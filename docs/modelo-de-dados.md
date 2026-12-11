# inutri — data model (first version)

The single source for tables, fields and access rules. Every task that touches data builds on this file; a change to it goes in its own pull request first. Database: PostgreSQL on Supabase (EU). Migrations live in `supabase/migrations/` of the [inutri-web](https://github.com/Alcagoita/inutri-web) repository.

Conventions: `id uuid` primary keys, `created_at timestamptz default now()`, dates as `date`, times in UTC (shown in Europe/Lisbon). Health data never leaves these tables except to the professional's website and the patient's own app.

## People and access

| Table | Fields | Notes |
|---|---|---|
| `professionals` | `id` (= `auth.users.id`), `name`, `email`, `license_number` (nullable: the professional licence number, *cédula profissional*), `phone` (nullable) | One row per nutritionist. Today only one; built for several (team management later). `license_number`, `phone` and `email` go in the footer of the plan PDF (INU-79, INU-80); she fills them in her own profile, and the PDF leaves out the ones that are empty. |
| `patients` | `id`, `professional_id` → professionals, `auth_user_id` (nullable until the invite is accepted), `name`, `email` (nullable; unique when set), `on_glp1 bool`, `status` (`no_app` · `invited` · `active` · `deactivated`, default `no_app`), `invited_at`, `activated_at`, `deactivated_at`, `feedback_weekday` (no longer used: the feedback day comes from `first_consult_date`, INU-54), `fat_mass_display` (`kg` · `percent`), `muscle_mass_display` (`kg` · `percent`), `first_consult_date` (required, defaults to the creation date, editable), `next_consult_date` (nullable), `activity_level` (nullable: `sedentary` · `moderate` · `intense`; website labels Sedentária · Atividade moderada · Atividade intensa) | Each patient has exactly one professional. A patient can exist **without the app and without an email** (INU-48). Deactivated: login blocked, all data kept, can be reactivated. See "Patient app status" below. |

## Private clinical record (professional only, never readable by the app)

| Table | Fields |
|---|---|
| `clinical_records` | `patient_id` (PK) → patients, `birth_date`, `sex` (nullable: `female` · `male`; website labels Feminino · Masculino; used by the nutrition-needs formulas and the waist risk, INU-76), `profession`, `phone`, `height_cm`, `doctor`, `history`, `usual_medication`, `allergies`, `lab_results`, `habits`, `weight_history`, `goals`, `initial_weight_kg` and `target_weight_kg` (nullable `numeric(5,1)`, in kg, each between 20 and 400 when set; filled by the professional on the clinical record; the target weight also shows on the summary next to the current weight, website only; INU-86) |
| `clinical_notes` | `id`, `patient_id`, `consult_date`, `text` |
| `clinical_attachments` | `id`, `patient_id`, `name`, `storage_path` (bucket `clinical`) |
| `nutrition_assessments` | `id`, `patient_id` → patients, `assessed_on` (date), `weight_kg`, `height_cm`, `sex` (`female` · `male`), `age_years`, `waist_cm` (nullable), `activity_factor` (e.g. 1.2 · 1.55 · 1.725), `objective` (`lose` · `maintain` · `gain`), `glp1` bool, `target_kcal`, `protein_pct`, `carbs_pct`, `fat_pct`, `created_at` |

`clinical_notes` holds the notes of each consult. Since INU-89 the website shows them in the "Consultas" tab, next to that consult's goals, and no longer in the clinical record, which keeps what is filled in at the first consult. The table does not change and stays private.

`nutrition_assessments` (INU-76) keeps each calculation of the "Cálculos" tab (called "Necessidades" until INU-86) with the data it used and the targets the professional chose. The database checks that values are positive, that `activity_factor` is between 1 and 2.5, and that the three percentages add up to 100. BMI, waist risk, basal metabolism (Mifflin-St Jeor), energy needs, ideal and adjusted weight, water needs and macronutrient grams are worked out by the website from these saved values, with the formulas in docs/decisoes.md (INU-76). A saved calculation is never changed afterwards: the professional saves a new one (no update; she can delete a calculation saved by mistake). The plan sheet shows the energy and macronutrient targets of the patient's latest saved calculation next to the plan's day totals (website only, never in the app or the PDF); there are no micronutrient targets, only the day totals of the micronutrients `foods` already stores (INU-86).

`initial_weight_kg` and `target_weight_kg` (INU-86) are part of the private clinical record: written and read only by the professional (with `aal2`, for every app status), never by the patient. The ideal and adjusted weight shown next to them are worked out by the website with the INU-76 formulas, from `height_cm` and `initial_weight_kg`; they are not stored.

## Foods and products

| Table | Fields | Notes |
|---|---|---|
| `foods` | `id`, `name`, `section` (`fruta` · `legumes` · `cereais` · `laticinios` · `carne_peixe_ovos` · `leguminosas` · `gorduras` · `bebidas` · `outros`), `source` (`insa` · `edited` · `manual`), `insa_code` (nullable), and per 100 g: `kcal`, `protein_g`, `carbs_g`, `fat_g`, `fibre_g`, plus `sugars_g` (part of `carbs_g`), `saturated_fat_g` (part of `fat_g`) and `calcium_mg` (nullable: null = not known, never 0) | Editing an INSA food sets `source = edited`. No AI suggestions in the first version. Sugars, saturated fat and calcium added 1 December 2026 (INU-41). |
| `food_supermarkets` | `food_id`, `supermarket` (`continente` · `pingo_doce` · `lidl` · `aldi` · `mercadona` · `auchan` · `intermarche`) | Marked by hand by the professional. |
| `products` | `barcode` (PK), `name`, `food_id` (nullable) → foods, `status` (`linked` · `pending`), `linked_at` | A barcode is a specific product linked to a generic food. `pending` = scanned by a patient, waiting for the professional to link it. Linked once, it works for every patient. |
| `product_scans` | `id`, `patient_id`, `barcode`, `scanned_at` | Unknown scans show up in reports. |

## Plans

| Table | Fields | Notes |
|---|---|---|
| `plans` | `id`, `patient_id`, `start_date`, `end_date`, `medication_weekday` (nullable, GLP-1 only) | One plan has many versions. Plans of one patient never overlap: a new plan starts after the current one ends, or ends it. |
| `plan_versions` | `id`, `plan_id`, `version int`, `status` (`draft` · `published`), `note_to_patient`, `published_at` | Editing creates a draft; publishing replaces what the app shows. Every published version stays as history. |
| `plan_meals` | `id`, `plan_version_id`, `name`, `position`, `time` (nullable, time of day, for example 08:00), `patient_text` (nullable), `show_nutrition bool` (default `true`), and the values stored at publishing: `kcal`, `protein_g`, `carbs_g`, `fat_g` (nullable) and `insa_source bool` (nullable) | A meal has two parts (INU-79, INU-80): the **calculations** (`plan_items`, professional only on screen) and the **patient plan** (`time`, `patient_text`, `show_nutrition`). See "Patient plan" below. |
| `plan_items` | `id`, `plan_meal_id`, `food_id`, `grams` | The calculations. The app reads them but never shows them (see "Patient plan"). |

**The app shows** the latest published version of the plan whose dates include today. After `end_date` it shows "À espera do teu novo plano".

**Totals** come from the database view `plan_version_totals` (per meal and per day: kcal, protein, carbs, fat, fibre, and % of energy from protein, carbs and fat with 4/4/9 kcal per gram), so the website and the app show the same numbers.

### Patient plan (INU-79, INU-80)

What the patient sees, in the app and in the PDF, is always the **patient plan**, never the calculations.
- **Time:** `time` is optional; the app and the PDF order the meals by `position` and show the time when it is set ("8h", "10h30").
- **Text:** `patient_text` null means the meal **still follows the calculations**: its text is then the database function `plan_meal_text(plan_meal_id)`, one line per item in `position` order, quantity before the food ("100 g de peito de frango", grams with a decimal comma as in "12,5 g"), so the website, the app and the PDF show the same text. Once the professional edits the text, `patient_text` holds it and changing the calculations no longer touches it. "Atualizar a partir dos cálculos" sets `patient_text` back to null, so the meal follows the calculations again. A published version never changes, so its text never changes either.
- **Meal values:** `show_nutrition` (default `true`) says whether the patient sees the meal's values; the professional can turn it off per meal. Never values per food.
- **Values stored at publishing:** when a version goes from `draft` to `published`, the database copies each meal's `kcal`, `protein_g`, `carbs_g` and `fat_g` from `plan_version_totals`, and sets `insa_source` to true when at least one food of the meal has `source` `insa` or `edited` (INSA data, INU-38). They are written only by that step, never by hand, and never change afterwards: the app and the PDF show what the professional saw when she published, even if a food is edited later. In a draft they stay null; the website shows the live totals. The app shows the INSA source line ("Fonte: Base de Dados da Composição de Alimentos. Instituto Nacional de Saúde Doutor Ricardo Jorge, I. P.- INSA. v 7.1 - 2026") when it shows the values of at least one meal with `insa_source` true.
- **New draft from a published version:** copies `time`, `patient_text` and `show_nutrition` with the meals and items; the stored values start null again.

## Measurements and doses

| Table | Fields | Notes |
|---|---|---|
| `measurements` | `id`, `patient_id`, `measured_on`, `kind` (`weight` · `waist` · `hip` · `fat_mass` · `muscle_mass`), `value numeric(6,1)`, `unit` (`kg` · `cm` · `percent`), `recorded_by` (`professional` · `patient`), `status` (`confirmed` · `pending`), `confirmed_at` | Weight in kg; waist and hip in cm; fat and muscle mass in kg **or** %, saved with the unit the person used. Charts show the patient's display unit and convert with the weight from the same day; with no same-day weight, the value is shown in its recorded unit. A patient's entry is `pending` until the professional confirms or corrects it. |
| `doses` | `id`, `patient_id`, `taken_on`, `medication` (e.g. semaglutido, tirzepatido), `dose_mg numeric(5,2)` | Recorded only by the professional. The app shows them; it never advises. |

## Weekly feedback

| Table | Fields | Notes |
|---|---|---|
| `feedback` | `id`, `patient_id`, `week_start`, `week_end`, `on_glp1` (copied from the patient when sent), `answers jsonb`, `submitted_at`, `read_at`, `reply` (nullable), `replied_at` | One per patient per week. Weeks count from the patient's `first_consult_date` (see "Weeks" below). The professional can write **one short reply** per feedback; the patient sees it in the app. Not a chat. |

The questions are in [decisoes.md](decisoes.md) ("Perguntas do feedback semanal"). **States** come from the database function `feedback_state(question, value)`:
- Days out of 7: **Correu bem** 5–7, **A construir** 3–4, **Ficou para a próxima** 0–2. Reversed for "comer entre refeições, fora do plano" (0–2 is *Correu bem*).
- Three-option answers: best option → *Correu bem*, middle → *A construir*, worst → *Ficou para a próxima*.
- Free text, weight and perimeter have no state. Hunger (`fome`) has no state either: it is only informative, never better or worse (INU-54).

**Weeks** (INU-54): counted from the patient's `first_consult_date` (C). Week *n* (from 0) runs from C + 1 + 7n to C + 7 + 7n (`week_end = week_start + 6`). Its feedback opens on the **feedback day**, `week_end + 1` (8 days after the consult for the first week), and stays open until the next feedback day: the patient can send it while `week_end < today ≤ week_end + 7`. Later consults don't restart the count. Before the first feedback day there is nothing to send.

**Answer keys** (`feedback.answers`, INU-17). Only answered questions are stored; empty texts are left out.

| Key | Group | Value |
|---|---|---|
| `fome` | both | `baixo` · `equilibrado` · `alto` |
| `energia` | both | `baixa` · `media` · `boa` |
| `sono` | both | `mal` · `razoavel` · `bem` |
| `agua_dias` | both | days, 0–7 |
| `atividade_dias` | both | days, 0–7 |
| `adesao_dias` | both | days, 0–7 |
| `proteina_dias` | GLP-1 | days, 0–7 |
| `sintomas` | GLP-1 | array of `nauseas` · `vomitos` · `enfartamento` · `obstipacao` · `diarreia` · `refluxo`, or `["nenhum"]` |
| `fora_plano_dias` | without GLP-1 | days, 0–7 (fewer is better) |
| `stress` | without GLP-1 | `nunca` · `as_vezes` · `varias_vezes` |
| `dificuldade`, `o_que_correu_bem`, `melhorar` | both | free text |
| `peso` | both | kg, one decimal. Also saved as a `measurements` row (`weight`, `recorded_by = patient`, `pending`, measured on the day she sends) unless the same value was already recorded that week; it reaches the charts once the professional confirms it. |
| `perimetro` | both | cm, one decimal. Same as `peso`, as `waist`. |
| `mensagem` | both | free text to the professional |

## Consult goals

| Table | Fields | Notes |
|---|---|---|
| `consult_goals` | `id`, `patient_id` → patients, `consult_date` (date of the consult where the goal was set), `text`, `position` (order in that consult's list), `review` (nullable: `went_well` · `building` · `next_time`; empty until reviewed), `reviewed_on` (nullable: date of the consult where it was reviewed), `created_at` | Goals set at each consult (INU-89), for example "comer devagar". At the next consult the professional reviews the earlier goals with the brand's three states: `went_well` *Correu bem* · `building` *A construir* · `next_time` *Ficou para a próxima*. The database refuses any other `review` value, and `review` and `reviewed_on` are set together or both empty. Keeping a reviewed goal for the new consult adds a new row with the new `consult_date`, so the history of each consult stays as it was. Unlike `clinical_notes`, the patient **reads** her goals in the app (Hábitos, "Os teus objetivos"). |

## Agenda (INU-93)

Decided by Inês Nascimento on 8 December 2026 (docs/decisoes.md). Times are stored as `timestamptz` and shown in Lisbon time. Prices are **informative only** (no online payments).

| Table | Fields | Notes |
|---|---|---|
| `consult_types` | `id`, `professional_id` → professionals, `name`, `duration_minutes` (> 0), `price_eur` (nullable, ≥ 0, two decimals), `active bool` (default `true`) | For example "Primeira consulta", 60 min, 50 €. An inactive type stays on past appointments but is not offered for new ones. |
| `locations` | `id`, `professional_id`, `kind` (`in_person` · `online`), `name`, `address` (required for `in_person`, else null), `meeting_url` (required for `online`, else null; `https://` only), `active bool` (default `true`) | Several offices are allowed. For `online` the professional **pastes the link** of her own video room; the app never creates links and sends no data to any service. |
| `availability` | `id`, `professional_id`, `location_id` → locations, either `on_date` (one day) or `weekday` (0 = Monday … 6 = Sunday, every week, with `valid_from` and optional `valid_until`), `starts_at` and `ends_at` (time of day, start < end) | The periods the professional opens for requests. The database refuses a row with both or neither of `on_date` and `weekday`. |
| `availability_consult_types` | `availability_id`, `consult_type_id` | The consult types a period accepts. |
| `appointments` | `id`, `professional_id`, `patient_id` (nullable only while a public request is not yet approved), `booking_request_id` (nullable) → booking_requests, `consult_type_id`, `location_id`, `starts_at`, `ends_at`, `price_eur` (copied from the type when booked, so a later price change does not rewrite history), `status` (`requested` · `confirmed` · `declined` · `cancelled`), `origin` (`professional` · `app` · `public`), `message` (nullable: the professional's note when she declines or cancels, shown only in the app), `cancelled_by` (nullable: `professional` · `patient`), `created_at`, `decided_at` (nullable), `patient_seen_at` (nullable) | See the rules below. |
| `waitlist` | `id`, `patient_id`, `consult_type_id`, `until_date` (she wants a consult before this date), `created_at` (the order of the list), `status` (`waiting` · `offered` · `booked` · `left`), `offered_at` (nullable), `offered_starts_at` (nullable) | One `waiting` or `offered` row per patient and type. |
| `booking_requests` | `id`, `professional_id`, `name`, `email`, `phone`, `note` (nullable), `privacy_text_version`, `email_token_hash`, `expires_at`, `email_confirmed_at` (nullable), `created_at`, `patient_id` (nullable: set when the professional approves and creates or links the patient) | A request from the public page, by someone without the app (INU-98). Only the hash of the email token is stored. |

Also `professionals.booking_slug` (nullable, unique): the address of her public booking page (`/marcar/<slug>`). While it is empty, she has no public page.

**Appointment rules** (enforced by the database):
- **No overlap:** two `requested` or `confirmed` appointments of the same professional never overlap in time. `declined` and `cancelled` ones free the time.
- `ends_at` defaults to `starts_at` + the type's duration; only the professional can change it.
- **Origin and status:** `professional` appointments are created `confirmed` and always have a `patient_id` (any app status, including `no_app`). `app` ones are created `requested` by the patient. `public` ones are created `requested` with a `booking_request_id` and no `patient_id`, which the professional sets when she approves.
- **Moves:** `requested` → `confirmed` or `declined` (by the professional, sets `decided_at`) or `cancelled` (the patient cancels her own request, or the professional); `confirmed` → `cancelled` (by the professional). Changing the time of a confirmed appointment keeps the row.
- **Free times:** the database function `free_slots(professional_id, consult_type_id, from, to)` returns the start and end of each free time, with the location's `kind` and `name` only: periods of `availability` that accept the type, cut by the type's duration from the period's start, minus `requested` and `confirmed` appointments and minus the past. The website, the app and the public page all use it, so they show the same times.
- **Consults (INU-89):** an appointment is linked to the consult of the same patient and the same day: from the agenda, the website opens her "Consultas" tab at that date. Notes and goals stay in `clinical_notes` and `consult_goals`.
- **Next consult:** while a patient has a future `confirmed` appointment, `patients.next_consult_date` follows the earliest one (database trigger). Without one, the professional still sets it by hand, as today.
- **Notices:** when a request is decided or an appointment is cancelled by the professional, the app shows it the next time she opens it (until `patient_seen_at` is set) and an email goes by Brevo. Texts carry the day, the time and the location, never health data, never the `message`. No push notifications.

**Waitlist rules:** the patient joins for one consult type and a date; the list is ordered by `created_at`. When a time opens that fits (a cancellation or a new period, before `until_date`), the first `waiting` patient gets `offered` (notice in the app and an email). She can then request that time (still `requested`, still approved by the professional) or let it go, and the next one is offered. The professional can also offer a time to anyone on the list by hand. Booking sets `booked`; leaving sets `left`.

**Public requests (INU-98):** the public page never reads tables. It works only through server functions: `public_free_slots(booking_slug, consult_type_id, from, to)` (times only, never names, never the meeting link) and `request_public_booking(...)`, which checks a rate limit per email and per address, stores the request with the privacy text version and sends a confirmation email. `confirm_public_booking(token)` checks the token's hash and expiry, sets `email_confirmed_at` and creates the `public` appointment as `requested`, only if the time is still free. Only then does it reach the agenda. Requests not confirmed by `expires_at` are deleted. Approving creates the patient (`no_app`) or links an existing one, then confirms; the answer goes by email.

## Documents, consent and requests

| Table | Fields | Notes |
|---|---|---|
| `library_documents` | `id`, `professional_id` → professionals, `name`, `category` (`document` · `recipe` · `tool`, required, default `document`), `storage_path` (bucket `documents`), `uploaded_at`, `updated_at` (set when the file is replaced) | The professional's library of support documents (INU-61): each file exists **once**. Replacing the file keeps the same row and sets `updated_at`, so it changes for every patient who has it. `category` says where the app shows it (INU-70, INU-72): `recipe` in Nutrição, `tool` in Hábitos, `document` with the support documents. Existing rows get `document`. Changing the category changes it for every patient who has the document and does **not** touch `updated_at` (only replacing the file shows "Atualizado"). Removing it from the library deletes its `patient_documents` rows (the website first shows how many patients have it) and its file. |
| `patient_documents` | `id`, `patient_id` → patients, `library_document_id` → library_documents, `shared_at`, `seen_at` | Which library documents each patient gets. Unique (`patient_id`, `library_document_id`). Ticking a document adds a row, unticking deletes it. A document uploaded from a patient's page creates the `library_documents` row and this row together. In the app: "Novo" while `seen_at` is null; "Atualizado" when the document's `updated_at` is later than `seen_at`. Works for every app status, including `no_app` (the website downloads or prints it). Replaces the old per-patient `documents` table (its test rows move to these two tables). |
| `consents` | `id`, `patient_id`, `text_version`, `accepted_at`, `method` (`app` · `email` · `manual`), `recorded_by` (`patient` · `professional`), `document_path` (nullable; the signed document in the private bucket `clinical`) | How the patient gave consent (INU-56, INU-57): `app` in the app; `email` through the link in a consent email; `manual` recorded by the professional, **only for a patient without an email**. Coherence, enforced by the database: `app` and `email` ⇔ `recorded_by = patient`; `manual` ⇔ `recorded_by = professional`; `document_path` only with `manual`. A patient can have several rows (for example `email`, then `app` when she joins the app); all are kept. **No app use without a current consent with `method = app`.** The website shows "Consentimento por registar" while a patient has no consent of any method; it never blocks the professional's work. |
| `consent_requests` | `id`, `patient_id` → patients, `text_version`, `token_hash`, `sent_at`, `expires_at`, `used_at` (nullable) | Consent asked by email for a patient with an email (INU-56). The email carries a random token; only its **hash** is stored. The request works **once** and until `expires_at`. Accepting creates a `consents` row (`method = email`, `recorded_by = patient`, the request's `text_version`) and sets `used_at`, in one step. The email carries no health data and no name. |
| `data_requests` | `id`, `patient_id`, `kind` (`export` · `delete`), `created_at`, `handled_at` | Arrive on the website; handled by the professional. |

## Patient app status

Creating a patient does not invite her (INU-48, 2 December 2026). The invite is a separate, optional step.

| `status` | Meaning | Website label | Rules |
|---|---|---|---|
| `no_app` | Created, never invited. Initial state. | Sem app | `email` optional; `invited_at`, `activated_at` and `auth_user_id` empty. |
| `invited` | Invite email sent; she has not chosen her password yet. | Convidada | `email` required; `invited_at` set. |
| `active` | She chose her password in the app. | Ativa | `email` required; `auth_user_id` and `activated_at` set. |
| `deactivated` | Access to the app blocked; every data kept. | Desativada | Only from `invited` or `active`. Reactivating gives back `active` if she was ever activated (`activated_at` set), else `invited`. |

- Moves: `no_app` → `invited` → `active`; `invited` or `active` → `deactivated` → back.
- The database refuses `invited` or `active` without an `email`, and `no_app` with an `auth_user_id`.
- `activity_level` is the patient's physical activity level (INU-65, INU-66). Optional and empty by default; set and changed **only by the professional** on the website, for any app status (including `no_app`). The patient can read her own level (for the app after the first version: steps goals per level) but never writes it.
- `first_consult_date` is the date of the consult where she was registered (today by default, editable). `next_consult_date` stays optional and is not asked when creating her; the list shows "Por marcar" while it is empty.

## Access rules (row-level security)

- **Professional:** reads and writes every row of her own patients (`patients.professional_id = auth.uid()`), including the clinical record. This **does not depend on the patient's app status**: record, plan, measurements, doses, documents and clinical record are read and written the same way for `no_app`, `invited`, `active` and `deactivated` (INU-48).
- **Professional needs the second step:** every professional rule above and below (her own row in `professionals`, her patients, foods and products writes, storage) holds only when the session's second step is done (`aal2`, authenticator app) and that step is less than 7 days old (the website session length). Without it she reads and writes nothing of the professional side. Patients' rules (the app) do not change. (INU-6, INU-45)
- **Patient:** reads only her own rows, and **never** `clinical_records`, `clinical_notes`, `clinical_attachments` or `nutrition_assessments`. She reads plans (published versions only), measurements, doses, her feedback and replies, her `consult_goals` (INU-89), her own `patient_documents` rows, and only the `library_documents` rows linked to her through them: **never the whole library**. (INU-62)
- **Professional's library:** she reads and writes her own `library_documents` (`professional_id = auth.uid()`) and the `patient_documents` of her own patients; a `patient_documents` row can only link her own patient to her own library document. (INU-62)
- **Document category:** `library_documents.category` is written only by the professional (with `aal2`), like the rest of the library. The patient reads it only on the library documents linked to her through `patient_documents`, never on the whole library, and never writes it. (INU-72)
- **Patient activates her account:** a database function, `start_patient_session()`, callable only with a session, finds the patient by the session's verified email. If she is `invited`, it links `auth_user_id`, sets `active` and `activated_at`. A `no_app` patient is **never** claimed or activated this way, even when the email matches: she must be invited first (returns `none`). It returns only the account state (`active`, `deactivated` or `none`), so the app ends the session of a deactivated patient or of someone who is not a patient. The app calls it after every sign-in and after she chooses her password. (INU-15, INU-46)
- **Patient can write only:** `measurements` (as `pending`, `recorded_by = patient`), `feedback` (her own, from the feedback day until the next one), `product_scans`, her own `appointments` requests and `waitlist` rows (see "Agenda, patient"), `consents` (only her own, with `method = app` and `recorded_by = patient`), `data_requests`, and `seen_at` of her own `patient_documents` rows (no other column).
- **Consult goals:** the patient's professional reads and writes `consult_goals` (create, review, reorder, delete) with `aal2`, for **every app status** (including `no_app`). The patient reads only her own goals (text, `consult_date`, `position`, `review`, `reviewed_on`) and **never writes** them. She still never reads `clinical_notes`. (INU-89)
- **Agenda, professional:** reads and writes her own `consult_types`, `locations`, `availability`, `availability_consult_types`, `appointments`, `waitlist` and `booking_requests` (with `aal2`), for patients of **every app status**. She is the only one who reads the name, email, phone and note of a public request. (INU-93)
- **Agenda, patient:** reads her own `appointments` and `waitlist` rows, never anyone else's. She reads the active `consult_types` and `locations` of her professional, but a `meeting_url` only on her own `confirmed` online appointments. She sees free times only through `free_slots`, never other appointments. She can create an `appointment` only as `requested`, `origin = app`, for herself and in a free time; cancel her own `requested` appointments; set `patient_seen_at` on her own rows; and join or leave the waitlist for herself. She writes nothing else of the agenda. (INU-93)
- **Agenda, public page:** no login and no direct access to any table; only `public_free_slots`, `request_public_booking` and `confirm_public_booking`, which never return names, contacts or links. (INU-93)
- **Activity level:** `patients.activity_level` is written only by the professional (with `aal2`, for every app status); the patient reads it on her own row and never writes it, nor any other column of `patients`. (INU-66)
- **Consent, professional:** reads the `consents` and `consent_requests` of her own patients, for **every app status** (including `no_app`). She creates a `consent_requests` row only for a patient **with an email**, and a `consents` row only with `method = manual` and `recorded_by = professional`, and only for a patient **without an email**. She never writes `app` or `email` consents and never changes or deletes a consent. Needs the second step (`aal2`), like every professional rule. (INU-57)
- **Patient plan:** only the professional writes `plan_meals` and `plan_items` (with `aal2`, for **every app status**, including `no_app`), like the rest of the plan; `kcal`, `protein_g`, `carbs_g`, `fat_g` and `insa_source` are written only when publishing (see "Patient plan"). The patient reads, in **published versions only**: the meal `name`, `position`, `time` and `patient_text` (or `plan_meal_text`), and the stored values **only when `show_nutrition` is true** (a view or column grant keeps them out of the patient API otherwise, so the app cannot read them). She never writes any of it. (INU-80)
- **Patient still reads the calculations:** she keeps reading `plan_items` (food and grams) of published versions, as today. The app **never shows** them nor any value per food: it uses them only for the shopping guide (INU-20, the foods of her plan by supermarket) and the barcode reader (INU-21, in which meal of the plan a product is). Per-food values are not a secret (`foods` is readable by every signed-in user); the rule is about what the app shows. Decided by Inês Nascimento on 8 December 2026 (INU-80, docs/decisoes.md).
- **Consent, patient:** reads her own `consents` rows but **never** `document_path` (the app does not select it; a view or column grant keeps it out of the patient API). She never reads `consent_requests`.
- **Consent page (email link):** no login. It accepts only through a server function, `accept_consent(token)`, which hashes the token, checks the request exists, is unused and not expired, then writes the `email` consent and marks the request used. It returns only whether it worked and **never gives direct access to any table**. (INU-57)
- **Foods and products:** readable by every signed-in user; written only by professionals (patients create `pending` products only through `product_scans`).
- **Storage:** a file in bucket `documents` is written by the professional who owns its `library_documents` row, and readable by her and by the patients who have it in `patient_documents` (only while the row exists); bucket `clinical` by the professional only. (INU-62)
- Tests in `supabase/tests/` (in inutri-web) prove each rule, above all: a patient cannot read another patient's data, and the app can never read the clinical record.
