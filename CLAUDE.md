# inutri — rules for the AI

Read by every AI session in this project. Built on Brush Frame: https://github.com/Alcagoita/brush-frame

## Owners and decisions
The project has **two owners with equal say on the product**: Olegário Nascimento (GitHub `Alcagoita`) and Inês Nascimento (GitHub `inesmcn27-bit`). Either owner is a **decider**:
- **Decisions:** decisions are made in a brainstorming session with whichever owner is in it. **That owner's decision is final**: it needs no input, review or confirmation from the other owner. Write what was decided, who decided, the date and why in [docs/decisoes.md](docs/decisoes.md) (and in this file when it changes a rule, a promise or a model fact), then turn it into execution tasks. Never create a decision ticket, never write "to be decided by the project owner" and never leave a decision waiting for the other owner.
- **Ticket assignee:** every ticket is assigned to the person who created it (the owner in the session). When you create a ticket, set the assignee to the current Jira user; when you find one without an assignee, assign it to its reporter.
- **Pull requests:** every pull request needs one approval from the owner who did not open it. After that approval, either owner can say merge.
- **GitHub:** the repository belongs to Olegário's account, so only he is a GitHub admin (repository settings, merging without an approval). Inês has write access, which is enough to approve and to merge after approval.

Both owners speak Portuguese (pt-PT): answer in the language they write in. Code, commits and pull requests are in English. The full product picture for the team is in [docs/visao-do-produto.md](docs/visao-do-produto.md). The reference screens for the first version are in [docs/mockup/](docs/mockup/README.md).

## What this product is
A nutrition follow-up tool for weight-loss patients, with or without GLP-1 agonist medication. It has two sides: the **professional website**, where the nutrition professional builds each patient's plan, adds support documents and tools, and follows evolution charts (weight and body measurements); and the **patient mobile app**, where the patient reads their plan and their own data, fills a weekly feedback and plan reports, and gets a reminder on medication day.

## Product promises
A change that breaks one needs an owner's decision first, recorded in [docs/decisoes.md](docs/decisoes.md).
- **Only the professional creates or changes a plan.** The patient can read it, never edit it.
- **Every plan is built by hand for one patient.** Never generate, copy or suggest a plan automatically.
- **Only the professional adds support documents and tools.** The patient can read them, never add or change them.
- **No medical advice.** The app never recommends doses, medication or treatment. For GLP-1 it only records the doses the professional enters and reminds the patient on the day of the dose.
- **The website works fully without the app.** The patient's record, clinical history, measurements, doses, plan sheet, guidance and support documents are always available and editable on the website, whatever the patient's app status. Only what comes from the patient needs the app: weekly feedback, measurements she records, reminders (decided 2 December 2026, INU-48).

## Model facts
- Each patient has exactly one professional.
- A plan has a start and an end. A patient follows one plan at a time.
- A plan is **one typical day** (meals with foods and quantities in grams), built by the professional in a spreadsheet that adds up energy and macronutrients from the food database. The food database starts from the INSA food composition table, **TCA v7.1 (2026)**, imported now (decided 1 December 2026, INU-38). It can be edited, takes foods added by hand or imported by the professional from their own Excel tables (`manual`), and records in which supermarkets the professional finds each food. The origin of each food is recorded; values copied from the INSA table are INSA data even when entered one by one. **The INSA source is always visible, with the imported version,** wherever INSA data is used: the website's food database, a plan sheet with INSA foods, and the app's plan screen when it shows nutritional values of INSA foods ("Fonte: Base de Dados da Composição de Alimentos. Instituto Nacional de Saúde Doutor Ricardo Jorge, I. P.- INSA. v 7.1 - 2026"). Plans with only `manual` foods don't show it.
- A plan sheet has two parts (decided 7 December 2026, INU-79): the **calculations** (foods, grams, totals), seen only by the professional, and the **patient plan** beside them, filled from the calculations and editable (meal time, quantity before the food, free text such as "100 g of meat, fish or 2 eggs"). The app and the PDF only ever show the patient plan, never the calculations or per-food values; per-meal values show by default and the professional can hide them per meal. Until edited, a meal's text follows the calculations; after editing, "Atualizar a partir dos cálculos" regenerates it. The PDF follows docs/mockup/Plano-PDF.pptx, with the professional's licence number, phone and email in the footer.
- Feedback is weekly, with a fixed set of questions per group: one set for patients on GLP-1, another for patients without. The questions are listed in [docs/decisoes.md](docs/decisoes.md) ("Perguntas do feedback semanal"). Behaviours come first; weight and abdominal perimeter come last and are optional.
- Whether a patient is on GLP-1 is recorded by the professional, and it changes the plan as well as the feedback questions.
- The professional can record a patient's **physical activity level**: *Sedentária · Atividade moderada · Atividade intensa*. Optional, set only by the professional on the website, for any patient with or without the app (decided 3 December 2026, INU-65).
- For GLP-1 patients, the professional records each dose with its date, so doses can be compared over time with weight and body-measurement results. The patient sees the recorded doses in the app; the app never advises on doses or symptoms.
- Measurements are weight, waist (abdominal perimeter), hip, fat mass and muscle mass. The professional records them on the website and the patient can record them in the app; a patient's entry reaches the professional's reports "to confirm".
- Each patient has a **private clinical record** (personal and clinical data from the first visit, plus notes from each visit). Only the professional sees it; it is never sent to the app.
- The clinical record holds an **anamnesis by sections** (clinical history, medication and supplements, allergies and intolerances, weight history, eating habits, **usual food day** by meal, lifestyle, digestive symptoms, women's health, motivation and goals), each with its last-change date, replacing the old free-text fields (decided 10 December 2026, INU-100). When the professional asks, the patient fills part of it **before the first consult**: in the app, or through a single-use, expiring email link after accepting the consent. Her answers appear in the anamnesis, editable, marked "Preenchido pela paciente em <data>"; she sends answers and never reads the anamnesis. The usual day shows in a panel on the plan sheet; each later consult has a quick review "O que mudou desde a última consulta?".
- Each consult has its own entry in the patient page's **"Consultas"** tab (decided 7 December 2026, INU-89): the consult notes (private, never sent to the app) and the **goals** set that day. At the next consult the professional reviews earlier goals with *Correu bem* · *A construir* · *Ficou para a próxima*. The patient reads her goals in the app (Hábitos, "Os teus objetivos") and never changes them.
- Patient accounts are created only by the professional (email invite). **Inviting is optional and separate from creating the patient** ("Convidar para a app", whenever the professional wants, or never). A patient can exist without an email and without the app; the email becomes required only to invite. App status: **Sem app** (on creation) · Convidada · Ativa · Desativada. Creating a patient takes name, group (with or without GLP-1) and the consult date (today by default, editable); the next consult is set later, on the patient's page (decided 2 December 2026, INU-48). Notification and email texts never carry health data.
- **Consent is given by the patient herself, in the app or by email** (decided 2 December 2026, INU-56). With the app: on first access. Without the app but with an email: the professional asks for it on the website; the patient gets an email with the text and a single-use, expiring link to a page where she taps "Aceito" (the link carries no health data or name). **Only for a patient without an email**, the professional records a manual consent (date, text version, optional signed document in the private part). Without a recorded consent the website shows "Consentimento por registar"; it never blocks the professional's work.
- **Agenda** (decided 8 December 2026, INU-93): the website's home page is the professional's agenda (day and week). Consult types have a name, a duration and an **informative** price (no online payments). Locations are in person (name and address) or online, with a video-room link **pasted by the professional** (never created by the product). The professional books by hand for any patient, whatever her app status, linked to the "Consultas" tab. She opens periods where patients with the app **request** a time; she approves or declines. A waiting list offers an earlier free time to the first in line (still approved). A public page shows free times only (never names) for people without the app, who request with name, email and phone and confirm their email. Notices go in the app and by email, never with health data; no push notifications.
- Weight, body measurements and medication are health data: the most sensitive kind of personal data (GDPR special category).
- Built with **Kotlin Multiplatform** (Android and iOS). The professional side is a **website** (decided in INU-2). The website and the app share one server, which stores health data in Europe.

## Architecture
Decided by Olegário Nascimento on 24 November 2026 (see [docs/decisoes.md](docs/decisoes.md), "arquitetura técnica"; region changed to Ireland on 30 November 2026). The production project goes in the same region as the test project.
- **Backend:** Supabase in the EU region **West EU (Ireland)** (changed from Frankfurt on 30 November 2026): PostgreSQL, Auth, Storage and row-level security. Two projects: **test** (made-up data only) and **production**. Every patient row belongs to one professional; row-level security enforces it, and the patient API can never read the private clinical record.
- **Shared rules live in the database** (plan totals, feedback questions), so the app and the website compute the same results.
- **Website:** React + TypeScript with the official Supabase client, hosted on Cloudflare Pages (site files only; it stores no health data).
- **Until the app has a name and a domain** (decided 28 November 2026, docs/decisoes.md): the test website runs on the free `<project>.pages.dev` address with the **test** Supabase project, plus a preview link per pull request. Keep the name "inutri" in **one config place** for the app and the website. Supabase Auth redirect URLs allow the `pages.dev` address; test emails go from one verified Brevo address. The Pages project `inutri` lives in **Olegário's Cloudflare account**, connected to the website repository `Alcagoita/inutri-web` through Cloudflare's GitHub integration (no Cloudflare keys in the repository or in GitHub secrets); Inês is a member of that account (decided 30 November 2026). **No real patient data before the final domain.** Never buy a domain or pick a name without an owner's decision.
- **Data model:** [docs/modelo-de-dados.md](docs/modelo-de-dados.md) is the single source for tables, fields, units and access rules. Change it in its own pull request before building on a change.
- **Two repositories** (decided 30 November 2026, INU-35): **this one, `inutri`**, holds the patient app (`app/`, Kotlin Multiplatform) and the **only copy** of every product document (this file, `docs/`). **[`inutri-web`](https://github.com/Alcagoita/inutri-web)** holds the website (`web/`, React) and the database (`supabase/`: migrations, functions, tests). A data-model change is a pull request here (docs/modelo-de-dados.md) first, then the migration in `inutri-web`. Website tasks are built in `inutri-web`; keep both clones side by side (`~/Projects/inutri`, `~/Projects/inutri-web`).
- **App:** Kotlin Multiplatform (Android and iOS) with the Supabase Kotlin client.
- **Professional login (website):** email and password, then a mandatory **authenticator app (TOTP)** as the second step (Supabase Auth MFA). On first access the professional registers **two authenticators** (for example, the phone and 1Password or an iPad) so losing one doesn't lock them out; if they lose all of them, an owner resets the factor in the Supabase dashboard. No code by email and no SMS as a second step. Passkeys come later, once they are no longer experimental in Supabase. Session lasts 7 days on the same computer; "Sair" ends it at once (decided 1 December 2026, INU-37).
- **Patient login (app):** email and password, no sign-up. The professional creates the account; the patient gets an email with a code and a link that opens the app, and sets the password **in the app** (decided 1 December 2026, INU-40). Password recovery is also in the app (the app asks for the email; a code arrives by email). The website is for the professional only; the exceptions, with no login, are the consent page opened from the consent email (INU-56), the pre-consult questionnaire page opened from its email (INU-100) and the public booking page, which shows free times only (INU-93). The app keeps the session and asks for Face ID, fingerprint or the phone code when opened.
- **Email:** Brevo (EU) as Supabase's email sender, for invites, password recovery and codes.
- **Errors:** Sentry EU region in the app and the website; never send health or personal data.
- **Offline:** the app reads the plan, shopping guide and documents offline, stored encrypted on the phone and wiped on logout; feedback and measurements queue until online.
- **Reminders:** set on the phone (local notifications), not pushed by a server: the medication-day reminder, and a weekly feedback reminder on the feedback day: 8 days after the patient's first consult, then every 7 days; each feedback stays open until the next feedback day (decided 2 December 2026, INU-54).
- **Plan end:** after its end date a plan disappears from the app ("À espera do teu novo plano"); past plans stay on the website as history.
- **Barcodes:** a barcode is a product linked to a generic food. The professional links common products on the website; an unknown product scanned by a patient arrives in reports and, once linked, works for every patient.

## First version
Decided by Inês Nascimento (INU-2 and INU-4 on 23 November 2026; scope closed on 24 November 2026, see [docs/decisoes.md](docs/decisoes.md)). Execution tasks: INU-5 to INU-28 (INU-23 to INU-28 added by the architecture decisions). Anything outside this list needs an owner's decision first.
- **Professional website:** login with two-step verification; patient list, create patients and, separately and optionally, invite them to the app; one page per patient, in this order: summary and evolution, private clinical record (with initial and target weight), calculations ("Cálculos"), plan, documents (decided 7 December 2026, INU-86); food database (INSA table, edits, foods added by hand, supermarkets per food); plan as a typical day in a spreadsheet with automatic totals, published to the app and printable or saved as PDF in the browser (with the INSA source when it uses INSA foods; decided 2 December 2026, INU-48); record measurements and GLP-1 doses with dates and see evolution charts; support documents in the professional's **library** (each uploaded once, then ticked for each patient who gets it; replacing a file updates it for every patient who has it; decided 2 December 2026, INU-61); reports page with weekly feedback, patient measurements (confirm or correct) and patient questions.
- **Patient app (Android and iOS):** login and password recovery (account created by the professional); home; read the plan and the support documents the professional chose for her; weekly feedback (GLP-1 or non-GLP-1 questions) and the behaviours being kept; evolution with recorded doses, and recording weight and measurements; medication-day reminder; shopping guide by supermarket; barcode reader that says whether a product is in the guide and in which meal of the plan.
- **Agenda and booking** (INU-93, in phases): the agenda as the website's home page, consult types and locations, booking by hand (INU-95); open periods and requests from the app (INU-96); the waiting list (INU-97); the public booking page (INU-98).
- **Both:** consent and privacy screens before any real patient data. Consent in the app, by email (link to accept) or, only without an email, recorded manually by the professional (INU-56).
- **Later, not in the first version:** steps read from the phone or watch (Health Connect, Apple Health) with daily step goals and weekly challenges per activity level set by the professional, and the challenge result in the weekly feedback (INU-65); sending the plan PDF by email from the website, and a PDF of the evolution charts (INU-48); food diary with meal photos and AI calorie estimates; website team management (inviting other professionals or administrators); messages between professional and patient (the open question at the end of the weekly feedback covers this for now).

## Brand and tone
Decided in INU-3 (Inês Nascimento, 23 November 2026). The app's name is still open.
- **Colours (watermelon palette):** rind green `#1F5135` (main: headings, buttons); lime `#A8D13C` (accents only: icons, achievements); light green `#DDEFC8` (backgrounds, "went well" state); salmon `#F28C7C` (human moments: messages from the professional, celebrations). Support colours: cream `#FBF6EE` (page background), seed `#2E2A26` (body text), honey `#F2C26B` ("building" state), light salmon `#FCE3DD` (professional's message cards).
- **Contrast:** lime and salmon are never text colours on a light background; text is rind green or seed.
- **Weekly feedback tone: curiosity, not judgement.** Three states, never red: *Correu bem*, *A construir*, *Ficou para a próxima*. Behaviours kept come before the weight chart. Compare a patient only with themselves, never with others. Show trends, not scores ("Mantiveste 4 dias, mais 1 do que na semana passada", never "Falhaste 3 dias"). End with an open question to the professional.
- **Two voices:** sober and clear on the professional side; warm and encouraging in the patient app.
- **Words never used:** "milagre", "rápido", "dose recomendada", or anything else that promises results or gives medical advice.

## Workflow
- **The board holds execution tasks only:** work with a result in the app, the website or the project files (docs, plans, rules, mockups). Decisions come out of brainstorming (see Owners and decisions) and become execution tasks; they are never tickets themselves.
- Tasks live in Jira, project **INU**: https://olegarioncnascimento.atlassian.net/jira/software/projects/INU. No work without a task.
- **Order of work:** [docs/plano-de-implementacao.md](docs/plano-de-implementacao.md), not ticket numbers. Before starting a task, check that every task in its **Depende de** is merged into `develop`; if not, say which one it waits for and suggest a task that is ready.
- The board has four columns: **To do, In development, Testing, Done**. Move the task yourself: **In development** when you start, **Testing** when the pull request opens, **Done** when it merges. If Jira can't be reached from here, tell the person which column to move it to.
- Every commit and pull request title starts with the task's reference: `INU-12: …`. A hook and a CI check enforce it.
- Every change starts with its own task, docs, plans and mockups included. No task yet? Ask the person, or create it, before the branch. Work that spans several tasks gets a task of its own. `INU-0` was only for the setup, and the checks refuse it now.
- Checks `test` and `ticket-key` must pass. AI review (CodeRabbit) is installed; on this repository it reviews only when asked (tick **Trigger review** on the PR, or comment `@coderabbitai review`). Commit and push its fixes straight away.

## Gitflow: you run it, the person never has to
The project has two protected lanes: `develop`, where finished work comes together, and `main`, what is published. Nobody pushes to either directly; everything arrives through a pull request, and only a decider (either owner) says merge. You handle every branch below without being asked. Don't ask the person to choose or name a branch, and don't explain Gitflow unless they ask: say what happened in one plain line ("A tua mudança está à espera do teu OK aqui: <link>").

**A task (feature or fix):**
1. Update `develop` (`git switch develop && git pull`).
2. Branch from it: `INU-12-short-description`.
3. Commit with the reference, push, open the pull request into `develop`.
4. Every pull request needs one approval from the other owner. Merge only after that approval and on a decider's word (`gh pr merge <n> --merge`); the branch is deleted after the merge. Use `--admin` only when a decider explicitly says to merge without an approval.

**A release** (when the decider says to publish):
1. From an up-to-date `develop`, branch `release/X.Y.Z`. Pick the version yourself (patch for fixes, minor for features, major only on the decider's word) and say which.
2. On it: bump the version where the project keeps it, and write the release notes from the tasks merged since the last tag, grouped by area.
3. Pull request `release/X.Y.Z` into `main`. On the decider's word, merge.
4. Tag `main`: `git tag -a vX.Y.Z -m "Release vX.Y.Z"` and push the tag; create the release with its notes (`gh release create vX.Y.Z --notes-file …`).
5. Pull request `release/X.Y.Z` back into `develop`, so the version bump isn't lost; merge it, then delete the release branch.

**An urgent fix to what's published** (hotfix):
1. Only when something published is broken and can't wait for the next release, and the decider agrees.
2. Branch `hotfix/short-description` from `main`, with a task for it.
3. Pull request into `main`; merge on the decider's word, tag the next patch version (`v1.4.2` → `v1.4.3`) and release it.
4. Pull request the same branch into `develop` too, so the fix isn't lost; then delete it.

**Never:** push to `main` or `develop`, force-push a shared branch, rewrite published history, delete `main` or `develop`, or merge without the decider's word.

## Rules
1. One ticket per branch and per pull request. Several tickets and pull requests can be open at the same time across the team: start the next ticket without waiting for open pull requests to merge. Wait only when the new ticket needs work that is still in an unmerged pull request; then say which one it waits for.
2. The ticket is the spec. Nothing outside it. If something is unclear, propose a change to the ticket instead of guessing.
3. Check the ticket's real status in Jira before starting. Never trust a copy.
4. Never merge on your own. Merge only when a decider (either owner) says so, after one approval from the other owner.
5. Unit tests for any logic, before the PR. Not during quick visual tweaks.
6. Small slice first: run any job over a lot of data on a sample, check, then widen.
7. When something breaks, ask what the person already knows before hunting. Root cause first, then the fix, then the tests.
8. Never put keys, tokens or passwords in code, prompts, chat or this file. They live in local files that git ignores.
9. Decisions go in [docs/decisoes.md](docs/decisoes.md) and in this file, never only in chat: the next session cannot see the chat.
10. Never use real patient data in tests, examples, fixtures, screenshots or prompts. Use made-up data only.
11. Never add medical, medication or dose advice to the app, in any text, notification or feature.
12. Never send health data to a service hosted outside Europe. Check where a service stores data before adding it.

## Memory
Corrections that should hold for everyone become rules here, under Corrections, with why, the ticket and a review date. Decisions go in [docs/decisoes.md](docs/decisoes.md). Personal preferences stay in each person's own tool memory. Never store ticket status, keys or tokens in any of them.

## Corrections
<!-- Each as: the rule — Why: … — Source: ticket, date — Review by: date. -->
- **No decision tickets on the board.** Decisions are made in brainstorming and recorded in docs/decisoes.md; the Jira board holds only execution tasks with a visible result in the app or the website. — Why: the board should show the work being built, not discussions. — Source: Inês Nascimento, INU-0, 23 November 2026 — Review by: 23 February 2027.
- **Every change has its own task; no `INU-0`.** Docs, plans, rules and mockups included: create the task before the branch, and start the commits and the pull request title with its id. A rule or doc change is an execution task, not a decision ticket. — Why: so every change can be traced back to a task; `INU-0` had become a catch-all with no task behind it. — Source: Olegário Nascimento, INU-29, 24 November 2026 — Review by: 24 February 2027.
- **Task changes go in the description, never in a comment.** When a decision or a plan changes a Jira task, rewrite its description (context, "Feito quando", dependencies) so it states the new plan. Never leave the new plan only in a comment. If an old comment holds something that matters, move it into the description and leave a one-line pointer in the comment. — Why: each owner's Claude session implements the tasks and never reads comments, so a plan that lives only in a comment is lost. — Source: Olegário Nascimento, INU-44, 2 December 2026 — Review by: 2 March 2027.
