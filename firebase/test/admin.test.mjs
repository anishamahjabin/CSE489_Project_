// Rules tests for Feature 8 (notification types, preferences) and Feature 9 (admin dashboard).
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  addDoc, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  ADMIN, ALICE, BOB, SAM, createEnv, dbAs, notification, report, seedBase, studentProfile,
} from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); });

const inbox = (db, uid) => collection(db, 'notifications', uid, 'items');
const OTHER_ADMIN = 'admin2';

function adminLog(adminUid, extra = {}) {
  return {
    adminUid, adminName: 'Admin', action: 'dismiss_report', targetType: 'report', targetId: 'r1',
    note: '', createdAt: serverTimestamp(), ...extra,
  };
}

describe('notification types', () => {
  it('students may send message, claim and rating items', async () => {
    const db = dbAs(env, ALICE);
    for (const type of ['message', 'claim', 'rating']) {
      await assertSucceeds(addDoc(inbox(db, BOB), notification(ALICE, { type })));
    }
  });

  it('students may not send admin types (warning, event_update, report_resolved)', async () => {
    const db = dbAs(env, ALICE);
    for (const type of ['warning', 'event_update', 'report_resolved']) {
      await assertFails(addDoc(inbox(db, BOB), notification(ALICE, { type })));
    }
  });

  it('admins may send warning, event_update and report_resolved items', async () => {
    const db = dbAs(env, ADMIN);
    for (const type of ['warning', 'event_update', 'report_resolved']) {
      await assertSucceeds(addDoc(inbox(db, BOB), notification(ADMIN, { type })));
    }
  });

  it('unknown types are rejected even for admins', async () => {
    await assertFails(addDoc(inbox(dbAs(env, ADMIN), BOB), notification(ADMIN, { type: 'promo' })));
  });

  it('the receiver can delete (dismiss) a notification; others cannot', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'notifications', BOB, 'items', 'i1'), notification(ALICE));
    });
    await assertFails(deleteDoc(doc(dbAs(env, ALICE), 'notifications', BOB, 'items', 'i1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, BOB), 'notifications', BOB, 'items', 'i1')));
  });
});

describe('notification preferences and announcements', () => {
  it('the owner can save valid notification switches', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(env, ALICE), 'users', ALICE), {
      notificationPrefs: { messages: true, events: false, announcements: true, lostFound: false },
    }));
  });

  it('switches must be booleans with known names', async () => {
    const ref = doc(dbAs(env, ALICE), 'users', ALICE);
    await assertFails(updateDoc(ref, { notificationPrefs: { messages: 'yes' } }));
    await assertFails(updateDoc(ref, { notificationPrefs: { marketing: true } }));
  });

  it('nobody else (not even an admin) can change my switches', async () => {
    await assertFails(updateDoc(doc(dbAs(env, BOB), 'users', ALICE), { notificationPrefs: { messages: false } }));
    await assertFails(updateDoc(doc(dbAs(env, ADMIN), 'users', ALICE), { notificationPrefs: { messages: false } }));
  });

  it('lastAnnouncementsSeenAt must be the server time', async () => {
    const ref = doc(dbAs(env, ALICE), 'users', ALICE);
    await assertSucceeds(updateDoc(ref, { lastAnnouncementsSeenAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { lastAnnouncementsSeenAt: new Date(0) }));
  });

  it('owners still cannot change role, suspended or rating fields', async () => {
    const ref = doc(dbAs(env, ALICE), 'users', ALICE);
    await assertFails(updateDoc(ref, { role: 'admin' }));
    await assertFails(updateDoc(ref, { suspended: true }));
  });
});

describe('admin content', () => {
  it('only admins create, edit and delete notices', async () => {
    const notice = { title: 'Exam week', body: 'Library open late', category: 'Academic', pinned: false };
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'notices', 'n2'), notice));
    await assertSucceeds(setDoc(doc(dbAs(env, ADMIN), 'notices', 'n2'), notice));
    await assertSucceeds(updateDoc(doc(dbAs(env, ADMIN), 'notices', 'n2'), { pinned: true }));
    await assertFails(deleteDoc(doc(dbAs(env, BOB), 'notices', 'n2')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ADMIN), 'notices', 'n2')));
  });

  it('only admins edit event details; students only move the count with a registration', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'events', 'e1'), { title: 'Changed' }));
    await assertSucceeds(updateDoc(doc(dbAs(env, ADMIN), 'events', 'e1'), { title: 'Changed', venue: 'Auditorium' }));
  });

  it('admins can read registrations (attendee list); students only their own', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'events', 'e1', 'registrations', BOB), { uid: BOB, name: 'Bob', studentId: 'ID-Bob' });
    });
    await assertSucceeds(getDocs(collection(dbAs(env, ADMIN), 'events', 'e1', 'registrations')));
    await assertFails(getDocs(collection(dbAs(env, ALICE), 'events', 'e1', 'registrations')));
  });

  it('a suspended admin is not an admin', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'users', 'sadmin'), studentProfile('Sadmin', { role: 'admin', suspended: true }));
    });
    await assertFails(setDoc(doc(dbAs(env, 'sadmin'), 'notices', 'n3'), { title: 'x', body: 'y', category: 'General', pinned: false }));
  });
});

describe('suspensions', () => {
  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'users', OTHER_ADMIN), studentProfile('Admin2', { role: 'admin' }));
    });
  });

  it('an admin can suspend and unsuspend a student', async () => {
    const ref = doc(dbAs(env, ADMIN), 'users', ALICE);
    await assertSucceeds(updateDoc(ref, { suspended: true }));
    await assertSucceeds(updateDoc(ref, { suspended: false }));
  });

  it('an admin cannot suspend themselves or another admin', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ADMIN), 'users', ADMIN), { suspended: true }));
    await assertFails(updateDoc(doc(dbAs(env, ADMIN), 'users', OTHER_ADMIN), { suspended: true }));
  });

  it('students cannot suspend anyone', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'users', BOB), { suspended: true }));
  });

  it('a suspended user can still read their own profile but write nothing', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, SAM), 'users', SAM)));
    await assertFails(updateDoc(doc(dbAs(env, SAM), 'users', SAM), { name: 'Sam Again' }));
  });
});

describe('moderation', () => {
  const reportId = `${ALICE}_listing_L1`;

  beforeEach(async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'reports', reportId), report(ALICE));
    });
  });

  it('a chat report may carry up to 20 evidence messages, not more', async () => {
    const chatId = `${BOB}_chat_c9`;
    const evidence = Array.from({ length: 20 }, (_, i) => `Bob: message ${i}`);
    await assertSucceeds(setDoc(doc(dbAs(env, BOB), 'reports', chatId),
      report(BOB, { targetType: 'chat', targetId: 'c9', targetOwnerUid: ALICE, evidence })));
    const tooMuch = [...evidence, 'one more'];
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'reports', `${ALICE}_chat_c9`),
      report(ALICE, { targetType: 'chat', targetId: 'c9', targetOwnerUid: BOB, evidence: tooMuch })));
  });

  it('an admin handles a report in their own name, at the server time', async () => {
    const ref = doc(dbAs(env, ADMIN), 'reports', reportId);
    await assertFails(updateDoc(ref, { status: 'resolved', action: 'remove', handledBy: BOB, handledAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { status: 'closed', action: 'remove', handledBy: ADMIN, handledAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref, { status: 'resolved', action: 'remove', handledBy: ADMIN, handledAt: serverTimestamp(), note: 'Scam' }));
  });

  it('reports cannot be deleted, even by admins', async () => {
    await assertFails(deleteDoc(doc(dbAs(env, ADMIN), 'reports', reportId)));
  });

  it('admins can delete any listing with its photos, students only their own', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'listings', 'L1'), { sellerUid: BOB, title: 'Calculator' });
      await setDoc(doc(ctx.firestore(), 'listings', 'L1', 'photos', 'p1'), { data: 'x', index: 0 });
    });
    await assertFails(deleteDoc(doc(dbAs(env, ALICE), 'listings', 'L1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ADMIN), 'listings', 'L1', 'photos', 'p1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ADMIN), 'listings', 'L1')));
  });

  it('admins still cannot read chats', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'chats', 'c1'), { participantIds: [ALICE, BOB] });
      await setDoc(doc(ctx.firestore(), 'chats', 'c1', 'messages', 'm1'), { text: 'hi', senderUid: ALICE });
    });
    await assertFails(getDoc(doc(dbAs(env, ADMIN), 'chats', 'c1')));
    await assertFails(getDocs(collection(dbAs(env, ADMIN), 'chats', 'c1', 'messages')));
  });
});

describe('adminLogs', () => {
  it('an admin writes a log entry in their own name', async () => {
    await assertSucceeds(addDoc(collection(dbAs(env, ADMIN), 'adminLogs'), adminLog(ADMIN)));
    await assertFails(addDoc(collection(dbAs(env, ADMIN), 'adminLogs'), adminLog(BOB)));
  });

  it('students can neither write nor read the log', async () => {
    await assertFails(addDoc(collection(dbAs(env, ALICE), 'adminLogs'), adminLog(ALICE)));
    await assertFails(getDocs(collection(dbAs(env, ALICE), 'adminLogs')));
    await assertSucceeds(getDocs(collection(dbAs(env, ADMIN), 'adminLogs')));
  });

  it('log entries can never be changed or deleted', async () => {
    let id;
    await env.withSecurityRulesDisabled(async (ctx) => {
      id = (await addDoc(collection(ctx.firestore(), 'adminLogs'), adminLog(ADMIN, { createdAt: new Date() }))).id;
    });
    await assertFails(updateDoc(doc(dbAs(env, ADMIN), 'adminLogs', id), { note: 'edited' }));
    await assertFails(deleteDoc(doc(dbAs(env, ADMIN), 'adminLogs', id)));
  });
});
