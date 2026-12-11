# CampusConnect: audit and baseline (before the redesign)

Date: 11 Dec 2026. Commit audited: `c072e43`.

## 1. Baseline

| Check | Result |
|---|---|
| Build (`assembleDebug`) | OK |
| Unit tests (`testDebugUnitTest`) | **36 / 36 pass**: ValidatorsTest 24, SearchFilterTest 7, PasswordHasherTest 5 |
| Lint (`lintDebug`) | 0 errors, 10 warnings: CustomSplashScreen, PluralsCandidate ×3, InsecureBaseConfiguration (debug-only cleartext, intended), UseCompoundDrawables, UnusedResources (`ic_warning`), UseKtx, 2 newer-version hints |
| Instrumented tests | none |
| App on emulator (Pixel 6a, API 37, Firebase emulators) | starts, login works, all 3 features usable, no crashes in logcat |

## 2. What exists

- **Architecture:** Kotlin, XML + ViewBinding, MVVM + Repository, LiveData of a sealed `UiState`, coroutines, manual DI (`AppContainer`).
  Repositories are interfaces with two implementations: Firebase (real project or Local Emulator Suite) and phone-only (`-Pbackend=local`).
- **Feature 1, Auth & Profile:** Splash router, Login, Register (validated), Forgot password, Profile (view, edit name + department, log out).
- **Feature 2, Notice Board:** list (pinned first, search + category chips), detail.
- **Feature 3, Events:** upcoming list (search + chips, seats left), detail with Register / Registered / Full (Firestore transaction).
- **Backend:** `firestore.rules` covering users / notices / events / registrations (12 rule checks done by hand), no composite indexes, debug seed button.
- **Docs:** README, SETUP_LOG, AI_USAGE, DEMO_SCRIPT. Milestone 1 wireframes (`CampusConnect Wireframes.pdf`) and schema (`Schema_DIAGRAM.pdf`) are in the repo root.

## 3. What is weak in the UI

| Area | Problem |
|---|---|
| **Brand / colour** | Default-looking blue M3 palette, no brand identity, no surface-container tones (all cards look the same as the background). Placeholder Android launcher icon. |
| **Typography** | System Roboto, no defined type scale use: titles, metadata and body text have similar weight, so hierarchy is weak. |
| **Navigation** | Only 3 tabs (Notices, Events, Profile). No Home dashboard, no place for Market, Lost & Found or Inbox. The wireframe's Home (2.1) does not exist. |
| **Spacing** | Mixed paddings (8/12/16/24dp) chosen per screen, no 8dp grid. Cards are dense; list items have little breathing room. |
| **Cards** | Notice and event cards have no visual anchor (no icon, date badge or image area). Category is a large outlined chip that competes with the title. |
| **Loading** | A centred spinner on every screen; content jumps when it appears. No skeleton. |
| **Empty / error** | Plain centred text (plus Retry). No icon, no friendly title, no action ("Clear filters"). |
| **Refresh** | No pull-to-refresh; reload only happens on `onResume`. |
| **Auth screens** | Large plain title, no logo, a lot of empty space above the form; error text floats between fields and button. |
| **Profile** | Long form only; no header card / avatar; read-only fields look like editable fields. |
| **Event detail** | Seats are shown as text only (no progress indicator); the date is not prominent. |
| **Splash** | Custom splash activity with a spinner (lint warning), no Android 12+ splash API. |
| **Transitions** | Default fragment swaps; no list-to-detail continuity. |
| **Touch targets** | Mostly fine (Material components), but the pinned icon and some text links are below 48dp. |
| **Contrast** | Light theme OK. Dark theme uses default M3 surfaces; secondary text on cards is close to the limit. |
| **Accessibility** | Icons have content descriptions; colour is not the only signal for "Full" (text too). Large font scale works but titles wrap awkwardly in the fixed chip rows. |

## 4. Plan

1. **Design system:** custom indigo (`#3B5BDB`) brand theme with full light and dark M3 colour roles (contrast checked by script), Plus Jakarta Sans mapped to the M3 type scale, shape scale (12/16/20dp), and reusable component styles (buttons, cards, chips, text fields, toolbar, bottom navigation, bottom sheets, FAB).
2. **Navigation shell:** 5 tabs (Home, Market, Lost & Found, Inbox with badge, Profile) using nested graphs so each tab keeps its own back stack. A **Campus** screen (Notices | Events tabs in a ViewPager2) is opened from Home. Market, Lost & Found and Inbox are empty states until phases 4–6.
3. **Home dashboard:** greeting with first name and date, search bar, quick actions, pinned-notices carousel and upcoming events, with "See all" links.
4. **Shared list states:** shimmer skeleton, pull-to-refresh, empty state (icon + title + text + action) and error state with Retry, all in one reusable view.
5. **Restyle features 1–3** (auth, profile, notices, events, event detail) with no change in behaviour.
6. **Splash and icon:** `core-splashscreen` and an adaptive vector launcher icon (with a monochrome layer).
7. **Transitions:** container transform from a notice or event card to its detail, switched off when the system "remove animations" setting is on.

Note: the brief's tab set (Home, Market, Lost & Found, Inbox, Profile) replaces the wireframe's (Home, Events, Market, Lost & Found, Profile). Events move into the Campus screen, and Messages get their own tab instead of the Home chat icon.
