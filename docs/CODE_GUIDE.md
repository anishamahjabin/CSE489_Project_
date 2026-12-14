# CampusConnect: how the code works (presenter's sheet)

Use this sheet to explain each feature in a video or a viva. Each feature has five parts:

- **What it does**: one or two sentences you can say first.
- **Core logic**: the steps the code takes.
- **Key files**: where to point the camera.
- **Say it like this**: a short script.
- **Likely questions**: with short answers.

Paths are relative to `app/src/main/java/com/campusconnect/app/` unless they start with `firebase/` or `app/`.

---

## 0. The big picture (explain this first, 1 minute)

**Architecture: MVVM with a repository layer and manual dependency injection.**

```
Fragment (screen)  →  ViewModel  →  Repository interface  →  Firebase implementation  (Firestore + Auth emulators)
   draws UiState      keeps state      "what"                  or Local implementation (JSON file, phone-only build)
```

- **Fragment**: only draws the screen and forwards taps. It observes `LiveData<UiState>`.
- **ViewModel**: survives rotation and holds the screen state. It calls the repository inside `viewModelScope` coroutines.
- **UiState** ([util/UiState.kt](../app/src/main/java/com/campusconnect/app/util/UiState.kt)) has four cases: `Loading`, `Success(data)`, `Empty(message)` and `Error(message)`. Every screen draws these four the same way, through the shared `view_state.xml`.
- **Repository interfaces** (for example `EventRepository`) have two implementations:
  - `firebase/…`: the real one.
  - `local/…`: a phone-only demo build that stores JSON on the phone (`-Pbackend=local`).
- **AppContainer** ([AppContainer.kt](../app/src/main/java/com/campusconnect/app/AppContainer.kt)) builds every repository once (`by lazy`) and picks Firebase or Local. ViewModels get them through a `Factory`. This is "manual DI": the brief does not allow Hilt or Dagger.
- **Router** ([ui/Router.kt](../app/src/main/java/com/campusconnect/app/ui/Router.kt)) is the one place that knows how to open each screen with its arguments.
- **Security is on the server.** [firestore.rules](../firestore.rules) decides who may read or write what. The app's checks are only for a friendly UX; the rules are the real protection. 111 automated rules tests prove it (`firebase/test/`).
- **Free Spark plan only**: no Cloud Functions and no Cloud Storage. So:
  - Photos are compressed on the phone and stored as small Base64 strings in Firestore.
  - Notifications are written by the action that causes them, inside the same batch.

**Likely questions**
- *Why MVVM?* The ViewModel survives rotation, so nothing is reloaded or lost. The Fragment has no business logic, so the logic can be unit tested without a phone.
- *Why interfaces for repositories?* We can swap Firebase for the phone-only version, and use fakes in unit tests.
- *How do you test?*
  - 304 JUnit tests for the pure logic and ViewModels.
  - 111 security-rules tests on the Firestore emulator.
  - A manual regression checklist in `docs/REGRESSION.md`.

---

## 1. Authentication and profile

**What it does.** Register, log in, forgot password, edit name and department, log out. The session survives restarts.

**Core logic**
1. **Validation runs before any network call**: [util/Validators.kt](../app/src/main/java/com/campusconnect/app/util/Validators.kt) checks the name length, the email format and domain, a password of 8+ characters with a letter and a digit, and the confirm field.
2. Register creates the Firebase Auth account, then writes `users/{uid}` (private) and `publicProfiles/{uid}` (name, department and the verified badge only).
3. The private / public split is how the app **never shows emails or phone numbers to other students**: the rules let others read only `publicProfiles`.
4. `LaunchActivity` checks `currentUser` at start and goes to Home or to Login. This is why the session persists.
5. Errors are turned into friendly messages in [util/ErrorMessages.kt](../app/src/main/java/com/campusconnect/app/util/ErrorMessages.kt) (wrong password, no internet, too many attempts…).
6. Phone-only build: passwords are hashed with **PBKDF2-HMAC-SHA256 and a random salt** ([util/PasswordHasher.kt](../app/src/main/java/com/campusconnect/app/util/PasswordHasher.kt)). They are never stored as plain text.

**Key files:** `ui/auth/LoginViewModel.kt`, `RegisterViewModel.kt`, `data/repository/firebase/FirebaseAuthRepository.kt`, `ui/profile/ProfileViewModel.kt`.

**Say it like this:** "Validation happens in pure Kotlin before we call Firebase. After sign-up we store two documents. The private one only the student and admins can read. The public one has just the name and department, so emails never leak."

**Likely questions**
- *Where is the password stored?* Only in Firebase Auth. We never store it. The phone-only build stores a salted PBKDF2 hash.
- *What stops a student from making themselves admin?* The rules: on create, `role` must be `student`. Afterwards the owner may change only the name, the department and the notification preferences.

---

## 2. Notice board

**What it does.** Notices newest first, pinned ones on top, with a category, a search box and filter chips.

**Core logic**
- The repository loads the notices ordered by `createdAt` descending. Then `pinnedFirst()` (a stable sort by `pinned`) puts pinned ones on top while keeping the date order.
- Search and chips filter that list on the phone. The list is small, and Firestore cannot do "contains" search.

**Key files:** `ui/notices/NoticesViewModel.kt`, `data/repository/NoticeRepository.kt`.

**Likely question:** *Can students post notices?* No. In the rules, `notices` are writable only when `isAdmin()`.

---

## 3. Events and registration (the most important transaction)

**What it does.** Upcoming events with "seats left". Register or cancel, and never over-book.

**Core logic.** `FirebaseEventRepository.register` ([firebase/FirebaseEventRepository.kt](../app/src/main/java/com/campusconnect/app/data/repository/firebase/FirebaseEventRepository.kt), line ~61) runs **one Firestore transaction**:
1. Read the event and my registration document `events/{id}/registrations/{uid}`.
2. If I am already registered, return `ALREADY_REGISTERED`. If `registeredCount >= capacity`, return `FULL`.
3. Otherwise write the registration **and** `registeredCount + 1` together.

If two students tap at the same moment, Firestore retries one transaction with the new count. So the last seat goes to exactly one of them.

The rules double-check it. A student may change **only** `registeredCount`, **only by +1 or −1**, and only if the matching registration document is created or deleted in the same write (`existsAfter`). So the count cannot be faked even with a hacked app.

The registration id is the uid, so one student can register only once.

**Say it like this:** "Registration is a transaction: read the seats, check, then write the registration and the counter together. The rules make sure the counter can only move by one, together with a real registration document."

**Likely question:** *Why not just increment the count?* Two people could both see one free seat and both register. The transaction makes the check and the write atomic.

---

## 4. Lost & Found

**What it does.** Post lost or found items with up to 3 photos. Smart "possible matches". Claim with a proof question; the finder approves or rejects.

**Core logic**
- **Photos**, in [util/image/](../app/src/main/java/com/campusconnect/app/util/image/):
  - Each photo is resized (max 1024 px, JPEG 70%) and given a 320 px thumbnail.
  - They are stored as Base64 in a `photos` subcollection, because Cloud Storage needs the paid plan.
  - The thumbnail sits on the post itself, so lists load fast.
- **Matching** ([util/MatchScorer.kt](../app/src/main/java/com/campusconnect/app/util/MatchScorer.kt)) gives points for:
  - same category: 40
  - same place: 20
  - dates within 7 days: 20
  - shared words: 20

  It shows the top 3 with a score of at least 45, from the 50 newest posts of the opposite type. It is pure Kotlin, so it is unit tested.
- **Claims**:
  - A claimant writes `lostFound/{id}/claims/{uid}` with their answer to the proof question (one claim per person).
  - The finder approves or rejects in one **batch** (`decideClaim`). Approve marks the post returned, rejects the other claims and notifies everyone.
  - After that, a separate write posts a system message in the claimant's chat.
- **Paging**: 20 per page with `startAfter(lastDocument)` ([ui/common/PagedListLoader.kt](../app/src/main/java/com/campusconnect/app/ui/common/PagedListLoader.kt)).

**Likely questions**
- *Why a proof question?* So that only the real owner can claim a found item.
- *Why a batch?* All the changes happen together or not at all. A half-approved claim is impossible.

---

## 5. Marketplace

**What it does.**
- A grid of listings (price in ৳) with filters (price range, condition, availability) and sort.
- Sell with a preview first. Save items with a heart.
- Reserve, mark sold, and rate the seller once.

**Core logic**
- **Filters and sort run on the server** (Firestore queries). The composite indexes they need are in `firestore.indexes.json`.
- **Rating** is a transaction in `rateSeller`:
  1. If my rating document already exists, do nothing.
  2. Otherwise write it and update the seller's `ratingSum` and `ratingCount`.

  The rules allow a rating only from the buyer chosen at "mark sold", only once, with 1–5 stars. The average is `sum / count` ([util/Ratings.kt](../app/src/main/java/com/campusconnect/app/util/Ratings.kt)).
- Prices are formatted with ৳ and Bangladeshi grouping (10,00,000) in [util/PriceFormat.kt](../app/src/main/java/com/campusconnect/app/util/PriceFormat.kt).

**Likely question:** *Can a seller rate themselves or rate twice?* No. The rules check that the rater is the recorded buyer, and the rating id is fixed per listing and buyer.

---

## 6. Messaging

**What it does.** One chat per item and person, an Inbox with unread badges, offline sending, and meetup proposals.

**Core logic**
- **Chat id is deterministic**: `Chat.idFor(contextType, contextId, requesterUid)` ([data/model/Chat.kt](../app/src/main/java/com/campusconnect/app/data/model/Chat.kt)). Tapping "Message seller" twice opens the same chat, never a duplicate.
- **One send is one batch** (`FirebaseChatRepository.send`, line ~107), so the summary and the unread counts never disagree with the messages. The batch holds:
  1. the message
  2. the chat summary (last message, time)
  3. the other person's unread count + 1
  4. a notification for them
- **Offline**: Firestore queues the batch. The message shows a clock icon until the server confirms it, and Retry appears if it fails.
- **Meetups** are a special message: a campus place and a future time. Only the other person can accept or decline, once. The rules check this.
- Day separators ("Today", "Yesterday") come from [util/ChatTimeline.kt](../app/src/main/java/com/campusconnect/app/util/ChatTimeline.kt), which is pure and tested.

**Likely question:** *Can someone read other people's chats?* No. The rules allow reading only for the two participants, and admins cannot read chats either.

---

## 7. Global search

**What it does.** Search notices, events, lost & found and market in one place, ranked, with the matched words in bold and recent searches.

**Core logic** ([util/SearchEngine.kt](../app/src/main/java/com/campusconnect/app/util/SearchEngine.kt))
- Split the query into words (`terms`) and score each item. A whole word in the title scores more than a word start, and a word start more than a match inside a word; title beats body; the exact phrase gets a bonus. Then sort by score.
- `highlights()` returns the character ranges to make bold.
- Firestore has no full-text search, so the app searches the newest 200 documents of each kind on the phone. In production you would use Algolia or Typesense.
- Recent searches are stored only on the phone (SharedPreferences), per user.

**Likely question:** *Why not query Firestore directly?* Firestore can only match exact values or prefixes. It cannot rank results or match words inside a title.

---

## 8. Notifications

**What it does.**
- A bell with an unread badge and a notification center: swipe to dismiss, mark all read.
- In-app banners while the app is open, and system notifications in the background.
- Reminders 1 hour before your events, and notification settings.

**Core logic**
1. **Who writes notifications?** The action itself, in the same batch. For example, sending a message also adds an item to `notifications/{otherUid}/items`. No server code is needed (Spark plan).
2. **One app-wide listener** ([notifications/NotificationWatcher.kt](../app/src/main/java/com/campusconnect/app/notifications/NotificationWatcher.kt)):
   - It listens for my unread items created after the session started (limit 20).
   - It starts after login and stops on logout (`AppContainer.startSession` / `endSession`).
3. **Foreground or background?** `ForegroundTracker` (activity callbacks) decides:
   - Foreground: a Snackbar banner with "View".
   - Background: a system notification, if that channel's switch is on.
   - The chat you are looking at gets neither (`ChatPresence`).
4. **Tapping a notification**: a `TaskStackBuilder` with an immutable `PendingIntent` opens `MainActivity`. It reads the route, selects the right tab and opens the screen, so Back works naturally ([notifications/NotificationRouter.kt](../app/src/main/java/com/campusconnect/app/notifications/NotificationRouter.kt), [ui/RouteResolver.kt](../app/src/main/java/com/campusconnect/app/ui/RouteResolver.kt)).
5. **Badge** = unread items + notices since I last opened the center. Both are `count()` aggregate queries, so nothing is downloaded.
6. **Reminders**: WorkManager with one unique job per event (`event_reminder_{eventId}`, REPLACE), starting 1 hour before the event.
   - `ReminderReconciler` re-checks the next 50 events at every app start, which fixes registrations made on another phone or events that moved.
   - The worker checks the event again before it notifies.
7. Android 13+ asks for the notification permission once, after an explanation sheet.

**Say it like this:** "Because we're on the free plan there are no Cloud Functions, so the app that causes a notification writes it in the same batch. One listener per session turns new items into a banner or a system notification, depending on whether the app is on screen."

**Likely questions**
- *Does a closed app get notifications?* Only through the FCM topic push, sent by hand from the console. Automatic push to a closed app needs Cloud Functions, which is paid. This is a documented limitation.
- *Why WorkManager?* It survives app restarts and reboots and respects battery limits, so the reminder fires even if the app is closed.

---

## 9. Admin

**What it does.**
- A dashboard with live counts.
- Manage notices and events, with an attendee list and CSV export.
- A moderation queue with four decisions.
- Suspend or restore users.
- Every action goes into a log that cannot be changed.

**Core logic**
1. **Who is admin?** The rules decide: `role == "admin"` and not suspended. The app shows the "Admin dashboard" button only to admins. Each admin screen also watches the live profile (`requireAdmin()` in [ui/admin/AdminUi.kt](../app/src/main/java/com/campusconnect/app/ui/admin/AdminUi.kt)) and leaves at once if the role is removed.
2. **Dashboard**: five `count()` queries run in parallel (`async`) and refresh each time you come back.
3. **Moderation is a pure plan** ([admin/ModerationPlan.kt](../app/src/main/java/com/campusconnect/app/admin/ModerationPlan.kt)):

   | Decision | Report becomes | Also does |
   |---|---|---|
   | Dismiss | dismissed | nothing else |
   | Remove content | resolved | deletes the item and warns the owner |
   | Warn owner | resolved | sends the owner a warning |
   | Suspend owner | resolved | warns the owner and suspends them |

   The repository applies the plan in **one batch** with the adminLogs entry, and notifies the owner and the reporter. Users and chats have nothing to remove. The report screen also hides Suspend for admins and for yourself.
4. **Chat reports carry evidence.** Admins cannot read chats (privacy), so when a student reports a chat, their app copies the last 20 text lines into the report ([util/ChatEvidence.kt](../app/src/main/java/com/campusconnect/app/util/ChatEvidence.kt)).
5. **Cascade delete**: deleting a listing or post first deletes its photos and claims in batches of 450 (Firestore allows 500 writes per batch, [admin/AdminRules.kt](../app/src/main/java/com/campusconnect/app/admin/AdminRules.kt)). Deleting an event removes its registrations and tells the registered students.
6. **Event edits**: only a new date/time or venue notifies the registrants (`isSignificantChange`). The capacity can never go below the current registrations ([admin/AdminForms.kt](../app/src/main/java/com/campusconnect/app/admin/AdminForms.kt)).
7. **Suspension**: sets `users/{uid}.suspended = true`. The suspended student's app observes its own profile live (`SessionViewModel`) and shows the "Account suspended" screen immediately. The rules also block all their writes (`isActive()`).
8. **CSV export** ([admin/AttendeeCsv.kt](../app/src/main/java/com/campusconnect/app/admin/AttendeeCsv.kt)):
   - It writes RFC 4180 CSV: values with commas or quotes are quoted.
   - Values that start with `= + - @` get a leading `'`, so spreadsheets cannot run them as formulas (CSV injection).
   - The file is shared through a `FileProvider` (a read-only link).
9. **adminLogs**: the rules allow admins to create and read entries, never to update or delete them. This is the audit trail.

**Say it like this:** "Every admin decision is planned by a small pure-Kotlin function, which is unit tested, and then written in a single batch together with its audit-log entry. The rules, not the app, decide who is an admin, and the log can never be edited."

**Likely questions**
- *Can an admin suspend another admin?* No. The UI hides the button, `AdminRules.suspendBlock` refuses, and the rules require the target not to be an admin.
- *How do admins judge a chat report without reading chats?* The reporter's app attaches the last 20 messages as evidence when reporting.

---

## 10. Quality points worth mentioning

- **Rotation and process death**: state lives in ViewModels (and `SavedStateHandle` for arguments). Pickers re-attach their listeners after rotation.
- **Offline**: the Firestore cache shows the last data, and writes are queued. Screens show an error with Retry instead of crashing.
- **Accessibility**: 48dp touch targets, content descriptions, one TalkBack item per row, and no shimmer when animations are turned off.
- **All text in `strings.xml`**, with plurals ("1 student", "2 students") and the phone's time zone.
- **Pagination**: 20 per page everywhere a list can grow.
- **Tests**: `./gradlew testDebugUnitTest` (304 tests) and `cd firebase && npm run test:rules` (111 tests).

## Suggested demo order (about 8 minutes)

1. Log in as Nadia (`student1@campus.edu` / `campus123`). Show Home, Notices (pinned on top) and Events: register, then show the seat count.
2. Lost & Found: open a found post, show the matches, and claim it with an answer.
3. Market: filter and sort, open a listing, Message seller, propose a meetup.
4. Search "chair" from Home: show the bold matches and the scopes.
5. Run `npm run notify` (in `firebase/`): the banner and the bell badge. Background the app and run it again: a system notification.
6. Report a chat (menu → Report conversation).
7. Log out and log in as `admin@campus.edu`. Show:
   - the dashboard
   - Moderation → the chat report with its evidence → Warn owner
   - Users → Tanvir → Suspend
   - an event → change the venue → "1 student notified"
   - Attendees → Share as CSV
8. Log in as `student3@campus.edu`: the "Account suspended" screen.
9. Optional: show `firestore.rules` and run the rules tests.
