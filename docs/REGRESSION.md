# Regression checklist

Run after every phase on the Android emulator with the Firebase emulators running
(`start-emulators.bat`). Test account: `student1@campus.edu` / `campus123` (admin).
Mark each line ✅ or ❌ in the commit message or AI_USAGE notes when something fails.

## Build and tests
- [ ] `.\gradlew.bat assembleDebug` builds without warnings from our code
- [ ] `.\gradlew.bat testDebugUnitTest` all green
- [ ] `.\gradlew.bat lintDebug` no errors

## Navigation shell (from Phase 2)
- [ ] Bottom bar has 5 tabs: Home, Market, Lost & Found, Inbox, Profile
- [ ] Switching tabs keeps each tab's place (e.g. open Campus from Home, switch to Profile, back to Home: still on Campus)
- [ ] Home: greeting with first name, today's date, search bar, 3 quick actions, pinned notices and upcoming events with "See all"
- [ ] "See all" / "Browse events" open Campus on the right tab (Notices | Events, swipeable)
- [ ] Tabs not built yet (Market, Lost & Found, Inbox) show a "Coming in the next update" message

## Feature 1: Authentication & Profile
- [ ] Cold start shows the splash screen (brand icon), then Login (signed out) or Home (signed in)
- [ ] Register with empty fields shows an error under each field; errors clear while typing
- [ ] Register with a valid form creates the account and opens Home
- [ ] Login with a wrong password shows "Incorrect email or password."
- [ ] Login with the test account opens Home
- [ ] Forgot password sends a reset link (the link appears in the emulator terminal)
- [ ] Profile shows name, department, student ID and email; student ID and email are read-only
- [ ] Edit name/department, then Save: shows "Profile updated" and keeps the value after reopening
- [ ] Log out returns to Login; Back does not return to signed-in screens
- [ ] Close and reopen the app: still signed in

## Feature 2: Notice Board (Home → See all, or Campus → Notices)
- [ ] Notices list: pinned notices first (Pinned tag), then newest first
- [ ] Pull down to refresh; first load shows skeleton cards
- [ ] Search by a word from a title or body filters the list; no match shows "No matches" with **Clear filters**, which resets search + chip
- [ ] Category chips filter; "All" resets
- [ ] Tap a notice opens the detail with title, category, date, author and full text
- [ ] Rotation keeps the search text and chip

## Feature 3: Events (Home → Browse events, or Campus → Events)
- [ ] Events list shows only upcoming events, soonest first, with a date badge and seats left (red "Event full" tag when full)
- [ ] Search (title / venue) and category chips work
- [ ] Event detail: Register reduces seats left by 1, the seats bar grows, and the button becomes "Registered · Tap to cancel"
- [ ] Cancel gives the seat back
- [ ] A full event shows "Event full" and the button is disabled
- [ ] Back to the list: seats left is up to date

## Cross-cutting
- [ ] Airplane mode: lists show the cached data or an error with Retry; no crash
- [ ] Rotate on every screen: no crash, input kept
- [ ] Dark mode: every screen readable
- [ ] Settings → Accessibility → Remove animations: no shimmer, no card-to-detail animation, everything still works
- [ ] Font size at 200% (Settings → Display → Font size): text wraps, nothing is cut off
- [ ] Phone-only build (`-Pbackend=local`): login with the demo account, notices, events, register work offline
