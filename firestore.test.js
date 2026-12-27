const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validProfile(uid, ts) {
  return {
    userId: uid,
    username: "maya_travels",
    displayName: "Maya Lin",
    bio: "Chasing light across coasts.",
    avatarKey: "preset_sunset",
    visibility: "public",
    postsCount: 0,
    followersCount: 0,
    followingCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPost(uid, ts) {
  return {
    authorId: uid,
    authorUsername: "maya_travels",
    authorDisplayName: "Maya Lin",
    authorAvatarKey: "preset_sunset",
    mediaType: "preset",
    mediaRef: "preset_sunset",
    caption: "Golden hour along the coast",
    location: "Amalfi Coast",
    filterName: "Original",
    tags: ["travel", "goldenhour"],
    likesCount: 0,
    commentsCount: 0,
    visibility: "public",
    featured: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("profiles").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("stories").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("posts").doc("post_1").set(validPost(ALICE_UID, ts)));
});

test("Public profiles isolate writes and block PII/shadow fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("profiles").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  // Filtered list query succeeds; unfiltered fails
  await assertSucceeds(bob.collection("profiles").where("visibility", "==", "public").get());
  await assertFails(bob.collection("profiles").get());

  // Owner updates allowed fields
  await assertSucceeds(
    alice.collection("profiles").doc(ALICE_UID).update({
      displayName: "Maya Lin Photo",
      bio: "Film & travel.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    alice.collection("profiles").doc(ALICE_UID).set({
      ...validProfile(ALICE_UID, ts),
      isAdmin: true,
    })
  );

  // Bob cannot overwrite Alice's bio, but can increment followersCount by +1
  await assertFails(
    bob.collection("profiles").doc(ALICE_UID).update({
      bio: "Hacked bio",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bob.collection("profiles").doc(ALICE_UID).update({
      followersCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cannot jump followersCount by +5
  await assertFails(
    bob.collection("profiles").doc(ALICE_UID).update({
      followersCount: 6,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Private account document is strictly owner-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      darkMode: "system",
      notificationsEnabled: true,
      seededStarterFeed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("private").doc("account").update({
      darkMode: "dark",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Posts CRUD, query alignment, like/comment counts, and timestamp bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Valid create (no DocumentId `id` field)
  await assertSucceeds(alice.collection("posts").doc("post_1").set(validPost(ALICE_UID, ts)));

  // Reject `@DocumentId` key inside document body
  await assertFails(
    alice.collection("posts").doc("post_2").set({
      id: "post_2",
      ...validPost(ALICE_UID, ts),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("posts").doc("post_3").set(validPost(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Reject spoofing another authorId
  await assertFails(alice.collection("posts").doc("post_4").set(validPost(BOB_UID, ts)));

  // Filtered queries match allow list; unfiltered fails
  await assertSucceeds(bob.collection("posts").where("visibility", "==", "public").get());
  await assertSucceeds(alice.collection("posts").where("authorId", "==", ALICE_UID).get());
  await assertFails(bob.collection("posts").get());

  // Bob can toggle likesCount +1/-1, cannot edit caption or delete
  await assertSucceeds(
    bob.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      likesCount: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      caption: "Defaced",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bob.collection("posts").doc("post_1").delete());

  // Author edits caption and rejects immutable createdAt change
  await assertSucceeds(
    alice.collection("posts").doc("post_1").update({
      caption: "Updated sunset caption",
      location: "Positano",
      filterName: "Warm",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("posts").doc("post_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Comments require existing parent post and owner-only delete", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Comment on non-existent post fails
  await assertFails(
    bob.collection("posts").doc("missing").collection("comments").doc("c1").set({
      postId: "missing",
      authorId: BOB_UID,
      authorUsername: "bob_photo",
      text: "Nice shot!",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(alice.collection("posts").doc("post_1").set(validPost(ALICE_UID, ts)));
  await assertSucceeds(
    bob.collection("posts").doc("post_1").collection("comments").doc("c1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorUsername: "bob_photo",
      authorAvatarKey: "preset_city",
      text: "Love the tones!",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("posts").doc("post_1").collection("comments").where("visibility", "==", "public").get()
  );
  await assertFails(alice.collection("posts").doc("post_1").collection("comments").doc("c1").delete());
  await assertSucceeds(bob.collection("posts").doc("post_1").collection("comments").doc("c1").delete());
});

test("Saved, likedPosts, following, stories, and notifications enforce isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Saved & liked refs are owner-only
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("saved").doc("post_1").set({
      userId: ALICE_UID,
      postId: "post_1",
      createdAt: ts,
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("saved").get()
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("likedPosts").doc("post_1").set({
      userId: ALICE_UID,
      postId: "post_1",
      createdAt: ts,
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("likedPosts").get()
  );

  // Following cannot self-follow
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("following").doc(ALICE_UID).set({
      userId: ALICE_UID,
      targetUserId: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      userId: ALICE_UID,
      targetUserId: BOB_UID,
      createdAt: ts,
    })
  );

  // Story creation & filtered read
  await assertSucceeds(
    alice.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorUsername: "maya_travels",
      authorAvatarKey: "preset_sunset",
      mediaType: "preset",
      mediaRef: "preset_coffee",
      caption: "Morning light",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bob.collection("stories").where("visibility", "==", "public").get());
  await assertFails(bob.collection("stories").get());

  // Notification: Bob can send a like notification to Alice with actorId == BOB_UID
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      actorId: BOB_UID,
      actorUsername: "bob_photo",
      actorAvatarKey: "preset_city",
      type: "like",
      postId: "post_1",
      previewText: "liked your photo",
      seen: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Bob cannot read Alice's notifications
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("notifications").get());
  // Alice can mark seen = true
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      seen: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Direct messages: conversations and messages enforce participant isolation and atomic batch writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];

  // Unauthenticated reads/writes fail
  await assertFails(unauth.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(
    unauth.collection("conversations").doc(convId).set({
      participantIds: participants,
      lastMessageText: "Hi",
      lastMessageSenderId: ALICE_UID,
      readBy: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Atomic WriteBatch: Alice creates conversation + first message together
  const convRefAlice = alice.collection("conversations").doc(convId);
  const msg1RefAlice = convRefAlice.collection("messages").doc("msg_1");
  const initBatch = alice.batch();
  initBatch.set(convRefAlice, {
    participantIds: participants,
    lastMessageText: "Hey Bob! Love your Kyoto shots.",
    lastMessageSenderId: ALICE_UID,
    readBy: [ALICE_UID],
    createdAt: ts,
    updatedAt: ts,
  });
  initBatch.set(msg1RefAlice, {
    conversationId: convId,
    senderId: ALICE_UID,
    senderUsername: "maya_travels",
    participantIds: participants,
    text: "Hey Bob! Love your Kyoto shots.",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(initBatch.commit());

  // Filtered participantIds queries succeed for Alice and Bob; unfiltered queries fail
  await assertSucceeds(alice.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());
  await assertSucceeds(bob.collection("conversations").where("participantIds", "array-contains", BOB_UID).get());
  await assertFails(alice.collection("conversations").get());

  await assertSucceeds(
    bob.collection("conversations").doc(convId).collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(bob.collection("conversations").doc(convId).collection("messages").get());

  // Charlie (non-participant) cannot read, list, update, or post into Alice-Bob conversation
  await assertFails(charlie.collection("conversations").doc(convId).get());
  await assertFails(charlie.collection("conversations").doc(convId).collection("messages").doc("msg_1").get());
  await assertFails(charlie.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(
    charlie.collection("conversations").doc(convId).collection("messages")
      .where("participantIds", "array-contains", ALICE_UID)
      .get()
  );
  const charlieSnap = await assertSucceeds(
    charlie.collection("conversations").doc(convId).collection("messages")
      .where("participantIds", "array-contains", CHARLIE_UID)
      .get()
  );
  if (charlieSnap.size !== 0) {
    throw new Error(`Expected 0 docs for non-participant Charlie, got ${charlieSnap.size}`);
  }
  await assertFails(
    charlie.collection("conversations").doc(convId).collection("messages").doc("msg_hack").set({
      conversationId: convId,
      senderId: CHARLIE_UID,
      senderUsername: "charlie",
      participantIds: [ALICE_UID, BOB_UID],
      text: "Intruder",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob marks conversation as read
  await assertSucceeds(
    bob.collection("conversations").doc(convId).update({
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 3000),
    })
  );
  // Stripping existing reader fails
  await assertFails(
    bob.collection("conversations").doc(convId).update({
      readBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 2500),
    })
  );
  // Tampering participantIds fails
  await assertFails(
    bob.collection("conversations").doc(convId).update({
      participantIds: [BOB_UID, CHARLIE_UID],
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Bob replies with a sharedPostId in a WriteBatch
  const replyTs = new Date(Date.now() - 2000);
  const convRefBob = bob.collection("conversations").doc(convId);
  const msg2RefBob = convRefBob.collection("messages").doc("msg_2");
  const replyBatch = bob.batch();
  replyBatch.update(convRefBob, {
    lastMessageText: "Thanks! Check this one out",
    lastMessageSenderId: BOB_UID,
    readBy: [BOB_UID],
    updatedAt: replyTs,
  });
  replyBatch.set(msg2RefBob, {
    conversationId: convId,
    senderId: BOB_UID,
    senderUsername: "bob_photo",
    participantIds: participants,
    text: "Thanks! Check this one out",
    sharedPostId: "post_1",
    createdAt: replyTs,
    updatedAt: replyTs,
  });
  await assertSucceeds(replyBatch.commit());

  // Reject spoofing message participantIds or DocumentId `id` field or future timestamp
  await assertFails(
    alice.collection("conversations").doc(convId).collection("messages").doc("msg_bad_1").set({
      id: "msg_bad_1",
      conversationId: convId,
      senderId: ALICE_UID,
      senderUsername: "maya_travels",
      participantIds: participants,
      text: "Bad id field",
      createdAt: replyTs,
      updatedAt: replyTs,
    })
  );
  await assertFails(
    alice.collection("conversations").doc(convId).collection("messages").doc("msg_bad_2").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderUsername: "maya_travels",
      participantIds: [ALICE_UID, CHARLIE_UID],
      text: "Mismatched participants",
      createdAt: replyTs,
      updatedAt: replyTs,
    })
  );
  await assertFails(
    alice.collection("conversations").doc(convId).collection("messages").doc("msg_bad_3").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderUsername: "maya_travels",
      participantIds: participants,
      text: "Future message",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Self-chat (Personal Notes) works for Alice alone
  const selfBatch = alice.batch();
  const selfConvRef = alice.collection("conversations").doc(ALICE_UID);
  selfBatch.set(selfConvRef, {
    participantIds: [ALICE_UID],
    lastMessageText: "Shot idea: golden hour at harbour",
    lastMessageSenderId: ALICE_UID,
    readBy: [ALICE_UID],
    createdAt: ts,
    updatedAt: ts,
  });
  selfBatch.set(selfConvRef.collection("messages").doc("note_1"), {
    conversationId: ALICE_UID,
    senderId: ALICE_UID,
    senderUsername: "maya_travels",
    participantIds: [ALICE_UID],
    text: "Shot idea: golden hour at harbour",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(selfBatch.commit());

  // Only sender can delete their own message; updates are forbidden
  await assertFails(alice.collection("conversations").doc(convId).collection("messages").doc("msg_2").delete());
  await assertFails(
    alice.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Edited",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(alice.collection("conversations").doc(convId).collection("messages").doc("msg_1").delete());
});

