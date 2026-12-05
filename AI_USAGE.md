# AI Usage Log

This project was built with help from an AI coding assistant (Claude Code, model Claude Opus 5.5).
Every generated file was reviewed, built and tested by me before committing.

| Step | What the AI generated | What I did myself |
|------|-----------------------|-------------------|
| Setup | Checked tools; looked up current stable versions (AGP 9.5.3, Gradle 9.9.3, Kotlin 2.5.0, Firebase BoM 35.2.0); generated Gradle project, version catalog, wrapper, .gitignore. | Firebase login in the browser; Firebase console steps. |
| 1. Project setup | Package structure (data/model, data/repository, ui/auth, ui/notices, ui/events, ui/profile, util), `Constants`, `UiState`, manual DI `AppContainer`, Material 3 DayNight theme, bottom-navigation shell with 3 placeholder tabs. | Reviewed the structure. |
| 2. Authentication | `Validators` + 24 JUnit tests, `User` model, `UserRepository`, `AuthRepository`, `ErrorMessages` (FirebaseAuthException → friendly text), Splash/Auth activities, Login / Register / Forgot-password fragments + ViewModels, logout. | Tested register, login, reset, logout and rotation on the emulator. |
| 2b. Local Firebase | Because the Firebase console requires 2-Step Verification on the Google account, added the official Firebase Local Emulator Suite: `FirebaseSetup` (debug builds use a `demo-` project when google-services.json is missing), `firebase.json`, `.firebaserc`, `firestore.rules` (full rules, written early because the emulator enforces them), `start-emulators.bat`, debug-only cleartext config for 10.0.2.2. Form UX fixes (errors clear on edit, password eye stays visible). Verified register → users doc → session → logout on the Android emulator. | Decided to use the emulator for now. |
| 3. Profile | `ProfileViewModel`/`ProfileFragment`: view profile, edit name + department (student ID and email read-only), verification banner with resend / "I've verified", logout. Shared `view_state.xml` (loading/empty/error + retry), `DateFormats`, offline-aware writes (`awaitOrQueuedOffline`). | Checked edit + verification on the emulator. |
| 4. Notice Board | `Notice` model, `NoticeRepository` (newest first from Firestore, pinned-first sort on device to avoid a composite index), `NoticesViewModel` + `NoticesFragment` + `NoticeAdapter` (ListAdapter/DiffUtil), `NoticeDetailViewModel` + `NoticeDetailFragment`, loading/empty/error states. | Checked list order, preview and detail on the emulator. |
