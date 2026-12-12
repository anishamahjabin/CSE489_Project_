# AI Usage Log

This project was built with help from an AI coding assistant (Claude Code, model Claude Opus 5.5).
The assistant generated code and documentation, then built it, ran the unit tests, and tried each
feature on the Android emulator before every commit. I directed the work, made the decisions listed
below, reviewed the result and tested it myself.

| Step | What the AI generated | What I did / decided |
|------|-----------------------|----------------------|
| Setup | Checked installed tools. Looked up current stable versions (AGP 9.5.3, Gradle 9.9.3, Kotlin 2.5.0, Firebase BoM 35.2.0). Generated the Gradle project, version catalog, wrapper and .gitignore. | Wrote the project brief and the rules (free plan only, no secrets in git). Logged in to the Firebase CLI. |
| 1. Project structure | Packages (data/model, data/repository, ui/…, util), `Constants`, `UiState`, manual DI `AppContainer`, Material 3 theme, bottom-navigation shell. | Reviewed the structure. |
| 2. Authentication | `Validators` + 24 JUnit tests, `User` model, `AuthRepository`, `UserRepository`, `ErrorMessages`, Splash/Auth activities, Login / Register / Forgot-password screens. | Tested register, login, reset and logout. |
| 2b. Local Firebase | Firebase Local Emulator Suite setup (`FirebaseSetup`, `firebase.json`, `start-emulators.bat`), full `firestore.rules`, debug-only cleartext config. | Decided to use the emulator because the Firebase console required 2-Step Verification that I could not complete. |
| 3. Profile | Profile view/edit (name, department), logout, shared loading/empty/error view, offline-aware saves. | Tested editing. |
| 4. Notice Board | `Notice` model, `NoticeRepository`, list (pinned first) + detail screens with ListAdapter/DiffUtil. | Checked order and detail screen. |
| 5. Events | `CampusEvent`/`Registration` models, `EventRepository` with Firestore **transactions**, list + detail screens, debug/admin sample-data button. Checked 12 security-rule cases. | Made my account admin in the Emulator UI and loaded sample data. Tested register / cancel / full. |
| 6. Search & Filters | `SearchFilter` + 7 JUnit tests, shared filter bar (search box + category chips), filter state in `SavedStateHandle`. Made the emulator host configurable for real-phone testing. | Tested search, chips and rotation. |
| 7. Phone-only mode | Repository interfaces with Firebase and on-device implementations, `LocalStore` (JSON file + lock), `PasswordHasher` (salted PBKDF2) + 5 JUnit tests, removed email verification. | Asked for simple email + password login with no verification that works on my phone without a PC. Tested it on my phone. |
| 8. Docs | README (setup, architecture, decisions), this log, setup log, demo script. | Reviewed and edited the documents. |
| P1. Audit | Read the code and docs, ran the build, tests (36/36) and lint, wrote `docs/AUDIT.md` (what exists, UI weaknesses, plan) and `docs/REGRESSION.md`. | Gave the new brief (redesign + features 4–7) and the rules. |
| P2. Design system + navigation | Brand palette script (seed #3B5BDB, contrast-checked), M3 theme light/dark, Plus Jakarta Sans type scale, shapes, spacing, component styles, icons, adaptive launcher icon, splash screen. 5-tab bottom bar with a back stack per tab, Home dashboard, Campus (Notices \| Events) screen, `Router`, restyled lists (skeleton, pull-to-refresh, empty/error states), detail screens (container transform), auth and profile. 14 new unit tests (50 total), lint 0 errors. | To check: Home, Campus, all three features, dark mode, font size 200 %, "Remove animations". |
| P3. Shared infrastructure | Public profiles (split from the private `users` doc), report bottom sheet + one-report-per-target ids, notification hook (`NotificationRepository.enqueue`), `ImageMath`/`ImageCodec` (Photo Picker images → Base64 JPEG within a size budget), user card, public profile screen, `RouteResolver`, `PostingPolicy`, rules for users/publicProfiles/notifications/reports with `isActive()` (suspended users cannot write). Node tooling in `firebase/`: 30 rules tests on an isolated emulator, and a seed script for 3 demo accounts. 29 new unit tests (79 total). | Chose to finish Features 4–7 before the notifications/admin brief. To check: log in as student1 and student2 (password campus123), "See your public profile". |

| P4. Lost & Found | Post model and repository (Firebase + phone-only) with photos and claims subcollections, list (Lost \| Found, category and location filters, 20 per page), detail (photo carousel, claims, top-3 matches), create/edit form (Photo Picker, date picker, validation), claim sheet, `MatchScorer`, `PostValidators`, `PagedListLoader`. Rules for posts, photos and claims plus 22 rules tests (52 total), 5 composite indexes, 6 demo posts with generated pictures in the seed and in phone-only mode. 59 new unit tests (138 total) with MockK, Turbine and coroutines-test. Fixed along the way: Bengali words split by the keyword regex, category alone counting as a match, the detail screen failing offline when claims were not cached, and pending claims left waiting after "Mark as returned". | To check with two accounts (student1 and student2, password campus123): post, match, claim, approve/reject, mark returned. "Message" comes with Phase 6. |

**What I learned / checked myself:** how MVVM separates UI from data, why the event registration
must be a transaction, how the Firestore rules stop a student from changing other people's data,
and how the UiState sealed class drives the loading / empty / error screens.
