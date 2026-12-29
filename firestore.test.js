const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARENT_UID = "parent_uid_123";
const CHILD_UID = "child_uid_456";
const STRANGER_UID = "stranger_uid_789";
const FAMILY_ID = "fam_abc123";
const DEVICE_ID = "dev_child_01";
const PAIR_CODE = "JA48K2";
const PIN_HASH = "a".repeat(64);
const PIN_SALT = "salt_123456789012";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
}

function buildFamilyPayload(memberUids = [PARENT_UID]) {
  const ts = nowMinus(5000);
  return {
    name: "Keluarga Budi",
    ownerUid: PARENT_UID,
    parentUids: [PARENT_UID],
    memberUids,
    pairingCode: PAIR_CODE,
    pairingEnabled: true,
    pinHash: PIN_HASH,
    pinSalt: PIN_SALT,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildDevicePayload(memberUids = [PARENT_UID, CHILD_UID]) {
  const ts = nowMinus(4000);
  return {
    familyId: FAMILY_ID,
    ownerUid: PARENT_UID,
    childUid: CHILD_UID,
    parentUids: [PARENT_UID],
    memberUids,
    childName: "Raka",
    deviceModel: "Pixel 8a",
    dailyLimitMinutes: 120,
    bonusMinutesToday: 0,
    usedMinutesToday: 45,
    locked: false,
    lockReason: "",
    bedtimeStart: "21:00",
    bedtimeEnd: "06:30",
    bedtimeEnabled: true,
    studyStart: "15:00",
    studyEnd: "17:00",
    studyEnabled: true,
    apkApprovalRequired: true,
    safeBrowsingEnabled: true,
    blockedKeywords: ["judi", "dewasa"],
    batteryPercent: 82,
    lastLat: -6.2088,
    lastLng: 106.8456,
    locationLabel: "Sekitar Rumah",
    insideSafeZone: true,
    sosActive: false,
    usageStatsReady: true,
    locationReady: true,
    accessibilityReady: false,
    deviceAdminReady: false,
    mirrorReady: false,
    online: true,
    lastSeenAt: ts,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write families or pairingCodes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(unauthDb.collection("pairingCodes").doc(PAIR_CODE).get());
  await assertFails(unauthDb.collection("families").doc(FAMILY_ID).set(buildFamilyPayload()));
});

test("Parent creates family and pairing code; list requires memberUids filter", async () => {
  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const created = nowMinus(5000);

  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).set(buildFamilyPayload())
  );
  await assertSucceeds(
    parentDb.collection("pairingCodes").doc(PAIR_CODE).set({
      familyId: FAMILY_ID,
      ownerUid: PARENT_UID,
      familyName: "Keluarga Budi",
      active: true,
      createdAt: created,
    })
  );

  // Filtered query succeeds; unfiltered query fails; listing pairingCodes always fails
  await assertSucceeds(
    parentDb.collection("families").where("memberUids", "array-contains", PARENT_UID).get()
  );
  await assertFails(parentDb.collection("families").get());
  await assertFails(parentDb.collection("pairingCodes").get());

  // Reject @DocumentId `id` key inside written payload
  await assertFails(
    parentDb.collection("families").doc("fam_extra").set({
      ...buildFamilyPayload(),
      id: "fam_extra",
    })
  );
});

test("Child looks up pairing code, joins family, and registers device with mirror session", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID]));
    await db.collection("pairingCodes").doc(PAIR_CODE).set({
      familyId: FAMILY_ID,
      ownerUid: PARENT_UID,
      familyName: "Keluarga Budi",
      active: true,
      createdAt: nowMinus(5000),
    });
  });

  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  await assertSucceeds(childDb.collection("pairingCodes").doc(PAIR_CODE).get());

  // Join family by appending own UID
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).update({
      memberUids: [PARENT_UID, CHILD_UID],
      updatedAt: nowMinus(1000),
    })
  );

  // Child cannot hijack family name or PIN
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).update({
      name: "Hacked",
      updatedAt: nowMinus(1000),
    })
  );

  // Child creates device and mirror doc
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID).set(buildDevicePayload())
  );

  const ts = nowMinus(2000);
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("mirror").doc(DEVICE_ID).set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      permissionGranted: true,
      streaming: false,
      viewerActive: false,
      frameBase64: "",
      frameWidth: 0,
      frameHeight: 0,
      frameSeq: 0,
      statusMessage: "Menunggu orang tua membuka layar",
      ownerUid: PARENT_UID,
      childUid: CHILD_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read device or mirror
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  await assertFails(
    strangerDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID).get()
  );
  await assertFails(
    strangerDb.collection("families").doc(FAMILY_ID).collection("mirror").doc(DEVICE_ID).get()
  );
});

test("Parent controls lock/limits, child reports telemetry, and cross-role fields are blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
    await db.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID).set(buildDevicePayload());
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const devRefParent = parentDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID);
  const devRefChild = childDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID);

  // Parent pauses & adds bonus time
  await assertSucceeds(
    devRefParent.update({
      locked: true,
      lockReason: "Waktunya makan malam",
      bonusMinutesToday: 15,
      updatedAt: nowMinus(1000),
    })
  );

  // Child cannot unlock device or alter dailyLimitMinutes
  await assertFails(
    devRefChild.update({
      locked: false,
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    devRefChild.update({
      dailyLimitMinutes: 500,
      updatedAt: nowMinus(500),
    })
  );

  // Child updates battery & location telemetry
  await assertSucceeds(
    devRefChild.update({
      batteryPercent: 79,
      usedMinutesToday: 48,
      lastLat: -6.209,
      lastLng: 106.846,
      locationLabel: "Dekat Rumah",
      online: true,
      lastSeenAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    devRefChild.update({
      batteryPercent: 70,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("APK approval request lifecycle enforces parent-only resolution and terminal state locking", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const reqId = "req_apk_01";
  const ts = nowMinus(3000);

  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("requests").doc(reqId).set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      type: "APK_INSTALL",
      status: "PENDING",
      title: "Belajar Matematika",
      packageName: "com.edu.math",
      requestedMinutes: 0,
      reason: "Tugas dari guru",
      parentNote: "",
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child cannot self-approve
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).collection("requests").doc(reqId).update({
      status: "APPROVED",
      parentNote: "ok",
      updatedAt: nowMinus(1000),
    })
  );

  // Parent approves
  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("requests").doc(reqId).update({
      status: "APPROVED",
      parentNote: "Boleh dipasang",
      updatedAt: nowMinus(1000),
    })
  );

  // Terminal state lock: cannot flip back to REJECTED after APPROVED
  await assertFails(
    parentDb.collection("families").doc(FAMILY_ID).collection("requests").doc(reqId).update({
      status: "REJECTED",
      parentNote: "Batal",
      updatedAt: nowMinus(500),
    })
  );

  // List query aligned with rules
  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("requests")
      .where("memberUids", "array-contains", PARENT_UID).get()
  );
  await assertFails(
    parentDb.collection("families").doc(FAMILY_ID).collection("requests").get()
  );
});

test("Mirror viewer toggle by parent and frame publishing by child work cleanly", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowMinus(4000);
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
    await db.collection("families").doc(FAMILY_ID).collection("mirror").doc(DEVICE_ID).set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      permissionGranted: true,
      streaming: false,
      viewerActive: false,
      frameBase64: "",
      frameWidth: 0,
      frameHeight: 0,
      frameSeq: 0,
      statusMessage: "Siap",
      ownerUid: PARENT_UID,
      childUid: CHILD_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();

  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("mirror").doc(DEVICE_ID).update({
      viewerActive: true,
      statusMessage: "Orang tua sedang melihat layar",
      updatedAt: nowMinus(1000),
    })
  );

  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("mirror").doc(DEVICE_ID).update({
      streaming: true,
      frameBase64: "iVBORw0KGgo=",
      frameWidth: 360,
      frameHeight: 720,
      frameSeq: 1,
      statusMessage: "Streaming aktif",
      updatedAt: nowMinus(500),
    })
  );
});

test("Geofence, alerts, appRules, and usageLogs enforce ownership and memberUids filtering", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const ts = nowMinus(3000);

  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("geofences").doc("zone_home").set({
      familyId: FAMILY_ID,
      name: "Rumah",
      latitude: -6.2088,
      longitude: 106.8456,
      radiusMeters: 250,
      enabled: true,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child cannot create geofences
  await assertFails(
    childDb.collection("families").doc(FAMILY_ID).collection("geofences").doc("zone_hack").set({
      familyId: FAMILY_ID,
      name: "Fake",
      latitude: -6.2,
      longitude: 106.8,
      radiusMeters: 200,
      enabled: true,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child can emit SOS alert
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("alerts").doc("alert_sos_1").set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      type: "SOS",
      severity: "HIGH",
      title: "Sinyal Darurat SOS",
      message: "Raka menekan tombol SOS",
      acknowledged: false,
      latitude: -6.2088,
      longitude: 106.8456,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Parent acknowledges SOS alert
  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("alerts").doc("alert_sos_1").update({
      acknowledged: true,
      updatedAt: nowMinus(1000),
    })
  );

  // AppRule and UsageLog
  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("appRules").doc("rule_yt").set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      category: "VIDEO",
      limitMinutes: 45,
      usedMinutes: 20,
      blocked: false,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("usageLogs").doc("dev_child_01_2026-12-28").set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      dayKey: "2026-12-28",
      totalMinutes: 45,
      topAppsSummary: ["YouTube · 20 mnt", "Duolingo · 15 mnt"],
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Task-to-Earn missions enforce parent create/approve and child submit-only transitions", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const taskRefParent = parentDb.collection("families").doc(FAMILY_ID).collection("tasks").doc("task_01");
  const taskRefChild = childDb.collection("families").doc(FAMILY_ID).collection("tasks").doc("task_01");
  const ts = nowMinus(3000);

  // Child cannot create missions
  await assertFails(
    taskRefChild.set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      title: "Misi palsu",
      description: "",
      rewardMinutes: 60,
      status: "OPEN",
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Parent creates mission
  await assertSucceeds(
    taskRefParent.set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      title: "Bereskan kamar",
      description: "Rapikan tempat tidur dan meja belajar",
      rewardMinutes: 15,
      status: "OPEN",
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child cannot self-approve
  await assertFails(
    taskRefChild.update({
      status: "APPROVED",
      updatedAt: nowMinus(1000),
    })
  );

  // Child marks mission as SUBMITTED
  await assertSucceeds(
    taskRefChild.update({
      status: "SUBMITTED",
      updatedAt: nowMinus(1000),
    })
  );

  // Parent approves mission
  await assertSucceeds(
    taskRefParent.update({
      status: "APPROVED",
      updatedAt: nowMinus(500),
    })
  );

  // Filtered list succeeds; unfiltered list fails
  await assertSucceeds(
    parentDb.collection("families").doc(FAMILY_ID).collection("tasks")
      .where("memberUids", "array-contains", PARENT_UID).get()
  );
  await assertFails(
    parentDb.collection("families").doc(FAMILY_ID).collection("tasks").get()
  );
});

test("LocationLogs, weekend schedule, parentMessage, ringRequested guard, and new alert types", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set(buildFamilyPayload([PARENT_UID, CHILD_UID]));
    await db.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID).set(buildDevicePayload());
  });

  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const devParent = parentDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID);
  const devChild = childDb.collection("families").doc(FAMILY_ID).collection("devices").doc(DEVICE_ID);
  const ts = nowMinus(3000);

  // Parent updates weekend schedule, sends quick message, and triggers ring alarm
  await assertSucceeds(
    devParent.update({
      weekendScheduleEnabled: true,
      weekendLimitMinutes: 210,
      weekendBedtimeStart: "22:30",
      weekendBedtimeEnd: "08:00",
      parentMessage: "Waktunya makan malam!",
      parentMessageRead: false,
      ringRequested: true,
      updatedAt: nowMinus(1500),
    })
  );

  // Child marks message read and silences ringRequested=false
  await assertSucceeds(
    devChild.update({
      parentMessageRead: true,
      ringRequested: false,
      updatedAt: nowMinus(1000),
    })
  );

  // Child cannot trigger ringRequested=true
  await assertFails(
    devChild.update({
      ringRequested: true,
      updatedAt: nowMinus(500),
    })
  );

  // Child cannot overwrite weekend schedule
  await assertFails(
    devChild.update({
      weekendLimitMinutes: 400,
      updatedAt: nowMinus(500),
    })
  );

  // Child creates locationLog entry; only parent can delete it
  const logRefChild = childDb.collection("families").doc(FAMILY_ID).collection("locationLogs").doc("loc_01");
  const logRefParent = parentDb.collection("families").doc(FAMILY_ID).collection("locationLogs").doc("loc_01");
  await assertSucceeds(
    logRefChild.set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      eventLabel: "Masuk zona Rumah",
      zoneName: "Rumah",
      insideSafeZone: true,
      latitude: -6.2088,
      longitude: 106.8456,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(logRefChild.delete());
  await assertSucceeds(logRefParent.delete());

  // New alert enums: LOW_BATTERY and PERMISSION_OFF
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("alerts").doc("alert_bat_1").set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      type: "LOW_BATTERY",
      severity: "MEDIUM",
      title: "Baterai Lemah (14%)",
      message: "Segera isi daya HP anak.",
      acknowledged: false,
      latitude: -6.2088,
      longitude: 106.8456,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    childDb.collection("families").doc(FAMILY_ID).collection("alerts").doc("alert_perm_1").set({
      familyId: FAMILY_ID,
      deviceId: DEVICE_ID,
      childName: "Raka",
      type: "PERMISSION_OFF",
      severity: "HIGH",
      title: "Izin Dimatikan",
      message: "Aksesibilitas dinonaktifkan.",
      acknowledged: false,
      latitude: -6.2088,
      longitude: 106.8456,
      ownerUid: PARENT_UID,
      memberUids: [PARENT_UID, CHILD_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
