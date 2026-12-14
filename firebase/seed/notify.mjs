// Demo helper: drops ONE new notification into a demo account's inbox on the LOCAL emulators,
// as if another student had just messaged them. Use it to show the in-app banner (app open)
// and the system notification (app in the background) without a second phone.
//
//   npm run notify                 -> a message notification for student1 (Nadia)
//   npm run notify -- student2     -> for student2 (Arif)
//
// Only works against a "demo-" emulator project, like the seed.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, doc, serverTimestamp, setDoc, setLogLevel } from 'firebase/firestore';
import { ACCOUNTS } from './data.mjs';

const PROJECT_ID = process.env.SEED_PROJECT_ID ?? 'demo-campusconnect';
const HOST = process.env.SEED_EMULATOR_HOST ?? '127.0.0.1';
if (!PROJECT_ID.startsWith('demo-')) {
  console.error(`Refusing to write to "${PROJECT_ID}": only demo- emulator projects.`);
  process.exit(1);
}
setLogLevel('error');

const key = process.argv[2] ?? 'student1';
const account = ACCOUNTS.find((a) => a.key === key);
if (!account) {
  console.error(`Unknown account "${key}". Use one of: ${ACCOUNTS.map((a) => a.key).join(', ')}`);
  process.exit(1);
}

async function uidOf(email) {
  const response = await fetch(`http://${HOST}:9099/identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/accounts:lookup`, {
    method: 'POST',
    headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: [email] }),
  });
  const user = (await response.json()).users?.[0];
  if (!user) throw new Error(`${email} not found: run "npm run seed" first.`);
  return user.localId;
}

const to = await uidOf(account.email);
const senderKey = key === 'student1' ? 'student2' : 'student1';
const sender = ACCOUNTS.find((a) => a.key === senderKey);
const from = await uidOf(sender.email);
const chatId = key === 'student1' ? `listing_demo-listing-lamp_${to}` : `listing_demo-listing-lamp_${from}`;

const env = await initializeTestEnvironment({ projectId: PROJECT_ID, firestore: { host: HOST, port: 8080 } });
try {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(collection(db, 'notifications', to, 'items')), {
      type: 'message', title: sender.name, body: `Test message sent at ${new Date().toLocaleTimeString()}`,
      route: 'chat', args: { id: chatId }, read: false, createdAt: serverTimestamp(), fromUid: from,
    });
  });
  console.log(`Sent a test notification to ${account.name}.`);
} finally {
  await env.cleanup();
}
