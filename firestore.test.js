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
const ADMIN_UID = "admin_bir_pujara";
const ADMIN_EMAIL = "birbahadurpujara99@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
}

function makeUserPayload(uid, username, extra = {}) {
  const ts = nowMinus(5000);
  return {
    userId: uid,
    displayName: `User ${username}`,
    username,
    bio: "Hello on BIHAN",
    location: "Kathmandu, Nepal",
    verified: false,
    official: false,
    privateAccount: false,
    suspended: false,
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    online: true,
    createdAt: ts,
    updatedAt: ts,
    ...extra,
  };
}

function makePrivateInfoPayload(uid, email) {
  const ts = nowMinus(5000);
  return {
    userId: uid,
    email,
    language: "en",
    pushEnabled: true,
    notifyLikes: true,
    notifyComments: true,
    notifyFollows: true,
    notifyMessages: true,
    notifyCalls: true,
    blockedUids: [],
    savedPostIds: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function makePostPayload(authorId, extra = {}) {
  const ts = nowMinus(5000);
  return {
    authorId,
    authorName: "Alice",
    authorUsername: "alice",
    authorVerified: false,
    postType: "TEXT",
    content: "Namaste BIHAN!",
    hashtags: ["bihan", "nepal"],
    visibility: "PUBLIC",
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
    viewsCount: 0,
    removed: false,
    createdAt: ts,
    updatedAt: ts,
    ...extra,
  };
}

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("posts").where("removed", "==", false).get());
  await assertFails(
    unauthDb.collection("posts").doc("post_1").set(makePostPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("adminSettings").doc("platform").get());
});

test("User profile creation prevents privilege escalation and isolates PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Valid profile create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, "alice"))
  );

  // Self-assigning verified/official/suspended fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob", { verified: true }))
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob", { official: true }))
  );

  // Ghost field fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob", { role: "ADMIN" }))
  );

  // Owner cannot self-verify on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: nowMinus(1000),
    })
  );

  // Private PII isolation: Alice writes private info, Bob cannot read or write it
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("private")
      .doc("info")
      .set(makePrivateInfoPayload(ALICE_UID, "alice@example.com"))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").update({
      language: "ne",
      updatedAt: nowMinus(1000),
    })
  );
});

test("Atomic follow batch updates follower count and blocks standalone count tampering", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, "alice"));
    await db.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, "bob"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Standalone tampering without /followers doc fails
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 1,
      updatedAt: nowMinus(1000),
    })
  );

  // Atomic batch creating follow + incrementing followersCount succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("followers").doc(`${ALICE_UID}_${BOB_UID}`), {
    followerId: ALICE_UID,
    followingId: BOB_UID,
    createdAt: nowMinus(1000),
  });
  batch.update(aliceDb.collection("users").doc(BOB_UID), {
    followersCount: 1,
    updatedAt: nowMinus(1000),
  });
  await assertSucceeds(batch.commit());
});

test("Posts, atomic likes, comments, and filtered queries enforce rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid post creation succeeds (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set(makePostPayload(ALICE_UID))
  );

  // Filtered query matching rules succeeds; unfiltered fails
  await assertSucceeds(
    bobDb
      .collection("posts")
      .where("removed", "==", false)
      .where("visibility", "==", "PUBLIC")
      .get()
  );
  await assertFails(bobDb.collection("posts").get());

  // Bob cannot like without atomic batch on /likes
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: nowMinus(1000),
    })
  );

  // Bob atomic like batch succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("likes").doc(`post_1_${BOB_UID}`), {
    postId: "post_1",
    userId: BOB_UID,
    createdAt: nowMinus(1000),
  });
  likeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likesCount: 1,
    updatedAt: nowMinus(1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Bob adds valid comment on existing post
  await assertSucceeds(
    bobDb.collection("comments").doc("comment_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      authorUsername: "bob",
      authorVerified: false,
      text: "Great post!",
      removed: false,
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );

  // Orphaned comment for non-existent post fails
  await assertFails(
    bobDb.collection("comments").doc("comment_orphan").set({
      postId: "missing_post",
      authorId: BOB_UID,
      authorName: "Bob",
      authorUsername: "bob",
      authorVerified: false,
      text: "Orphan",
      removed: false,
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );
});

test("Messaging, friend requests, and calls enforce participant scoping and terminal locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();

  const convId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      lastMessageText: "Hi Bob",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE_UID,
      typingUids: [],
      createdAt: nowMinus(2000),
      updatedAt: nowMinus(2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("messages").doc("msg_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      receiverId: BOB_UID,
      messageType: "TEXT",
      text: "Hi Bob!",
      deliveryStatus: "SENT",
      deleted: false,
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );

  // Charlie cannot read Alice-Bob conversation or messages
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("messages").doc("msg_1").get());

  // Bob marks message READ
  await assertSucceeds(
    bobDb.collection("messages").doc("msg_1").update({
      deliveryStatus: "READ",
      updatedAt: nowMinus(500),
    })
  );

  // Call signaling & terminal state lock
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      durationSeconds: 0,
      createdAt: nowMinus(2000),
      updatedAt: nowMinus(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "REJECTED",
      updatedAt: nowMinus(1000),
    })
  );
  // Cannot mutate after terminal REJECTED state
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ACCEPTED",
      updatedAt: nowMinus(500),
    })
  );
});

test("Verification & Admin Panel enforce verified Super Admin claim and reject email spoofing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, "alice"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Alice submits verification request
  await assertSucceeds(
    aliceDb.collection("verificationRequests").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Sharma",
      username: "alice",
      category: "Creator",
      reason: "Public creator on BIHAN",
      status: "PENDING",
      createdAt: nowMinus(2000),
      updatedAt: nowMinus(2000),
    })
  );

  // Non-admin & unverified-email spoof CANNOT approve verification or modify adminSettings
  await assertFails(
    aliceDb.collection("verificationRequests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedBy: ALICE_UID,
      updatedAt: nowMinus(1000),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("verificationRequests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedBy: "spoof_uid",
      updatedAt: nowMinus(1000),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("adminSettings").doc("platform").set({
      platformName: "BIHAN",
      tagline: "Hacked",
      maintenanceMode: true,
      allowNewRegistrations: false,
      allowMediaUploads: false,
      officialAccountUid: "spoof",
      updatedBy: "spoof_uid",
      updatedAt: nowMinus(1000),
    })
  );

  // Verified Super Admin BIR PUJARA approves verification & grants blue badge
  await assertSucceeds(
    realAdminDb.collection("verificationRequests").doc(ALICE_UID).update({
      status: "APPROVED",
      reviewedBy: ADMIN_UID,
      reviewNote: "Approved by Super Admin",
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: nowMinus(1000),
    })
  );
});
