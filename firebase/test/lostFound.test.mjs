// Rules tests: Lost & Found posts, their photos and claims.
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp, updateDoc, writeBatch,
} from 'firebase/firestore';
import {
  ADMIN, ALICE, BOB, CAROL, SAM, claim, createEnv, dbAs, lostFoundPost, notification, seedBase, storedLostFoundPost,
} from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); });

// Alice found a phone (post "found1"); Bob lost a wallet (post "lost1").
async function seedPosts(foundExtra = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'lostFound', 'found1'), storedLostFoundPost(ALICE, 'Alice', {
      type: 'found', title: 'Phone in a blue case', category: 'Phone',
      proofQuestion: 'What is the lock screen picture?', ...foundExtra,
    }));
    await setDoc(doc(db, 'lostFound', 'lost1'), storedLostFoundPost(BOB, 'Bob'));
  });
}

/** Claims found1 the way the app does: claim + post status + notification in one batch. */
function claimBatch(db, uid, name, { withClaim = true, withStatus = true } = {}) {
  const batch = writeBatch(db);
  if (withClaim) batch.set(doc(db, 'lostFound', 'found1', 'claims', uid), claim(uid, name));
  if (withStatus) batch.update(doc(db, 'lostFound', 'found1'), { status: 'claim_pending', updatedAt: serverTimestamp() });
  batch.set(doc(collection(db, 'notifications', ALICE, 'items')), notification(uid, { type: 'claim_received', route: 'lostFound' }));
  return batch.commit();
}

describe('lost & found posts', () => {
  it('an active student can post with photos in the same batch', async () => {
    const db = dbAs(env, ALICE);
    const batch = writeBatch(db);
    const ref = doc(collection(db, 'lostFound'));
    batch.set(ref, lostFoundPost(ALICE, 'Alice', { photoCount: 2 }));
    batch.set(doc(ref, 'photos', '0'), { data: 'AAAA', index: 0 });
    batch.set(doc(ref, 'photos', '1'), { data: 'BBBB', index: 1 });
    await assertSucceeds(batch.commit());
  });

  it("a post in someone else's name, or not open, is rejected", async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(BOB, 'Bob')));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Bob')));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { status: 'returned' })));
  });

  it('category, location and text lengths are checked', async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { category: 'Car' })));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { locationName: 'Moon' })));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { title: 'ab' })));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { description: 'short' })));
  });

  it('the item date cannot be in the future', async () => {
    const nextWeek = Timestamp.fromMillis(Date.now() + 7 * 86_400_000);
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { eventDate: nextWeek })));
  });

  it('found posts need a proof question and lost posts have none', async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { type: 'found', proofQuestion: '' })));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { proofQuestion: 'What colour?' })));
    await assertSucceeds(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { type: 'found', proofQuestion: 'What colour is it?' })));
  });

  it('the thumbnail and photo count are size-limited', async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { thumbBase64: 'x'.repeat(60_001) })));
    await assertFails(setDoc(doc(db, 'lostFound', 'p1'), lostFoundPost(ALICE, 'Alice', { photoCount: 4 })));
  });

  it('a suspended student cannot post', async () => {
    await assertFails(setDoc(doc(dbAs(env, SAM), 'lostFound', 'p1'), lostFoundPost(SAM, 'Sam')));
  });

  it('the owner can edit details and mark returned, but not change the type or owner', async () => {
    await seedPosts();
    const ref = doc(dbAs(env, BOB), 'lostFound', 'lost1');
    await assertSucceeds(updateDoc(ref, { title: 'Brown leather wallet', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { type: 'found', proofQuestion: 'Which bank card?', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { ownerUid: ALICE, updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref, { status: 'returned', updatedAt: serverTimestamp() }));
  });

  it('other students cannot edit or close a post', async () => {
    await seedPosts();
    const ref = doc(dbAs(env, ALICE), 'lostFound', 'lost1');
    await assertFails(updateDoc(ref, { title: 'Hacked title', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { status: 'returned', updatedAt: serverTimestamp() }));
  });

  it('the owner or an admin can delete a post, other students cannot', async () => {
    await seedPosts();
    await assertFails(deleteDoc(doc(dbAs(env, ALICE), 'lostFound', 'lost1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, BOB), 'lostFound', 'lost1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ADMIN), 'lostFound', 'found1')));
  });
});

describe('lost & found photos', () => {
  it('only the owner adds photos, within the slot, count and size limits', async () => {
    await seedPosts({ photoCount: 2 });
    const owner = dbAs(env, ALICE);
    await assertSucceeds(setDoc(doc(owner, 'lostFound', 'found1', 'photos', '1'), { data: 'AAAA', index: 1 }));
    await assertFails(setDoc(doc(owner, 'lostFound', 'found1', 'photos', '2'), { data: 'AAAA', index: 2 }));
    await assertFails(setDoc(doc(owner, 'lostFound', 'found1', 'photos', '0'), { data: 'x'.repeat(300_001), index: 0 }));
    await assertFails(setDoc(doc(dbAs(env, BOB), 'lostFound', 'found1', 'photos', '0'), { data: 'AAAA', index: 0 }));
  });
});

describe('lost & found claims', () => {
  it('a student can claim a found item: claim, status and notification in one batch', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
  });

  it('a claim and the status change must happen together', async () => {
    await seedPosts();
    await assertFails(claimBatch(dbAs(env, BOB), BOB, 'Bob', { withStatus: false }));
    await assertFails(claimBatch(dbAs(env, BOB), BOB, 'Bob', { withClaim: false }));
  });

  it('a claim cannot use someone else\'s uid or name', async () => {
    await seedPosts();
    const db = dbAs(env, BOB);
    const batch = writeBatch(db);
    batch.set(doc(db, 'lostFound', 'found1', 'claims', BOB), claim(BOB, 'Carol'));
    batch.update(doc(db, 'lostFound', 'found1'), { status: 'claim_pending', updatedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });

  it('nobody claims their own post, a lost post or a returned post', async () => {
    await seedPosts();
    await assertFails(claimBatch(dbAs(env, ALICE), ALICE, 'Alice'));

    const db = dbAs(env, CAROL);
    const batch = writeBatch(db);
    batch.set(doc(db, 'lostFound', 'lost1', 'claims', CAROL), claim(CAROL, 'Carol'));
    batch.update(doc(db, 'lostFound', 'lost1'), { status: 'claim_pending', updatedAt: serverTimestamp() });
    await assertFails(batch.commit());

    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'lostFound', 'found1'), { status: 'returned' });
    });
    await assertFails(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
  });

  it('a second student can also claim while a claim is pending, but nobody claims twice', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    await assertSucceeds(claimBatch(dbAs(env, CAROL), CAROL, 'Carol'));
    await assertFails(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
  });

  it('claims are visible to the claimant and the owner only', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    await assertSucceeds(getDoc(doc(dbAs(env, BOB), 'lostFound', 'found1', 'claims', BOB)));
    await assertSucceeds(getDocs(collection(dbAs(env, ALICE), 'lostFound', 'found1', 'claims')));
    await assertFails(getDoc(doc(dbAs(env, CAROL), 'lostFound', 'found1', 'claims', BOB)));
    await assertFails(getDocs(collection(dbAs(env, CAROL), 'lostFound', 'found1', 'claims')));
  });

  it('only the owner approves; approving closes the post', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    await assertFails(updateDoc(doc(dbAs(env, BOB), 'lostFound', 'found1', 'claims', BOB),
      { status: 'approved', decidedAt: serverTimestamp() }));

    const owner = dbAs(env, ALICE);
    const batch = writeBatch(owner);
    batch.update(doc(owner, 'lostFound', 'found1', 'claims', BOB), { status: 'approved', decidedAt: serverTimestamp() });
    batch.update(doc(owner, 'lostFound', 'found1'), { status: 'returned', updatedAt: serverTimestamp() });
    batch.set(doc(collection(owner, 'notifications', BOB, 'items')), notification(ALICE, { type: 'claim_approved', route: 'lostFound' }));
    await assertSucceeds(batch.commit());
  });

  it('rejecting the last claim reopens the post, and a decision is final', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    const owner = dbAs(env, ALICE);
    const claimRef = doc(owner, 'lostFound', 'found1', 'claims', BOB);
    const batch = writeBatch(owner);
    batch.update(claimRef, { status: 'rejected', decidedAt: serverTimestamp() });
    batch.update(doc(owner, 'lostFound', 'found1'), { status: 'open', updatedAt: serverTimestamp() });
    await assertSucceeds(batch.commit());
    await assertFails(updateDoc(claimRef, { status: 'approved', decidedAt: serverTimestamp() }));
  });

  it('marking returned turns pending claims down in the same batch', async () => {
    await seedPosts();
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    const owner = dbAs(env, ALICE);
    const batch = writeBatch(owner);
    batch.update(doc(owner, 'lostFound', 'found1', 'claims', BOB), { status: 'rejected', decidedAt: serverTimestamp() });
    batch.set(doc(collection(owner, 'notifications', BOB, 'items')), notification(ALICE, { type: 'claim_rejected', route: 'lostFound' }));
    batch.update(doc(owner, 'lostFound', 'found1'), { status: 'returned', updatedAt: serverTimestamp() });
    await assertSucceeds(batch.commit());
  });

  it('the owner cannot reopen a returned post', async () => {
    await seedPosts({ status: 'returned' });
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'lostFound', 'found1'), { status: 'open', updatedAt: serverTimestamp() }));
  });

  it('deleting a post removes its photos and claims in one batch', async () => {
    await seedPosts({ photoCount: 1 });
    await assertSucceeds(claimBatch(dbAs(env, BOB), BOB, 'Bob'));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'lostFound', 'found1', 'photos', '0'), { data: 'AAAA', index: 0 });
    });
    const owner = dbAs(env, ALICE);
    const batch = writeBatch(owner);
    batch.delete(doc(owner, 'lostFound', 'found1', 'photos', '0'));
    batch.delete(doc(owner, 'lostFound', 'found1', 'claims', BOB));
    batch.delete(doc(owner, 'lostFound', 'found1'));
    await assertSucceeds(batch.commit());
  });
});
