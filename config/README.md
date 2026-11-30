# App configuration shared by the website and the app

`app.properties` is the **only place** with the app's name ("inutri" until the owners pick the final name, see docs/decisoes.md, 28 November 2026). Change the name there and nowhere else:

- **Website (`web/`):** Vite reads it at build time for the page title and the entry screen.
- **Android (`app/androidApp`):** Gradle reads it for the launcher name.
- **iOS (`app/iosApp`):** `Configuration/Config.xcconfig` includes it for the home-screen name.
- **Shared app code (`app/shared`):** Gradle generates the `AppConfig.APP_NAME` constant from it.

Keep the file as plain `KEY=value` lines with no comments: both Gradle (Java properties) and Xcode (xcconfig) read it, and they don't share a comment syntax.

Supabase addresses and keys are **not** here: they live in local files that git ignores (`web/.env.local`, `app/local.properties`) and in the Cloudflare Pages settings. See `web/README.md` and `app/README.md`.
