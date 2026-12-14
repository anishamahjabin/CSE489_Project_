# CampusConnect: Milestone 2

An Android app for university students: sign in with a student account, read the
notice board, browse upcoming events and register for them, search and filter both lists, and
report lost or found items, with match suggestions and owner-approved claims, buy and sell
second-hand items in a campus marketplace with saved items and seller ratings, and message other
students about a post or listing, with meetup proposals, and search everything from one search screen.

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
| **Lost & Found** | Lost \| Found lists, newest first, 20 per page, with category chips and a location filter. Post with type, title, description, category, campus location, date and up to 3 photos (compressed on the phone); found posts need a **proof question**. Detail: photo carousel, poster's card, status badge, and the **top 3 matches** of the opposite type (category, place, date and shared words). "This is mine" sends the answer to the proof question; the finder **approves or rejects**. Approving marks the item returned, turns down the other claims and notifies everyone involved. Owners can edit, mark returned and delete; others can **message the poster** or report the post. |
| **Marketplace** | Grid of listings (2 columns, 3 on wide screens), 20 per page, with category chips, a filter sheet (price range, condition, "show reserved and sold") and sort (newest, price low→high, high→low); all filtering and sorting run on the server. Sell with title, description, price in ৳, negotiable, condition, category, meetup spots and up to 3 photos, with a **preview** before posting. Detail: photos, price, tags, safety tip, meetup spots, seller card and **Message seller**. Hearts save items ("Saved items" on the profile, with Undo). The seller reserves, marks sold (choosing the buyer) or deletes; the buyer then **rates the seller once** (1–5 stars + comment), and the rating shows on the seller's public profile. Home shows the latest listings; profiles show "Selling now". |
| **Messaging** | One conversation per item and person, started from a Lost & Found post ("Message") or a listing ("Message seller"). **Inbox** tab with the newest conversations first, unread counts in bold and a badge on the tab (99+). Chat: item header (tap to open the item), messages grouped by day, sending shows a clock until the server has the message, Retry when sending fails, older messages load when scrolling up. **Meetup proposals** (campus place + date and time in the future): the other person accepts or declines, and an accepted meetup can be added to the calendar. Approving a Lost & Found claim posts a system message in the claimant's chat. Chats can be reported. Works offline (messages wait and send later). |
| **Search & Filters** | **Global search** from the Home search bar (and the search icon on the Market and Lost & Found tabs): scope chips All \| Notices \| Events \| Lost & Found \| Market, results ranked by relevance with the matched words in bold, sections of 3 with "See all" for All, 20 at a time for one scope. Lost & Found and Market scopes have the same **filter sheets** as their tabs (type, category, place; price, condition, availability) and a sort for the Market (best match, newest, price). **Recent searches** stay on the phone, with Clear. The Notices and Events lists also keep their own search box and category chips. Query, scope and filters survive rotation. |
| **Notifications** | **Bell with an unread badge** on Home (unread items + new notices, from count queries). **Notification center**: new announcements, then my notifications (messages, claims, ratings, event changes, admin warnings, report results), unread in bold with a dot, tap to open the right screen, **swipe to dismiss**, **Mark all as read**, 20 per page. While the app is open a new notification shows as an **in-app banner** (nothing for the chat on screen); in the background it becomes a **system notification** in one of four channels (Messages, Events, Announcements, Lost & Found) that opens the right screen with a sensible Back. **Event reminders** 1 hour before every event you registered for (WorkManager). **Notification settings** (Profile) with one switch per channel and a shortcut to Android's settings. Android 13+ asks for permission once, after an explanation sheet. |
| **Admin** | **Admin dashboard** (Profile → Admin dashboard, admins only, checked live): five counts (open reports, users, listings for sale, open lost & found, upcoming events) and the latest admin actions. **Notices**: create, edit, pin / unpin, delete. **Events**: create and edit with date and time pickers (moving the time or venue notifies the registered students), capacity never below the registrations, delete (registrations removed, students told), **attendee list** with search and **Share as CSV**. **Moderation**: report queue filtered by status and type; report detail with the reporter, the owner, a preview of the item (or the last chat lines the reporter's app copied) and **Dismiss / Remove content / Warn owner / Suspend owner**, each confirmed with a note; the owner and the reporter are notified. **Users**: search by name, student ID or email; account detail with counts and **Suspend / Restore** (never yourself or another admin); a suspended student sees a blocking screen at once. Every admin write adds an entry to the **admin activity log**, which cannot be changed. |
| **Quality** | Loading / empty / error-with-Retry states on every data screen, no crash offline (Firestore offline cache), all text in `strings.xml`, 48dp touch targets, content descriptions on icons, rotation-safe. |

---

## Documentation

- [docs/CODE_GUIDE.md](docs/CODE_GUIDE.md): how each feature works in the code, with a demo order and likely questions (for presenting).
- [docs/REGRESSION.md](docs/REGRESSION.md): the manual test checklist, feature by feature.
- [docs/screenshots/](docs/screenshots/): screenshots of every feature, including notifications (35–36) and admin (40–44).
- [AI_USAGE.md](AI_USAGE.md): what was built with AI help in each phase and how it was checked.

## Phone-only mode (no PC, no internet)

Build the app so that it saves everything on the phone itself:

```
.\gradlew.bat assembleDebug '-Pbackend=local'
```

Install `app/build/outputs/apk/debug/app-debug.apk` on any Android phone (8.0+), with no
server, PC or internet needed. To hand the APK out, copy it to `dist/` (for example
`dist/CampusConnect-phone.apk`). That folder is git-ignored, so APKs never go into the repository.

This is the build to put on a real phone. The normal build looks for the emulators on the PC
(`10.0.2.2`, which only the Android emulator can reach), so on a phone its login says
"Can't reach the CampusConnect server on the PC".
- Sign up with any email + password, or use a demo account created on first start (password **campus123**):
  **student1@campus.edu** (Nadia Rahman), **student2@campus.edu** (Arif Hossain),
  **student3@campus.edu** (Tanvir Ahmed, the one to suspend in the admin demo), **admin@campus.edu** (admin).
  Log out and in again to switch between people on one phone.
- The admin finds three open reports in Moderation: a listing (scam), a chat with evidence lines (offensive)
  and Tanvir's account (spam). Phones that already had an older version of the app get Tanvir and these
  reports on the next start; nothing they made is touched.
- Log in checks the email and password against the account saved on the phone. The password
  is never stored. Only a salted PBKDF2-SHA256 hash is kept (`util/PasswordHasher.kt`).
- The sample notices and events are added on first start. Event registration is atomic (one lock + all-or-nothing save).
- Six demo Lost & Found posts are added too (with generated pictures): a wallet and a set of keys that
  each have a matching lost/found post, a pending claim from Arif on the keys Nadia found, and a returned hoodie.
- Three demo conversations are added as well: Nadia and Arif about the notes listing (read), about the lamp
  with an accepted meetup tomorrow at 15:00 (one unread for Nadia), and about the keys Nadia found (one unread).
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
4. Create the demo accounts (once, with the emulators running):
   ```
   cd firebase
   npm install
   npm run seed
   ```
   This creates **admin@campus.edu** (admin), **student1@campus.edu** and **student2@campus.edu**
   (verified students), all with the password **campus123**, six demo Lost & Found posts
   (two lost/found matches, one pending claim, one returned item), six demo listings and three demo
   conversations between Nadia and Arif. It only ever talks to the local emulators (`demo-` project).
   Running it again is safe: it resets the demo posts, listings and conversations and leaves everything
   made in the app alone.
5. Log in as admin@campus.edu → Profile → **Load sample data (debug, admin only)** for the notices and events.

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

- `.\gradlew.bat testDebugUnitTest`: 304 JUnit tests (validation, search engine and recent searches,
  notification formatting, routing and preferences, reminder timing and reconciling,
  password hashing, date formats, image size maths, ratings, routes, report ids, posting policy, match
  scoring, post and price validation, price formatting, paging, the chat timeline, and the Lost & Found,
  Marketplace, Inbox, Chat, Search and Notifications ViewModels with fake repositories and MockK).
- Firestore rules: `cd firebase`, `npm install` once, then `npm run test:rules`. It starts its own
  Firestore emulator on port 8180 (so it can run next to the app's emulators) and runs 111 cases
  with `@firebase/rules-unit-testing`.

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
 │ LostFound / Marketplace / Chat repositories     │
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
├── data/model/        User, PublicProfile, Notice, CampusEvent, Registration, Report, AppNotification,
│                      LostFoundPost (+ Claim, draft, filter), Listing (+ draft, filter, sort, Rating),
│                      Chat (+ ChatMessage, ChatStart, Meetup), Live, Search (scope, results), Page, Routes
├── data/repository/   repository interfaces + SampleContent
│   ├── firebase/      Firebase Auth / Firestore implementations
│   ├── local/         phone-only implementations (LocalStore = JSON file on the device)
│   └── device/        recent searches (SharedPreferences, both backends)
├── ui/auth/           Login, Register, ForgotPassword (+ ViewModels)
├── ui/home/           Home dashboard (greeting, quick actions, carousels)
├── ui/campus/         Campus screen: Notices | Events pages (ViewPager2)
├── ui/Router.kt       opens screens (detail by id, tabs, Campus)
├── ui/notices/        list + detail
├── ui/events/         list + detail (register / cancel)
├── ui/lostfound/      list (Lost | Found, filters, paging), detail (photos, claims, matches), create/edit form
├── ui/market/         Market grid (filter sheet, sort), listing detail (sold flow, rating sheet),
│                      sell/edit form with preview, My listings / Saved items, Favorites (hearts)
├── ui/chat/           Inbox (unread badge), Chat (bubbles, day headers, paging up), meetup sheet
├── ui/search/         global search (scope chips, filter sheets, recent searches, ranked sections)
├── ui/profile/        profile, edit, logout; public profile (what other students see)
├── ui/report/         Report bottom sheet (reason chips + details)
├── ui/RouteResolver.kt  stored routes ("notice" + {id}) → screens; used by notifications
├── ui/common/         shared loading/empty/error view, filter bar, transitions, snackbar, user card,
│                      image loading, paging (PagedListLoader + footer), photo pager/editor, verify-email banner
├── util/image/        ImageMath (size budget, pure) + ImageCodec (Photo Picker images → Base64 JPEG)
└── util/              UiState, Validators, PostValidators, MatchScorer, SearchEngine, RecentSearches,
                       ContentChanges, SearchFilter,
                       ChatTimeline, PasswordHasher, ErrorMessages, Ratings, PostingPolicy, Constants…
firebase/              Node tooling: rules tests (test/) and the emulator seed script (seed/)
```

### Firestore data model

| Collection | Fields |
|---|---|
| `users/{uid}` (private) | name, studentId, department, email, role (`student`/`admin`), suspended, createdAt |
| `publicProfiles/{uid}` | name, department, verified, ratingSum, ratingCount, lastRatingId, createdAt |
| `notices/{id}` | title, body, category, pinned, createdAt, postedBy |
| `events/{id}` | title, description, venue, category, organizer, startTime, capacity, registeredCount, createdAt |
| `events/{id}/registrations/{uid}` | uid, name, studentId, registeredAt |
| `notifications/{uid}/items/{id}` | type, title, body, route, args, read, createdAt, fromUid |
| `lostFound/{id}` | type (`lost`/`found`), title, description, category, locationName, eventDate, proofQuestion (found only), ownerUid, ownerName, status (`open`/`claim_pending`/`returned`), thumbBase64, photoCount, createdAt, updatedAt |
| `lostFound/{id}/photos/{0..2}` | data (Base64 JPEG), index |
| `lostFound/{id}/claims/{claimantUid}` | claimantUid, claimantName, answer, status (`pending`/`approved`/`rejected`), createdAt, decidedAt |
| `listings/{id}` | title, description, priceBdt (whole ৳), negotiable, condition (`new`/`like_new`/`good`/`fair`), category, meetupSpots, sellerUid, sellerName, status (`available`/`reserved`/`sold`), soldToUid, thumbBase64, photoCount, createdAt, updatedAt |
| `listings/{id}/photos/{0..2}` | data (Base64 JPEG), index |
| `users/{uid}/favorites/{listingId}` | listingId, createdAt |
| `users/{sellerUid}/ratings/{raterUid}_{listingId}` | stars (1–5), comment, listingId, raterUid, createdAt |
| `chats/{contextType}_{contextId}_{requesterUid}` | contextType (`lostFound`/`listing`), contextId, contextTitle, contextThumb (96 px Base64), participantIds [requester, owner], participantNames, lastMessage, lastMessageAt, lastSenderUid, lastMessageId, unread {uid: count}, viewing {uid: time}, createdAt |
| `chats/{chatId}/messages/{id}` | type (`text`/`meetup`/`system`), text, senderUid, createdAt; meetups also `meetup` {location, startTime, status (`pending`/`accepted`/`declined`)} |
| `reports/{reporterUid}_{targetType}_{targetId}` | targetType, targetId, targetOwnerUid, reason, details, reporterUid, status, createdAt |

Security rules are in [`firestore.rules`](firestore.rules). Students can only read and write their own
profile, and only `name` and `department` can be changed. Only admins write notices and events. A student
can change an event's `registeredCount` only by +1 or −1, and only together with creating or deleting their
own registration document (`existsAfter` / `getAfter`).
Lost & Found posts are checked field by field (allowed keys, lengths, category and location lists, photo
limits, server timestamps, poster's real name). Only the owner edits or closes a post. Another student can
change a found post only to `claim_pending`, and only in the same batch that creates their own first claim.
Claim answers are visible to the claimant, the post's owner and admins, and only the owner decides a claim, once.
Listings are checked the same way (price an integer from 0 to 1,000,000, known condition, category and meetup
spots). Only the seller edits a listing, and a sold listing cannot change again. Saved items are private to
their owner. A rating can be created only by the buyer the seller chose, on a sold listing, once (the id is
`{buyer}_{listing}`), and only in the same transaction that adds exactly its stars to the seller's
`ratingSum`/`ratingCount` on the public profile.
Chats are readable only by their two participants (admins cannot read them). A chat can only be started
by the person in its id, about a real post or listing whose owner is the other participant, and only in
the same batch as its first message. Each new message must be the chat's `lastMessageId`, raises only the
other person's unread count by one, and comes from the signed-in sender at the server time. A person can only
reset their own unread count. Only the other participant answers a pending meetup, and only its status changes.
System messages are allowed only from a post's owner, on a Lost & Found chat, after approving that claim.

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
- **The Home search bar opened Campus at first**; Phase 7 replaces it with global search.
- **Motion respects "Remove animations":** the shimmer and the card-to-detail container transform are skipped.

### Phase 3 (shared infrastructure) decisions

- **Public profile split into its own collection.** The brief puts `verified`, `ratingSum` and
  `ratingCount` on `users/{uid}`, but other students must see them on user cards, and Firestore rules
  cannot hide single fields of a document. Making `users` readable would expose email addresses and
  student IDs. So `users/{uid}` stays private (owner and admins) and `publicProfiles/{uid}` holds only
  name, department, verified and rating. `suspended` and `role` stay private. Accounts made before
  this change get a public profile at their next app start (`AppContainer.syncPublicProfileOnce`).
- **`verified` can only become true with a verified email.** The rules check `request.auth.token.email_verified`.
  The seed marks the demo accounts verified in the Auth emulator.
- **REQUIRE_VERIFIED_EMAIL_TO_POST is off by default** in every build, because sign-up deliberately
  has no verification step. Turn it on with `-PrequireVerifiedEmail=true`. Phone-only mode cannot
  verify email, so it is never blocked there.
- **Photos as Base64 in Firestore (no Cloud Storage on the free plan).** The thumbnail (320 px, JPEG
  quality 60, at most 60 000 characters) lives in the item document. Each full photo (1024 px, quality 70)
  is its own document in a `photos` subcollection, under 300 KB, max 3 per post. If a picture is too big,
  the quality drops to 30 and then the picture shrinks. Production would upload to Cloud Storage and keep
  only a URL. Base64 adds about 33 % to the size, and every read of a photo costs a document read.
- **One report per person and target.** The report id is `{reporterUid}_{targetType}_{targetId}`. A
  transaction creates it only if it does not exist yet, so a second report says "You have already reported this."
- **Suspended users cannot write anything.** Every student write in the rules requires `isActive()`:
  signed in, has a profile, and `suspended` is not true. Missing `suspended` fields count as not suspended.
- **Seeding without the Admin SDK.** `firebase/seed/seed.mjs` uses `@firebase/rules-unit-testing`
  (already needed for the rules tests) with rules disabled, plus the Auth emulator's REST API. It refuses
  any project id that does not start with `demo-`.
- **Notification text is written by the sender.** `NotificationRepository.enqueue` stores a title and body
  plus a `type` and `args`, so Feature 8 can format the text on the receiving phone instead.

### Phase 4 (Lost & Found) decisions

- **Claims only on found posts, one per student.** The claim id is the claimant's uid, so a second claim
  is impossible. The proof question is public; the answers are not.
- **Claiming is one batch:** claim + post status `claim_pending` + notification to the finder. The rules
  check `!exists` before and `existsAfter` after, so a post cannot be set to "claim pending" without a
  real claim. Approving marks the post returned and turns down the other pending claims; rejecting the
  last pending claim reopens the post; "Mark as returned" also turns pending claims down. Every
  claimant is notified, and a decision cannot be changed.
- **Matching runs on the phone** (`util/MatchScorer`, unit-tested): same category 40 points, same place 20,
  dates within 7 days up to 20, shared words up to 20. A suggestion needs at least 45, so the same category
  alone (every wallet) is not a match. Candidates are the 50 newest open posts of the opposite type,
  because Firestore has no text search. The top 3 are shown as Strong (70+), Good (50+) or Possible.
  Combining marks count as letters, so Bengali words are compared whole.
- **Paging:** 20 posts per page with the last document as the cursor. Filters are equality filters, so each
  combination has a composite index in `firestore.indexes.json` (5 for `lostFound`). Lists reload on return
  only when a post was created, changed or deleted (`ContentChanges`).
- **Fixed campus locations** (`Constants.CAMPUS_LOCATIONS`) instead of free text, so posts can be
  filtered and matched by place and the rules can check the value.
- **Dates:** the picked day is stored as midnight in the phone's time zone. The rules allow up to one day
  ahead of the server's clock so that time zones never block a post made "today".
- **Offline:** post, claim and decision writes wait at most 10 s for the server, then count as queued
  (Firestore sends them when the phone is back online, and the screen already shows them from the local cache).
  If the claims cannot be read offline, the post is still shown and claiming waits until the phone is online.
- **Demo pictures are generated** (a colour gradient) instead of shipping photos: as PNG by the seed script
  and as JPEG with `Canvas` in phone-only mode.
- **Added in Phase 6:** the "Message" button on a post and the automatic chat message when a claim is
  approved (the approval also notifies the claimant).

### Phase 5 (Marketplace) decisions

- **Filters and sorting run on the server**, so paging stays correct: `status in [...]` plus optional
  category and condition equality, an optional price range, ordered by date or price. Every combination
  has a composite index (18 for `listings`, plus 2 for a seller's listings). Firestore SDK 27 allows the
  price range together with the newest-first order.
- **Price slider 0 to ৳50,000 in steps of ৳500**; the right end means "no upper limit", so expensive items
  are never hidden by accident. Prices are whole taka, stored as an integer.
- **Reserved and sold items are hidden by default** and can be shown with one switch in the filter sheet.
- **Sold is final.** When marking sold, the seller chooses the buyer from the people who chatted about the
  listing, or "Someone else" (then nobody can rate). The list is read from the chats about the listing
  (index `chats (participantIds, contextType, contextId)`); the demo data also has a sold listing with a
  buyer so rating can be tried.
- **One rating per sale, in one transaction**: the rating document plus `ratingSum`/`ratingCount` on the
  seller's public profile, which the rules check (`getAfter`, exact +1 and +stars). The seller is notified.
  Profiles show the average, so no list of ratings has to be read.
- **Saved items** are ids under the user's own document (`users/{uid}/favorites`), read once per screen
  (at most 500), so hearts need no query per card. A heart flips at once and flips back if the save fails.
- **Preview before posting** reuses the grid card, so the seller sees exactly what buyers will see.
- **Edit keeps photos** unless the seller changes them (no re-upload). A sold listing cannot be edited.
- **Added in Phase 6:** "Message seller" on the detail screen.

### Phase 6 (Messaging) decisions

- **One chat per item and person.** The id is `{contextType}_{contextId}_{requesterUid}`, so opening
  "Message" again finds the same chat without a query, and two chats about the same item cannot appear.
- **A chat is created together with its first message** in one batch. Empty chats never show up in the
  Inbox, and the rules can check that the first message really exists (`existsAfter`).
- **Every unread increment is tied to a real message.** The chat stores `lastMessageId`; a new message must be
  that id and must not exist yet, so the unread count cannot be raised without sending something.
- **Opening a chat resets my unread count** and writes `viewing.{me}` (fresh for 5 minutes). It is a
  best-effort hint for Feature 8 to skip a notification while the person is reading that chat.
- **The first message of a new chat shows at once, even offline.** The messages listener reads only from
  the local cache while the chat itself is not on the server yet (otherwise the server listener is refused,
  because the rules read the chat to check the participants), then switches to the server listener and stays there.
- **Meetups** use the fixed campus places and must start in the future; the time picker follows the phone's
  12/24-hour setting and the dates are shown in the phone's time zone. "Add to calendar" opens the calendar app
  with the place and a one-hour slot; no calendar permission is needed.
- **Claim approval posts a system message** in the claimant's chat about the post. It is best effort: if
  it cannot be sent, the approval still counts and the claimant still gets the notification.
- **Admins cannot read chats.** A chat report stores the chat id; Feature 9 attaches the evidence.
- **The chat stores a 96 px thumbnail** of the item (at most 12,000 characters) so the Inbox needs no extra reads.
- **No ternary operators in the rules.** The Firestore emulator crashes on `cond ? a : b` when `cond` is an
  error, which left the rules tests hanging, so the rules use `&&`/`||` and `removeAll` instead.
- **Build fix:** Kotlin inlines `BuildConfig` constants, so switching `-Pbackend` did not always recompile. The
  `-P` options are now inputs of the Kotlin compile tasks.
- **The keyboard pushes the chat input up**: when the bottom bar is hidden, the activity pads for the keyboard.

### Phase 7 (Global search) decisions

- **Firestore has no full-text search, so the phone ranks a bounded window.** For each kind of content
  Search reads at most the **200** most recent documents (newest notices, next upcoming events, newest
  Lost & Found posts, newest listings), with every filter Firestore can apply on the server (type,
  category, place, condition, price range, availability, sort). `util/SearchEngine` (pure Kotlin,
  unit-tested) then keeps the items that contain every query word and ranks them. Older documents are not
  searched. **In production** the app would use a search service such as **Algolia** or **Typesense**
  (kept in sync with Firestore), which also gives typo tolerance and searches every document.
- **Ranking:** a whole word in the title scores 10, the start of a title word 6, inside a title word 3
  (only for 3+ letters), and 4 / 3 / 1 for the body (description, place, category, venue…). The whole
  query in the title as written adds 8. Equal scores keep the window's order (newest or soonest first).
  Every query word must match (AND), so adding words narrows the results.
- **Windows are read once per screen** and kept while it is open, so typing only re-ranks; the search
  waits for a 300 ms pause in typing. Retry reads them again.
- **A chosen Market sort wins over relevance** (price low→high keeps that order); "Best match" is the default.
- **Lost & Found with "Any" type and filters** reads both types with the existing indexes and merges them,
  instead of adding new composite indexes.
- **The filter sheets are shared:** `MarketFilterSheet` (Market tab and Search) and `LostFoundFilterSheet`
  (Lost & Found tab, where it replaced the place dialog, and Search, where it also has Lost / Found / Any).
- **Recent searches** (8, newest first, case-insensitive duplicates removed) are stored on the phone only,
  separately for each account, and are saved when the user presses Search or opens a result.

### Phase 8 (Notifications) decisions

- **One app-wide listener** (`notifications/NotificationWatcher`): my unread items created after the session
  started, at most 20, newest first. It starts in `MainActivity` (after login and on every app start;
  repeated calls do nothing) and stops on logout (`AppContainer.endSession`, which also cancels reminders,
  leaves the FCM topic and clears the status bar). Items are written by the action that causes them (a message,
  a claim, a rating, an admin decision), so no server code is needed.
- **Foreground or background** is decided by `ForegroundTracker` (activity callbacks, no extra library).
  Foreground: a Snackbar banner with "View". Background with the process alive: a system notification, if the
  matching switch is on. The chat on screen (`ChatPresence`) gets neither, and opening a chat clears its
  notification. Messages of one chat share a tag, so a new one replaces the old one.
- **Taps rebuild the task** with `TaskStackBuilder` and an immutable `PendingIntent`; `MainActivity` reads the
  route from the Intent extras, selects the matching tab (Inbox for chats, Market for listings, Home for
  events and notices) and opens the screen on top, so Back returns to that tab.
- **Badge = unread items + notices since `users/{uid}.lastAnnouncementsSeenAt`**, both from `count()`
  aggregate queries (no documents downloaded). Opening the center marks the announcements as seen; they stay
  listed as new for that visit. A user without the field counts notices since their account was created.
- **Preferences** live in `users/{uid}.notificationPrefs` (missing = on) and only control system
  notifications; everything still appears in the center. Claims and ratings use the Lost & Found switch;
  admin warnings and report results use Announcements.
- **Reminders**: one unique WorkManager job per event (`event_reminder_{eventId}`, REPLACE), 1 hour before the
  start, skipped when that moment has passed. `ReminderReconciler` runs at every app start for the next 50
  upcoming events (one registration read each), so a registration made or cancelled on another phone, or a
  moved event, is fixed; the worker also re-checks the event before it notifies.
- **FCM**: the app subscribes to the `announcements` topic after login (and leaves it on logout or when the
  Announcements switch is off), inside try/catch because the emulators and the demo project have no FCM;
  `firebase_messaging_auto_init_enabled` is off so no token is requested at start. A test push can be sent from
  the Firebase console (Messaging → topic `announcements`, optional data key `noticeId`) once a real
  `google-services.json` is used. Sending pushes automatically (for example to a CLOSED app when someone
  messages you) needs a server or Cloud Functions (Blaze plan), which is out of scope.
- **Permission**: Android 13+ asks once, after the first login, behind an explanation sheet; if denied, a
  Snackbar points to Android's settings, and Notification settings shows a card while notifications are blocked.
- **Demo without a second phone**: `npm run notify` (in `firebase/`) drops a test message notification into
  Nadia's inbox (`npm run notify -- student2` for Arif).

### Phase 9 (Admin) decisions

- **The admin is a separate demo account**, `admin@campus.edu` (Campus Admin). The brief suggested making
  student1 the admin; a separate account keeps the student demos (Nadia, Arif) realistic and lets an admin
  moderate reports about them. `student3@campus.edu` (Tanvir) is the account to suspend in demos.
- **Who is an admin is decided by the rules**, not the app: `users/{uid}.role == "admin"` and not suspended.
  The app only hides the entry (Profile) and leaves the admin screens as soon as the live profile says the
  user is no longer an active admin (`requireAdmin()`, from the activity-scoped `SessionViewModel`).
- **Every admin write is one batch with its log entry** (`adminLogs`, create-only in the rules, never updated
  or deleted), so an action and its record cannot drift apart.
- **Moderation is a pure plan** (`admin/ModerationPlan`): Dismiss → dismissed; Remove → resolved, delete the
  item, warn the owner; Warn → resolved, warn; Suspend → resolved, warn and suspend. Users and chats have
  nothing to remove. The report screen also hides Remove when the item is already gone and Suspend when the
  owner is an admin or yourself. The reporter is always told the outcome.
- **Admins cannot read chats** (privacy, unchanged rules). A chat report therefore carries **evidence**: the
  reporter's app copies the last 20 text messages ("Name: text", 300 characters each) into the report.
- **Removing content deletes its subcollections first** (photos, claims) in batches of 450 (Firestore's
  limit is 500 writes per batch); the same for an event's registrations. A chat about a removed item keeps
  its stored title; opening the item says "This item no longer exists".
- **Event changes**: only a new date/time or venue notifies (typo fixes in the text do not); at most 400
  registrants per change so one batch stays under the limit. The capacity can never go below the number
  already registered (form check, and the repository re-checks before writing).
- **Dashboard counts** use `count()` aggregate queries (nothing downloaded) and refresh each time the
  dashboard comes back into view.
- **Users screen** loads the newest 200 accounts once and searches and pages them (20 at a time) on the
  phone; Firestore cannot search "name contains". Emails are shown only on the admin's account screen.
- **CSV export** is written to the app's cache and shared through a `FileProvider` (read-only link, only
  that folder). Values that start with `= + - @` get a leading `'` so spreadsheets do not run them as formulas.

## Known limitations

- Without `google-services.json`, the app only works while the PC emulators are running. A phone also has to be on the same Wi-Fi.
- Phone-only mode: data stays on that phone (not shared), there is no password reset, and the sample events are dated relative to the first start, so after about 10 days they move into the past.
- Reset emails are not really sent by the emulator. The links appear in the emulator terminal / Emulator UI.
- Landscape uses the same bottom bar as portrait (no navigation rail), so lists show less content in landscape.
- Lost & Found: match suggestions only look at the 50 newest posts of the other type.
- Marketplace: a rating cannot be edited or removed, and ratings have no written list on the profile (only the average and count).
- Messaging: no blocking, typing indicators, read ticks or message deletion; only text and meetups (no photos).
  A chat started offline shows its messages from the phone's cache until it reaches the server. If the claim
  approval's chat message cannot be sent (for example offline for a long time), only the notification remains.
- Search: only the 200 newest documents of each kind (and only upcoming events) are searched, matching is
  by words and word starts (no typo tolerance or synonyms), and opening Search with "All" reads up to
  800 documents including thumbnails. See the Phase 7 decisions for what production would use.
- Notifications reach the phone only while the app process is alive (the listener) or through a topic push
  sent by hand from the Firebase console; automatic push to a closed app needs Cloud Functions (paid).
  "New since this session" uses the phone's clock, so a phone with a wrong clock may miss or repeat a banner
  (the center is always right). Reminders are scheduled only for the next 50 upcoming events.
- Admin: the Users screen searches only the newest 200 accounts; an event change notifies at most 400
  registrants; the attendee list shows at most 1,000. A suspended student's session is blocked on the phone
  at once, but posts they made earlier stay until an admin removes them.
- The Notices and Events lists still load the whole (small) collection so that
  search and chips can filter on the device; pagination is used for the new, larger lists.
