# Regression checklist

Run after every phase on the Android emulator with the Firebase emulators running
(`start-emulators.bat`). Test account: `student1@campus.edu` / `campus123` (admin).
Mark each line ✅ or ❌ in the commit message or AI_USAGE notes when something fails.

## Build and tests
- [ ] `.\gradlew.bat assembleDebug` builds without warnings from our code
- [ ] `.\gradlew.bat testDebugUnitTest` all green
- [ ] `.\gradlew.bat lintDebug` no errors

## Feature 1: Authentication & Profile
- [ ] Cold start shows the splash, then Login (signed out) or Home (signed in)
- [ ] Register with empty fields shows an error under each field; errors clear while typing
- [ ] Register with a valid form creates the account and opens Home
- [ ] Login with a wrong password shows "Incorrect email or password."
- [ ] Login with the test account opens Home
- [ ] Forgot password sends a reset link (the link appears in the emulator terminal)
- [ ] Profile shows name, department, student ID and email; student ID and email are read-only
- [ ] Edit name/department, then Save: shows "Profile updated" and keeps the value after reopening
- [ ] Log out returns to Login; Back does not return to signed-in screens
- [ ] Close and reopen the app: still signed in

## Feature 2: Notice Board
- [ ] Notices list: pinned notices first, then newest first
- [ ] Search by a word from a title or body filters the list; no match shows the empty state
- [ ] Category chips filter; "All" resets
- [ ] Tap a notice opens the detail with title, category, date, author and full text
- [ ] Rotation keeps the search text and chip

## Feature 3: Events
- [ ] Events list shows only upcoming events, soonest first, with seats left
- [ ] Search (title / venue) and category chips work
- [ ] Event detail: Register reduces seats left by 1 and the button becomes "Registered (tap to cancel)"
- [ ] Cancel gives the seat back
- [ ] A full event shows "Event full" and the button is disabled
- [ ] Back to the list: seats left is up to date

## Cross-cutting
- [ ] Airplane mode: lists show the cached data or an error with Retry; no crash
- [ ] Rotate on every screen: no crash, input kept
- [ ] Dark mode: every screen readable
- [ ] Font size at 200% (Settings → Display → Font size): text wraps, nothing is cut off
- [ ] Phone-only build (`-Pbackend=local`): login with the demo account, notices, events, register work offline
