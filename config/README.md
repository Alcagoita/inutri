# App configuration for the patient app

`app.properties` is the **only place in this repository** with the app's name ("inutri" until the owners pick the final name, see docs/decisoes.md, 28 November 2026). Change the name there and nowhere else:

- **Android (`app/androidApp`):** Gradle reads it for the launcher name.
- **iOS (`app/iosApp`):** `Configuration/Config.xcconfig` includes it for the home-screen name.
- **Shared app code (`app/shared`):** Gradle generates the `AppConfig.APP_NAME` constant from it.

The website has its own copy in [inutri-web](https://github.com/Alcagoita/inutri-web) (`config/app.properties`). When the owners pick the final name, change it in **both** repositories, in the same task.

Keep the file as plain `KEY=value` lines with no comments: both Gradle (Java properties) and Xcode (xcconfig) read it, and they don't share a comment syntax.

Supabase addresses and keys are **not** here: they live in local files that git ignores (`app/local.properties`). See `app/README.md`.
