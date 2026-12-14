// Seeds the LOCAL Firebase emulators with demo data for CampusConnect.
//
//   1. Start the emulators (start-emulators.bat in the project folder).
//   2. In this folder: npm install (once), then: npm run seed
//
// Safe to run again: accounts are reused and the demo documents are reset in place. Content
// the app created is kept, except claims on the demo posts, ratings of the demo accounts and
// messages in the demo conversations (they would not match the reset data). Refuses to run against anything but a "demo-"
// emulator project, so it can never touch a live Firebase project.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  collection, doc, getDoc, getDocs, serverTimestamp, setDoc, setLogLevel, Timestamp, writeBatch,
} from 'firebase/firestore';
import { ACCOUNTS, CHATS, DEMO_PASSWORD, LISTINGS, LOST_FOUND_POSTS } from './data.mjs';
import { demoPhotoBase64 } from './demoImage.mjs';

const PROJECT_ID = process.env.SEED_PROJECT_ID ?? 'demo-campusconnect';
const HOST = process.env.SEED_EMULATOR_HOST ?? '127.0.0.1';
const AUTH_URL = `http://${HOST}:9099`;
const FIRESTORE_PORT = 8080;

if (!PROJECT_ID.startsWith('demo-')) {
  console.error(`Refusing to seed "${PROJECT_ID}": only demo- emulator projects can be seeded.`);
  process.exit(1);
}
setLogLevel('error');

/** Calls the Auth emulator's admin API ("Bearer owner" is accepted only by the emulator). */
async function authAdmin(path, body) {
  const response = await fetch(`${AUTH_URL}/identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/${path}`, {
    method: 'POST',
    headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  const json = await response.json();
  if (!response.ok) throw new Error(`Auth emulator ${path}: ${json.error?.message ?? response.status}`);
  return json;
}

/** Returns the uid for the account, creating it if needed; marks the email verified. */
async function ensureAuthAccount(account) {
  const found = await authAdmin('accounts:lookup', { email: [account.email] });
  const existing = found.users?.[0];
  if (existing) {
    await authAdmin('accounts:update', { localId: existing.localId, emailVerified: true, displayName: account.name });
    return { uid: existing.localId, created: false };
  }
  const created = await authAdmin('accounts', {
    email: account.email, password: DEMO_PASSWORD, displayName: account.name, emailVerified: true,
  });
  return { uid: created.localId, created: true };
}

async function seedAccounts(db) {
  const uids = {};
  for (const account of ACCOUNTS) {
    const { uid, created } = await ensureAuthAccount(account);
    uids[account.key] = uid;

    await setDoc(doc(db, 'users', uid), {
      name: account.name, studentId: account.studentId, department: account.department,
      email: account.email, role: account.role, suspended: false,
      ...(created ? { createdAt: serverTimestamp() } : {}),
    }, { merge: true });

    const publicRef = doc(db, 'publicProfiles', uid);
    const publicSnap = await getDoc(publicRef);
    await setDoc(publicRef, publicSnap.exists()
      ? { name: account.name, department: account.department, verified: true }
      : {
        name: account.name, department: account.department, verified: true,
        ratingSum: 0, ratingCount: 0, lastRatingId: '', createdAt: serverTimestamp(),
      }, { merge: true });

    console.log(`  ${created ? 'created' : 'updated'}  ${account.email.padEnd(22)} ${account.role.padEnd(8)} ${account.name}`);
  }
  return uids;
}

const HOUR = 3_600_000;

/** Midnight (this computer's time zone) [days] days ago, like the app's date picker. */
function daysAgo(days) {
  const date = new Date();
  date.setHours(0, 0, 0, 0);
  date.setDate(date.getDate() - days);
  return Timestamp.fromDate(date);
}

/** The demo Lost & Found posts with one generated photo each (and the pending claim). Resets them. */
async function seedLostFound(db, uids) {
  const names = Object.fromEntries(ACCOUNTS.map((a) => [a.key, a.name]));
  const now = Date.now();
  for (const post of LOST_FOUND_POSTS) {
    const created = Timestamp.fromMillis(now - post.hoursAgo * HOUR);
    const ref = doc(db, 'lostFound', post.id);
    const batch = writeBatch(db);
    // Reset: claims made on a demo post while testing would not match its reset status.
    (await getDocs(collection(ref, 'claims'))).forEach((claim) => batch.delete(claim.ref));
    batch.set(ref, {
      type: post.type, title: post.title, description: post.description, category: post.category,
      locationName: post.locationName, eventDate: daysAgo(post.daysAgo), proofQuestion: post.proofQuestion ?? '',
      ownerUid: uids[post.owner], ownerName: names[post.owner], status: post.status ?? 'open',
      thumbBase64: demoPhotoBase64(post.top, post.bottom, 320, 240), photoCount: 1,
      createdAt: created, updatedAt: created,
    });
    batch.set(doc(ref, 'photos', '0'), { data: demoPhotoBase64(post.top, post.bottom, 1024, 768), index: 0 });
    if (post.claim) {
      const claimant = uids[post.claim.by];
      batch.set(doc(ref, 'claims', claimant), {
        claimantUid: claimant, claimantName: names[post.claim.by], answer: post.claim.answer,
        status: 'pending', createdAt: Timestamp.fromMillis(created.toMillis() + HOUR),
      });
    }
    await batch.commit();
    console.log(`  ${post.type.padEnd(6)} ${(post.status ?? 'open').padEnd(14)} ${post.title}`);
  }
}

/** The demo listings with one generated photo each. Resets them and every demo account's ratings. */
async function seedListings(db, uids) {
  const names = Object.fromEntries(ACCOUNTS.map((a) => [a.key, a.name]));
  const now = Date.now();
  // Reset: ratings given while testing would not match the totals reset in seedAccounts().
  for (const uid of Object.values(uids)) {
    const batch = writeBatch(db);
    (await getDocs(collection(db, 'users', uid, 'ratings'))).forEach((rating) => batch.delete(rating.ref));
    await batch.commit();
  }
  for (const item of LISTINGS) {
    const created = Timestamp.fromMillis(now - item.hoursAgo * HOUR);
    const ref = doc(db, 'listings', item.id);
    const batch = writeBatch(db);
    batch.set(ref, {
      title: item.title, description: item.description, priceBdt: item.priceBdt, negotiable: item.negotiable,
      condition: item.condition, category: item.category, meetupSpots: item.meetupSpots,
      thumbBase64: demoPhotoBase64(item.top, item.bottom, 320, 320), photoCount: 1,
      sellerUid: uids[item.seller], sellerName: names[item.seller], status: item.status ?? 'available',
      soldToUid: item.soldTo ? uids[item.soldTo] : '', createdAt: created, updatedAt: created,
    });
    batch.set(doc(ref, 'photos', '0'), { data: demoPhotoBase64(item.top, item.bottom, 1024, 1024), index: 0 });
    await batch.commit();
    console.log(`  ${(item.status ?? 'available').padEnd(10)} ৳${String(item.priceBdt).padEnd(6)} ${item.title}`);
  }
}

/** Tomorrow at [hour]:00 in this computer's time zone. */
function tomorrowAt(hour) {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  date.setHours(hour, 0, 0, 0);
  return Timestamp.fromDate(date);
}

/** The demo conversations and their messages. Resets them (messages sent while testing go). */
async function seedChats(db, uids) {
  const names = Object.fromEntries(ACCOUNTS.map((a) => [a.key, a.name]));
  const items = Object.fromEntries([
    ...LISTINGS.map((l) => [l.id, { title: l.title, owner: l.seller, top: l.top, bottom: l.bottom, w: 96, h: 96 }]),
    ...LOST_FOUND_POSTS.map((p) => [p.id, { title: p.title, owner: p.owner, top: p.top, bottom: p.bottom, w: 96, h: 72 }]),
  ]);
  const now = Date.now();
  for (const chat of CHATS) {
    const item = items[chat.contextId];
    const requester = uids[chat.requester];
    const owner = uids[item.owner];
    const chatId = `${chat.contextType}_${chat.contextId}_${requester}`;
    const ref = doc(db, 'chats', chatId);
    const batch = writeBatch(db);
    (await getDocs(collection(ref, 'messages'))).forEach((message) => batch.delete(message.ref));
    let last;
    chat.messages.forEach((m, index) => {
      const id = `demo-m${index + 1}`;
      const createdAt = Timestamp.fromMillis(now - m.hoursAgo * HOUR);
      const data = m.meetup
        ? {
          senderUid: uids[m.from], type: 'meetup', text: '', createdAt,
          meetup: { location: m.meetup.location, startTime: tomorrowAt(m.meetup.tomorrowAtHour), status: m.meetup.status },
        }
        : { senderUid: uids[m.from], type: 'text', text: m.text, createdAt };
      batch.set(doc(ref, 'messages', id), data);
      last = { id, from: uids[m.from], text: m.text ?? `Meetup proposed: ${m.meetup?.location}`, createdAt };
    });
    batch.set(ref, {
      contextType: chat.contextType, contextId: chat.contextId, contextTitle: item.title,
      contextThumb: demoPhotoBase64(item.top, item.bottom, item.w, item.h),
      participantIds: [requester, owner],
      participantNames: { [requester]: names[chat.requester], [owner]: names[item.owner] },
      lastMessage: last.text, lastMessageAt: last.createdAt, lastSenderUid: last.from, lastMessageId: last.id,
      unread: Object.fromEntries(Object.entries(chat.unread).map(([key, count]) => [uids[key], count])),
      viewing: {}, createdAt: Timestamp.fromMillis(now - chat.messages[0].hoursAgo * HOUR),
    });
    await batch.commit();
    console.log(`  ${chat.messages.length} message(s)  ${names[chat.requester]} -> ${names[item.owner]}: ${item.title}`);
  }
}

/** Unread notification items for student2: one of each type a student can receive. Resets them. */
async function seedNotifications(db, uids) {
  const now = Date.now();
  const items = [
    {
      id: 'demo-n-message', type: 'message', title: 'Nadia Rahman', body: 'Is the desk lamp still available?',
      route: 'chat', args: { id: `listing_demo-listing-lamp_${uids.student1}` }, fromUid: uids.student1, minutesAgo: 20,
    },
    {
      id: 'demo-n-claim', type: 'claim', title: 'Claim update: Keys with a red keychain',
      body: 'Nadia Rahman is reviewing your claim.', route: 'lostFound', args: { id: 'demo-lf-keys-found' },
      fromUid: uids.student1, minutesAgo: 90,
    },
    {
      id: 'demo-n-rating', type: 'rating', title: 'New rating: 5 stars',
      body: 'Nadia Rahman rated you for "Organic chemistry notes".', route: 'profile', args: { id: uids.student2 },
      fromUid: uids.student1, minutesAgo: 180,
    },
    {
      id: 'demo-n-warning', type: 'warning', title: 'Warning from the campus admin',
      body: 'Please keep listing descriptions accurate. Repeated reports can lead to a suspension.',
      route: 'listing', args: { id: 'demo-listing-chair' }, fromUid: uids.admin, minutesAgo: 300,
    },
  ];
  const batch = writeBatch(db);
  for (const { id, minutesAgo, ...item } of items) {
    batch.set(doc(db, 'notifications', uids.student2, 'items', id), {
      ...item, read: false, createdAt: Timestamp.fromMillis(now - minutesAgo * 60_000),
    });
  }
  await batch.commit();
  console.log(`  ${items.length} unread notification(s) for Arif Hossain`);
}

/** Three open reports (a listing, a chat with evidence, a user) and three admin log entries. */
async function seedModeration(db, uids) {
  const now = Date.now();
  const lampChat = `listing_demo-listing-lamp_${uids.student1}`;
  const evidence = (await getDocs(collection(db, 'chats', lampChat, 'messages'))).docs
    .map((m) => m.data())
    .filter((m) => m.type === 'text')
    .sort((a, b) => a.createdAt.toMillis() - b.createdAt.toMillis())
    .slice(-20)
    .map((m) => `${m.senderUid === uids.student1 ? 'Nadia Rahman' : 'Arif Hossain'}: ${m.text}`);
  const reports = [
    {
      reporter: 'student1', targetType: 'listing', targetId: 'demo-listing-chair', owner: 'student2',
      reason: 'scam', details: 'The photo looks like a different chair from a shop website.', hoursAgo: 2,
    },
    {
      reporter: 'student2', targetType: 'chat', targetId: lampChat, owner: 'student1',
      reason: 'offensive', details: 'Rude replies about the price.', hoursAgo: 5, evidence,
    },
    {
      reporter: 'student1', targetType: 'user', targetId: uids.student3, owner: 'student3',
      reason: 'spam', details: 'Sends the same advert to everyone.', hoursAgo: 26,
    },
  ];
  const batch = writeBatch(db);
  for (const r of reports) {
    const id = `${uids[r.reporter]}_${r.targetType}_${r.targetId}`;
    batch.set(doc(db, 'reports', id), {
      targetType: r.targetType, targetId: r.targetId, targetOwnerUid: uids[r.owner], reason: r.reason,
      details: r.details, reporterUid: uids[r.reporter], status: 'open',
      createdAt: Timestamp.fromMillis(now - r.hoursAgo * HOUR), ...(r.evidence ? { evidence: r.evidence } : {}),
    });
  }
  const logs = [
    { action: 'pin_notice', targetType: 'notice', targetId: 'demo-notice', note: 'Exam schedule pinned', hoursAgo: 30 },
    { action: 'edit_event', targetType: 'event', targetId: 'demo-event-reminder', note: 'Venue changed', hoursAgo: 28 },
    { action: 'dismiss_report', targetType: 'report', targetId: 'demo-old-report', note: 'Not a violation', hoursAgo: 27 },
  ];
  logs.forEach((log, i) => {
    const { hoursAgo, ...rest } = log;
    batch.set(doc(db, 'adminLogs', `demo-log-${i + 1}`), {
      adminUid: uids.admin, adminName: 'Campus Admin', ...rest, createdAt: Timestamp.fromMillis(now - hoursAgo * HOUR),
    });
  });
  await batch.commit();
  console.log(`  ${reports.length} open report(s), ${logs.length} admin log entries`);
}

/**
 * An event starting in 2 hours that Arif is registered for, so the reminder reconciler
 * schedules a reminder (in about 1 hour) right after he logs in. Moved forward on every run.
 */
async function seedReminderEvent(db, uids) {
  const ref = doc(db, 'events', 'demo-event-reminder');
  const batch = writeBatch(db);
  batch.set(ref, {
    title: 'Career fair preparation workshop', description: 'Bring your CV: mentors review it on the spot and '
      + 'share interview tips for the campus career fair.',
    venue: 'Multipurpose Hall', category: 'Career', organizer: 'Career Services Office',
    startTime: Timestamp.fromMillis(Date.now() + 2 * HOUR), capacity: 40, registeredCount: 1,
    createdAt: Timestamp.fromMillis(Date.now() - 24 * HOUR),
  });
  batch.set(doc(ref, 'registrations', uids.student2), {
    uid: uids.student2, name: 'Arif Hossain', studentId: '22021-1-60-002', registeredAt: Timestamp.now(),
  });
  await batch.commit();
  console.log('  "Career fair preparation workshop" in 2 hours (Arif Hossain registered)');
}

async function main() {
  try {
    await fetch(AUTH_URL);
  } catch {
    console.error(`Cannot reach the Auth emulator at ${AUTH_URL}. Start the emulators first (start-emulators.bat).`);
    process.exit(1);
  }

  const env = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { host: HOST, port: FIRESTORE_PORT },
  });
  try {
    await env.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore();
      console.log('Accounts (password for all: ' + DEMO_PASSWORD + ')');
      const uids = await seedAccounts(db);
      console.log('Lost & Found posts');
      await seedLostFound(db, uids);
      console.log('Marketplace listings');
      await seedListings(db, uids);
      console.log('Conversations');
      await seedChats(db, uids);
      console.log('Notifications');
      await seedNotifications(db, uids);
      console.log('Reports and admin activity');
      await seedModeration(db, uids);
      console.log('Event with a reminder');
      await seedReminderEvent(db, uids);
    });
    console.log('Done. Data is saved to emulator-data when the emulators are stopped with Ctrl+C.');
  } finally {
    await env.cleanup(); // closes the connections only; never clears data
  }
}

main().catch((error) => {
  console.error(error.message ?? error);
  process.exit(1);
});
