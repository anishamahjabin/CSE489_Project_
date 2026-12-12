// Shared setup for the Firestore rules tests. Runs against the Firestore emulator that
// `npm run test:rules` starts (firebase.rules-test.json, port 8180), never a live project.
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { doc, serverTimestamp, setDoc, setLogLevel, Timestamp } from 'firebase/firestore';

// assertFails() expects PERMISSION_DENIED; do not print the SDK's warning for each one.
setLogLevel('silent');

export const PROJECT_ID = 'demo-rules-test';

export async function createEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
}

// Test users: three active students, an admin and a suspended student.
export const ALICE = 'alice';
export const BOB = 'bob';
export const CAROL = 'carol';
export const ADMIN = 'admin';
export const SAM = 'sam'; // suspended

export function studentProfile(name, extra = {}) {
  return {
    name, studentId: `ID-${name}`, department: 'Computer Science & Engineering',
    email: `${name.toLowerCase()}@campus.edu`, role: 'student', suspended: false,
    createdAt: Timestamp.now(), ...extra,
  };
}

/** Writes the base data with rules disabled: users, public profiles, one notice and one event. */
export async function seedBase(env) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users', ALICE), studentProfile('Alice'));
    await setDoc(doc(db, 'users', BOB), studentProfile('Bob'));
    await setDoc(doc(db, 'users', CAROL), studentProfile('Carol'));
    await setDoc(doc(db, 'users', ADMIN), studentProfile('Admin', { role: 'admin' }));
    await setDoc(doc(db, 'users', SAM), studentProfile('Sam', { suspended: true }));
    for (const [uid, name] of [[ALICE, 'Alice'], [BOB, 'Bob'], [CAROL, 'Carol'], [ADMIN, 'Admin'], [SAM, 'Sam']]) {
      await setDoc(doc(db, 'publicProfiles', uid), {
        name, department: 'CSE', verified: false, ratingSum: 0, ratingCount: 0, lastRatingId: '', createdAt: Timestamp.now(),
      });
    }
    await setDoc(doc(db, 'notices', 'n1'), { title: 'Hello', body: 'World', category: 'General', pinned: false });
    await setDoc(doc(db, 'events', 'e1'), { title: 'Talk', capacity: 2, registeredCount: 0 });
  });
}

/** Firestore for a signed-in user (optionally with token claims such as email_verified). */
export function dbAs(env, uid, claims = {}) {
  return env.authenticatedContext(uid, claims).firestore();
}

export function dbAnon(env) {
  return env.unauthenticatedContext().firestore();
}

export function notification(fromUid, extra = {}) {
  return {
    type: 'message', title: 'New message', body: 'Hi there', route: 'chat', args: { id: 'c1' },
    read: false, createdAt: serverTimestamp(), fromUid, ...extra,
  };
}

export function report(reporterUid, extra = {}) {
  return {
    targetType: 'listing', targetId: 'L1', targetOwnerUid: BOB, reason: 'scam', details: '',
    reporterUid, status: 'open', createdAt: serverTimestamp(), ...extra,
  };
}

/** A valid Lost & Found post as the app writes it (server timestamps). */
export function lostFoundPost(ownerUid, ownerName, extra = {}) {
  return {
    type: 'lost', title: 'Black leather wallet', description: 'Lost near the library entrance in the afternoon.',
    category: 'Wallet', locationName: 'Library', eventDate: Timestamp.fromMillis(Date.now() - 86_400_000),
    proofQuestion: '', ownerUid, ownerName, status: 'open', thumbBase64: 'aGVsbG8=', photoCount: 0,
    createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
  };
}

/** The same post as stored data (fixed timestamps), for writing with rules disabled. */
export function storedLostFoundPost(ownerUid, ownerName, extra = {}) {
  return lostFoundPost(ownerUid, ownerName, { createdAt: Timestamp.now(), updatedAt: Timestamp.now(), ...extra });
}

export function claim(claimantUid, claimantName, extra = {}) {
  return { claimantUid, claimantName, answer: 'It has my library card inside', status: 'pending', createdAt: serverTimestamp(), ...extra };
}

/** A valid listing as the app writes it (server timestamps). */
export function listing(sellerUid, sellerName, extra = {}) {
  return {
    title: 'Calculus textbook', description: 'Eighth edition, a few pencil notes, no torn pages.',
    priceBdt: 650, negotiable: true, condition: 'good', category: 'Books', meetupSpots: ['Library', 'Cafeteria'],
    thumbBase64: 'aGVsbG8=', photoCount: 0, sellerUid, sellerName, status: 'available', soldToUid: '',
    createdAt: serverTimestamp(), updatedAt: serverTimestamp(), ...extra,
  };
}

/** The same listing as stored data (fixed timestamps), for writing with rules disabled. */
export function storedListing(sellerUid, sellerName, extra = {}) {
  return listing(sellerUid, sellerName, { createdAt: Timestamp.now(), updatedAt: Timestamp.now(), ...extra });
}
