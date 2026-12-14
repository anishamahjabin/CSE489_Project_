// Rules tests: conversations (chats/{chatId}) and their messages.
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, deleteField, doc, getDoc, getDocs, increment, orderBy, query, serverTimestamp,
  setDoc, Timestamp, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import {
  ALICE, BOB, CAROL, SAM, createEnv, dbAs, notification, seedBase, storedListing, storedLostFoundPost,
} from './helpers.mjs';

let env;
before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); await seedBase(env); await seedItems(); });

const CHAT = `listing_book1_${BOB}`; // Bob asks Alice about her listing "book1"

// Alice sells "book1" and found "found1"; Bob's claim on it is approved, Carol's is pending.
async function seedItems() {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'listings', 'book1'), storedListing(ALICE, 'Alice'));
    await setDoc(doc(db, 'lostFound', 'found1'), storedLostFoundPost(ALICE, 'Alice', {
      type: 'found', proofQuestion: 'What is inside the wallet?', status: 'claim_pending',
    }));
    await setDoc(doc(db, 'lostFound', 'found1', 'claims', BOB), {
      claimantUid: BOB, claimantName: 'Bob', answer: 'My library card', status: 'approved',
      createdAt: Timestamp.now(), decidedAt: Timestamp.now(),
    });
    await setDoc(doc(db, 'lostFound', 'found1', 'claims', CAROL), {
      claimantUid: CAROL, claimantName: 'Carol', answer: 'Some money', status: 'pending', createdAt: Timestamp.now(),
    });
  });
}

/** The conversation document as the app creates it with its first message. */
function newChat({
  type = 'listing', id = 'book1', requester = BOB, owner = ALICE, requesterName = 'Bob', ownerName = 'Alice',
  sender = requester, messageId, extra = {},
} = {}) {
  const receiver = sender === requester ? owner : requester;
  return {
    contextType: type, contextId: id, contextTitle: 'Calculus textbook', contextThumb: 'aGVsbG8=',
    participantIds: [requester, owner], participantNames: { [requester]: requesterName, [owner]: ownerName },
    lastMessage: 'Hi! Is it still available?', lastMessageAt: serverTimestamp(), lastSenderUid: sender,
    lastMessageId: messageId, unread: { [sender]: 0, [receiver]: 1 }, viewing: {}, createdAt: serverTimestamp(),
    ...extra,
  };
}

function textMessage(senderUid, text = 'Hi! Is it still available?') {
  return { senderUid, type: 'text', text, createdAt: serverTimestamp() };
}

function meetupMessage(senderUid, extra = {}) {
  return {
    senderUid, type: 'meetup', text: '',
    meetup: { location: 'Library', startTime: Timestamp.fromMillis(Date.now() + 86_400_000), status: 'pending', ...extra },
    createdAt: serverTimestamp(),
  };
}

/** Starts a conversation the way the app does: message + conversation + notification, one batch. */
function startChat(db, chatId, { chat = {}, message, withMessage = true, notifyUid = ALICE, senderUid = BOB } = {}) {
  const batch = writeBatch(db);
  const msgRef = doc(collection(db, 'chats', chatId, 'messages'));
  if (withMessage) batch.set(msgRef, message ?? textMessage(senderUid));
  batch.set(doc(db, 'chats', chatId), newChat({ messageId: msgRef.id, ...chat }));
  batch.set(doc(collection(db, 'notifications', notifyUid, 'items')), notification(senderUid, { args: { id: chatId } }));
  return batch.commit();
}

/** A later message: message + summary (receiver +1 unread, mine 0), one batch. */
function sendMessage(db, uid, other, { message, unreadOther = increment(1), withSummary = true, withMessage = true, messageId } = {}) {
  const batch = writeBatch(db);
  const msgRef = messageId ? doc(db, 'chats', CHAT, 'messages', messageId) : doc(collection(db, 'chats', CHAT, 'messages'));
  if (withMessage) batch.set(msgRef, message ?? textMessage(uid, 'Yes, still available.'));
  if (withSummary) {
    batch.update(doc(db, 'chats', CHAT), {
      lastMessage: 'Yes, still available.', lastMessageAt: serverTimestamp(), lastSenderUid: uid,
      lastMessageId: msgRef.id, [`unread.${other}`]: unreadOther, [`unread.${uid}`]: 0,
    });
  }
  return batch.commit();
}

/** Bob and Alice already talk about "book1": one message from Bob, unread by Alice. */
async function seedChat(requester = BOB, requesterName = 'Bob') {
  const chatId = `listing_book1_${requester}`;
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'chats', chatId), {
      ...newChat({ requester, requesterName, messageId: 'm1' }), lastMessageAt: Timestamp.now(), createdAt: Timestamp.now(),
    });
    await setDoc(doc(db, 'chats', chatId, 'messages', 'm1'), { ...textMessage(requester), createdAt: Timestamp.now() });
  });
  return chatId;
}

describe('chats: starting a conversation', () => {
  it('a student starts a conversation about an item together with the first message', async () => {
    await assertSucceeds(startChat(dbAs(env, BOB), CHAT));
  });

  it('a conversation without its first message is rejected', async () => {
    await assertFails(startChat(dbAs(env, BOB), CHAT, { withMessage: false }));
  });

  it("the id, members, names and unread counts must match the item and the sender", async () => {
    const db = dbAs(env, BOB);
    await assertFails(startChat(db, `listing_book1_${CAROL}`)); // someone else's conversation id
    await assertFails(startChat(db, CHAT, { chat: { owner: CAROL, ownerName: 'Carol' } })); // not the seller
    await assertFails(startChat(db, CHAT, { chat: { ownerName: 'The Boss' } })); // not the seller's name
    await assertFails(startChat(db, CHAT, { chat: { requesterName: 'Alice' } })); // not my name
    await assertFails(startChat(db, CHAT, { chat: { extra: { unread: { [BOB]: 0, [ALICE]: 5 } } } }));
    await assertFails(startChat(db, CHAT, { chat: { extra: { contextId: 'other' } } }));
  });

  it('nobody starts a conversation with themself, and a suspended student cannot start one', async () => {
    await assertFails(startChat(dbAs(env, ALICE), `listing_book1_${ALICE}`, {
      chat: { requester: ALICE, requesterName: 'Alice' }, senderUid: ALICE,
    }));
    await assertFails(startChat(dbAs(env, SAM), `listing_book1_${SAM}`, {
      chat: { requester: SAM, requesterName: 'Sam' }, senderUid: SAM,
    }));
  });
});

describe('chats: reading', () => {
  it('only the two participants read a conversation and its messages', async () => {
    await seedChat();
    await assertSucceeds(getDoc(doc(dbAs(env, BOB), 'chats', CHAT)));
    await assertSucceeds(getDoc(doc(dbAs(env, ALICE), 'chats', CHAT)));
    await assertSucceeds(getDocs(collection(dbAs(env, ALICE), 'chats', CHAT, 'messages')));
    await assertFails(getDoc(doc(dbAs(env, CAROL), 'chats', CHAT)));
    await assertFails(getDocs(collection(dbAs(env, CAROL), 'chats', CHAT, 'messages')));
  });

  it('before it exists, only the student named in the id can look a conversation up', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, BOB), 'chats', CHAT)));
    await assertFails(getDoc(doc(dbAs(env, CAROL), 'chats', CHAT)));
  });

  it('the Inbox query returns only my conversations', async () => {
    await seedChat();
    const mine = (uid) => query(collection(dbAs(env, uid), 'chats'),
      where('participantIds', 'array-contains', uid), orderBy('lastMessageAt', 'desc'));
    await assertSucceeds(getDocs(mine(BOB)));
    await assertSucceeds(getDocs(mine(CAROL)));
    await assertFails(getDocs(query(collection(dbAs(env, CAROL), 'chats'), orderBy('lastMessageAt', 'desc'))));
  });
});

describe('chats: sending', () => {
  it('a participant sends a message: message + summary + one more unread for the other', async () => {
    await seedChat();
    await assertSucceeds(sendMessage(dbAs(env, ALICE), ALICE, BOB));
    await assertSucceeds(sendMessage(dbAs(env, BOB), BOB, ALICE));
  });

  it('an outsider cannot send, and a suspended participant cannot send', async () => {
    await seedChat();
    await assertFails(sendMessage(dbAs(env, CAROL), CAROL, ALICE));
    const samChat = await seedChat(SAM, 'Sam');
    const db = dbAs(env, SAM);
    const batch = writeBatch(db);
    const msgRef = doc(collection(db, 'chats', samChat, 'messages'));
    batch.set(msgRef, textMessage(SAM));
    batch.update(doc(db, 'chats', samChat), {
      lastMessage: 'Hi', lastMessageAt: serverTimestamp(), lastSenderUid: SAM, lastMessageId: msgRef.id,
      [`unread.${ALICE}`]: increment(1), [`unread.${SAM}`]: 0,
    });
    await assertFails(batch.commit());
  });

  it('the unread count goes up by exactly one, and only together with a new message', async () => {
    await seedChat();
    const db = dbAs(env, ALICE);
    await assertFails(sendMessage(db, ALICE, BOB, { unreadOther: increment(5) }));
    await assertFails(sendMessage(db, ALICE, BOB, { withSummary: false })); // a message without the summary
    await assertFails(sendMessage(db, ALICE, BOB, { withMessage: false })); // unread without a message
    await assertFails(sendMessage(db, ALICE, BOB, { withMessage: false, messageId: 'm1' })); // an old message again
  });

  it("messages are in the sender's own name, 1 to 1000 characters", async () => {
    await seedChat();
    const db = dbAs(env, ALICE);
    await assertFails(sendMessage(db, ALICE, BOB, { message: textMessage(BOB) }));
    await assertFails(sendMessage(db, ALICE, BOB, { message: textMessage(ALICE, '') }));
    await assertFails(sendMessage(db, ALICE, BOB, { message: textMessage(ALICE, 'x'.repeat(1001)) }));
    await assertSucceeds(sendMessage(db, ALICE, BOB, { message: textMessage(ALICE, 'x'.repeat(1000)) }));
  });
});

describe('chats: read receipts', () => {
  it('opening a conversation sets my own unread to 0 and marks me as viewing', async () => {
    await seedChat();
    const ref = doc(dbAs(env, ALICE), 'chats', CHAT);
    await assertSucceeds(updateDoc(ref, { [`unread.${ALICE}`]: 0, [`viewing.${ALICE}`]: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref, { [`viewing.${ALICE}`]: deleteField() }));
  });

  it("nobody resets the other person's unread or changes the members or the item", async () => {
    await seedChat();
    const ref = doc(dbAs(env, BOB), 'chats', CHAT);
    await assertFails(updateDoc(ref, { [`unread.${ALICE}`]: 0 }));
    await assertFails(updateDoc(ref, { [`unread.${BOB}`]: 3 }));
    await assertFails(updateDoc(ref, { [`viewing.${ALICE}`]: serverTimestamp() }));
    await assertFails(updateDoc(ref, { participantIds: [BOB, CAROL] }));
    await assertFails(updateDoc(ref, { contextTitle: 'Something else' }));
    await assertFails(updateDoc(doc(dbAs(env, CAROL), 'chats', CHAT), { [`unread.${CAROL}`]: 0 }));
  });
});

describe('chats: meetups', () => {
  it('a meetup proposal needs a campus place and a future time', async () => {
    await seedChat();
    const db = dbAs(env, BOB);
    await assertSucceeds(sendMessage(db, BOB, ALICE, { message: meetupMessage(BOB) }));
    await assertFails(sendMessage(db, BOB, ALICE, { message: meetupMessage(BOB, { location: 'My dorm room' }) }));
    await assertFails(sendMessage(db, BOB, ALICE, {
      message: meetupMessage(BOB, { startTime: Timestamp.fromMillis(Date.now() - 3_600_000) }),
    }));
    await assertFails(sendMessage(db, BOB, ALICE, { message: meetupMessage(BOB, { status: 'accepted' }) }));
  });

  it('only the other participant answers a pending proposal, once, and only its status', async () => {
    await seedChat();
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'chats', CHAT, 'messages', 'meet1'), {
        ...meetupMessage(BOB), createdAt: Timestamp.now(),
      });
    });
    const ref = (uid) => doc(dbAs(env, uid), 'chats', CHAT, 'messages', 'meet1');
    await assertFails(updateDoc(ref(BOB), { 'meetup.status': 'accepted' })); // the proposer
    await assertFails(updateDoc(ref(CAROL), { 'meetup.status': 'accepted' })); // an outsider
    await assertFails(updateDoc(ref(ALICE), { 'meetup.status': 'accepted', 'meetup.location': 'Cafeteria' }));
    await assertFails(updateDoc(ref(ALICE), { 'meetup.status': 'maybe' }));
    await assertSucceeds(updateDoc(ref(ALICE), { 'meetup.status': 'accepted' }));
    await assertFails(updateDoc(ref(ALICE), { 'meetup.status': 'declined' })); // already answered
  });
});

describe('chats: claim approved (system message)', () => {
  const FOUND_CHAT = `lostFound_found1_${BOB}`;
  const systemMessage = () => ({
    senderUid: ALICE, type: 'system', text: 'Claim approved for "Black leather wallet".', createdAt: serverTimestamp(),
  });
  const ownerStarts = (claimant, claimantName) => startChat(dbAs(env, ALICE), `lostFound_found1_${claimant}`, {
    chat: { type: 'lostFound', id: 'found1', requester: claimant, requesterName: claimantName, sender: ALICE },
    message: systemMessage(), notifyUid: claimant, senderUid: ALICE,
  });

  it('the owner of a found item starts the conversation after approving the claim', async () => {
    await assertSucceeds(getDoc(doc(dbAs(env, ALICE), 'chats', FOUND_CHAT))); // checks whether it exists
    await assertSucceeds(ownerStarts(BOB, 'Bob'));
  });

  it('not for a claim that is still pending, and students cannot write system messages', async () => {
    await assertFails(ownerStarts(CAROL, 'Carol'));
    await assertFails(startChat(dbAs(env, BOB), FOUND_CHAT, {
      chat: { type: 'lostFound', id: 'found1' }, message: { ...systemMessage(), senderUid: BOB },
    }));
  });
});

describe('chats: deleting', () => {
  it('nobody deletes conversations or messages', async () => {
    await seedChat();
    await assertFails(deleteDoc(doc(dbAs(env, BOB), 'chats', CHAT)));
    await assertFails(deleteDoc(doc(dbAs(env, BOB), 'chats', CHAT, 'messages', 'm1')));
  });
});
