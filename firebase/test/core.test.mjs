// Rules tests: private users, public profiles, notices and events.
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, getDoc, increment, runTransaction, serverTimestamp, setDoc, updateDoc, Timestamp } from 'firebase/firestore';
import { ADMIN, ALICE, BOB, SAM, createEnv, dbAnon, dbAs, seedBase, studentProfile } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); });

describe('users (private profile)', () => {
  it('a new user can create their own profile as a student', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, 'carol'), 'users', 'carol'), studentProfile('Carol')));
  });

  it('a new user cannot make themselves an admin', async () => {
    await assertFails(setDoc(doc(dbAs(env, 'carol'), 'users', 'carol'), studentProfile('Carol', { role: 'admin' })));
  });

  it('a new user cannot create a profile that is already suspended or has extra fields', async () => {
    const db = dbAs(env, 'carol');
    await assertFails(setDoc(doc(db, 'users', 'carol'), studentProfile('Carol', { suspended: true })));
    await assertFails(setDoc(doc(db, 'users', 'carol'), studentProfile('Carol', { verified: true })));
  });

  it("nobody can create someone else's profile", async () => {
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'users', 'carol'), studentProfile('Carol')));
  });

  it('the owner can change name and department only', async () => {
    const ref = doc(dbAs(env, ALICE), 'users', ALICE);
    await assertSucceeds(updateDoc(ref, { name: 'Alice R', department: 'Law' }));
    await assertFails(updateDoc(ref, { role: 'admin' }));
    await assertFails(updateDoc(ref, { email: 'new@campus.edu' }));
  });

  it('a suspended user cannot unsuspend themselves or edit their profile', async () => {
    const ref = doc(dbAs(env, SAM), 'users', SAM);
    await assertFails(updateDoc(ref, { suspended: false }));
    await assertFails(updateDoc(ref, { name: 'Sammy' }));
  });

  it("students cannot read another student's private profile; admins can", async () => {
    await assertFails(getDoc(doc(dbAs(env, BOB), 'users', ALICE)));
    await assertSucceeds(getDoc(doc(dbAs(env, ALICE), 'users', ALICE)));
    await assertSucceeds(getDoc(doc(dbAs(env, ADMIN), 'users', ALICE)));
  });

  it('an admin can suspend a student but not change their role, and not suspend themselves', async () => {
    const db = dbAs(env, ADMIN);
    await assertSucceeds(updateDoc(doc(db, 'users', ALICE), { suspended: true }));
    await assertFails(updateDoc(doc(db, 'users', BOB), { role: 'admin' }));
    await assertFails(updateDoc(doc(db, 'users', ADMIN), { suspended: true }));
  });
});

describe('publicProfiles', () => {
  const fresh = (extra = {}) => ({
    name: 'Carol', department: 'Law', verified: false, ratingSum: 0, ratingCount: 0, lastRatingId: '', createdAt: serverTimestamp(), ...extra,
  });

  it('any signed-in user can read a public profile; signed-out users cannot', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, BOB), 'publicProfiles', ALICE)));
    await assertFails(getDoc(doc(dbAnon(env), 'publicProfiles', ALICE)));
  });

  it('verified = true needs a verified email in the sign-in token', async () => {
    await assertFails(setDoc(doc(dbAs(env, 'carol'), 'publicProfiles', 'carol'), fresh({ verified: true })));
    await assertSucceeds(setDoc(doc(dbAs(env, 'carol', { email_verified: true }), 'publicProfiles', 'carol'), fresh({ verified: true })));
  });

  it('a public profile cannot start with ratings or contact details', async () => {
    const db = dbAs(env, 'carol');
    await assertFails(setDoc(doc(db, 'publicProfiles', 'carol'), fresh({ ratingSum: 5, ratingCount: 1 })));
    await assertFails(setDoc(doc(db, 'publicProfiles', 'carol'), fresh({ email: 'carol@campus.edu' })));
  });

  it('the owner cannot change their own rating', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'publicProfiles', ALICE), { ratingSum: 50, ratingCount: 10 }));
  });

  it("nobody else can edit a user's public profile", async () => {
    await assertFails(updateDoc(doc(dbAs(env, BOB), 'publicProfiles', ALICE), { name: 'Hacked' }));
  });

  it('the owner can keep name and department in step', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, ALICE), 'publicProfiles', ALICE), { name: 'Alice R', department: 'Law' }));
  });
});

describe('notices', () => {
  it('students can read but not write notices; admins can write', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, ALICE), 'notices', 'n1')));
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'notices', 'n2'), { title: 'Fake' }));
    await assertSucceeds(setDoc(doc(dbAs(env, ADMIN), 'notices', 'n2'), { title: 'Real' }));
  });
});

describe('events and registrations', () => {
  const register = (db, uid) => runTransaction(db, async (tx) => {
    const eventRef = doc(db, 'events', 'e1');
    await tx.get(eventRef);
    tx.update(eventRef, { registeredCount: increment(1) });
    tx.set(doc(db, 'events', 'e1', 'registrations', uid), { uid, name: uid, studentId: 'x', registeredAt: serverTimestamp() });
  });

  it('a student can register: +1 seat and their own registration together', async () => {
    await assertSucceeds(register(dbAs(env, ALICE), ALICE));
  });

  it('a student cannot take a seat without a registration document', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'events', 'e1'), { registeredCount: 1 }));
  });

  it('a suspended student cannot register', async () => {
    await assertFails(register(dbAs(env, SAM), SAM));
  });
});
