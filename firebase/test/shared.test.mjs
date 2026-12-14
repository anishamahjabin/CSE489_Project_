// Rules tests: notifications and reports (shared by Lost & Found, Marketplace and Messaging).
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { addDoc, collection, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { ADMIN, ALICE, BOB, SAM, createEnv, dbAs, notification, report, seedBase } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); });

const inbox = (db, uid) => collection(db, 'notifications', uid, 'items');

describe('notifications', () => {
  it('an active user can notify another user in their own name', async () => {
    await assertSucceeds(addDoc(inbox(dbAs(env, ALICE), BOB), notification(ALICE)));
  });

  it('nobody can send a notification pretending to be someone else', async () => {
    await assertFails(addDoc(inbox(dbAs(env, ALICE), BOB), notification(ADMIN)));
  });

  it('a notification must start unread and stay within the size limits', async () => {
    const db = dbAs(env, ALICE);
    await assertFails(addDoc(inbox(db, BOB), notification(ALICE, { read: true })));
    await assertFails(addDoc(inbox(db, BOB), notification(ALICE, { body: 'x'.repeat(501) })));
  });

  it('a suspended user cannot send notifications', async () => {
    await assertFails(addDoc(inbox(dbAs(env, SAM), BOB), notification(SAM)));
  });

  it('only the receiver can read their notifications', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'notifications', BOB, 'items', 'i1'), notification(ALICE));
    });
    await assertSucceeds(getDocs(inbox(dbAs(env, BOB), BOB)));
    await assertFails(getDocs(inbox(dbAs(env, ALICE), BOB)));
  });

  it('the receiver can mark a notification read but not change its text', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'notifications', BOB, 'items', 'i1'), notification(ALICE));
    });
    const ref = doc(dbAs(env, BOB), 'notifications', BOB, 'items', 'i1');
    await assertSucceeds(updateDoc(ref, { read: true }));
    await assertFails(updateDoc(ref, { title: 'Changed' }));
  });
});

describe('reports', () => {
  const idFor = (uid, type = 'listing', target = 'L1') => `${uid}_${type}_${target}`;

  it('a student can report with the deterministic id', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, ALICE), 'reports', idFor(ALICE)), report(ALICE)));
  });

  it('a report with any other id, reporter, status or reason is rejected', async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'reports', 'random-id'), report(ALICE)));
    await assertFails(setDoc(doc(db, 'reports', idFor(BOB)), report(BOB)));
    await assertFails(setDoc(doc(db, 'reports', idFor(ALICE)), report(ALICE, { status: 'resolved' })));
    await assertFails(setDoc(doc(db, 'reports', idFor(ALICE)), report(ALICE, { reason: 'boring' })));
  });

  it('the same student cannot report the same target twice', async () => {
    const ref = doc(dbAs(env, ALICE), 'reports', idFor(ALICE));
    await assertSucceeds(setDoc(ref, report(ALICE)));
    await assertFails(setDoc(ref, report(ALICE, { details: 'again' })));
  });

  it("a reporter can read their own report but not someone else's", async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, ALICE), 'reports', idFor(ALICE)), report(ALICE)));
    await assertSucceeds(getDoc(doc(dbAs(env, ALICE), 'reports', idFor(ALICE))));
    await assertFails(getDoc(doc(dbAs(env, BOB), 'reports', idFor(ALICE))));
  });

  it('only admins can list and resolve reports', async () => {
    await assertSucceeds(setDoc(doc(dbAs(env, ALICE), 'reports', idFor(ALICE)), report(ALICE)));
    await assertFails(getDocs(collection(dbAs(env, BOB), 'reports')));
    await assertSucceeds(getDocs(collection(dbAs(env, ADMIN), 'reports')));
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'reports', idFor(ALICE)), { status: 'resolved' }));
    await assertSucceeds(updateDoc(doc(dbAs(env, ADMIN), 'reports', idFor(ALICE)), {
      status: 'resolved', action: 'dismiss', handledBy: ADMIN, handledAt: serverTimestamp(), note: '',
    }));
  });

  it('a suspended user cannot report', async () => {
    await assertFails(setDoc(doc(dbAs(env, SAM), 'reports', idFor(SAM)), report(SAM)));
  });
});
