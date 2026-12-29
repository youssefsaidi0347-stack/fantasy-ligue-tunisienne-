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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTeamPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    teamName: "Aigles de Carthage",
    managerName: "Alice",
    formation: "4-3-3",
    budgetTotalTnd: 100000000,
    freeTransfersRemaining: 1,
    captainPlayerId: "est_fwd_04",
    viceCaptainPlayerId: "est_mid_01",
    weeklyPoints: 0,
    totalPoints: 0,
    members: [
      { playerId: "est_gk_01", isStarter: true, slotOrder: 0 },
      { playerId: "est_fwd_04", isStarter: true, slotOrder: 1 },
    ],
    migratedFromLocal: true,
    schemaVersion: 1,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any user data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("fantasy").doc("team").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("fantasy").doc("team").set(validTeamPayload(ALICE_UID))
  );
});

test("Owner can create and update profile; cross-user access and list are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Listing all users is denied (PII protection)
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid owner update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice TN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Fantasy team allows owner create/update, protects budget and createdAt, blocks deletion & cross-user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("fantasy").doc("team");

  await assertSucceeds(ref.set(validTeamPayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fantasy").get());

  // Cross-user read/write blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fantasy").doc("team").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fantasy").doc("team").update({
      teamName: "Stolen",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid update (rename, formation, members, captain, points)
  await assertSucceeds(
    ref.update({
      teamName: "Étoile de Tunis",
      formation: "4-4-2",
      freeTransfersRemaining: 0,
      captainPlayerId: "est_mid_01",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampering total budget is blocked
  await assertFails(
    ref.update({
      budgetTotalTnd: 150000000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Deleting user team doc is blocked
  await assertFails(ref.delete());
});

test("Transfer history is append-only and isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const trRef = aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_1");
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    trRef.set({
      userId: ALICE_UID,
      outPlayerId: "st_mid_03",
      outPlayerName: "Zakaria El Ayeb",
      inPlayerId: "usmo_mid_03",
      inPlayerName: "Raed Bouchniba",
      priceDeltaTnd: 1500000,
      matchweekNumber: 3,
      timestampMillis: Date.now() - 1000,
      createdAt: now,
    })
  );

  // Self-transfer blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transfers").doc("tr_dup").set({
      userId: ALICE_UID,
      outPlayerId: "st_mid_03",
      outPlayerName: "Zakaria El Ayeb",
      inPlayerId: "st_mid_03",
      inPlayerName: "Zakaria El Ayeb",
      matchweekNumber: 3,
      timestampMillis: Date.now() - 1000,
      createdAt: now,
    })
  );

  // Append-only: update/delete denied
  await assertFails(trRef.update({ matchweekNumber: 4 }));
  await assertFails(trRef.delete());

  // Cross-user list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transfers").get());
});

test("Private leagues are isolated per owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const leagueRef = aliceDb.collection("users").doc(ALICE_UID).collection("leagues").doc("lg_1");
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    leagueRef.set({
      userId: ALICE_UID,
      name: "Ma Ligue Privée",
      inviteCode: "TUN2026",
      adminName: "Alice",
      members: [{ managerName: "Alice", teamName: "Aigles", weeklyPoints: 0, totalPoints: 0, isCurrentUser: true }],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("leagues").get());
  await assertSucceeds(
    leagueRef.update({
      name: "Ligue Tunis",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(leagueRef.delete());
});

test("App version config is publicly readable by get, denied for list/delete, and admin-only for write", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const regularDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const unverifiedAdminDb = testEnv
    .authenticatedContext("fake_admin", { email: "youssefsaidi0347@gmail.com", email_verified: false })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "youssefsaidi0347@gmail.com", email_verified: true })
    .firestore();

  const validConfig = {
    latestVersion: "1.2.0",
    minSupportedVersion: "1.1.0",
    latestVersionCode: 3,
    minSupportedVersionCode: 2,
    androidUpdateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.fantasyliguetn.kqxmpz",
    webUpdateUrl: "https://example.github.io/fantasy-ligue-tunisienne-/",
    forceUpdate: true,
    message: "MISE À JOUR OBLIGATOIRE",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Non-admin & unverified admin cannot write
  await assertFails(unauthDb.collection("app_config").doc("version").set(validConfig));
  await assertFails(regularDb.collection("app_config").doc("version").set(validConfig));
  await assertFails(unverifiedAdminDb.collection("app_config").doc("version").set(validConfig));

  // Admin with invalid non-HTTPS URL is denied
  await assertFails(
    adminDb.collection("app_config").doc("version").set({
      ...validConfig,
      androidUpdateUrl: "javascript:alert(1)",
    })
  );

  // Verified admin can create and update valid config
  await assertSucceeds(adminDb.collection("app_config").doc("version").set(validConfig));
  await assertSucceeds(
    adminDb.collection("app_config").doc("version").update({
      minSupportedVersion: "1.2.0",
      minSupportedVersionCode: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Public get works (for pre-login mandatory update blocking), list & delete are denied
  await assertSucceeds(unauthDb.collection("app_config").doc("version").get());
  await assertSucceeds(regularDb.collection("app_config").doc("version").get());
  await assertFails(unauthDb.collection("app_config").get());
  await assertFails(adminDb.collection("app_config").doc("version").delete());
});

test("Official news collection allows public read and restricts write/delete to verified admin", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const regularDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "youssefsaidi0347@gmail.com", email_verified: true })
    .firestore();

  const validNews = {
    title: "Communiqué officiel : convocation Ligue 1",
    description: "Mise à jour officielle publiée par le club.",
    sourceName: "Communiqué officiel",
    sourceUrl: "https://www.mosaiquefm.net/fr/sport",
    imageUrl: "",
    category: "CLUBS",
    verificationStatus: "CONFIRMED",
    isBreaking: true,
    clubCode: "EST",
    publishedAt: new Date(Date.now() - 1000),
    createdAt: new Date(Date.now() - 1000),
  };

  await assertFails(unauthDb.collection("news").doc("news_1").set(validNews));
  await assertFails(regularDb.collection("news").doc("news_1").set(validNews));
  await assertSucceeds(adminDb.collection("news").doc("news_1").set(validNews));
  await assertSucceeds(unauthDb.collection("news").doc("news_1").get());
  await assertSucceeds(unauthDb.collection("news").get());
  await assertFails(regularDb.collection("news").doc("news_1").delete());
  await assertSucceeds(adminDb.collection("news").doc("news_1").delete());
});


