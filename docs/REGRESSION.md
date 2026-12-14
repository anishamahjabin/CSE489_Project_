# Regression checklist

Run after every phase on the Android emulator with the Firebase emulators running
(`start-emulators.bat`) and the demo data seeded (`cd firebase`, `npm run seed`). Accounts (password
`campus123`): `student1@campus.edu` (Nadia), `student2@campus.edu` (Arif), `admin@campus.edu` (admin).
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
- [ ] The Inbox tab shows a badge with the number of unread messages (99+ above 99)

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

## Feature 4: Lost & Found (tab)
- [ ] Lost | Found switch; newest first; image cards (placeholder without a photo); status badge (Open, Claim pending, Returned)
- [ ] Category chips and the location filter narrow the list; no match shows "No posts match these filters" with Clear filters
- [ ] Scrolling to the end loads the next 20 (footer spinner; Retry on failure)
- [ ] Post: empty form shows an error on every field; found posts ask for a proof question; future dates cannot be picked
- [ ] Post with 1–3 photos: opens the new post; Back returns to the list, where it is at the top
- [ ] Detail: photos (swipe, "1 / 3"), poster's card opens their public profile, "Possible matches" opens the matching post
- [ ] As student2 on a found post by student1: "This is mine", answer, Send: status "Claim pending", "Your claim is waiting…"
- [ ] As student1 (owner): the claim with its answer; Approve: post "Returned", claim "Approved"; Reject on the last claim reopens the post
- [ ] Owner menu: Edit (fields prefilled, type fixed), Mark as returned, Delete (confirm); other students see Report instead
- [ ] Airplane mode: the list and a cached post open; claiming says to connect first; no crash
- [ ] Rotation on the list, detail and form keeps filters, typed text, picked photos and the date

## Feature 5: Marketplace (tab)
- [ ] Grid of available items (2 columns; 3 in landscape), price in ৳ with grouping, condition tag; own items have no heart
- [ ] Category chips; Filters sheet (opens fully, buttons above the gesture bar): price range, condition, "Show reserved and sold"; "Filters (n)" counts them; no match shows Clear filters
- [ ] Sort: Newest, Price low→high, high→low (the order is right across pages)
- [ ] Heart saves at once ("Saved"); Profile → Saved items lists it; removing there offers Undo
- [ ] Sell: empty form shows an error on every field; "12.5" or "-5" price is refused; "1,200" is accepted
- [ ] Preview shows the grid card, category, meetup spots and description; Post opens the new listing; Back returns to the Market
- [ ] Seller menu: Edit (prefilled, photos kept), Mark as reserved / available, Mark as sold (buyer choice, "Someone else"), Delete (confirm)
- [ ] Sold: status "Sold", no more actions; hidden from the Market unless "Show reserved and sold" is on
- [ ] As Nadia on "Organic chemistry notes" (sold to her): "Rate the seller", stars required, comment ≤ 300; afterwards "You rated the seller 4 stars"; the seller card and Arif's public profile show the rating
- [ ] Profile → My listings shows every status; Home shows "Latest listings"; a public profile shows "Selling now"
- [ ] Rotation on the grid, filter sheet, form (text, chips, photos) and detail keeps everything

## Feature 6: Messaging (Inbox tab)
- [ ] Inbox as Nadia: the seeded conversations, newest first, item thumbnail and title, "You: …" for my last message, unread in bold with a count; badge on the tab
- [ ] Opening a chat clears its unread count and the tab badge goes down
- [ ] Chat: the item header opens the post or listing; messages grouped by day; mine on the right, theirs on the left; the keyboard pushes the input up
- [ ] Send a text: it shows at once with a clock, then without; the input clears; Send is disabled while empty
- [ ] Airplane mode: a sent message keeps its clock and is sent when back online; no crash
- [ ] Meetup: pick a place, a date and a time (12/24 h as on the phone); a past time is refused; the card shows "Waiting for …"
- [ ] As the other person: Accept / Decline on the card; an accepted card shows "Add to calendar", which opens the calendar app with the place filled in
- [ ] Lost & Found: "Message" on someone else's open post starts a chat; the first message appears at once; opening "Message" again returns to the same chat
- [ ] Marketplace: "Message seller" on someone else's listing (not sold) starts a chat; the seller does not see the button on their own listing
- [ ] Approving a claim posts "Claim approved for …" in the claimant's chat about that post
- [ ] Mark as sold: the buyer list shows the people who chatted about the listing
- [ ] Chat menu → Report opens the report sheet; a second report says "already reported"
- [ ] Scrolling up in a long chat loads older messages; rotation keeps the typed text and the place in the list
- [ ] Empty Inbox (a new account): "No messages yet" with "Browse the market"

## Feature 7: Global search (Home search bar)
- [ ] Home search bar opens Search with the keyboard up; empty box shows "Search CampusConnect" or the recent searches
- [ ] Type "lamp": after a short pause, sections (Notices, Events, Lost & Found, Market) with the matched word in bold; "See all" switches the scope chip
- [ ] Scope chips: each scope shows only its kind; more than 20 results load 20 more on scrolling
- [ ] Lost & Found scope: Filters sheet with Lost / Found / Any, category and place; "Filters (n)"; results follow it
- [ ] Market scope: Filters sheet (same as the Market tab) and Sort (Best match, Newest, Price); price order is kept
- [ ] No results: "No results" with Search everything (one scope) or Clear filters (filters set)
- [ ] Press Search on the keyboard, or open a result: the query appears under Recent searches; tapping it searches again; Clear empties the list
- [ ] The search icon on the Market and Lost & Found tabs opens Search on that scope
- [ ] Lost & Found tab: the place chip opens the shared filter sheet (category and place)
- [ ] Rotation keeps the query, scope, filters and results; airplane mode shows cached results or an error with Retry

## Feature 8: Notifications (Home bell)
- [ ] First login on Android 13+: the "Stay in the loop" sheet; Allow shows Android's prompt; Don't allow shows a Snackbar with Settings; never asked again
- [ ] `npm run seed`, log in as Arif (student2): bell badge 4+; the center lists message, claim, rating and warning items, unread in bold with a dot
- [ ] Tap an item: it turns read and opens its chat / post / profile / listing; Back returns to the center
- [ ] Swipe an item away: "Notification removed"; it is gone after a refresh. TalkBack: the row has a "Dismiss" action
- [ ] Mark all as read (toolbar): no bold rows; the badge disappears on Home
- [ ] App open on Home as Nadia, run `npm run notify`: banner "Arif Hossain: Test message…" with View; the badge goes up
- [ ] Open that chat and run `npm run notify` again: no banner
- [ ] Press Home (app in background), run `npm run notify`: a system notification in Messages; tapping it opens the chat, Back goes to the Inbox
- [ ] Profile → Notification settings: turn Messages off, background the app, `npm run notify`: no system notification (the item is still in the center)
- [ ] Register for an event that starts in more than 1 hour: `adb shell dumpsys jobscheduler | findstr campusconnect` lists a job; cancel the registration: it is gone
- [ ] Log in as Arif after the seed: a reminder for "Career fair preparation workshop" is scheduled (fires 1 hour before it starts)
- [ ] Log out: the status bar notifications disappear and no banner appears for the old account
- [ ] Rotation on the center and the settings keeps the list and the switches

## Feature 9: Admin (log in as admin@campus.edu / campus123 after `npm run seed`)
- [ ] Students (Nadia) have no "Admin dashboard" button on Profile; the admin has it
- [ ] Dashboard: five counts (3 open reports after the seed) and Recent activity; See all opens the activity log
- [ ] Moderation: Open is selected; the status and type chips filter; "Clear filters" on an empty filtered list
- [ ] Chat report: the evidence lines are shown; buttons Dismiss / Warn / Suspend (no Remove)
- [ ] Warn owner with a note: status becomes Resolved, "Owner warned by Campus Admin" and the note; the dashboard shows 2 open reports
- [ ] Listing report → Remove content: the listing disappears from the Market; the seller gets "Your post was removed"; the reporter gets "Your report was reviewed"
- [ ] Users: search "tanv" finds Tanvir; his account shows counts; your own account and other admins show "cannot be suspended" instead of the button
- [ ] Suspend Tanvir with a reason, log in as student3: the "Account suspended" screen with Log out; Restore him again as admin
- [ ] Events: edit the workshop's venue and Save: "Event saved. 1 registered student was notified."; Arif gets "Event updated"
- [ ] Event editor: capacity below the registered count shows an error; a new event in the past shows "Choose a start time in the future"
- [ ] Attendees (event editor toolbar): search, "x of y seats taken", Share as CSV opens the share sheet with attendees-….csv
- [ ] Notices: New notice (title, category, text, pin) appears on Home and in Notices; edit and Delete (with confirmation) work
- [ ] Rotation on every admin screen keeps the form and the list; no crash

## Cross-cutting
- [ ] Airplane mode: lists show the cached data or an error with Retry; no crash
- [ ] Rotate on every screen: no crash, input kept
- [ ] Dark mode: every screen readable
- [ ] Settings → Accessibility → Remove animations: no shimmer, no card-to-detail animation, everything still works
- [ ] Font size at 200% (Settings → Display → Font size): text wraps, nothing is cut off
- [ ] Phone-only build (`-Pbackend=local`): login with the demo account, notices, events, register work offline; the demo chats are in the Inbox
- [ ] Phone-only build as admin (airplane mode): the dashboard shows 3 open reports and 4 users; Remove content on the chair listing; suspend Tanvir, then student3 sees the "Account suspended" screen
- [ ] Emulator build on a real phone with the PC emulators off: login shows "Can't reach the CampusConnect server on the PC…" (not a plain "no internet")
- [ ] TalkBack on the "Account suspended" screen: swiping only reaches the overlay (title, text, Log out), never the screens underneath
