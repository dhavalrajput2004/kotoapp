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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user: denied read and write across users, contacts, directory, rooms, and messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(unauthDb.collection("directory").doc("user_alice").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      preferredTheme: "linen",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauthDb.collection("rooms").get());
  await assertFails(unauthDb.collection("rooms").doc("room_1").collection("messages").get());
});

test("UserProfile, SyncedContacts & Directory: owner create/update/sync succeeds; cross-user PII read and impersonation fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice Lin",
      username: "alice_lin",
      email: "alice@example.com",
      phoneNumber: "+1 555 234 5678",
      preferredTheme: "linen",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on allowed fields (including username and phoneNumber) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "alicelin",
      phoneNumber: "+1 555 999 8888",
      preferredTheme: "midnight",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Register @username in /directory/{lookupKey}
  await assertSucceeds(
    aliceDb.collection("directory").doc("user_alicelin").set({
      ownerUid: ALICE_UID,
      displayName: "Alice Lin",
      username: "alicelin",
      phoneNumber: "+1 555 999 8888",
      inviteCode: "USER-ALIC",
      roomId: "invite_user_alicelin",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Authenticated user Bob can look up Alice's @username directory entry to start a chat
  await assertSucceeds(
    bobDb.collection("directory").doc("user_alicelin").get()
  );

  // Bob cannot overwrite Alice's directory entry
  await assertFails(
    bobDb.collection("directory").doc("user_alicelin").update({
      phoneNumber: "+1 000 000 0000",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Sync a phone contact into /users/{userId}/contacts/{contactId}
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("contacts")
      .doc("contact_919876543210")
      .set({
        ownerUid: ALICE_UID,
        contactName: "Rahul Sharma",
        phoneNumber: "+91 98765 43210",
        normalizedPhone: "919876543210",
        isRegisteredOnKoto: true,
        invitedCount: 0,
        roomId: "invite_9198_76543210",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user PII read on profile and synced contacts fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
});

test("ChatRoom: create real-user room (hasCompanionBots = false), member list query, phone/username join, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Alice creates a joinable real-user chat room (hasCompanionBots: false)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("invite_9198_76543210").set({
      title: "Rahul Sharma",
      subtitle: "+91 98765 43210",
      roomKind: "dm",
      themeId: "linen",
      inviteCode: "919876543210",
      allowJoin: true,
      hasCompanionBots: false,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      readByUids: [ALICE_UID],
      lastMessageText: "Say hi to Rahul Sharma",
      lastMessageSenderName: "Alice",
      lastMessageMode: "normal",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice creates a private sample room (allowJoin = false, hasCompanionBots = true)
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_private_alice").set({
      title: "Maya",
      subtitle: "Sample Chat",
      roomKind: "dm",
      themeId: "matcha",
      inviteCode: "PRIV-0001",
      allowJoin: false,
      hasCompanionBots: true,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      readByUids: [ALICE_UID],
      lastMessageText: "Put the kettle on.",
      lastMessageSenderName: "Maya",
      lastMessageMode: "normal",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered Kotlin repository query succeeds for Alice
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered top-level query fails
  await assertFails(aliceDb.collection("rooms").get());

  // Non-member Bob cannot read Alice's room before joining
  await assertFails(bobDb.collection("rooms").doc("invite_9198_76543210").get());

  // Non-member Charlie cannot join Alice's private room (allowJoin == false)
  await assertFails(
    charlieDb.collection("rooms").doc("room_private_alice").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      readByUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob joins the joinable phone room via Action 2 (appending only his own UID)
  await assertSucceeds(
    bobDb.collection("rooms").doc("invite_9198_76543210").update({
      memberUids: [ALICE_UID, BOB_UID],
      readByUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read the room and update message summary
  await assertSucceeds(bobDb.collection("rooms").doc("invite_9198_76543210").get());
  await assertSucceeds(
    bobDb.collection("rooms").doc("invite_9198_76543210").update({
      lastMessageText: "Hey Alice, connected in real time!",
      lastMessageSenderName: "Bob",
      lastMessageMode: "resonate",
      messageCount: 2,
      readByUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("RoomMessage: member create, reaction/whisper/read updates, and non-member rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("rooms").doc("room_shared").set({
      title: "Friends Group",
      subtitle: "Group Chat",
      roomKind: "loft",
      themeId: "linen",
      inviteCode: "GRP-1234",
      allowJoin: true,
      hasCompanionBots: false,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      readByUids: [ALICE_UID],
      lastMessageText: "Hello",
      lastMessageSenderName: "Alice",
      lastMessageMode: "normal",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    });
  });

  // Member Alice creates a Whisper message
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_shared").collection("messages").doc("msg_1").set({
      roomId: "room_shared",
      ownerUid: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "Alice",
      mode: "whisper",
      text: "A quiet frosted note.",
      replyToName: "Bob",
      replyToText: "Evening air cooled down.",
      whisperRevealed: false,
      reacted: false,
      reactionCount: 0,
      seenByNames: ["Alice"],
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Member Alice unblurs whisper and adds double-tap shimmer reaction
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_shared").collection("messages").doc("msg_1").update({
      whisperRevealed: true,
      reacted: true,
      reactionCount: 1,
      seenByNames: ["Alice", "Bob"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered message query aligned with security rules succeeds
  await assertSucceeds(
    aliceDb
      .collection("rooms")
      .doc("room_shared")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Non-member Bob cannot read Alice's message, run unfiltered queries, or query Alice's messages
  await assertFails(
    bobDb.collection("rooms").doc("room_shared").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    bobDb.collection("rooms").doc("room_shared").collection("messages").get()
  );
  await assertFails(
    bobDb
      .collection("rooms")
      .doc("room_shared")
      .collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});
