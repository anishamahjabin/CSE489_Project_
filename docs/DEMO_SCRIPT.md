# Demo video script (about 7 minutes)

**Before you record**
1. **Phone-only APK:** nothing to start, just open the app. **Firebase/emulator version:** run `start-emulators.bat` and wait for "All emulators ready".
2. Open the app (emulator or phone). Log out so the video starts at the Login screen.
3. Have these ready in other windows: Android Studio with the 5 code files below opened in tabs,
   and the Emulator UI at http://127.0.0.1:4000.
4. Optional, for the "Event full" demo: the Kotlin workshop has 2 seats. Register for it from
   two accounts before recording (e.g. `student1@campus.edu` and one more), so a third
   account sees **Event full**.

Text in *italics* is what to do on screen. Plain text is what to say.

---

## 1. Introduction (0:00 – 0:30)

"Hello, I'm ___. This is CampusConnect, our Android app for university students, Milestone 2.
It has four features: authentication and profile, a notice board, events with registration,
and search and filters. It is written in Kotlin with XML layouts and Material 3. It uses
Firebase Authentication and Cloud Firestore, and the architecture is MVVM with repositories."

## 2. Register and log in (0:30 – 1:45)

*Tap "Create account". Tap Register with empty fields.*

"All fields are validated. Errors appear under each field and disappear when I start typing."

*Type a short password, then mismatched passwords, to show the messages. Then fill the form correctly and register.*

"Passwords must be at least 8 characters, with a letter and a number. The password is only
sent to Firebase Authentication. We never store it ourselves. After registering, a profile
profile is created with the role 'student'. There is no email verification: email and password are enough."

*Log out, then log in with a wrong password.*

"A wrong login shows one friendly message. We don't reveal whether the email exists. Now the right password…"

*Log in. Close and reopen the app.*

"The session is remembered, so I don't have to log in again."

## 3. Notice Board, search and filters (1:45 – 3:00)

*Notices tab.*

"The notice board shows the newest notices first, and important notices are pinned on top."

*Tap a notice, then go back.*

"Tapping opens the full notice."

*Type "exam" in the search box. Then tap the "Club" chip. Then "All".*

"I can search by title or text, and filter by category with these chips. If nothing matches,
the app shows a clear empty message instead of a blank screen."

*Rotate the phone.*

"The search and the selected chip survive rotation, because they are stored in the ViewModel's saved state."

## 4. Events and registration (3:00 – 4:30)

*Events tab. Search by a venue name, then clear the search.*

"Events show upcoming events only, soonest first, with how many seats are left. Search works
here too, by title or venue."

*Open the Kotlin workshop. Tap Register.*

"When I register, the seat count goes down and the button changes to 'Registered'. I can tap it again to cancel."

*Tap again to cancel, then register again. (Optional: log in as a third account and show "Event full".)*

"When an event is full, the button is disabled. Registration uses a Firestore transaction,
so two students can never take the last seat at the same time. I'll show that code in a minute."

## 5. Profile (4:30 – 5:00)

*Profile tab. Change the department and tap Save.*

"On the profile I can edit my name and department. Student ID and email are read-only. The
security rules also block changing them. And here is Log out."

*(Optional) Turn on airplane mode, open Notices.*

"Offline, the app does not crash. It shows the data it already loaded, or an error with a Retry button."

## 6. Backend (5:00 – 5:30)

*Emulator UI → Firestore: open `users`, then `events/sample-event-1/registrations`.*

"Here is the data in Firestore: my user profile, and my registration document under the event.
We use the official Firebase Emulator Suite, so it is completely free. The same code works with a
real Firebase project when google-services.json is added."

## 7. Code walkthrough (5:30 – 7:30)

**File 1: `util/UiState.kt` and `ui/notices/NoticesFragment.kt` (around line 50)**
"Every screen has four states: Loading, Success, Empty and Error. This is a sealed class. The
fragment observes LiveData and uses a `when` to show the spinner, the list, an empty message, or
an error with Retry. The fragment only displays things; it has no logic."

**File 2: `ui/notices/NoticesViewModel.kt` (`setQuery` line 65, `publish` line 78)**
"The ViewModel loads notices through the repository using coroutines. The search text and category
are kept in SavedStateHandle. `publish()` filters the loaded list and decides which state to show."

**File 3: `data/repository/EventRepository.kt` (`register`, line 51)**
"This is the most important part. Inside `runTransaction` we read the event and my registration.
If I'm already registered or the event is full, we stop. Otherwise we create the registration and
increase `registeredCount` by one. All of this happens together, or not at all."

**File 4: `firestore.rules` (events, from line 62)**
"The server also protects the data. A student can only change `registeredCount`, only by plus or
minus one, only up to the capacity, and only if their own registration document is created or
deleted in the same transaction. `existsAfter` and `getAfter` check that. Users can only edit
their own name and department, and only admins can post notices and events."

**File 5: `data/repository/AuthRepository.kt` (`register`, line 34) and `AppContainer.kt`**
"Registration creates the Firebase Auth account, then the Firestore profile. If the profile
fails, we delete the account so nothing is left half-created. AppContainer is our manual
dependency injection: it creates each repository once and the ViewModels get them from there."

## 8. Closing (7:30 – 7:50)

"To summarise: authentication and profile, notice board, events with safe registration, and
search and filters, with MVVM, Firestore security rules, and unit tests for validation and
search. Next milestone we plan Lost and Found, a Marketplace, Messaging, and an Admin panel.
Thank you."
