const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rock_01";
const BOB_UID = "bob_rock_02";
const CAROL_UID = "carol_rock_03";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (msAgo = 5000) => new Date(Date.now() - msAgo);
const futureDate = (msAhead = 120000) => new Date(Date.now() + msAhead);

function makeUserAccount(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    email: `${uid}@example.com`,
    themeMode: "dark",
    privacyLastSeen: "everyone",
    readReceiptsEnabled: true,
    notificationsEnabled: true,
    language: "English",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeUserProfile(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    displayName: "Rock User",
    username: `user_${uid}`,
    usernameLower: `user_${uid}`.toLowerCase(),
    bio: "Connect Beyond Limits.",
    onlineState: "online",
    discoverable: true,
    lastSeenAt: ts,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeConversation(overrides = {}) {
  const ts = pastDate(10000);
  return {
    type: "direct",
    title: "",
    memberUids: [ALICE_UID, BOB_UID],
    adminUids: [ALICE_UID, BOB_UID],
    createdBy: ALICE_UID,
    lastMessageText: "Say hello on Rock Chat",
    lastMessageSenderId: ALICE_UID,
    lastMessageType: "system",
    lastMessageAt: ts,
    pinnedBy: [],
    archivedBy: [],
    mutedBy: [],
    unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeMessage(conversationId, senderId, memberUids, overrides = {}) {
  const ts = pastDate(5000);
  return {
    conversationId,
    memberUids,
    senderId,
    senderName: "Alice",
    type: "text",
    text: "Hello world!",
    reactions: {},
    readBy: [senderId],
    edited: false,
    deleted: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("userProfiles").doc(ALICE_UID).get());
  await assertFails(db.collection("conversations").get());
  await assertFails(
    db.collection("conversations").doc("conv_1").set(makeConversation())
  );
  await assertFails(
    db
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set(makeMessage("conv_1", ALICE_UID, [ALICE_UID, BOB_UID]))
  );
});

test("Private users/{uid} enforces strict owner isolation, schema & timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(makeUserAccount(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      themeMode: "light",
      updatedAt: pastDate(500),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "amoled",
      readReceiptsEnabled: false,
      updatedAt: pastDate(500),
    })
  );

  // Shadow field & invalid enum & future timestamp & immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "neon",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "light",
      updatedAt: futureDate(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});

test("Public userProfiles enforce discoverability, non-PII keys, and owner writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("userProfiles")
      .doc(ALICE_UID)
      .set(makeUserProfile(ALICE_UID))
  );

  // Reject PII ghost field (email) on public profile
  await assertFails(
    bobDb
      .collection("userProfiles")
      .doc(BOB_UID)
      .set(makeUserProfile(BOB_UID, { email: "bob@example.com" }))
  );

  // Bob can read discoverable profile & run filtered query
  await assertSucceeds(bobDb.collection("userProfiles").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb
      .collection("userProfiles")
      .where("discoverable", "==", true)
      .limit(50)
      .get()
  );

  // Unfiltered query rejected
  await assertFails(bobDb.collection("userProfiles").get());

  // Cross-user update rejected
  await assertFails(
    bobDb.collection("userProfiles").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Presence heartbeat & profile edit succeed for owner
  await assertSucceeds(
    aliceDb.collection("userProfiles").doc(ALICE_UID).update({
      onlineState: "away",
      lastSeenAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("userProfiles").doc(ALICE_UID).update({
      displayName: "Sayanth Rock",
      bio: "Building luxury software.",
      updatedAt: pastDate(400),
    })
  );
});

test("Conversations enforce membership reads, filtered list, and action-based updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc("group_alpha")
      .set(
        makeConversation({
          type: "group",
          title: "Rock Core",
          adminUids: [ALICE_UID],
          memberUids: [ALICE_UID, BOB_UID],
        })
      )
  );

  // Filtered query succeeds for member; unfiltered fails
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("conversations").get());

  // Outsider Carol denied
  await assertFails(
    carolDb.collection("conversations").doc("group_alpha").get()
  );

  // Member Bob can pin/archive and update summary, but cannot edit group title
  await assertSucceeds(
    bobDb.collection("conversations").doc("group_alpha").update({
      pinnedBy: [BOB_UID],
      archivedBy: [],
      mutedBy: [],
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc("group_alpha").update({
      title: "Unauthorized Rename",
      updatedAt: pastDate(500),
    })
  );

  // Admin Alice can rename group
  await assertSucceeds(
    aliceDb.collection("conversations").doc("group_alpha").update({
      title: "Rock Core HQ",
      description: "Design & engineering",
      updatedAt: pastDate(400),
    })
  );

  // Non-admin Bob can leave group
  await assertSucceeds(
    bobDb.collection("conversations").doc("group_alpha").update({
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      updatedAt: pastDate(300),
    })
  );
});

test("Messages enforce denormalized memberUids, sender ownership, and reaction/read branches", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const members = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_1").set(makeConversation())
  );

  // Reject @DocumentId "id" key in payload
  await assertFails(
    aliceDb
      .collection("conversations")
      .doc("dm_1")
      .collection("messages")
      .doc("msg_bad")
      .set(makeMessage("dm_1", ALICE_UID, members, { id: "msg_bad" }))
  );

  // Alice creates valid message
  const msgRef = aliceDb
    .collection("conversations")
    .doc("dm_1")
    .collection("messages")
    .doc("msg_1");
  await assertSucceeds(
    msgRef.set(makeMessage("dm_1", ALICE_UID, members))
  );

  // Filtered list matches Kotlin query
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc("dm_1")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Outsider Carol denied
  await assertFails(
    carolDb
      .collection("conversations")
      .doc("dm_1")
      .collection("messages")
      .doc("msg_1")
      .get()
  );

  // Bob can react & mark read, but CANNOT edit Alice's text
  const bobMsgRef = bobDb
    .collection("conversations")
    .doc("dm_1")
    .collection("messages")
    .doc("msg_1");
  await assertSucceeds(
    bobMsgRef.update({
      reactions: { "🔥": [BOB_UID] },
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobMsgRef.update({
      text: "Tampered",
      edited: true,
      updatedAt: pastDate(500),
    })
  );

  // Alice can edit and soft-delete own message
  await assertSucceeds(
    msgRef.update({
      text: "Hello Rock Chat!",
      edited: true,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    msgRef.update({
      deleted: true,
      text: "",
      updatedAt: pastDate(300),
    })
  );

  // Cannot edit after soft-delete
  await assertFails(
    msgRef.update({
      text: "Restored?",
      edited: true,
      updatedAt: pastDate(200),
    })
  );
});

test("Typing indicators allow owner writes and member-scoped reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const members = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("conversations").doc("dm_typing").set(makeConversation())
  );

  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc("dm_typing")
      .collection("typing")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Alice",
        memberUids: members,
        typing: true,
        updatedAt: pastDate(500),
      })
  );

  // Bob cannot spoof Alice's typing status
  await assertFails(
    bobDb
      .collection("conversations")
      .doc("dm_typing")
      .collection("typing")
      .doc(ALICE_UID)
      .update({
        typing: false,
        updatedAt: pastDate(300),
      })
  );

  // Bob can list typing statuses; Carol cannot
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc("dm_typing")
      .collection("typing")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    carolDb
      .collection("conversations")
      .doc("dm_typing")
      .collection("typing")
      .doc(ALICE_UID)
      .get()
  );
});
