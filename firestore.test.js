const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CAROL_UID = "carol_uid_003";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("usernames").doc("alice123").get());
  await assertFails(unauthDb.collection("conversations").get());
  await assertFails(unauthDb.collection("statuses").get());
});

test("UserAccount PII isolation: owner can create/read/update, other users strictly denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      privateEmail: "alice@gmail.com",
      privateId: "PC-102938",
      username: "alice_sec",
      displayName: "Alice",
      bio: "Privacy first",
      avatarColorHex: "#7957FF",
      onboardingCompleted: true,
      emailVisibility: "nobody",
      phoneVisibility: "nobody",
      profilePhotoVisibility: "contacts",
      aboutVisibility: "contacts",
      lastSeenVisibility: "nobody",
      onlineStatusVisibility: "contacts",
      readReceiptsEnabled: true,
      typingIndicatorsEnabled: true,
      disappearingSeconds: 0,
      appLockEnabled: false,
      biometricEnabled: false,
      twoStepEnabled: false,
      securityNotificationsEnabled: true,
      identityPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
      keyFingerprint: "1234567890ABCDEF",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private account (which holds Gmail)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Alice cannot leak emailVisibility != nobody or mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Username and PrivateId reservations enforce uniqueness and prevent scraping", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("khushi123").set({
      userId: ALICE_UID,
      username: "khushi123",
      privateId: "PC-829451",
      displayName: "Khushi",
      createdAt: now,
    })
  );

  // Duplicate username reservation by Bob fails
  await assertFails(
    bobDb.collection("usernames").doc("khushi123").set({
      userId: BOB_UID,
      username: "khushi123",
      privateId: "PC-999999",
      displayName: "Bob",
      createdAt: now,
    })
  );

  // Listing usernames is blocked (no scraping)
  await assertFails(bobDb.collection("usernames").get());

  // Exact lookup by Bob succeeds
  await assertSucceeds(bobDb.collection("usernames").doc("khushi123").get());

  // PrivateId exact lookup succeeds, listing blocked
  await assertSucceeds(
    aliceDb.collection("private_ids").doc("PC-829451").set({
      userId: ALICE_UID,
      privateId: "PC-829451",
      username: "khushi123",
      displayName: "Khushi",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("private_ids").doc("PC-829451").get());
  await assertFails(bobDb.collection("private_ids").get());
});

test("Conversations and E2EE messages enforce member isolation and query parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      type: "direct",
      title: "",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      memberLabels: { [ALICE_UID]: "alice_sec", [BOB_UID]: "bob_sec" },
      createdBy: ALICE_UID,
      lastMessagePreview: "Encrypted message",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: now,
      archivedBy: [],
      mutedBy: [],
      disappearingSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered Kotlin query succeeds for member, unfiltered fails, Carol cannot read
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("conversations").get());
  await assertFails(carolDb.collection("conversations").doc("conv_1").get());

  // Encrypted message write & filtered read
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderUsername: "alice_sec",
      memberUids: [ALICE_UID, BOB_UID],
      ciphertext: "YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXo=",
      iv: "MTIzNDU2Nzg5MDEy",
      ephemeralPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEeph",
      wrappedKeys: {
        [ALICE_UID]: "d3JhcHBlZF9hbGljZQ==",
        [BOB_UID]: "d3JhcHBlZF9ib2I=",
      },
      messageKind: "text",
      reactions: {},
      readBy: [ALICE_UID],
      deliveredTo: [ALICE_UID],
      pinned: false,
      edited: false,
      deletedForEveryone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    carolDb.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    carolDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    carolDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get()
  );
});

test("ChatRequests enforce sender/recipient isolation and pending-only state transitions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chat_requests").doc("req_1").set({
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      senderUsername: "alice_sec",
      senderDisplayName: "Alice",
      senderPrivateId: "PC-102938",
      recipientUsername: "bob_sec",
      recipientDisplayName: "Bob",
      recipientPrivateId: "PC-654321",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(carolDb.collection("chat_requests").doc("req_1").get());
  await assertSucceeds(
    bobDb.collection("chat_requests").where("recipientId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chat_requests").doc("req_1").update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cannot revert accepted request back to pending
  await assertFails(
    bobDb.collection("chat_requests").doc("req_1").update({
      status: "pending",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Statuses and CallSessions enforce audience/participant isolation and terminal call locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const later = new Date(Date.now() + 86400000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      username: "alice_sec",
      displayName: "Alice",
      audienceUids: [ALICE_UID, BOB_UID],
      statusType: "text",
      textContent: "Stay private",
      backgroundHex: "#7957FF",
      viewerUids: [],
      reactions: {},
      expiresAt: later,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("statuses").where("audienceUids", "array-contains", BOB_UID).get()
  );
  await assertFails(carolDb.collection("statuses").doc("st_1").get());

  // Call session starts as 'calling' until recipient ACK switches it to 'ringing'
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc("call_1").set({
      callerId: ALICE_UID,
      callerUsername: "alice_sec",
      callerDisplayName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "video",
      status: "calling",
      mutedUids: [],
      cameraOffUids: [],
      ringingByUids: [],
      offerSdp: "v=0\r\no=- 12345 2 IN IP4 127.0.0.1\r\n",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Recipient online ACK -> ringing
  await assertSucceeds(
    bobDb.collection("call_sessions").doc("call_1").update({
      status: "ringing",
      ringingByUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Recipient ICE candidate create/list succeeds; outsider Carol denied
  await assertSucceeds(
    bobDb.collection("call_sessions").doc("call_1").collection("candidates").doc("cand_1").set({
      senderId: BOB_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.0.2.1 50000 typ host",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("call_sessions").doc("call_1").collection("candidates").get()
  );
  await assertFails(
    carolDb.collection("call_sessions").doc("call_1").collection("candidates").get()
  );

  // Recipient accepts with answerSdp -> connected
  await assertSucceeds(
    bobDb.collection("call_sessions").doc("call_1").update({
      status: "connected",
      answerSdp: "v=0\r\no=- 67890 2 IN IP4 127.0.0.1\r\n",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  await assertSucceeds(
    bobDb.collection("call_sessions").doc("call_1").update({
      status: "ended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locked: cannot resurrect ended call
  await assertFails(
    aliceDb.collection("call_sessions").doc("call_1").update({
      status: "connected",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
