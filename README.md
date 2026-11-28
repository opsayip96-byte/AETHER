# AETHER

A native Android personal command centre with an original sci-fi HUD, offline-first missions and notes, basic device insights, voice input and optional user-configured AI.

AETHER is an independent project and is not affiliated with Marvel or any film franchise.

## Features
- Animated AETHER CORE reactor dashboard and mission progress.
- Mission Control: create, complete and remove objectives.
- Knowledge Vault: save and delete notes in a private local SQLite database.
- Device Core: basic battery and app-readable storage readings.
- Intelligence: optional OpenAI-compatible HTTPS chat endpoint, disabled until configured.
- Voice input through Android speech recognition when supported.
- GitHub Actions debug APK build and downloadable artifact.

## Privacy and cost control
No API key or AI vendor is bundled. The offline core needs no account or internet. AI requests are only sent after the user configures an HTTPS endpoint and presses Send. Provider prices, quotas, retention and privacy policies are controlled by that provider. The API key is kept in memory for the current app session, not stored by AETHER. Mission and Vault data stay in the app's private local database.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.11.1 or compatible.
Run `gradle assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions
Open **Actions**, select **Android APK**, then run it manually or push to `main`/ `master`. Download the **AETHER-debug-apk** artifact from a successful workflow run.

## Requirements
Android 8.0 (API 26) or later.

## Roadmap
Goal decomposition, reminders, Vault export/import, accessibility/localization, automated UI tests and optional local model integrations.

## License
MIT, see [LICENSE](LICENSE).
