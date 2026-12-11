# CampusConnect: Milestone 2

An Android app for university students: sign in with a student account, read the
notice board, browse upcoming events and register for them, and search and filter both lists.

- **Language / UI:** Kotlin, XML layouts + ViewBinding, Material 3 (light and dark)
- **Backend:** Firebase Authentication (email/password) + Cloud Firestore, Spark (free) plan features only.
  There is also a **phone-only mode** that keeps everything on the device (see below).
- **Architecture:** MVVM + Repository, LiveData of a sealed `UiState`, coroutines, manual DI
- **minSdk 26**, target/compile SDK 37

---

## Features

| Feature | What it does |
|---|---|
| **Auth & Profile** | Register (name, student ID, department, email, password, with validation), log in (just email + password, no email verification), forgot password (Firebase only), edit name/department, log out. Session persists across app restarts. |
| **Notice Board** | Notices newest first, **pinned notices on top**, category chip, date, preview; tap for the full notice. |
| **Events** | Upcoming events soonest first with "seats left". Event detail with **Register / Registered (tap to cancel) / Event full**. Registration runs in a **Firestore transaction** so an event can never be over-booked. |
| **Search & Filters** | Search box + category chips on both lists (notices: title/body; events: title/venue). The search and chip survive rotation. |
| **Quality** | Loading / empty / error-with-Retry states on every data screen, no crash offline (Firestore offline cache), all text in `strings.xml`, 48dp touch targets, content descriptions on icons, rotation-safe. |

---

## Phone-only mode (no PC, no internet)

Build the app so that it saves everything on the phone itself:

```
.\gradlew.bat assembleDebug '-Pbackend=local'
```

Install `app/build/outputs/apk/debug/app-debug.apk` on any Android phone (8.0+), with no
server, PC or internet needed.
- Sign up with any email + password, or use the demo account that is created on first start:
  **student1@campus.edu / campus123**.
- Log in checks the email and password against the account saved on the phone. The password
  is never stored. Only a salted PBKDF2-SHA256 hash is kept (`util/PasswordHasher.kt`).
- The sample notices and events are added on first start. Event registration is atomic (one lock + all-or-nothing save).
- Each phone has its own data. Accounts and registrations are not shared between phones.

## How to run (local Firebase emulator, the default)

The app runs against the **Firebase Local Emulator Suite** on your computer. It needs no
Google account and no billing, and everything stays on your PC.

**Requirements:** Android Studio (or the Android SDK), JDK 17+, Node.js 18+.

1. Start the emulators: double-click **`start-emulators.bat`**, or run
   `npx firebase-tools emulators:start --only auth,firestore --project demo-campusconnect --import=./emulator-data --export-on-exit=./emulator-data`.
   Leave that window open. The Emulator UI is at **http://127.0.0.1:4000**.
2. Start an Android emulator (AVD).
3. Build and install: `.\gradlew.bat installDebug` (or press Run in Android Studio).
4. Register a new account in the app. To load demo data, make the account an admin:
   Emulator UI → Firestore → `users/{your uid}` → set `role` to `admin`. Then go to
   Profile → **Load sample data (debug, admin only)**.

The app finds the emulator at `10.0.2.2`, which is how the Android emulator reaches the PC.

### On a real phone (same Wi-Fi as the PC)

1. Find the PC's Wi-Fi IPv4 address (`ipconfig`), for example `192.168.0.183`.
2. Build with that address. Keep the quotes when running it from PowerShell:
   `.\gradlew.bat assembleDebug '-PemulatorHost=192.168.0.183'`
3. Install `app/build/outputs/apk/debug/app-debug.apk` on the phone. You need to allow
   "Install unknown apps".
4. The PC must be on, with the emulators running and Windows Firewall allowing Node.js
   and Java on that network.

### With a real Firebase project (optional)

1. Create a Firebase project (Spark plan). Enable **Authentication → Email/Password** and **Firestore**.
2. Add an Android app with package `com.campusconnect.app` and download `google-services.json`
   into `app/`. It is git-ignored on purpose: never commit it to a public repo.
3. Deploy the rules: `npx firebase-tools deploy --only firestore:rules --project <your-project-id>`.
4. Rebuild. When `google-services.json` is present, the app uses real Firebase automatically.

### Tests

`.\gradlew.bat testDebugUnitTest` runs 36 JUnit tests: form validation, search/filter matching and password hashing.

---

## Architecture

```
 ┌──────────────── UI layer (ui/) ─────────────────┐
 │ Activity / Fragment  ── observes ──▶ LiveData   │
 │   (ViewBinding,                    UiState<T>   │
 │    ListAdapter+DiffUtil)  Loading/Success/      │
 │        │ user actions      Empty/Error          │
 │        ▼                       ▲                │
 │    ViewModel  (viewModelScope coroutines,       │
 │                SavedStateHandle for filters)    │
 └────────┬─────────────────────────────────────────┘
          │ suspend calls
 ┌────────▼──────── data layer (data/) ────────────┐
 │ AuthRepository  UserRepository   (interfaces)   │
 │ NoticeRepository  EventRepository               │
 │  ├─ Firebase*Repository  (Auth + Firestore)     │
 │  └─ Local*Repository     (phone-only mode)      │
 └────────┬─────────────────────────────────────────┘
          │ Firebase SDK + await()
 ┌────────▼─────────────────────────────────────────┐
 │ Firebase Auth      Cloud Firestore               │
 │ (emulator or real) + firestore.rules             │
 └──────────────────────────────────────────────────┘
   AppContainer (manual DI) creates one of each repository.
```

```
app/src/main/java/com/campusconnect/app/
├── CampusConnectApp.kt, AppContainer.kt, FirebaseSetup.kt
├── data/model/        User, Notice, CampusEvent, Registration
├── data/repository/   repository interfaces + SampleContent
│   ├── firebase/      Firebase Auth / Firestore implementations
│   └── local/         phone-only implementations (LocalStore = JSON file on the device)
├── ui/auth/           Login, Register, ForgotPassword (+ ViewModels)
├── ui/home/           Home dashboard (greeting, quick actions, carousels)
├── ui/campus/         Campus screen: Notices | Events pages (ViewPager2)
├── ui/Router.kt       opens screens (detail by id, tabs, Campus)
├── ui/notices/        list + detail
├── ui/events/         list + detail (register / cancel)
├── ui/profile/        profile, edit, logout
├── ui/common/         shared loading/empty/error view, filter bar, transitions, snackbar, placeholder tab
└── util/              UiState, Validators, SearchFilter, PasswordHasher, ErrorMessages, Constants…
```

### Firestore data model

| Collection | Fields |
|---|---|
| `users/{uid}` | name, studentId, department, email, role (`student`/`admin`), createdAt |
| `notices/{id}` | title, body, category, pinned, createdAt, postedBy |
| `events/{id}` | title, description, venue, category, organizer, startTime, capacity, registeredCount, createdAt |
| `events/{id}/registrations/{uid}` | uid, name, studentId, registeredAt |

Security rules are in [`firestore.rules`](firestore.rules). Students can only read and write their own
profile, and only `name` and `department` can be changed. Only admins write notices and events. A student
can change an event's `registeredCount` only by +1 or −1, and only together with creating or deleting their
own registration document (`existsAfter` / `getAfter`).

---

## Decisions

- **Local Emulator Suite instead of a live Firebase project.** The Firebase console required
  2-Step Verification on the Google account, which could not be completed. The emulator is
  Google's official tool, free and offline. The code is identical for real Firebase: adding
  `google-services.json` switches over automatically.
- **Phone-only mode.** The Firebase versions need a PC (emulator) or a live project. To demo on
  a phone with no PC, every repository is an interface with a Firebase and a local implementation,
  and `AppContainer` picks one at build time (`-Pbackend=local`). The screens and ViewModels are the same.
  Passwords are stored only as salted PBKDF2 hashes. The demo account's password is in the source
  code on purpose so the demo works out of the box. It only exists on the device.
- **No email verification.** Sign-up and login are just email + password, as requested.
- **Manual DI (`AppContainer`) instead of Hilt.** It is enough for this size of app and needs no extra dependency.
- **Transactions for registration.** Read the event and the registration, check capacity, then
  write both. Two students cannot take the last seat at the same time. The rules enforce the same thing on the server.
- **Search and filtering on the device.** Firestore has no "contains" text search, and the lists
  are small, so the loaded list is filtered in the ViewModel (`SearchFilter`, unit-tested).
- **Pinned-first sort on the device.** Firestore orders by `createdAt`, and the pinned notices are moved
  to the top in Kotlin. This avoids needing a composite index.
- **One message for "wrong password" and "no account" on login.** Firebase's email-enumeration
  protection returns the same error for both, so the app shows "Incorrect email or password."
- **Offline writes.** Firestore queues writes while offline. Profile saves wait at most 10 s and then
  tell the user the change will sync later, instead of spinning forever.
- **Rules and the seed button were built early.** The emulator enforces the rules, so they were needed
  from the start. The "Load sample data" button only exists in debug builds and only for admins.
- **Debug-only cleartext HTTP.** This is needed to talk to the local emulator. Release builds stay HTTPS-only.
- **Event categories:** Academic, Club, Sports, Cultural, Career. **Notice categories:** Academic, Administrative, Club, General.
- **Toolchain:** built with JDK 24, targeting Java 17 bytecode.
- `/docs` contained no extra specification, so the feature prompt was followed as written.

### Phase 2 (redesign) decisions

- **Tabs follow the new brief, not the Milestone 1 wireframe.** The wireframe had Home, Events, Market,
  Lost & Found and Profile; the brief asks for Home, Market, Lost & Found, Inbox and Profile. Notices and
  Events now live on a **Campus** screen (Notices | Events tabs) opened from Home ("See all", "Browse events").
- **One nested navigation graph per tab** (menu item id = graph id), so every tab keeps its own back stack.
  Detail screens are at the root of the graph and opened through `ui/Router.kt` from any tab.
- **Brand palette** generated from the seed `#3B5BDB` with an LCH tone script; dynamic colour is off so the
  brand stays the same on every phone. Lowest body-text contrast: 5.8:1 (light), 7.2:1 (dark).
- **Font:** Plus Jakarta Sans (SIL Open Font License, copy in `docs/licenses/`), bundled in `res/font`.
- **Home carousels use limited queries** (5 pinned notices, next 5 events) instead of loading every notice.
  The pinned query needs the composite index `notices (pinned ASC, createdAt DESC)` in `firestore.indexes.json`.
- **The Home search bar opens Campus for now**; global search arrives in Phase 7.
- **Motion respects "Remove animations":** the shimmer and the card-to-detail container transform are skipped.

## Known limitations

- Without `google-services.json`, the app only works while the PC emulators are running. A phone also has to be on the same Wi-Fi.
- Phone-only mode: data stays on that phone (not shared), there is no password reset, and the sample events are dated relative to the first start, so after about 10 days they move into the past.
- Reset emails are not really sent by the emulator. The links appear in the emulator terminal / Emulator UI.
- No admin screens yet: notices and events are created via the seed button or the Emulator UI.
- Landscape uses the same bottom bar as portrait (no navigation rail), so lists show less content in landscape.
- No push notifications. The Notices and Events lists still load the whole (small) collection so that
  search and chips can filter on the device; pagination is used for the new, larger lists.
