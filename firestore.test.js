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
