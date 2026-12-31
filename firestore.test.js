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

test("Public profiles forbid email PII, block list/delete, and allow owner write with signed-in get", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Email field strictly forbidden in public_profiles
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Ben Ali",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid owner create
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Ben Ali",
      photoUrl: "https://lh3.googleusercontent.com/a/example",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Signed-in get allowed; unauth get and list denied
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("public_profiles").get());

  // Cross-user update and delete denied
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("public_profiles").doc(ALICE_UID).delete());

  // Owner displayName update succeeds without email
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      displayName: "Alice Ben Ali Official",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Global leaderboard prevents point spoofing, email leaks, invalid matchweeks, and allows admin official scoring", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "youssefsaidi0347@gmail.com", email_verified: true })
    .firestore();
  const now = new Date(Date.now() - 1000);

  const mw1Entries = (db) => db.collection("leaderboards").doc("mw_1").collection("entries");

  // Unauthenticated read/write denied
  await assertFails(mw1Entries(unauthDb).get());
  await assertFails(
    mw1Entries(unauthDb).doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      matchweekNumber: 1,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );

  // Invalid matchweek IDs rejected (mw_0, mw_31)
  await assertFails(
    aliceDb.collection("leaderboards").doc("mw_0").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      matchweekNumber: 0,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("leaderboards").doc("mw_31").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      matchweekNumber: 31,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );

  // Email leakage strictly rejected
  await assertFails(
    mw1Entries(aliceDb).doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      matchweekNumber: 1,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );

  // Point spoofing on create strictly rejected
  await assertFails(
    mw1Entries(aliceDb).doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      matchweekNumber: 1,
      points: 99,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );

  // Spoofing validatedByAdmin strictly rejected
  await assertFails(
    mw1Entries(aliceDb).doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      matchweekNumber: 1,
      points: 0,
      validatedByAdmin: true,
      updatedAt: now,
    })
  );

  // Valid owner registration with 0 points, unvalidated
  await assertSucceeds(
    mw1Entries(aliceDb).doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Google",
      matchweekNumber: 1,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    mw1Entries(bobDb).doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Google",
      matchweekNumber: 1,
      points: 0,
      validatedByAdmin: false,
      updatedAt: now,
    })
  );

  // Owner cannot tamper points or validatedByAdmin on update
  await assertFails(
    mw1Entries(aliceDb).doc(ALICE_UID).update({
      points: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    mw1Entries(aliceDb).doc(ALICE_UID).update({
      validatedByAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user update and owner delete denied
  await assertFails(
    mw1Entries(bobDb).doc(ALICE_UID).update({
      displayName: "Spoof",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(mw1Entries(aliceDb).doc(ALICE_UID).delete());

  // Verified admin can update official points and validate matchweek metadata
  await assertSucceeds(
    mw1Entries(adminDb).doc(ALICE_UID).update({
      points: 78,
      validatedByAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    mw1Entries(adminDb).doc(BOB_UID).update({
      points: 92,
      validatedByAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("leaderboards").doc("mw_1").set({
      matchweekNumber: 1,
      isValidated: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboards").doc("mw_1").set({
      matchweekNumber: 1,
      isValidated: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can still sync their Google displayName without altering official points
  await assertSucceeds(
    mw1Entries(aliceDb).doc(ALICE_UID).update({
      displayName: "Alice Tunisie",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Signed-in users can query/list Top leaderboard entries (descending by points)
  await assertSucceeds(mw1Entries(aliceDb).orderBy("points", "desc").limit(500).get());
  await assertSucceeds(aliceDb.collection("leaderboards").doc("mw_1").get());
  await assertSucceeds(adminDb.collection("leaderboards").doc("mw_30").collection("entries").doc(ALICE_UID).set({
    userId: ALICE_UID,
    displayName: "Alice Tunisie",
    matchweekNumber: 30,
    points: 64,
    validatedByAdmin: true,
    updatedAt: new Date(Date.now() - 100),
  }));
});

test("Per-club 6h match locks: admin-only config, EST unlocked vs CA locked (mirrors 16h/14h at 09h)", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "youssefsaidi0347@gmail.com", email_verified: true })
    .firestore();

  const nowMs = Date.now();
  const HOUR = 60 * 60 * 1000;
  // Mirrors: EST kickoff 16:00 (lock 10:00, +1h ahead -> UNLOCKED), CA kickoff 14:00 (lock 08:00, -1h past -> LOCKED)
  const clubLocksConfig = {
    kickoffs: {
      EST: new Date(nowMs + 7 * HOUR),
      CA: new Date(nowMs + 5 * HOUR),
      ESS: new Date(nowMs + 9 * HOUR),
    },
    locks: {
      EST: new Date(nowMs + 1 * HOUR),
      CA: new Date(nowMs - 1 * HOUR),
      ESS: new Date(nowMs + 3 * HOUR),
    },
    updatedAt: new Date(nowMs - 1000),
  };

  // Non-admin cannot write /app_config/club_locks
  await assertFails(unauthDb.collection("app_config").doc("club_locks").set(clubLocksConfig));
  await assertFails(aliceDb.collection("app_config").doc("club_locks").set(clubLocksConfig));

  // Verified admin writes config; public get allowed; list & delete denied
  await assertSucceeds(adminDb.collection("app_config").doc("club_locks").set(clubLocksConfig));
  await assertSucceeds(unauthDb.collection("app_config").doc("club_locks").get());
  await assertSucceeds(aliceDb.collection("app_config").doc("club_locks").get());
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(adminDb.collection("app_config").doc("club_locks").delete());

  // Setup Alice's team with EST (unlocked) and CA (locked) players
  const teamRef = aliceDb.collection("users").doc(ALICE_UID).collection("fantasy").doc("team");
  const initialMembersByClub = {
    CA: ["ca_def_01:1", "ca_mid_01:0"],
    ESS: ["ess_mid_01:1"],
    EST: ["est_fwd_01:1", "est_gk_01:1"],
  };
  await assertSucceeds(
    teamRef.set(
      validTeamPayload(ALICE_UID, {
        captainPlayerId: "est_fwd_01",
        captainClubCode: "EST",
        viceCaptainPlayerId: "ess_mid_01",
        viceCaptainClubCode: "ESS",
        members: [
          { playerId: "est_gk_01", isStarter: true, slotOrder: 0 },
          { playerId: "ca_def_01", isStarter: true, slotOrder: 1 },
          { playerId: "ess_mid_01", isStarter: true, slotOrder: 2 },
          { playerId: "est_fwd_01", isStarter: true, slotOrder: 3 },
          { playerId: "ca_mid_01", isStarter: false, slotOrder: 4 },
        ],
        membersByClub: initialMembersByClub,
      })
    )
  );

  // 1) Modifying ONLY EST (unlocked) succeeds while CA stays untouched
  await assertSucceeds(
    teamRef.update({
      members: [
        { playerId: "est_gk_01", isStarter: true, slotOrder: 0 },
        { playerId: "ca_def_01", isStarter: true, slotOrder: 1 },
        { playerId: "ess_mid_01", isStarter: true, slotOrder: 2 },
        { playerId: "est_fwd_01", isStarter: false, slotOrder: 3 },
        { playerId: "ca_mid_01", isStarter: false, slotOrder: 4 },
      ],
      membersByClub: {
        ...initialMembersByClub,
        EST: ["est_fwd_01:0", "est_gk_01:1"],
      },
      captainPlayerId: "ess_mid_01",
      captainClubCode: "ESS",
      updatedAt: new Date(nowMs - 500),
    })
  );

  // 2) Modifying CA (locked) fails
  await assertFails(
    teamRef.update({
      membersByClub: {
        CA: ["ca_def_01:0", "ca_mid_01:1"],
        ESS: ["ess_mid_01:1"],
        EST: ["est_fwd_01:0", "est_gk_01:1"],
      },
      updatedAt: new Date(nowMs - 400),
    })
  );

  // 3) Clearing or nulling membersByClub to bypass lock fails
  await assertFails(
    teamRef.update({
      membersByClub: {},
      updatedAt: new Date(nowMs - 300),
    })
  );
  await assertFails(
    teamRef.update({
      membersByClub: null,
      updatedAt: new Date(nowMs - 250),
    })
  );

  // 4) Moving captain or vice-captain to a CA (locked) player fails
  await assertFails(
    teamRef.update({
      captainPlayerId: "ca_def_01",
      captainClubCode: "CA",
      updatedAt: new Date(nowMs - 200),
    })
  );
  await assertFails(
    teamRef.update({
      viceCaptainPlayerId: "ca_def_01",
      viceCaptainClubCode: "CA",
      updatedAt: new Date(nowMs - 200),
    })
  );

  // 5) Transfers involving CA (out or in, or lowercase "ca") fail; omitting club codes fails
  const trCol = aliceDb.collection("users").doc(ALICE_UID).collection("transfers");
  await assertFails(
    trCol.doc("tr_ca_out").set({
      userId: ALICE_UID,
      outPlayerId: "ca_def_01",
      outPlayerName: "Joueur CA",
      outClubCode: "CA",
      inPlayerId: "ess_def_02",
      inPlayerName: "Joueur ESS",
      inClubCode: "ESS",
      matchweekNumber: 1,
      timestampMillis: nowMs - 1000,
      createdAt: new Date(nowMs - 1000),
    })
  );
  await assertFails(
    trCol.doc("tr_ca_in_lower").set({
      userId: ALICE_UID,
      outPlayerId: "est_fwd_01",
      outPlayerName: "Joueur EST",
      outClubCode: "EST",
      inPlayerId: "ca_fwd_09",
      inPlayerName: "Joueur CA",
      inClubCode: "ca",
      matchweekNumber: 1,
      timestampMillis: nowMs - 1000,
      createdAt: new Date(nowMs - 1000),
    })
  );
  await assertFails(
    trCol.doc("tr_missing_codes").set({
      userId: ALICE_UID,
      outPlayerId: "est_fwd_01",
      outPlayerName: "Joueur EST",
      inPlayerId: "ess_fwd_02",
      inPlayerName: "Joueur ESS",
      matchweekNumber: 1,
      timestampMillis: nowMs - 1000,
      createdAt: new Date(nowMs - 1000),
    })
  );

  // 6) Transfer between unlocked clubs (EST -> ESS) succeeds!
  await assertSucceeds(
    trCol.doc("tr_est_ess_ok").set({
      userId: ALICE_UID,
      outPlayerId: "est_fwd_01",
      outPlayerName: "Joueur EST",
      outClubCode: "EST",
      inPlayerId: "ess_fwd_02",
      inPlayerName: "Joueur ESS",
      inClubCode: "ESS",
      matchweekNumber: 1,
      timestampMillis: nowMs - 1000,
      createdAt: new Date(nowMs - 1000),
    })
  );
});

test("Player overrides allow public read, block non-admins/unverified-admins/delete/forbidden fields, and allow verified admin name+price updates", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const unverifiedAdminDb = testEnv
    .authenticatedContext("fake_admin", { email: "youssefsaidi0347@gmail.com", email_verified: false })
    .firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid", { email: "youssefsaidi0347@gmail.com", email_verified: true })
    .firestore();

  const validOverride = {
    name: "Ammar Abdelhak",
    shortName: "Abdelhak",
    priceTnd: 3000000,
    updatedAt: new Date(Date.now() - 1000),
    updatedBy: "admin_uid",
  };

  // Public & regular users can read (get & list)
  await assertSucceeds(unauthDb.collection("player_overrides").doc("ca_def_03").get());
  await assertSucceeds(unauthDb.collection("player_overrides").get());
  await assertSucceeds(aliceDb.collection("player_overrides").get());

  // Unauthenticated, regular user, and unverified admin are strictly denied
  await assertFails(unauthDb.collection("player_overrides").doc("ca_def_03").set(validOverride));
  await assertFails(
    aliceDb.collection("player_overrides").doc("ca_def_03").set({
      ...validOverride,
      updatedBy: ALICE_UID,
    })
  );
  await assertFails(
    unverifiedAdminDb.collection("player_overrides").doc("ca_def_03").set({
      ...validOverride,
      updatedBy: "fake_admin",
    })
  );

  // Even verified admin cannot inject forbidden fields (club, position, points, goals, budget, email)
  for (const [k, v] of [
    ["club", "EST"],
    ["clubCode", "EST"],
    ["position", "FWD"],
    ["fantasyPoints", 999],
    ["goals", 20],
    ["assists", 10],
    ["cleanSheets", 5],
    ["yellowCards", 0],
    ["email", "youssefsaidi0347@gmail.com"],
  ]) {
    await assertFails(
      adminDb.collection("player_overrides").doc("ca_def_03").set({
        ...validOverride,
        [k]: v,
      })
    );
  }

  // Invalid price bounds, step, type, name, updatedBy, or playerId are rejected
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, priceTnd: 1500000 })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, priceTnd: 12500000 })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, priceTnd: 3250000 })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, priceTnd: "3000000" })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, name: "A" })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, name: "X".repeat(81) })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, shortName: "" })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("ca_def_03").set({ ...validOverride, updatedBy: "spoof_uid" })
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("new_custom_player").set(validOverride)
  );
  await assertFails(
    adminDb.collection("player_overrides").doc("EST_GK_01").set(validOverride)
  );

  // Verified admin succeeds on valid create and update
  await assertSucceeds(adminDb.collection("player_overrides").doc("ca_def_03").set(validOverride));
  await assertSucceeds(
    adminDb.collection("player_overrides").doc("ca_def_03").update({
      name: "Ammar Abdelhak",
      shortName: "Abdelhak",
      priceTnd: 3500000,
      updatedAt: new Date(Date.now() - 500),
      updatedBy: "admin_uid",
    })
  );

  // Regular user cannot update or delete existing override
  await assertFails(
    aliceDb.collection("player_overrides").doc("ca_def_03").update({
      priceTnd: 2000000,
      updatedAt: new Date(Date.now() - 200),
      updatedBy: ALICE_UID,
    })
  );
  await assertFails(aliceDb.collection("player_overrides").doc("ca_def_03").delete());

  // Even verified admin cannot delete (protects saved teams & roster count)
  await assertFails(adminDb.collection("player_overrides").doc("ca_def_03").delete());

  // Public read returns updated override
  await assertSucceeds(unauthDb.collection("player_overrides").doc("ca_def_03").get());
});





