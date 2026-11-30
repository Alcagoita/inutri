# App da paciente (`app/`)

Kotlin Multiplatform with Compose Multiplatform: one shared UI for Android and iOS, and the Supabase Kotlin client. Based on JetBrains' official KMP app template.

- `shared/`: shared code and UI (`com.inutri`), tests in `shared/src/commonTest`.
- `androidApp/`: the Android app.
- `iosApp/`: the Xcode project; it builds `shared` through Gradle.

## Run it

Needs JDK 21 and the Android SDK (Android Studio installs both). iOS needs a Mac with Xcode.

```bash
cd app
cp local.properties.example local.properties   # fill in the Supabase test project address and publishable key
./gradlew check                                  # shared tests and Android checks
./gradlew :androidApp:installDebug               # install on a running emulator or phone
```

For iOS, open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme on a simulator.

The app's name comes from `config/app.properties` (see `config/README.md`): Gradle uses it for the Android launcher and `AppConfig.APP_NAME`, and `iosApp/Configuration/Config.xcconfig` includes it for iOS. The Supabase address and key are read at build time from `local.properties` or the `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` environment variables; without them the entry screen says "Servidor por configurar".

The store identifiers (`com.inutri.app` on Android and iOS) can't change once the app is published: confirm them with the final name, before the first store upload.

## Fonts

Nunito (`shared/src/commonMain/composeResources/font/`), by Vernon Adams, Cyreal and Jacques Le Bailly, under the SIL Open Font License 1.1.
