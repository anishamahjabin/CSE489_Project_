// Seeds the LOCAL Firebase emulators with demo data for CampusConnect.
//
//   1. Start the emulators (start-emulators.bat in the project folder).
//   2. In this folder: npm install (once), then: npm run seed
//
// Safe to run again: accounts are reused, existing documents are updated in place, and
// nothing the app created is deleted. Refuses to run against anything but a "demo-"
// emulator project, so it can never touch a live Firebase project.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, getDoc, serverTimestamp, setDoc, setLogLevel } from 'firebase/firestore';
import { ACCOUNTS, DEMO_PASSWORD } from './data.mjs';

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
      await seedAccounts(db);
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
