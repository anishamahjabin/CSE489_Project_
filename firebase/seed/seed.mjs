// Seeds the LOCAL Firebase emulators with demo data for CampusConnect.
//
//   1. Start the emulators (start-emulators.bat in the project folder).
//   2. In this folder: npm install (once), then: npm run seed
//
// Safe to run again: accounts are reused, existing documents are updated in place, and
// nothing the app created is deleted. Refuses to run against anything but a "demo-"
// emulator project, so it can never touch a live Firebase project.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  collection, doc, getDoc, getDocs, serverTimestamp, setDoc, setLogLevel, Timestamp, writeBatch,
} from 'firebase/firestore';
import { ACCOUNTS, DEMO_PASSWORD, LOST_FOUND_POSTS } from './data.mjs';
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
