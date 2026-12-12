// Rules tests: Marketplace listings, their photos, favorites ("Saved") and seller ratings.
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, serverTimestamp, setDoc, updateDoc, writeBatch,
} from 'firebase/firestore';
import { ADMIN, ALICE, BOB, CAROL, SAM, createEnv, dbAs, listing, notification, seedBase, storedListing } from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); });

// Alice sells "book1"; "sold1" was sold by Alice to Bob.
async function seedListings() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'listings', 'book1'), storedListing(ALICE, 'Alice'));
    await setDoc(doc(db, 'listings', 'sold1'), storedListing(ALICE, 'Alice', { status: 'sold', soldToUid: BOB }));
  });
}

/** Bob rates Alice for "sold1" the way the app's transaction does: rating + totals + notification. */
function ratingBatch(db, uid, { stars = 4, sum = stars, count = 1, listingId = 'sold1', withProfile = true, withRating = true } = {}) {
  const ratingId = `${uid}_${listingId}`;
  const batch = writeBatch(db);
  if (withRating) {
    batch.set(doc(db, 'users', ALICE, 'ratings', ratingId), {
      stars, comment: 'Friendly and on time', listingId, raterUid: uid, createdAt: serverTimestamp(),
    });
  }
  if (withProfile) {
    batch.update(doc(db, 'publicProfiles', ALICE), { ratingSum: sum, ratingCount: count, lastRatingId: ratingId });
  }
  batch.set(doc(collection(db, 'notifications', ALICE, 'items')), notification(uid, { type: 'rating_received', route: 'profile' }));
  return batch.commit();
}

describe('listings', () => {
  it('an active student can list an item with photos in the same batch', async () => {
    const db = dbAs(env, ALICE);
    const batch = writeBatch(db);
    const ref = doc(collection(db, 'listings'));
    batch.set(ref, listing(ALICE, 'Alice', { photoCount: 2 }));
    batch.set(doc(ref, 'photos', '0'), { data: 'AAAA', index: 0 });
    batch.set(doc(ref, 'photos', '1'), { data: 'BBBB', index: 1 });
    await assertSucceeds(batch.commit());
  });

  it("a listing in someone else's name, not available, or already sold is rejected", async () => {
    const db = dbAs(env, ALICE);
    await assertFails(setDoc(doc(db, 'listings', 'x'), listing(BOB, 'Bob')));
    await assertFails(setDoc(doc(db, 'listings', 'x'), listing(ALICE, 'Bob')));
    await assertFails(setDoc(doc(db, 'listings', 'x'), listing(ALICE, 'Alice', { status: 'sold' })));
    await assertFails(setDoc(doc(db, 'listings', 'x'), listing(ALICE, 'Alice', { soldToUid: BOB })));
  });

  it('price, condition, category and meetup spots are checked', async () => {
    const db = dbAs(env, ALICE);
    const bad = [
      { priceBdt: -1 }, { priceBdt: 1_000_001 }, { priceBdt: '650' }, { priceBdt: 10.5 },
      { condition: 'broken' }, { category: 'Cars' }, { meetupSpots: [] }, { meetupSpots: ['My dorm room'] },
      { title: 'ab' }, { negotiable: 'yes' },
    ];
    for (const extra of bad) await assertFails(setDoc(doc(db, 'listings', 'x'), listing(ALICE, 'Alice', extra)));
    await assertSucceeds(setDoc(doc(db, 'listings', 'free'), listing(ALICE, 'Alice', { priceBdt: 0 })));
  });

  it('a suspended student cannot list items', async () => {
    await assertFails(setDoc(doc(dbAs(env, SAM), 'listings', 'x'), listing(SAM, 'Sam')));
  });

  it('only the seller edits; nobody changes the seller', async () => {
    await seedListings();
    const changes = { priceBdt: 500, updatedAt: serverTimestamp() };
    await assertSucceeds(updateDoc(doc(dbAs(env, ALICE), 'listings', 'book1'), changes));
    await assertFails(updateDoc(doc(dbAs(env, BOB), 'listings', 'book1'), changes));
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'listings', 'book1'), { sellerUid: BOB, updatedAt: serverTimestamp() }));
  });

  it('the seller reserves it, then marks it sold to a buyer (never to themself)', async () => {
    await seedListings();
    const ref = doc(dbAs(env, ALICE), 'listings', 'book1');
    await assertSucceeds(updateDoc(ref, { status: 'reserved', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { status: 'available', soldToUid: BOB, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { status: 'sold', soldToUid: ALICE, updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref, { status: 'sold', soldToUid: BOB, updatedAt: serverTimestamp() }));
  });

  it('a sold listing is final: it cannot be edited or reopened', async () => {
    await seedListings();
    const ref = doc(dbAs(env, ALICE), 'listings', 'sold1');
    await assertFails(updateDoc(ref, { status: 'available', soldToUid: '', updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref, { priceBdt: 1, updatedAt: serverTimestamp() }));
  });

  it('the seller or an admin can delete; other students cannot', async () => {
    await seedListings();
    await assertFails(deleteDoc(doc(dbAs(env, BOB), 'listings', 'book1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ALICE), 'listings', 'book1')));
    await assertSucceeds(deleteDoc(doc(dbAs(env, ADMIN), 'listings', 'sold1')));
  });

  it('only the seller adds photos, within photoCount and the size limit', async () => {
    await seedListings();
    await env.withSecurityRulesDisabled(async (ctx) => {
      await updateDoc(doc(ctx.firestore(), 'listings', 'book1'), { photoCount: 1 });
    });
    await assertSucceeds(setDoc(doc(dbAs(env, ALICE), 'listings', 'book1', 'photos', '0'), { data: 'AAAA', index: 0 }));
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'listings', 'book1', 'photos', '1'), { data: 'AAAA', index: 1 }));
    await assertFails(setDoc(doc(dbAs(env, BOB), 'listings', 'book1', 'photos', '0'), { data: 'AAAA', index: 0 }));
    await assertFails(setDoc(doc(dbAs(env, ALICE), 'listings', 'book1', 'photos', '0'), { data: 'A'.repeat(300_001), index: 0 }));
  });
});

describe('favorites', () => {
  it('a student saves, reads and removes their own favorites', async () => {
    const db = dbAs(env, BOB);
    const ref = doc(db, 'users', BOB, 'favorites', 'book1');
    await assertSucceeds(setDoc(ref, { listingId: 'book1', createdAt: serverTimestamp() }));
    await assertSucceeds(getDoc(ref));
    await assertSucceeds(deleteDoc(ref));
  });

  it("nobody reads or writes someone else's favorites, and the shape is fixed", async () => {
    await assertFails(setDoc(doc(dbAs(env, CAROL), 'users', BOB, 'favorites', 'book1'), { listingId: 'book1', createdAt: serverTimestamp() }));
    await assertFails(getDoc(doc(dbAs(env, CAROL), 'users', BOB, 'favorites', 'book1')));
    await assertFails(setDoc(doc(dbAs(env, BOB), 'users', BOB, 'favorites', 'book1'), { listingId: 'other', createdAt: serverTimestamp() }));
  });
});

describe('ratings', () => {
  it('the buyer rates the seller once, with the totals in the same transaction', async () => {
    await seedListings();
    await assertSucceeds(ratingBatch(dbAs(env, BOB), BOB, { stars: 4 }));
    // Second time: the rating document already exists.
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { stars: 5, sum: 9, count: 2 }));
  });

  it('someone who did not buy it cannot rate', async () => {
    await seedListings();
    await assertFails(ratingBatch(dbAs(env, CAROL), CAROL));
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { listingId: 'book1' })); // not sold
  });

  it('the totals must match the stars, and neither write works alone', async () => {
    await seedListings();
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { stars: 1, sum: 5 }));
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { stars: 6, sum: 6 }));
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { withProfile: false }));
    await assertFails(ratingBatch(dbAs(env, BOB), BOB, { withRating: false }));
  });

  it('nobody can change their own rating totals', async () => {
    await assertFails(updateDoc(doc(dbAs(env, ALICE), 'publicProfiles', ALICE), { ratingSum: 50, ratingCount: 10 }));
  });
});
