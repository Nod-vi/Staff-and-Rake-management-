const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DEPOT_ID = "ppio_main";
const ADMIN_UID = "vinod_admin_uid";
const SUP_UID = "sse_supervisor_uid";
const STOREMATE_UID = "storemate_uid";
const TECH_UID = "tech_uid";
const SHIFT_INCHARGE_UID = "shift_incharge_uid";

const serverTs = () => new Date(Date.now() - 1000);

function istDateOffset(dayOffset) {
  const istMs = Date.now() + 330 * 60 * 1000 + dayOffset * 24 * 60 * 60 * 1000;
  const d = new Date(istMs);
  const y = d.getUTCFullYear();
  const m = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "chinthawarvinod@gmail.com",
    email_verified: true,
  });
}

function supervisorContext() {
  return testEnv.authenticatedContext(SUP_UID, {
    email: "sse.depot@example.com",
    email_verified: true,
  });
}

function storemateContext() {
  return testEnv.authenticatedContext(STOREMATE_UID, {
    email: "storemate@example.com",
    email_verified: true,
  });
}

function techContext() {
  return testEnv.authenticatedContext(TECH_UID, {
    email: "tech@example.com",
    email_verified: true,
  });
}

function shiftInchargeContext() {
  return testEnv.authenticatedContext(SHIFT_INCHARGE_UID, {
    email: "shift.incharge@example.com",
    email_verified: true,
  });
}

async function seedSharedDepotBase() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const depot = db.collection("depots").doc(DEPOT_ID);
    const ts = new Date(Date.now() - 5000);

    await depot.collection("userRoles").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "chinthawarvinod@gmail.com",
      displayName: "Vinod Chinthawar",
      role: "ADMIN",
      staffId: "staff_4",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("userRoles").doc(SUP_UID).set({
      uid: SUP_UID,
      email: "sse.depot@example.com",
      displayName: "VENKATA KRISHNA",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("userRoles").doc(STOREMATE_UID).set({
      uid: STOREMATE_UID,
      email: "storemate@example.com",
      displayName: "Depot Storemate",
      role: "STOREMATE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("userRoles").doc(TECH_UID).set({
      uid: TECH_UID,
      email: "tech@example.com",
      displayName: "P. RAM KUMAR",
      role: "TECHNICIAN",
      staffId: "staff_7",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("userRoles").doc(SHIFT_INCHARGE_UID).set({
      uid: SHIFT_INCHARGE_UID,
      email: "shift.incharge@example.com",
      displayName: "Shift Incharge",
      role: "SHIFT_INCHARGE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });

    await depot.collection("staff").doc("staff_1").set({
      userId: DEPOT_ID,
      serialNo: 1,
      name: "VENKATA KRISHNA",
      designation: "SSE",
      competency: "NONE",
      stationDuty: false,
      shedDuty: false,
      weeklyRestDay: "NONE",
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("staff").doc("staff_3").set({
      userId: DEPOT_ID,
      serialNo: 3,
      name: "Y. SAI KRISHNA",
      designation: "JE",
      competency: "NONE",
      stationDuty: false,
      shedDuty: false,
      weeklyRestDay: "NONE",
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("staff").doc("staff_7").set({
      userId: DEPOT_ID,
      serialNo: 7,
      name: "P. RAM KUMAR",
      designation: "SR_TECH",
      competency: "NONE",
      stationDuty: true,
      shedDuty: false,
      weeklyRestDay: "SUNDAY",
      createdAt: ts,
      updatedAt: ts,
    });
    await depot.collection("staff").doc("staff_29").set({
      userId: DEPOT_ID,
      serialNo: 29,
      name: "G. RAJESH",
      designation: "KHP",
      competency: "POINTSMAN",
      stationDuty: true,
      shedDuty: true,
      weeklyRestDay: "MONDAY",
      createdAt: ts,
      updatedAt: ts,
    });
  });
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

test("Unauthenticated access is denied across shared depot collections", async () => {
  await seedSharedDepotBase();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const depot = unauthDb.collection("depots").doc(DEPOT_ID);
  await assertFails(depot.collection("staff").get());
  await assertFails(depot.collection("assignments").get());
  await assertFails(depot.collection("dutyDrafts").get());
  await assertFails(depot.collection("leaves").get());
});

test("Brand-new signed-in user can read own non-existent userRoles, userCredentials, and roleInvites docs during sign-in", async () => {
  const freshUid = "freshUserUid1234567890abcd";
  const freshEmail = "new.staff@gmail.com";
  const freshDepot = testEnv.authenticatedContext(freshUid, {
    email: freshEmail,
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);

  await assertSucceeds(freshDepot.collection("userRoles").doc(freshUid).get());
  await assertSucceeds(freshDepot.collection("userCredentials").doc(freshUid).get());
  await assertSucceeds(freshDepot.collection("roleInvites").doc(freshEmail).get());
  await assertFails(freshDepot.collection("userRoles").doc("someone_else").get());
  await assertFails(freshDepot.collection("userCredentials").doc("someone_else").get());
  await assertFails(freshDepot.collection("roleInvites").doc("someone.else@gmail.com").get());
});

test("User role registration defaults to TECHNICIAN, blocks self-escalation & email spoofing, allows Admin assignment", async () => {
  const depotAdmin = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  // Spoofed unverified admin email cannot claim ADMIN
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "chinthawarvinod@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("depots").doc(DEPOT_ID).collection("userRoles").doc("spoof_uid").set({
      uid: "spoof_uid",
      email: "chinthawarvinod@gmail.com",
      displayName: "Spoofer",
      role: "ADMIN",
      staffId: "",
      updatedByUid: "spoof_uid",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Verified bootstrap Admin can register himself as ADMIN
  await assertSucceeds(
    depotAdmin.collection("userRoles").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "chinthawarvinod@gmail.com",
      displayName: "Vinod Chinthawar",
      role: "ADMIN",
      staffId: "staff_4",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Uninvited new user CANNOT self-register even as TECHNICIAN (must be created by Admin first)
  const newcomerDb = testEnv.authenticatedContext("new_user", {
    email: "new@example.com",
    email_verified: true,
  }).firestore();
  const newcomerDepot = newcomerDb.collection("depots").doc(DEPOT_ID);
  const newcomerRoles = newcomerDepot.collection("userRoles");

  await assertFails(
    newcomerRoles.doc("new_user").set({
      uid: "new_user",
      email: "new@example.com",
      displayName: "New User",
      role: "SUPERVISOR",
      staffId: "",
      updatedByUid: "new_user",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertFails(
    newcomerRoles.doc("new_user").set({
      uid: "new_user",
      email: "new@example.com",
      displayName: "New User",
      role: "TECHNICIAN",
      staffId: "",
      updatedByUid: "new_user",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Uninvited user also cannot reserve usernames or create credentials
  await assertFails(
    newcomerDepot.collection("usernames").doc("uninvited_user").set({
      username: "uninvited_user",
      uid: "new_user",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newcomerDepot.collection("userCredentials").doc("new_user").set({
      uid: "new_user",
      username: "uninvited_user",
      email: "new@example.com",
      passwordSalt: "c2FsdF8xMjM0NTY3ODkwMTIzNDU2",
      passwordHash: "aGFzaF8xMjM0NTY3ODkwMTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM=",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Once Admin creates the account via roleInvites, the user can register with their assigned role (not a higher one)
  await assertSucceeds(
    depotAdmin.collection("roleInvites").doc("new@example.com").set({
      email: "new@example.com",
      displayName: "New User",
      role: "TECHNICIAN",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertFails(
    newcomerRoles.doc("new_user").set({
      uid: "new_user",
      email: "new@example.com",
      displayName: "New User",
      role: "SUPERVISOR",
      staffId: "",
      updatedByUid: "new_user",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    newcomerRoles.doc("new_user").set({
      uid: "new_user",
      email: "new@example.com",
      displayName: "New User",
      role: "TECHNICIAN",
      staffId: "",
      updatedByUid: "new_user",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Non-admin cannot list other users' PII email profiles or escalate their own role
  await assertFails(newcomerRoles.get());
  await assertFails(
    newcomerRoles.doc("new_user").update({
      role: "STOREMATE",
      updatedAt: serverTs(),
    })
  );

  // Admin can list users, promote new_user to STOREMATE, and create a user with username
  await assertSucceeds(depotAdmin.collection("userRoles").get());
  await assertSucceeds(
    depotAdmin.collection("userRoles").doc("new_user").update({
      role: "STOREMATE",
      staffId: "staff_29",
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    depotAdmin.collection("userRoles").doc("user_created_1").set({
      uid: "user_created_1",
      username: "ravi_store",
      email: "ravi@example.com",
      displayName: "Ravi Kumar",
      role: "STOREMATE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("Technician has read access, cannot write duties/leaves directly, and can apply PENDING leave forwarded to SSE only", async () => {
  await seedSharedDepotBase();
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);

  // Can read shared staff & assignments
  await assertSucceeds(techDepot.collection("staff").get());
  await assertSucceeds(techDepot.collection("assignments").get());

  // Cannot assign duties or submit duty drafts
  await assertFails(
    techDepot.collection("assignments").doc("2026-11-18_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-18",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      approvedLocked: false,
      approvedByName: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("dutyDrafts").doc("draft_1").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-11-18",
      status: "PENDING",
      submittedByUid: TECH_UID,
      submittedByName: "P. RAM KUMAR",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [{ slotId: "2026-11-18_SHIFT_06_14_SHED_0", staffId: "staff_29" }],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Cannot create directly APPROVED leave
  await assertFails(
    techDepot.collection("leaves").doc("leave_bad_approved").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: "2026-11-19",
      endDate: "2026-11-20",
      status: "APPROVED",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "Self approve attempt",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Cannot forward leave to JE (staff_3); must be SSE Only
  await assertFails(
    techDepot.collection("leaves").doc("leave_bad_je").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: "2026-11-19",
      endDate: "2026-11-20",
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_3",
      forwardedToName: "Y. SAI KRISHNA",
      reviewedByName: "",
      notes: "JE target invalid",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Valid PENDING leave forwarded to SSE (staff_1 VENKATA KRISHNA) succeeds
  await assertSucceeds(
    techDepot.collection("leaves").doc("leave_ok_sse").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: istDateOffset(2),
      endDate: istDateOffset(3),
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "Family emergency",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician cannot approve their own leave; Supervisor can approve it
  await assertFails(
    techDepot.collection("leaves").doc("leave_ok_sse").update({
      status: "APPROVED",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    supDepot.collection("leaves").doc("leave_ok_sse").update({
      status: "APPROVED",
      reviewedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );
});

test("Storemate submits dutyDraft for Supervisor approval; after approval & lock, Storemate cannot alter but Supervisor can", async () => {
  await seedSharedDepotBase();
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  // Storemate cannot write directly to shared assignments DB
  await assertFails(
    storeDepot.collection("assignments").doc("2026-11-18_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-18",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      approvedLocked: false,
      approvedByName: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Storemate submits a PENDING dutyDraft for 2026-11-18
  await assertSucceeds(
    storeDepot.collection("dutyDrafts").doc("draft_2026_11_18").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-11-18",
      status: "PENDING",
      submittedByUid: STOREMATE_UID,
      submittedByName: "Depot Storemate",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [
        {
          slotId: "2026-11-18_SHIFT_06_14_SHED_0",
          date: "2026-11-18",
          shiftType: "SHIFT_06_14",
          dutyArea: "SHED",
          roleType: "POINTSMAN",
          slotIndex: 0,
          staffId: "staff_29",
          staffName: "G. RAJESH",
        },
      ],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor approves draft, publishes assignment to DB (visible to everyone), and locks date
  await assertSucceeds(
    supDepot.collection("assignments").doc("2026-11-18_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-18",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      approvedLocked: true,
      approvedByName: "VENKATA KRISHNA",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    supDepot.collection("dutyDrafts").doc("draft_2026_11_18").update({
      status: "APPROVED",
      reviewedByUid: SUP_UID,
      reviewedByName: "VENKATA KRISHNA",
      reviewNotes: "Approved",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    supDepot.collection("dutyLocks").doc("2026-11-18").set({
      dutyDate: "2026-11-18",
      lockedByUid: SUP_UID,
      lockedByName: "VENKATA KRISHNA",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician sees the shared assignment
  const techSnap = await assertSucceeds(techDepot.collection("assignments").get());
  if (techSnap.size !== 1) throw new Error("Expected Technician to read published assignment");

  // Once approved & locked, Storemate CANNOT alter the approved draft OR submit a new draft for 2026-11-18
  await assertFails(
    storeDepot.collection("dutyDrafts").doc("draft_2026_11_18").update({
      proposedSlots: [{ slotId: "x", staffId: "staff_7" }],
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    storeDepot.collection("dutyDrafts").doc("draft_2026_11_18_v2").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-11-18",
      status: "PENDING",
      submittedByUid: STOREMATE_UID,
      submittedByName: "Depot Storemate",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [{ slotId: "2026-11-18_SHIFT_06_14_SHED_0", staffId: "staff_7" }],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor CAN still directly change existing assigned duties even when locked
  await assertSucceeds(
    supDepot.collection("assignments").doc("2026-11-18_SHIFT_06_14_SHED_0").update({
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      updatedAt: serverTs(),
    })
  );
});

test("Supervisor cannot manage staff profiles or user roles; Admin can add/edit/delete staff", async () => {
  await seedSharedDepotBase();
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  // Supervisor cannot add staff or edit user roles
  await assertFails(
    supDepot.collection("staff").doc("staff_40").set({
      userId: DEPOT_ID,
      serialNo: 40,
      name: "UNAUTHORIZED",
      designation: "KHP",
      competency: "NONE",
      stationDuty: false,
      shedDuty: true,
      weeklyRestDay: "NONE",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("userRoles").doc(TECH_UID).update({
      role: "SUPERVISOR",
      updatedAt: serverTs(),
    })
  );

  // Supervisor CAN update weeklyRestDay
  await assertSucceeds(
    supDepot.collection("staff").doc("staff_7").update({
      weeklyRestDay: "FRIDAY",
      updatedAt: serverTs(),
    })
  );

  // Admin can add, edit, and remove staff
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_40").set({
      userId: DEPOT_ID,
      serialNo: 40,
      name: "S. ARJUN",
      designation: "TECH_II",
      competency: "NONE",
      stationDuty: true,
      shedDuty: true,
      weeklyRestDay: "WEDNESDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_40").update({
      name: "S. ARJUN RAO",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(adminDepot.collection("staff").doc("staff_40").delete());
});

test("Admin roleInvites allow cross-device Google Sign-In role claiming while blocking spoofing and cross-user reads", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const invitedEmail = "rahul.sse@gmail.com";

  // Unauthenticated cannot read or write roleInvites
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  await assertFails(unauthDepot.collection("roleInvites").doc(invitedEmail).get());

  // Non-admin cannot create or list roleInvites
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  await assertFails(supDepot.collection("roleInvites").get());
  await assertFails(
    supDepot.collection("roleInvites").doc(invitedEmail).set({
      email: invitedEmail,
      username: "rahul",
      displayName: "RAHUL SSE",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: SUP_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin creates role invite for Phone 2's Google email
  await assertSucceeds(
    adminDepot.collection("roleInvites").doc(invitedEmail).set({
      email: invitedEmail,
      username: "rahul",
      displayName: "RAHUL SSE",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Other user cannot read Rahul's invite
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  await assertFails(techDepot.collection("roleInvites").doc(invitedEmail).get());

  // Unverified email spoofing cannot read invite or claim SUPERVISOR
  const unverifiedDepot = testEnv.authenticatedContext("spoof_rahul", {
    email: invitedEmail,
    email_verified: false,
  }).firestore().collection("depots").doc(DEPOT_ID);
  await assertFails(unverifiedDepot.collection("roleInvites").doc(invitedEmail).get());
  await assertFails(
    unverifiedDepot.collection("userRoles").doc("spoof_rahul").set({
      uid: "spoof_rahul",
      username: "rahul",
      email: invitedEmail,
      displayName: "RAHUL SSE",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: "spoof_rahul",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Verified Phone 2 user can read their own invite, CANNOT escalate to ADMIN, and CAN claim exact SUPERVISOR + staffId
  const rahulDepot = testEnv.authenticatedContext("rahul_google_uid", {
    email: "Rahul.SSE@gmail.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);

  await assertSucceeds(rahulDepot.collection("roleInvites").doc(invitedEmail).get());

  await assertFails(
    rahulDepot.collection("userRoles").doc("rahul_google_uid").set({
      uid: "rahul_google_uid",
      username: "rahul",
      email: invitedEmail,
      displayName: "RAHUL SSE",
      role: "ADMIN",
      staffId: "staff_1",
      updatedByUid: "rahul_google_uid",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    rahulDepot.collection("userRoles").doc("rahul_google_uid").set({
      uid: "rahul_google_uid",
      username: "rahul",
      email: invitedEmail,
      displayName: "RAHUL SSE",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: "rahul_google_uid",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin later updates invite to STOREMATE; user can sync their own userRoles doc to match verified invite
  await assertSucceeds(
    adminDepot.collection("roleInvites").doc(invitedEmail).update({
      role: "STOREMATE",
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(
    rahulDepot.collection("userRoles").doc("rahul_google_uid").update({
      role: "STOREMATE",
      staffId: "staff_1",
      displayName: "RAHUL SSE",
      username: "rahul",
      email: invitedEmail,
      updatedAt: serverTs(),
    })
  );
});

test("Depot settings config is Admin-writable only and readable by signed-in depot users", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  // Unauthenticated cannot read or write settings
  await assertFails(unauthDepot.collection("settings").doc("config").get());

  // Non-admin cannot create settings
  await assertFails(
    supDepot.collection("settings").doc("config").set({
      allowTechnicianShare: false,
      updatedByUid: SUP_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      updatedByUid: TECH_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin can create settings config
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: false,
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Signed-in Technician & Supervisor can read config, cannot list or update or delete it
  await assertSucceeds(techDepot.collection("settings").doc("config").get());
  await assertSucceeds(supDepot.collection("settings").doc("config").get());
  await assertFails(techDepot.collection("settings").get());
  await assertFails(
    techDepot.collection("settings").doc("config").update({
      allowTechnicianShare: true,
      updatedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );

  // Supervisor can update Shunter visibility/export toggles, but CANNOT change allowTechnicianShare
  await assertSucceeds(
    supDepot.collection("settings").doc("config").update({
      showShunterForTechnicians: true,
      includeShunterInExport: true,
      updatedByUid: SUP_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("settings").doc("config").update({
      allowTechnicianShare: true,
      updatedByUid: SUP_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin can toggle allowTechnicianShare and Shunter flags, cannot delete
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      allowTechnicianShare: true,
      showShunterForTechnicians: false,
      includeShunterInExport: false,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(adminDepot.collection("settings").doc("config").delete());
});

test("LAP/LHAP leave types work; Technician can self-update LAP once, then requires Supervisor/Admin approval", async () => {
  await seedSharedDepotBase();
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);

  // Technician can apply LAP and LHAP pending leaves forwarded to SSE
  await assertSucceeds(
    techDepot.collection("leaves").doc("leave_lap_1").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "LAP",
      startDate: "2026-11-22",
      endDate: "2026-11-24",
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "LAP request",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    techDepot.collection("leaves").doc("leave_lhap_1").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "LHAP",
      startDate: "2026-11-26",
      endDate: "2026-11-27",
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "Medical LHAP",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician CANNOT create a leaveAccount for another staff member (staff_29)
  await assertFails(
    techDepot.collection("leaveAccounts").doc("staff_29").set({
      staffId: "staff_29",
      staffName: "G. RAJESH",
      baseYear: 2026,
      lapOpeningBalance: 120,
      lhapOpeningBalance: 20,
      lapSelfUpdated: true,
      pendingLapBalance: 0,
      pendingLapYear: 0,
      pendingLapReason: "",
      pendingLapStatus: "NONE",
      pendingLapRequestedByUid: "",
      pendingLapReviewedByName: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician CAN perform their ONE-TIME direct LAP self-update on their own linked staff_7
  await assertSucceeds(
    techDepot.collection("leaveAccounts").doc("staff_7").set({
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      baseYear: 2026,
      lapOpeningBalance: 145,
      lhapOpeningBalance: 20,
      lapSelfUpdated: true,
      pendingLapBalance: 0,
      pendingLapYear: 0,
      pendingLapReason: "",
      pendingLapStatus: "NONE",
      pendingLapRequestedByUid: "",
      pendingLapReviewedByName: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician CANNOT directly overwrite lapOpeningBalance a 2nd time!
  await assertFails(
    techDepot.collection("leaveAccounts").doc("staff_7").update({
      lapOpeningBalance: 160,
      updatedAt: serverTs(),
    })
  );

  // Technician CAN submit a PENDING LAP correction request with a reason
  await assertSucceeds(
    techDepot.collection("leaveAccounts").doc("staff_7").update({
      staffName: "P. RAM KUMAR",
      pendingLapBalance: 155,
      pendingLapYear: 2026,
      pendingLapReason: "Typo on first entry, service register shows 155",
      pendingLapStatus: "PENDING",
      pendingLapRequestedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );

  // Supervisor CAN approve the pending LAP correction and update lapOpeningBalance
  await assertSucceeds(
    supDepot.collection("leaveAccounts").doc("staff_7").update({
      baseYear: 2026,
      lapOpeningBalance: 155,
      pendingLapStatus: "APPROVED",
      pendingLapReviewedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );
});

test("Duty relief permissions are strictly visible and writable ONLY to Supervisor and Admin", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const validPayload = {
    userId: DEPOT_ID,
    staffId: "staff_7",
    staffName: "P. RAM KUMAR",
    date: "2026-11-22",
    shiftType: "SHIFT_06_14",
    hours: 2.5,
    reliefType: "EARLY_RELIEF",
    reason: "Medical appointment",
    grantedByUid: SUP_UID,
    grantedByName: "VENKATA KRISHNA",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Unauthenticated, Technician, and Storemate CANNOT read or create dutyPermissions
  await assertFails(unauthDepot.collection("dutyPermissions").get());
  await assertFails(techDepot.collection("dutyPermissions").get());
  await assertFails(storeDepot.collection("dutyPermissions").get());
  await assertFails(techDepot.collection("dutyPermissions").doc("perm_tech").set(validPayload));
  await assertFails(storeDepot.collection("dutyPermissions").doc("perm_store").set(validPayload));

  // Invalid hours (0 or >12) are rejected even for Supervisor
  await assertFails(
    supDepot.collection("dutyPermissions").doc("perm_bad_zero").set({
      ...validPayload,
      hours: 0,
    })
  );
  await assertFails(
    supDepot.collection("dutyPermissions").doc("perm_bad_high").set({
      ...validPayload,
      hours: 15,
    })
  );

  // Supervisor CAN create, read, and update dutyPermissions
  await assertSucceeds(supDepot.collection("dutyPermissions").doc("perm_1").set(validPayload));
  await assertSucceeds(supDepot.collection("dutyPermissions").get());
  await assertSucceeds(
    supDepot.collection("dutyPermissions").doc("perm_1").update({
      hours: 3,
      reason: "Extended medical relief",
      updatedAt: serverTs(),
    })
  );

  // Technician & Storemate still CANNOT read or delete the created permission doc
  await assertFails(techDepot.collection("dutyPermissions").doc("perm_1").get());
  await assertFails(storeDepot.collection("dutyPermissions").doc("perm_1").get());
  await assertFails(techDepot.collection("dutyPermissions").doc("perm_1").delete());

  // Admin CAN read and delete dutyPermissions
  await assertSucceeds(adminDepot.collection("dutyPermissions").doc("perm_1").get());
  await assertSucceeds(adminDepot.collection("dutyPermissions").doc("perm_1").delete());
});

test("TRAINING leave type and staff trainingDueDate updates enforce role and schema validation", async () => {
  await seedSharedDepotBase();
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  // Technician can apply PENDING TRAINING leave forwarded to SSE
  await assertSucceeds(
    techDepot.collection("leaves").doc("leave_trg_tech").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "TRAINING",
      startDate: "2026-12-20",
      endDate: "2026-12-24",
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "Periodic Technical Refresher",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor can approve the TRAINING leave
  await assertSucceeds(
    supDepot.collection("leaves").doc("leave_trg_tech").update({
      status: "APPROVED",
      reviewedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );

  // Technician & Storemate CANNOT set trainingDueDate on staff records
  await assertFails(
    techDepot.collection("staff").doc("staff_7").update({
      trainingDueDate: "2026-12-15",
      trainingCourse: "Safety / PME",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    storeDepot.collection("staff").doc("staff_7").update({
      trainingDueDate: "2026-12-15",
      trainingCourse: "Safety / PME",
      updatedAt: serverTs(),
    })
  );

  // Invalid date format is rejected even for Supervisor
  await assertFails(
    supDepot.collection("staff").doc("staff_7").update({
      trainingDueDate: "15-12-2026",
      trainingCourse: "Safety / PME",
      updatedAt: serverTs(),
    })
  );

  // Supervisor CAN set and update trainingDueDate & trainingCourse
  await assertSucceeds(
    supDepot.collection("staff").doc("staff_7").update({
      trainingDueDate: "2026-12-15",
      trainingCourse: "Technical Refresher",
      updatedAt: serverTs(),
    })
  );

  // Admin CAN clear trainingDueDate & trainingCourse (empty strings allowed)
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_7").update({
      trainingDueDate: "",
      trainingCourse: "",
      updatedAt: serverTs(),
    })
  );
});

test("SHIFT_INCHARGE has ONLY Permission Manager write access and staff optional phoneNumber is validated", async () => {
  await seedSharedDepotBase();
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  // ShiftIncharge CAN read staff & assignments (needed for Live Dashboard)
  await assertSucceeds(siDepot.collection("staff").get());
  await assertSucceeds(siDepot.collection("assignments").get());

  // ShiftIncharge CAN create, read, update, and delete dutyPermissions
  const permPayload = {
    userId: DEPOT_ID,
    staffId: "staff_7",
    staffName: "P. RAM KUMAR",
    date: "2026-11-22",
    shiftType: "SHIFT_06_14",
    hours: 2,
    reliefType: "EARLY_RELIEF",
    reason: "Shift relief approved",
    grantedByUid: SHIFT_INCHARGE_UID,
    grantedByName: "Shift Incharge",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };
  await assertSucceeds(siDepot.collection("dutyPermissions").doc("perm_si").set(permPayload));
  await assertSucceeds(siDepot.collection("dutyPermissions").get());
  await assertSucceeds(
    siDepot.collection("dutyPermissions").doc("perm_si").update({
      hours: 1.5,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(siDepot.collection("dutyPermissions").doc("perm_si").delete());

  // ShiftIncharge CANNOT assign duties, create drafts, apply/approve leaves, or edit staff
  await assertFails(
    siDepot.collection("assignments").doc("asgn_si").set({
      userId: DEPOT_ID,
      date: "2026-11-22",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "GENERAL_DUTY",
      slotIndex: 0,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("dutyDrafts").doc("draft_si").set({
      userId: DEPOT_ID,
      date: "2026-11-22",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "GENERAL_DUTY",
      slotIndex: 0,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      submittedByUid: SHIFT_INCHARGE_UID,
      submittedByName: "Shift Incharge",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("leaves").doc("leave_si").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: "2026-11-23",
      endDate: "2026-11-23",
      status: "PENDING",
      appliedByUid: SHIFT_INCHARGE_UID,
      appliedByName: "Shift Incharge",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("staff").doc("staff_7").update({
      phoneNumber: "9848012345",
      updatedAt: serverTs(),
    })
  );

  // Admin CAN save optional phoneNumber and secondaryPhoneNumber on any staff (overlong values rejected)
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_7").update({
      phoneNumber: "9848012345",
      secondaryPhoneNumber: "9123456789",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    adminDepot.collection("staff").doc("staff_7").update({
      phoneNumber: "1234567890123456789012345",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    adminDepot.collection("staff").doc("staff_7").update({
      secondaryPhoneNumber: "1234567890123456789012345",
      updatedAt: serverTs(),
    })
  );
});

test("SHUNTER designation and roleType are allowed for regular and General Shift assignments by Supervisor/Admin only", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  // Admin can create a staff member with SHUNTER designation
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_shunter_1").set({
      userId: DEPOT_ID,
      serialNo: 39,
      name: "K. SHUNTER TEST",
      designation: "SHUNTER",
      competency: "NONE",
      stationDuty: false,
      shedDuty: true,
      weeklyRestDay: "SUNDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin can create a staff member with ACT_APPRENTICE designation
  await assertSucceeds(
    adminDepot.collection("staff").doc("staff_apprentice_1").set({
      userId: DEPOT_ID,
      serialNo: 40,
      name: "R. APPRENTICE TEST",
      designation: "ACT_APPRENTICE",
      competency: "NONE",
      stationDuty: false,
      shedDuty: true,
      weeklyRestDay: "SUNDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor can assign Shunter in regular shift (slotIndex 6)
  await assertSucceeds(
    supDepot.collection("assignments").doc("2026-11-22_SHIFT_06_14_SHED_6").set({
      userId: DEPOT_ID,
      date: "2026-11-22",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "SHUNTER",
      slotIndex: 6,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor can assign Shunter in General Shift 08/17 (slotIndex 6)
  await assertSucceeds(
    supDepot.collection("assignments").doc("2026-11-22_SHIFT_08_17_SHED_6").set({
      userId: DEPOT_ID,
      date: "2026-11-22",
      shiftType: "SHIFT_08_17",
      dutyArea: "SHED",
      roleType: "SHUNTER",
      slotIndex: 6,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // ShiftIncharge & Technician cannot assign Shunter or toggle settings
  await assertFails(
    siDepot.collection("assignments").doc("2026-11-23_SHIFT_06_14_SHED_6").set({
      userId: DEPOT_ID,
      date: "2026-11-23",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "SHUNTER",
      slotIndex: 6,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: true,
      includeShunterInExport: true,
      updatedByUid: SHIFT_INCHARGE_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: true,
      includeShunterInExport: false,
      updatedByUid: TECH_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor can bootstrap settings/config when toggling Shunter (with allowTechnicianShare == true)
  await assertSucceeds(
    supDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: false,
      includeShunterInExport: true,
      updatedByUid: SUP_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("importantContacts: Admin-only create/update/delete, ShiftIncharge/Supervisor/Admin read-only, Technician/Storemate denied", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  const validContact = {
    userId: DEPOT_ID,
    label: "RRI KZJ",
    phoneNumber: "7815913694",
    category: "Signal / RRI",
    sortOrder: 1,
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Non-admin roles cannot create important contacts
  await assertFails(supDepot.collection("importantContacts").doc("rri_kzj").set(validContact));
  await assertFails(siDepot.collection("importantContacts").doc("rri_kzj").set(validContact));
  await assertFails(storeDepot.collection("importantContacts").doc("rri_kzj").set(validContact));
  await assertFails(techDepot.collection("importantContacts").doc("rri_kzj").set(validContact));

  // Admin cannot create invalid contact payloads (empty label, too-short/too-long phone)
  await assertFails(
    adminDepot.collection("importantContacts").doc("bad_label").set({
      ...validContact,
      label: "",
    })
  );
  await assertFails(
    adminDepot.collection("importantContacts").doc("bad_phone").set({
      ...validContact,
      phoneNumber: "123456789012345678901",
    })
  );

  // Admin can create an important contact and mark settings/config importantContactsInitialized
  await assertSucceeds(adminDepot.collection("importantContacts").doc("rri_kzj").set(validContact));
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: false,
      includeShunterInExport: false,
      importantContactsInitialized: true,
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor & ShiftIncharge CAN read (list & get) importantContacts
  await assertSucceeds(supDepot.collection("importantContacts").get());
  await assertSucceeds(supDepot.collection("importantContacts").doc("rri_kzj").get());
  await assertSucceeds(siDepot.collection("importantContacts").get());
  await assertSucceeds(siDepot.collection("importantContacts").doc("rri_kzj").get());

  // Technician & Storemate CANNOT read importantContacts
  await assertFails(techDepot.collection("importantContacts").get());
  await assertFails(techDepot.collection("importantContacts").doc("rri_kzj").get());
  await assertFails(storeDepot.collection("importantContacts").get());
  await assertFails(storeDepot.collection("importantContacts").doc("rri_kzj").get());

  // Supervisor & ShiftIncharge CANNOT update or delete importantContacts, nor alter importantContactsInitialized
  await assertFails(
    supDepot.collection("importantContacts").doc("rri_kzj").update({
      label: "HACKED",
      updatedAt: serverTs(),
    })
  );
  await assertFails(supDepot.collection("importantContacts").doc("rri_kzj").delete());
  await assertFails(siDepot.collection("importantContacts").doc("rri_kzj").delete());
  await assertFails(
    supDepot.collection("settings").doc("config").update({
      importantContactsInitialized: false,
      updatedByUid: SUP_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin CAN update and delete importantContacts
  await assertSucceeds(
    adminDepot.collection("importantContacts").doc("rri_kzj").update({
      label: "RRI KZJ CONTROL",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(adminDepot.collection("importantContacts").doc("rri_kzj").delete());
});

test("Online registration enforces unique usernames, strict owner-only userCredentials, and linked staff phone sync", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const newUserA = testEnv.authenticatedContext("reg_user_a", {
    email: "user.a@gmail.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);
  const newUserB = testEnv.authenticatedContext("reg_user_b", {
    email: "user.b@gmail.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);

  // Admin creates User A & User B accounts via roleInvites (with default mustChangePassword: true) before they can register
  await assertSucceeds(
    adminDepot.collection("roleInvites").doc("user.a@gmail.com").set({
      email: "user.a@gmail.com",
      displayName: "P. RAM KUMAR",
      role: "TECHNICIAN",
      staffId: "staff_7",
      mustChangePassword: true,
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("roleInvites").doc("user.b@gmail.com").set({
      email: "user.b@gmail.com",
      displayName: "User B",
      role: "TECHNICIAN",
      staffId: "",
      mustChangePassword: true,
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // User A reserves username 'ram_kumar'
  await assertSucceeds(
    newUserA.collection("usernames").doc("ram_kumar").set({
      username: "ram_kumar",
      uid: "reg_user_a",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Listing usernames is denied (anti-enumeration), but single-doc availability lookup succeeds
  await assertFails(newUserB.collection("usernames").get());
  await assertSucceeds(newUserB.collection("usernames").doc("ram_kumar").get());

  // User B CANNOT claim or overwrite already-existing username 'ram_kumar' or delete User A's claim
  await assertFails(
    newUserB.collection("usernames").doc("ram_kumar").set({
      username: "ram_kumar",
      uid: "reg_user_b",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(newUserB.collection("usernames").doc("ram_kumar").delete());

  // User A completes registered profile with staff link, phone numbers, and mustChangePassword = false
  await assertSucceeds(
    newUserA.collection("userRoles").doc("reg_user_a").set({
      uid: "reg_user_a",
      username: "ram_kumar",
      email: "user.a@gmail.com",
      displayName: "P. RAM KUMAR",
      role: "TECHNICIAN",
      staffId: "staff_7",
      phoneNumber: "9848011223",
      secondaryPhoneNumber: "9123450099",
      registered: true,
      mustChangePassword: false,
      updatedByUid: "reg_user_a",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // User A saves own PBKDF2 password credential with mustChangePassword = false
  await assertSucceeds(
    newUserA.collection("userCredentials").doc("reg_user_a").set({
      uid: "reg_user_a",
      username: "ram_kumar",
      email: "user.a@gmail.com",
      passwordSalt: "c2FsdF8xMjM0NTY3ODkwMTIzNDU2",
      passwordHash: "aGFzaF8xMjM0NTY3ODkwMTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM=",
      mustChangePassword: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Owner can read and update their own password credential (including clearing mustChangePassword = false)
  await assertSucceeds(newUserA.collection("userCredentials").doc("reg_user_a").get());
  await assertSucceeds(
    newUserA.collection("userCredentials").doc("reg_user_a").update({
      passwordSalt: "bmV3X3NhbHRfMTIzNDU2Nzg5MDEyMw==",
      passwordHash: "bmV3X2hhc2hfMTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM0NTY3ODk=",
      mustChangePassword: false,
      updatedAt: serverTs(),
    })
  );
  // Owner can clear mustChangePassword = false on own userRoles doc (e.g. after forced password change), but cannot set it back to true
  await assertSucceeds(
    newUserA.collection("userRoles").doc("reg_user_a").update({
      mustChangePassword: false,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newUserA.collection("userRoles").doc("reg_user_a").update({
      mustChangePassword: true,
      updatedAt: serverTs(),
    })
  );
  // Owner can also clear mustChangePassword = false on own roleInvites doc (so PWA won't double-prompt), but cannot alter role or another user's invite
  await assertSucceeds(
    newUserA.collection("roleInvites").doc("user.a@gmail.com").update({
      mustChangePassword: false,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newUserA.collection("roleInvites").doc("user.a@gmail.com").update({
      role: "ADMIN",
      mustChangePassword: false,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newUserA.collection("roleInvites").doc("user.b@gmail.com").update({
      mustChangePassword: false,
      updatedAt: serverTs(),
    })
  );

  // Neither another user NOR Admin can list, read, or overwrite User A's password credential
  await assertFails(newUserB.collection("userCredentials").doc("reg_user_a").get());
  await assertFails(adminDepot.collection("userCredentials").doc("reg_user_a").get());
  await assertFails(adminDepot.collection("userCredentials").get());
  await assertFails(
    adminDepot.collection("userCredentials").doc("reg_user_a").update({
      passwordHash: "dGFtcGVyZWRfaGFzaF8xMjM0NTY3ODkwMTIzNDU2Nzg5MDEyMzQ=",
      updatedAt: serverTs(),
    })
  );

  // User A can sync phone numbers to their linked staff record (staff_7), but NOT alter designation or another staff member
  await assertSucceeds(
    newUserA.collection("staff").doc("staff_7").update({
      phoneNumber: "9848011223",
      secondaryPhoneNumber: "9123450099",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newUserA.collection("staff").doc("staff_7").update({
      designation: "SSE",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    newUserA.collection("staff").doc("staff_29").update({
      phoneNumber: "9848011223",
      updatedAt: serverTs(),
    })
  );

  // Admin can clean up username and userCredential docs when deleting a user account
  await assertSucceeds(adminDepot.collection("usernames").doc("ram_kumar").delete());
  await assertSucceeds(adminDepot.collection("userCredentials").doc("reg_user_a").delete());
});

test("Leave balance update allows one-time self-update of BOTH LAP and LHAP, then requires Supervisor/Admin approval", async () => {
  await seedSharedDepotBase();
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);

  // First-time self-update sets BOTH lapOpeningBalance (140) and lhapOpeningBalance (65) directly
  await assertSucceeds(
    techDepot.collection("leaveAccounts").doc("staff_7").set({
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      baseYear: 2026,
      lapOpeningBalance: 140,
      lhapOpeningBalance: 65,
      lapSelfUpdated: true,
      pendingLapBalance: 0,
      pendingLhapBalance: 0,
      pendingLapYear: 0,
      pendingLapReason: "",
      pendingLapStatus: "NONE",
      pendingLapRequestedByUid: "",
      pendingLapReviewedByName: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Second direct update to LHAP or LAP is denied
  await assertFails(
    techDepot.collection("leaveAccounts").doc("staff_7").update({
      lhapOpeningBalance: 80,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("leaveAccounts").doc("staff_7").update({
      lapOpeningBalance: 150,
      updatedAt: serverTs(),
    })
  );

  // Subsequent change submits PENDING request with BOTH pendingLapBalance and pendingLhapBalance
  await assertSucceeds(
    techDepot.collection("leaveAccounts").doc("staff_7").update({
      staffName: "P. RAM KUMAR",
      pendingLapBalance: 150,
      pendingLhapBalance: 72,
      pendingLapYear: 2026,
      pendingLapReason: "Verified against service sheet",
      pendingLapStatus: "PENDING",
      pendingLapRequestedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );

  // Supervisor approves both LAP and LHAP balances
  await assertSucceeds(
    supDepot.collection("leaveAccounts").doc("staff_7").update({
      baseYear: 2026,
      lapOpeningBalance: 150,
      lhapOpeningBalance: 72,
      pendingLapStatus: "APPROVED",
      pendingLapReviewedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );
});

test("Rake Manager: all signed-in roles can read rakes; only Admin, Supervisor, and ShiftIncharge can create/edit/delete", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const shiftInchargeDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const storemateDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  const validRakePayload = {
    userId: DEPOT_ID,
    rakeName: "3-Ph EMU Rake 1",
    category: "EMU_3PHASE_12CAR",
    make: "ICF",
    tcasFitted: false,
    startEnd: "KZJ",
    finishEnd: "SC",
    remarks: "Standard 12-car formation",
    sortOrder: 101,
    coaches: [
      { position: 1, coachNumber: "188396", coachType: "DTC", altNumber: "", endTag: "KZJ" },
      { position: 2, coachNumber: "388", coachType: "MC", altNumber: "", endTag: "" },
    ],
    updatedByUid: ADMIN_UID,
    updatedByName: "Vinod Chinthawar",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Unauthenticated cannot read or write rakes
  await assertFails(unauthDepot.collection("rakes").get());
  await assertFails(unauthDepot.collection("rakes").doc("rake_emu3p_1").set(validRakePayload));

  // Admin creates a rake formation
  await assertSucceeds(adminDepot.collection("rakes").doc("rake_emu3p_1").set(validRakePayload));

  // ShiftIncharge can create a Vande Bharat rake and set rakesInitialized flag
  await assertSucceeds(
    shiftInchargeDepot.collection("rakes").doc("rake_vb_83").set({
      ...validRakePayload,
      rakeName: "Vande Bharat R-83",
      category: "VANDE_BHARAT",
      sortOrder: 601,
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    shiftInchargeDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: false,
      includeShunterInExport: false,
      rakesInitialized: true,
      rakesSchemaVersion: 2,
      updatedByUid: SHIFT_INCHARGE_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // All signed-in roles (including Technician & Storemate) can list and read rakes
  await assertSucceeds(techDepot.collection("rakes").get());
  await assertSucceeds(techDepot.collection("rakes").doc("rake_emu3p_1").get());
  await assertSucceeds(storemateDepot.collection("rakes").get());
  await assertSucceeds(shiftInchargeDepot.collection("rakes").get());

  // Technician (READ_ONLY) cannot create, update, or delete rakes; Storemate (EDIT_WITH_APPROVAL) can edit but cannot delete
  await assertFails(
    techDepot.collection("rakes").doc("rake_tech_bad").set({
      ...validRakePayload,
      updatedByUid: TECH_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("rakes").doc("rake_emu3p_1").update({
      remarks: "Unauthorized edit",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    storemateDepot.collection("rakes").doc("rake_emu3p_1").update({
      remarks: "Storemate formation edit with approval level",
      updatedByUid: STOREMATE_UID,
      updatedByName: "Depot Storemate",
      updatedAt: serverTs(),
    })
  );
  await assertFails(storemateDepot.collection("rakes").doc("rake_emu3p_1").delete());
  await assertFails(techDepot.collection("rakes").doc("rake_emu3p_1").delete());

  // Supervisor can update mutable fields, but cannot alter immutable userId or createdAt or send invalid category/empty coaches
  await assertSucceeds(
    supDepot.collection("rakes").doc("rake_emu3p_1").update({
      rakeName: "3-Ph EMU Rake 1 (Updated)",
      tcasFitted: true,
      remarks: "TCAS commissioned",
      updatedByUid: SUP_UID,
      updatedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("rakes").doc("rake_emu3p_1").update({
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("rakes").doc("rake_emu3p_1").update({
      category: "INVALID_TYPE",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("rakes").doc("rake_emu3p_1").update({
      coaches: [],
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    adminDepot.collection("rakes").doc("rake_future_ts").set({
      ...validRakePayload,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Supervisor and Admin can delete rakes
  await assertSucceeds(supDepot.collection("rakes").doc("rake_vb_83").delete());
  await assertSucceeds(adminDepot.collection("rakes").doc("rake_emu3p_1").delete());
});

test("SSE and JE roles work with defaults and Admin Roles Manager dynamically enforces 3-level menu access", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);

  const SSE_UID = "sse_role_uid";
  const JE_UID = "je_role_uid";

  const sseDepot = testEnv.authenticatedContext(SSE_UID, {
    email: "sse.officer@example.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);

  const jeDepot = testEnv.authenticatedContext(JE_UID, {
    email: "je.officer@example.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);

  // Admin creates SSE and JE user accounts
  await assertSucceeds(
    adminDepot.collection("userRoles").doc(SSE_UID).set({
      uid: SSE_UID,
      email: "sse.officer@example.com",
      displayName: "SSE Officer",
      role: "SSE",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("userRoles").doc(JE_UID).set({
      uid: JE_UID,
      email: "je.officer@example.com",
      displayName: "JE Officer",
      role: "JE",
      staffId: "staff_3",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Default SSE: can directly assign duties, approve leaves, grant & delete permissions
  await assertSucceeds(
    sseDepot.collection("assignments").doc("2026-11-28_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-28",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Default JE: cannot directly assign duties (EDIT_WITH_APPROVAL), CAN submit dutyDrafts
  await assertFails(
    jeDepot.collection("assignments").doc("2026-11-29_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-29",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    jeDepot.collection("dutyDrafts").doc("draft_je_1").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-11-29",
      status: "PENDING",
      submittedByUid: JE_UID,
      submittedByName: "JE Officer",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [{ slotId: "2026-11-29_SHIFT_06_14_SHED_0", staffId: "staff_29" }],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Default JE has EDIT_WITH_APPROVAL on PERMISSIONS -> can grant, CANNOT delete
  await assertSucceeds(
    jeDepot.collection("dutyPermissions").doc("perm_je_1").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      date: "2026-11-29",
      shiftType: "SHIFT_06_14",
      hours: 2,
      reliefType: "EARLY_RELIEF",
      reason: "JE granted relief",
      grantedByUid: JE_UID,
      grantedByName: "JE Officer",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(jeDepot.collection("dutyPermissions").doc("perm_je_1").delete());

  // Non-Admin (SSE, Supervisor, JE) CANNOT write roleMenuAccess in settings/config
  await assertFails(
    sseDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: { JE: { SCHEDULE: "FULL_CONTROL" } },
      updatedByUid: SSE_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    supDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: { JE: { SCHEDULE: "FULL_CONTROL" } },
      updatedByUid: SUP_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin CANNOT write an override for 'ADMIN' key (Admin is permanently locked to Full Control)
  await assertFails(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: { ADMIN: { SCHEDULE: "READ_ONLY" } },
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Admin configures dynamic roleMenuAccess:
  // - Promote JE SCHEDULE to FULL_CONTROL
  // - Downgrade SSE LEAVE to READ_ONLY
  // - Grant TECHNICIAN RAKES = EDIT_WITH_APPROVAL (can create/update, cannot delete)
  // - Grant SSE USERS = FULL_CONTROL (can manage non-Admin users, still cannot escalate to ADMIN)
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: {
        JE: { SCHEDULE: "FULL_CONTROL" },
        SSE: { LEAVE: "READ_ONLY", USERS: "FULL_CONTROL" },
        TECHNICIAN: { RAKES: "EDIT_WITH_APPROVAL" },
      },
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Now JE CAN directly assign duties because SCHEDULE == FULL_CONTROL
  await assertSucceeds(
    jeDepot.collection("assignments").doc("2026-11-29_SHIFT_06_14_SHED_0").set({
      userId: DEPOT_ID,
      date: "2026-11-29",
      shiftType: "SHIFT_06_14",
      dutyArea: "SHED",
      roleType: "POINTSMAN",
      slotIndex: 0,
      staffId: "staff_29",
      staffName: "G. RAJESH",
      isEmergencyOverride: false,
      overrideReason: "",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Now SSE CANNOT write leaves because LEAVE == READ_ONLY
  await assertFails(
    sseDepot.collection("leaves").doc("leave_sse_blocked").set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: "2026-11-30",
      endDate: "2026-11-30",
      status: "APPROVED",
      appliedByUid: SSE_UID,
      appliedByName: "SSE Officer",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "SSE Officer",
      notes: "Should fail under READ_ONLY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician with RAKES == EDIT_WITH_APPROVAL can create & update rake, CANNOT delete
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  await assertSucceeds(
    techDepot.collection("rakes").doc("rake_tech_edit_ok").set({
      userId: DEPOT_ID,
      rakeName: "Tech Editable Rake",
      category: "EMU_3PHASE_12CAR",
      make: "ICF",
      tcasFitted: false,
      startEnd: "KZJ",
      finishEnd: "SC",
      remarks: "Allowed by EDIT_WITH_APPROVAL",
      sortOrder: 201,
      coaches: [{ position: 1, coachNumber: "188396", coachType: "DTC", altNumber: "", endTag: "KZJ" }],
      updatedByUid: TECH_UID,
      updatedByName: "P. RAM KUMAR",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(techDepot.collection("rakes").doc("rake_tech_edit_ok").delete());

  // SSE with USERS == FULL_CONTROL can update a Technician's role to JE,
  // but CANNOT promote anyone to ADMIN or modify/delete the ADMIN account
  await assertSucceeds(
    sseDepot.collection("userRoles").doc(TECH_UID).update({
      role: "JE",
      updatedByUid: SSE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    sseDepot.collection("userRoles").doc(TECH_UID).update({
      role: "ADMIN",
      updatedByUid: SSE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    sseDepot.collection("userRoles").doc(ADMIN_UID).update({
      role: "TECHNICIAN",
      updatedByUid: SSE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(sseDepot.collection("userRoles").doc(ADMIN_UID).delete());
});

test("OTA appRelease/latest is readable by all signed-in users, writable only by Admin with strict HTTPS & SHA-256 validation", async () => {
  const SSE_UID = "sse_ota_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: "admin@rail.in",
      displayName: "Vinod Chinthawar",
      role: "ADMIN",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(SUP_UID).set({
      uid: SUP_UID,
      email: "sup@rail.in",
      displayName: "Supervisor",
      role: "SUPERVISOR",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(SSE_UID).set({
      uid: SSE_UID,
      email: "sse@rail.in",
      displayName: "SSE Officer",
      role: "SSE",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(TECH_UID).set({
      uid: TECH_UID,
      email: "tech@rail.in",
      displayName: "Tech",
      role: "TECHNICIAN",
      staffId: "staff_7",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_UID, { email: "sse@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);

  const validPayload = {
    latestVersionCode: 2,
    latestVersionName: "1.1.0",
    minSupportedVersionCode: 1,
    mandatory: false,
    downloadUrl: "https://github.com/ppio-depot/ppio-roster/releases/download/v1.1.0/ppio-roster.apk",
    releaseNotes: "Added SSE/JE roles and Roles Manager.",
    sha256Checksum: "a".repeat(64),
    publishedByUid: ADMIN_UID,
    publishedByName: "Vinod Chinthawar",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Non-Admins cannot create appRelease/latest
  await assertFails(supDepot.collection("appRelease").doc("latest").set(validPayload));
  await assertFails(sseDepot.collection("appRelease").doc("latest").set(validPayload));
  await assertFails(techDepot.collection("appRelease").doc("latest").set(validPayload));
  await assertFails(unauthDepot.collection("appRelease").doc("latest").set(validPayload));

  // Admin cannot publish insecure http:// URL, invalid SHA-256, or wrong doc id
  await assertFails(
    adminDepot.collection("appRelease").doc("latest").set({
      ...validPayload,
      downloadUrl: "http://github.com/ppio-depot/ppio-roster/releases/download/v1.1.0/app.apk",
    })
  );
  await assertFails(
    adminDepot.collection("appRelease").doc("latest").set({
      ...validPayload,
      sha256Checksum: "invalid-hash",
    })
  );
  await assertFails(adminDepot.collection("appRelease").doc("other").set(validPayload));

  // Admin CAN publish valid HTTPS GitHub Releases config
  await assertSucceeds(adminDepot.collection("appRelease").doc("latest").set(validPayload));

  // Signed-in users can get 'latest' (but cannot list or delete); unauthenticated cannot read
  await assertSucceeds(techDepot.collection("appRelease").doc("latest").get());
  await assertSucceeds(sseDepot.collection("appRelease").doc("latest").get());
  await assertSucceeds(supDepot.collection("appRelease").doc("latest").get());
  await assertFails(unauthDepot.collection("appRelease").doc("latest").get());
  await assertFails(techDepot.collection("appRelease").get());
  await assertFails(adminDepot.collection("appRelease").doc("latest").delete());

  // Non-Admin cannot hijack or modify the update URL
  await assertFails(
    sseDepot.collection("appRelease").doc("latest").update({
      downloadUrl: "https://evil.example.com/fake.apk",
      updatedAt: serverTs(),
    })
  );

  // Admin can update to mandatory and also pause/clear cleanly
  await assertSucceeds(
    adminDepot.collection("appRelease").doc("latest").update({
      mandatory: true,
      minSupportedVersionCode: 2,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("appRelease").doc("latest").update({
      latestVersionCode: 0,
      latestVersionName: "",
      minSupportedVersionCode: 0,
      mandatory: false,
      downloadUrl: "",
      releaseNotes: "",
      sha256Checksum: "",
      updatedAt: serverTs(),
    })
  );
});

test("Rake Positions: all signed-in roles can read Morning/Evening positions; only RAKES editors can write with strict tag & ID validation", async () => {
  const SSE_UID = "sse-rake-pos";
  const JE_UID = "je-rake-pos";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(SSE_UID).set({
      uid: SSE_UID,
      email: "sse.pos@rail.in",
      displayName: "SSE Position",
      role: "SSE",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(JE_UID).set({
      uid: JE_UID,
      email: "je.pos@rail.in",
      displayName: "JE Position",
      role: "JE",
      staffId: "staff_2",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(TECH_UID).set({
      uid: TECH_UID,
      email: "tech@rail.in",
      displayName: "Tech",
      role: "TECHNICIAN",
      staffId: "staff_7",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_UID, { email: "sse.pos@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const jeDepot = testEnv.authenticatedContext(JE_UID, { email: "je.pos@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);

  const activeDate = istDateOffset(0);
  const docId = `${activeDate}_MORNING`;
  const validPayload = {
    userId: DEPOT_ID,
    date: activeDate,
    session: "MORNING",
    positions: {
      R1: "rake_emu3p_1",
      R12: "rake_emuconv_1",
      TRAIN_67785: "rake_memu3p_1",
      TRAIN_17693: "rake_memubhel_1",
      SC_MEMU: "rake_memubhel_2",
    },
    positionLabels: {
      R1: "188396-188397",
      R12: "109049B-61B(4B)-52B",
      TRAIN_67785: "198870-198866-198869",
      TRAIN_17693: "253538-253540-253539",
      SC_MEMU: "258054-258062-258053",
    },
    remarks: "Morning position checked at 07:30",
    updatedByUid: SSE_UID,
    updatedByName: "SSE Position",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Unauthenticated and read-only Technician cannot create
  await assertFails(unauthDepot.collection("rakePositions").doc(docId).set(validPayload));
  await assertFails(techDepot.collection("rakePositions").doc(docId).set(validPayload));

  // Invalid doc ID, mismatched date/session, or unknown tag key are rejected even for Admin
  await assertFails(adminDepot.collection("rakePositions").doc("bad_id").set(validPayload));
  await assertFails(
    adminDepot.collection("rakePositions").doc(`${activeDate}_EVENING`).set(validPayload)
  );
  await assertFails(
    adminDepot.collection("rakePositions").doc(docId).set({
      ...validPayload,
      positions: { ...validPayload.positions, R99: "rake_emu3p_2" },
    })
  );

  // SSE (RAKES Full Control) can create Morning position (including trainNumbers, tmrNumbers, and TRAIN_17693)
  await assertSucceeds(
    sseDepot.collection("rakePositions").doc(docId).set({
      ...validPayload,
      trainNumbers: { R1: "47101", TRAIN_67785: "67785", TRAIN_17693: "17693" },
      tmrNumbers: { R1: "9876543210", TRAIN_17693: "9123456780" },
    })
  );

  // Legacy client key TRAIN_17694 remains accepted on rules during transition
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(`${istDateOffset(1)}_MORNING`).set({
      ...validPayload,
      date: istDateOffset(1),
      positions: { TRAIN_17694: "rake_memubhel_1" },
      positionLabels: { TRAIN_17694: "253538-253540-253539" },
    })
  );

  // All signed-in roles (including Technician) can get & list; unauthenticated cannot
  await assertSucceeds(techDepot.collection("rakePositions").doc(docId).get());
  await assertSucceeds(techDepot.collection("rakePositions").get());
  await assertSucceeds(jeDepot.collection("rakePositions").doc(docId).get());
  await assertFails(unauthDepot.collection("rakePositions").doc(docId).get());
  await assertFails(unauthDepot.collection("rakePositions").get());

  // JE (RAKES Full Control) can update positions, trainNumbers, and tmrNumbers; Technician cannot update or delete
  await assertSucceeds(
    jeDepot.collection("rakePositions").doc(docId).update({
      positions: {
        ...validPayload.positions,
        BPQ_MEMU: "rake_memubhel_2",
      },
      positionLabels: {
        ...validPayload.positionLabels,
        BPQ_MEMU: "258061-258069-258070",
      },
      trainNumbers: { R1: "47103", BPQ_MEMU: "17003" },
      tmrNumbers: { R1: "9876543211", BPQ_MEMU: "9123456789" },
      remarks: "Updated BPQ MEMU link",
      updatedByUid: JE_UID,
      updatedByName: "JE Position",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("rakePositions").doc(docId).update({
      remarks: "Unauthorized edit",
      updatedAt: serverTs(),
    })
  );
  await assertFails(techDepot.collection("rakePositions").doc(docId).delete());

  // Immutable fields (date/session) cannot be mutated on update
  await assertFails(
    adminDepot.collection("rakePositions").doc(docId).update({
      session: "EVENING",
      updatedAt: serverTs(),
    })
  );

  // Evening session allows R1-R12 only (even with empty maps and trainNumbers/tmrNumbers); MEMU tags are strictly Morning-only even for Admin
  const eveningDocId = `${activeDate}_EVENING`;
  const pastDate = istDateOffset(-1);
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(`${pastDate}_EVENING`).set({
      userId: DEPOT_ID,
      date: pastDate,
      session: "EVENING",
      positions: {},
      positionLabels: {},
      trainNumbers: {},
      tmrNumbers: {},
      remarks: "",
      updatedByUid: ADMIN_UID,
      updatedByName: "Admin",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    sseDepot.collection("rakePositions").doc(eveningDocId).set({
      userId: DEPOT_ID,
      date: activeDate,
      session: "EVENING",
      positions: { R1: "rake_emu3p_1", R12: "rake_emuconv_1" },
      positionLabels: { R1: "188396-188397", R12: "109049B-61B(4B)-52B" },
      trainNumbers: { R1: "47101" },
      tmrNumbers: {},
      remarks: "Evening EMU links updated",
      updatedByUid: SSE_UID,
      updatedByName: "SSE Position",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    adminDepot.collection("rakePositions").doc(eveningDocId).update({
      positions: { R1: "rake_emu3p_1", TRAIN_67785: "rake_memu3p_1" },
      positionLabels: { R1: "188396-188397", TRAIN_67785: "198870-198866-198869" },
      updatedAt: serverTs(),
    })
  );
});

test("Rake Position: 06/14 Station staff update Morning only, 14/22 Station staff update Evening only, Shed/Night denied, ShiftIncharge+ has full access", async () => {
  await seedSharedDepotBase();
  const MORNING_STATION_UID = "station_0614_uid";
  const EVENING_STATION_UID = "station_1422_uid";
  const SHED_0614_UID = "shed_0614_uid";
  const NIGHT_STATION_UID = "station_2206_uid";
  const targetDate = istDateOffset(0);
  const otherDate = istDateOffset(1);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const depot = ctx.firestore().collection("depots").doc(DEPOT_ID);
    const seedRole = (uid, email, displayName, staffId) =>
      depot.collection("userRoles").doc(uid).set({
        uid,
        email,
        displayName,
        role: "TECHNICIAN",
        staffId,
        updatedByUid: ADMIN_UID,
        createdAt: serverTs(),
        updatedAt: serverTs(),
      });
    await seedRole(MORNING_STATION_UID, "morn.stn@rail.in", "Morning Station Staff", "staff_morn_stn");
    await seedRole(EVENING_STATION_UID, "eve.stn@rail.in", "Evening Station Staff", "staff_eve_stn");
    await seedRole(SHED_0614_UID, "shed.morn@rail.in", "Shed Morning Staff", "staff_shed_morn");
    await seedRole(NIGHT_STATION_UID, "night.stn@rail.in", "Night Station Staff", "staff_night_stn");

    const seedAssign = (slotId, date, shiftType, dutyArea, slotIndex, staffId, staffName) =>
      depot.collection("assignments").doc(slotId).set({
        userId: DEPOT_ID,
        date,
        shiftType,
        dutyArea,
        roleType: "GENERAL_DUTY",
        slotIndex,
        staffId,
        staffName,
        isEmergencyOverride: false,
        overrideReason: "",
        createdAt: serverTs(),
        updatedAt: serverTs(),
      });

    // 06/14 Station SC slot 0 -> staff_morn_stn
    await seedAssign(`${targetDate}_SHIFT_06_14_STATION_SC_0`, targetDate, "SHIFT_06_14", "STATION_SC", 0, "staff_morn_stn", "Morning Station Staff");
    // 14/22 Station SC slot 1 -> staff_eve_stn
    await seedAssign(`${targetDate}_SHIFT_14_22_STATION_SC_1`, targetDate, "SHIFT_14_22", "STATION_SC", 1, "staff_eve_stn", "Evening Station Staff");
    // 06/14 Shed slot 1 -> staff_shed_morn
    await seedAssign(`${targetDate}_SHIFT_06_14_SHED_1`, targetDate, "SHIFT_06_14", "SHED", 1, "staff_shed_morn", "Shed Morning Staff");
    // 22/06 Station UR slot 0 -> staff_night_stn
    await seedAssign(`${targetDate}_SHIFT_22_06_STATION_UR_0`, targetDate, "SHIFT_22_06", "STATION_UR", 0, "staff_night_stn", "Night Station Staff");
  });

  const mornStnDepot = testEnv.authenticatedContext(MORNING_STATION_UID, { email: "morn.stn@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const eveStnDepot = testEnv.authenticatedContext(EVENING_STATION_UID, { email: "eve.stn@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const shedDepot = testEnv.authenticatedContext(SHED_0614_UID, { email: "shed.morn@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const nightDepot = testEnv.authenticatedContext(NIGHT_STATION_UID, { email: "night.stn@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);

  const morningDocId = `${targetDate}_MORNING`;
  const eveningDocId = `${targetDate}_EVENING`;
  const otherDayMorningId = `${otherDate}_MORNING`;

  const makePayload = (date, session, uid, name, positions, labels) => ({
    userId: DEPOT_ID,
    date,
    session,
    positions,
    positionLabels: labels,
    remarks: `${session} update by ${name}`,
    updatedByUid: uid,
    updatedByName: name,
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });

  // Shed 06/14 and Night 22/06 Station staff CANNOT create Morning or Evening rake position
  await assertFails(
    shedDepot.collection("rakePositions").doc(morningDocId).set(
      makePayload(targetDate, "MORNING", SHED_0614_UID, "Shed Morning Staff", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );
  await assertFails(
    nightDepot.collection("rakePositions").doc(morningDocId).set(
      makePayload(targetDate, "MORNING", NIGHT_STATION_UID, "Night Station Staff", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );

  // 14/22 Station staff CANNOT create Morning position; 06/14 Station staff CANNOT create Evening or another date's Morning position
  await assertFails(
    eveStnDepot.collection("rakePositions").doc(morningDocId).set(
      makePayload(targetDate, "MORNING", EVENING_STATION_UID, "Evening Station Staff", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );
  await assertFails(
    mornStnDepot.collection("rakePositions").doc(eveningDocId).set(
      makePayload(targetDate, "EVENING", MORNING_STATION_UID, "Morning Station Staff", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );
  await assertFails(
    mornStnDepot.collection("rakePositions").doc(otherDayMorningId).set(
      makePayload(otherDate, "MORNING", MORNING_STATION_UID, "Morning Station Staff", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );

  // 06/14 Station staff CAN create & update Morning position on their assigned date, CANNOT delete
  await assertSucceeds(
    mornStnDepot.collection("rakePositions").doc(morningDocId).set(
      makePayload(targetDate, "MORNING", MORNING_STATION_UID, "Morning Station Staff", { R1: "rake_1", SC_MEMU: "rake_m1" }, { R1: "188396-188397", SC_MEMU: "258054" })
    )
  );
  await assertSucceeds(
    mornStnDepot.collection("rakePositions").doc(morningDocId).update({
      positions: { R1: "rake_1", R2: "rake_2", SC_MEMU: "rake_m1" },
      positionLabels: { R1: "188396-188397", R2: "188398-188399", SC_MEMU: "258054" },
      remarks: "Updated R2 at SC platform",
      updatedByUid: MORNING_STATION_UID,
      updatedByName: "Morning Station Staff",
      updatedAt: serverTs(),
    })
  );
  await assertFails(mornStnDepot.collection("rakePositions").doc(morningDocId).delete());

  // 14/22 Station staff CANNOT update Morning position, CAN create & update Evening position on their assigned date, CANNOT delete
  await assertFails(
    eveStnDepot.collection("rakePositions").doc(morningDocId).update({
      remarks: "Evening staff attempting morning edit",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    eveStnDepot.collection("rakePositions").doc(eveningDocId).set(
      makePayload(targetDate, "EVENING", EVENING_STATION_UID, "Evening Station Staff", { R1: "rake_1", R5: "rake_5" }, { R1: "188396-188397", R5: "188400" })
    )
  );
  await assertSucceeds(
    eveStnDepot.collection("rakePositions").doc(eveningDocId).update({
      positions: { R1: "rake_1", R5: "rake_5", R6: "rake_6" },
      positionLabels: { R1: "188396-188397", R5: "188400", R6: "188401" },
      remarks: "Updated Evening R6",
      updatedByUid: EVENING_STATION_UID,
      updatedByName: "Evening Station Staff",
      updatedAt: serverTs(),
    })
  );
  await assertFails(eveStnDepot.collection("rakePositions").doc(eveningDocId).delete());

  // ShiftIncharge has FULL access to create, update, and delete Morning & Evening positions on any date
  await assertSucceeds(
    siDepot.collection("rakePositions").doc(otherDayMorningId).set(
      makePayload(otherDate, "MORNING", SHIFT_INCHARGE_UID, "Shift Incharge", { R1: "rake_1" }, { R1: "188396-188397" })
    )
  );
  await assertSucceeds(
    siDepot.collection("rakePositions").doc(eveningDocId).update({
      remarks: "Verified by ShiftIncharge",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(siDepot.collection("rakePositions").doc(otherDayMorningId).delete());
});

test("Online Defects: Only current active-shift Station Duty Technicians, Storemate, JE, SSE, Shift Incharge, and Admin can log defects", async () => {
  const STATION_TECH_UID = "station-tech-defect";
  const OFF_DUTY_STATION_TECH_UID = "offduty-station-tech-defect";
  const SHED_TECH_UID = "shed-tech-defect";
  const STOREMATE_DEFECT_UID = "storemate-defect-uid";
  const SI_UID = "si-defect-uid";
  const JE_UID = "je-defect-uid";
  const SSE_DEFECT_UID = "sse-defect-uid";

  // Compute current active IST shift station slot ID matching firestore.rules isCurrentlyOnStationDuty()
  const istNow = new Date(Date.now() + 330 * 60 * 1000);
  const istHour = istNow.getUTCHours();
  const formatUtcIso = (d) =>
    `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}-${String(d.getUTCDate()).padStart(2, "0")}`;
  const istTodayStr = formatUtcIso(istNow);
  const istYesterdayStr = formatUtcIso(new Date(istNow.getTime() - 24 * 60 * 60 * 1000));
  let activeShiftDate = istTodayStr;
  let activeShiftType = "SHIFT_06_14";
  let activeStationArea = "STATION_SC";
  if (istHour >= 6 && istHour < 14) {
    activeShiftDate = istTodayStr;
    activeShiftType = "SHIFT_06_14";
    activeStationArea = "STATION_SC";
  } else if (istHour >= 14 && istHour < 22) {
    activeShiftDate = istTodayStr;
    activeShiftType = "SHIFT_14_22";
    activeStationArea = "STATION_SC";
  } else if (istHour >= 22) {
    activeShiftDate = istTodayStr;
    activeShiftType = "SHIFT_22_06";
    activeStationArea = "STATION_UR";
  } else {
    activeShiftDate = istYesterdayStr;
    activeShiftType = "SHIFT_22_06";
    activeStationArea = "STATION_UR";
  }
  const activeStationSlotId = `${activeShiftDate}_${activeShiftType}_${activeStationArea}_0`;
  const activeShedSlotId = `${activeShiftDate}_${activeShiftType}_SHED_1`;

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const depot = db.collection("depots").doc(DEPOT_ID);
    await depot.collection("staff").doc("staff_7").set({
      userId: DEPOT_ID,
      serialNo: 7,
      name: "P. RAM KUMAR",
      designation: "SR_TECH",
      competency: "NONE",
      stationDuty: true,
      shedDuty: false,
      weeklyRestDay: "MONDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("staff").doc("staff_12").set({
      userId: DEPOT_ID,
      serialNo: 12,
      name: "OFF DUTY STATION TECH",
      designation: "SR_TECH",
      competency: "NONE",
      stationDuty: true,
      shedDuty: true,
      weeklyRestDay: "WEDNESDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("staff").doc("staff_9").set({
      userId: DEPOT_ID,
      serialNo: 9,
      name: "R. YADAGIRI",
      designation: "SR_TECH",
      competency: "NONE",
      stationDuty: false,
      shedDuty: true,
      weeklyRestDay: "TUESDAY",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    // Assign staff_7 to the CURRENT active shift's Station slot, and staff_9 to SHED in the same shift
    await depot.collection("assignments").doc(activeStationSlotId).set({
      userId: DEPOT_ID,
      date: activeShiftDate,
      shiftType: activeShiftType,
      dutyArea: activeStationArea,
      roleType: "GENERAL_DUTY",
      slotIndex: 0,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("assignments").doc(activeShedSlotId).set({
      userId: DEPOT_ID,
      date: activeShiftDate,
      shiftType: activeShiftType,
      dutyArea: "SHED",
      roleType: "GENERAL_DUTY",
      slotIndex: 1,
      staffId: "staff_9",
      staffName: "R. YADAGIRI",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(STATION_TECH_UID).set({
      uid: STATION_TECH_UID,
      email: "station.tech@rail.in",
      displayName: "P. RAM KUMAR",
      role: "TECHNICIAN",
      staffId: "staff_7",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(OFF_DUTY_STATION_TECH_UID).set({
      uid: OFF_DUTY_STATION_TECH_UID,
      email: "offduty.station.tech@rail.in",
      displayName: "OFF DUTY STATION TECH",
      role: "TECHNICIAN",
      staffId: "staff_12",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(SHED_TECH_UID).set({
      uid: SHED_TECH_UID,
      email: "shed.tech@rail.in",
      displayName: "R. YADAGIRI",
      role: "TECHNICIAN",
      staffId: "staff_9",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(STOREMATE_DEFECT_UID).set({
      uid: STOREMATE_DEFECT_UID,
      email: "storemate.defect@rail.in",
      displayName: "Depot Storemate",
      role: "STOREMATE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(SI_UID).set({
      uid: SI_UID,
      email: "si.defect@rail.in",
      displayName: "Shift Incharge",
      role: "SHIFT_INCHARGE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(JE_UID).set({
      uid: JE_UID,
      email: "je.defect@rail.in",
      displayName: "JE Officer",
      role: "JE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await depot.collection("userRoles").doc(SSE_DEFECT_UID).set({
      uid: SSE_DEFECT_UID,
      email: "sse.defect@rail.in",
      displayName: "SSE Officer",
      role: "SSE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const stationTechDepot = testEnv.authenticatedContext(STATION_TECH_UID, { email: "station.tech@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const offDutyStationTechDepot = testEnv.authenticatedContext(OFF_DUTY_STATION_TECH_UID, { email: "offduty.station.tech@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const shedTechDepot = testEnv.authenticatedContext(SHED_TECH_UID, { email: "shed.tech@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const storemateDefectDepot = testEnv.authenticatedContext(STOREMATE_DEFECT_UID, { email: "storemate.defect@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = testEnv.authenticatedContext(SI_UID, { email: "si.defect@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const jeDepot = testEnv.authenticatedContext(JE_UID, { email: "je.defect@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const sseDefectDepot = testEnv.authenticatedContext(SSE_DEFECT_UID, { email: "sse.defect@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);

  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const makeDefect = (uid, name, role, overrides = {}) => ({
    userId: DEPOT_ID,
    date: "2026-11-28",
    rakeId: "rake_emu3p_1",
    rakeName: "188396-188397",
    rakeCategory: "EMU_3PHASE_12CAR",
    coachNumber: "188396",
    coachRole: "DTC",
    coachPosition: 1,
    coachEndTag: "FM",
    defectDescription: "Door interlock indicator flickering at SC platform",
    severity: "TEMPORARILY_ATTENDED",
    status: "OPEN",
    reportedByUid: uid,
    reportedByName: name,
    reportedByRole: role,
    resolvedByUid: "",
    resolvedByName: "",
    resolutionNotes: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
    ...overrides,
  });

  // Unauthenticated, Shed Technician, AND Station-qualified Technician NOT on current station shift CANNOT create defects
  await assertFails(unauthDepot.collection("onlineDefects").doc("def_unauth").set(makeDefect("x", "Anon", "TECHNICIAN")));
  await assertFails(shedTechDepot.collection("onlineDefects").doc("def_shed").set(makeDefect(SHED_TECH_UID, "R. YADAGIRI", "Technician")));
  await assertFails(offDutyStationTechDepot.collection("onlineDefects").doc("def_offduty_station").set(makeDefect(OFF_DUTY_STATION_TECH_UID, "OFF DUTY STATION TECH", "Technician")));

  // Current-shift Station Duty Staff CANNOT spoof another user's reportedByUid, use retired MINOR/MAJOR/CRITICAL tags, or close ATTENDED immediately on create
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_spoof").set(
      makeDefect(SI_UID, "Shift Incharge", "ShiftIncharge")
    )
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_bad_sev").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Technician", { severity: "EXTREME" })
    )
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_legacy_minor").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Technician", { severity: "MINOR" })
    )
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_attended_closed").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Technician", { severity: "ATTENDED", status: "RESOLVED" })
    )
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_short").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Technician", { defectDescription: "x" })
    )
  );

  // Current-shift Station Duty Staff CAN log valid OPEN defects with ATTENDED (stays OPEN) and TEMPORARILY_ATTENDED, including up to 3 photos
  await assertSucceeds(
    stationTechDepot.collection("onlineDefects").doc("def_station_1").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Station Duty Staff", {
        severity: "ATTENDED",
        photoBase64List: ["/9j/4AAQSkZJRgABAQAAAQABAAD/photo1", "/9j/4AAQSkZJRgABAQAAAQABAAD/photo2"],
      })
    )
  );

  // Storemate, JE, SSE, Shift Incharge, and Admin CAN ALL log defects even without Station Duty slot
  await assertSucceeds(
    storemateDefectDepot.collection("onlineDefects").doc("def_storemate_1").set(
      makeDefect(STOREMATE_DEFECT_UID, "Depot Storemate", "Storemate", {
        severity: "TEMPORARILY_ATTENDED",
        defectDescription: "Pantograph carbon strip inspection requested",
      })
    )
  );
  await assertFails(storemateDefectDepot.collection("onlineDefects").doc("def_storemate_1").delete());
  await assertSucceeds(
    jeDepot.collection("onlineDefects").doc("def_je_1").set(
      makeDefect(JE_UID, "JE Officer", "JE")
    )
  );
  await assertSucceeds(
    sseDefectDepot.collection("onlineDefects").doc("def_sse_1").set(
      makeDefect(SSE_DEFECT_UID, "SSE Officer", "SSE")
    )
  );
  await assertSucceeds(
    adminDepot.collection("onlineDefects").doc("def_admin_1").set(
      makeDefect(ADMIN_UID, "Admin", "Admin")
    )
  );

  // Photo list validation: >3 photos or non-string entries must be rejected
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_too_many_photos").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Station Duty Staff", {
        photoBase64List: ["p1", "p2", "p3", "p4"],
      })
    )
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_bad_photo_type").set(
      makeDefect(STATION_TECH_UID, "P. RAM KUMAR", "Station Duty Staff", {
        photoBase64List: [12345],
      })
    )
  );

  // Shift Incharge CAN log a valid OPEN defect with NEED_SHED_ATTENTION
  await assertSucceeds(
    siDepot.collection("onlineDefects").doc("def_si_1").set(
      makeDefect(SI_UID, "Shift Incharge", "ShiftIncharge", {
        coachNumber: "388",
        coachRole: "MC",
        coachPosition: 2,
        coachEndTag: "",
        severity: "NEED_SHED_ATTENTION",
        defectDescription: "Traction motor blower tripped during run",
      })
    )
  );

  // Shed-only Technician CAN read (list & get), unauthenticated CANNOT
  await assertSucceeds(shedTechDepot.collection("onlineDefects").get());
  await assertSucceeds(shedTechDepot.collection("onlineDefects").doc("def_station_1").get());
  await assertFails(unauthDepot.collection("onlineDefects").get());

  // By default, Technician role CANNOT close or archive even their own defect (Admin controls roleJobCardAccess), and CANNOT delete
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_station_1").update({
      status: "RESOLVED",
      resolvedByUid: STATION_TECH_UID,
      resolvedByName: "P. RAM KUMAR",
      resolutionNotes: "Door switch adjusted at SC",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    stationTechDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "RESOLVED",
      resolvedByUid: STATION_TECH_UID,
      resolvedByName: "P. RAM KUMAR",
      resolutionNotes: "Unauthorized resolve",
      updatedAt: serverTs(),
    })
  );
  await assertFails(stationTechDepot.collection("onlineDefects").doc("def_station_1").delete());

  // Non-admin CANNOT modify roleJobCardAccess in settings/config
  await assertFails(
    jeDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleJobCardAccess: { TECHNICIAN: true },
      updatedByUid: JE_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // JE (default roleJobCardAccess = true) CANNOT mutate immutable coachNumber, CANNOT archive without scheduleDate, CAN archive & resolve
  await assertFails(
    jeDepot.collection("onlineDefects").doc("def_si_1").update({
      coachNumber: "999999",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    jeDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "ATTENDED_IN_SHED",
      attendedScheduleDate: "",
      resolvedByUid: JE_UID,
      resolvedByName: "JE Officer",
      resolutionNotes: "Added to Job Card",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    shedTechDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "ATTENDED_IN_SHED",
      attendedScheduleDate: "2026-11-29",
      resolvedByUid: SHED_TECH_UID,
      resolvedByName: "Shed Tech",
      resolutionNotes: "Unauthorized archive",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    jeDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "ATTENDED_IN_SHED",
      attendedScheduleDate: "2026-11-29",
      resolvedByUid: JE_UID,
      resolvedByName: "JE Officer",
      resolutionNotes: "Added to Job Card (Schedule 29/11/2026)",
      updatedAt: serverTs(),
    })
  );

  // Admin customizes roleJobCardAccess: revokes JE (false) and grants TECHNICIAN (true)
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleJobCardAccess: { JE: false, TECHNICIAN: true },
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // With JE revoked by Admin, JE CANNOT close or archive defects
  await assertFails(
    jeDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "RESOLVED",
      attendedScheduleDate: "",
      resolvedByUid: JE_UID,
      resolvedByName: "JE Officer",
      resolutionNotes: "Revoked JE resolve",
      updatedAt: serverTs(),
    })
  );

  // With TECHNICIAN granted by Admin, Station Tech CAN archive to Job Card and resolve defects
  await assertSucceeds(
    stationTechDepot.collection("onlineDefects").doc("def_station_1").update({
      status: "ATTENDED_IN_SHED",
      attendedScheduleDate: "2026-11-29",
      resolvedByUid: STATION_TECH_UID,
      resolvedByName: "P. RAM KUMAR",
      resolutionNotes: "Added to Job Card (Schedule 29/11/2026)",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    stationTechDepot.collection("onlineDefects").doc("def_si_1").update({
      status: "RESOLVED",
      attendedScheduleDate: "",
      resolvedByUid: STATION_TECH_UID,
      resolvedByName: "P. RAM KUMAR",
      resolutionNotes: "Attended in pit line",
      updatedAt: serverTs(),
    })
  );

  // Admin can restore JE and JE still retains delete when DEFECTS is FULL_CONTROL
  await assertSucceeds(jeDepot.collection("onlineDefects").doc("def_si_1").delete());
});

test("Leave cancellation & back-dated modification: staff can only delete own unsanctioned/upcoming leaves; only SSE or Admin can modify/cancel back-dated leaves", async () => {
  await seedSharedDepotBase();
  const SSE_UID = "sse_role_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const depot = ctx.firestore().collection("depots").doc(DEPOT_ID);
    const ts = new Date(Date.now() - 5000);
    await depot.collection("userRoles").doc(SSE_UID).set({
      uid: SSE_UID,
      email: "sse.officer@example.com",
      displayName: "SSE Officer",
      role: "SSE",
      staffId: "staff_1",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    const seedLeave = (id, overrides) => depot.collection("leaves").doc(id).set({
      userId: DEPOT_ID,
      staffId: "staff_7",
      staffName: "P. RAM KUMAR",
      leaveType: "CL",
      startDate: istDateOffset(3),
      endDate: istDateOffset(4),
      status: "PENDING",
      appliedByUid: TECH_UID,
      appliedByName: "P. RAM KUMAR",
      forwardedToStaffId: "staff_1",
      forwardedToName: "VENKATA KRISHNA",
      reviewedByName: "",
      notes: "Seeded leave",
      createdAt: ts,
      updatedAt: ts,
      ...overrides,
    });

    await seedLeave("lv_tech_pending_today", {
      startDate: istDateOffset(0),
      endDate: istDateOffset(1),
      status: "PENDING",
    });
    await seedLeave("lv_tech_pending_editable", {
      startDate: istDateOffset(2),
      endDate: istDateOffset(3),
      status: "PENDING",
    });
    await seedLeave("lv_tech_approved_upcoming", {
      startDate: istDateOffset(5),
      endDate: istDateOffset(6),
      status: "APPROVED",
    });
    await seedLeave("lv_tech_approved_today", {
      startDate: istDateOffset(0),
      endDate: istDateOffset(1),
      status: "APPROVED",
    });
    await seedLeave("lv_tech_backdated_pending", {
      startDate: istDateOffset(-2),
      endDate: istDateOffset(1),
      status: "PENDING",
    });
    await seedLeave("lv_tech_backdated_approved", {
      startDate: istDateOffset(-5),
      endDate: istDateOffset(-3),
      status: "APPROVED",
    });
    await seedLeave("lv_tech_backdated_admin", {
      startDate: istDateOffset(-6),
      endDate: istDateOffset(-4),
      status: "APPROVED",
    });
    await seedLeave("lv_other_upcoming", {
      staffId: "staff_29",
      staffName: "OTHER STAFF",
      appliedByUid: "other_staff_uid",
      startDate: istDateOffset(4),
      endDate: istDateOffset(5),
      status: "PENDING",
    });
  });

  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_UID, {
    email: "sse.officer@example.com",
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  // Technician CAN edit leaveType, startDate, endDate, and notes on own non-backdated PENDING leave
  await assertSucceeds(
    techDepot.collection("leaves").doc("lv_tech_pending_editable").update({
      leaveType: "LAP",
      startDate: istDateOffset(3),
      endDate: istDateOffset(4),
      notes: "Updated personal reason while pending",
      updatedAt: serverTs(),
    })
  );
  // Technician CANNOT self-approve, back-date, edit own APPROVED leave, edit back-dated PENDING leave, or edit another staff's leave
  await assertFails(
    techDepot.collection("leaves").doc("lv_tech_pending_editable").update({
      status: "APPROVED",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("leaves").doc("lv_tech_pending_editable").update({
      startDate: istDateOffset(-1),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("leaves").doc("lv_tech_approved_upcoming").update({
      notes: "Trying to edit approved leave",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("leaves").doc("lv_tech_backdated_pending").update({
      notes: "Trying to edit back-dated pending leave",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("leaves").doc("lv_other_upcoming").update({
      notes: "Trying to edit another staff pending leave",
      updatedAt: serverTs(),
    })
  );

  // Staff CAN delete own unsanctioned leave (today) and own upcoming sanctioned leave
  await assertSucceeds(techDepot.collection("leaves").doc("lv_tech_pending_today").delete());
  await assertSucceeds(techDepot.collection("leaves").doc("lv_tech_approved_upcoming").delete());

  // Staff CANNOT delete own sanctioned leave starting today, back-dated leaves, or another staff's leave
  await assertFails(techDepot.collection("leaves").doc("lv_tech_approved_today").delete());
  await assertFails(techDepot.collection("leaves").doc("lv_tech_backdated_pending").delete());
  await assertFails(techDepot.collection("leaves").doc("lv_tech_backdated_approved").delete());
  await assertFails(techDepot.collection("leaves").doc("lv_other_upcoming").delete());

  // Supervisor (not SSE or Admin) CANNOT modify or cancel back-dated leaves, nor move an upcoming leave into back dates
  await assertFails(
    supDepot.collection("leaves").doc("lv_tech_backdated_approved").update({
      notes: "Supervisor trying back-date edit",
      updatedAt: serverTs(),
    })
  );
  await assertFails(supDepot.collection("leaves").doc("lv_tech_backdated_approved").delete());
  await assertFails(
    supDepot.collection("leaves").doc("lv_other_upcoming").update({
      startDate: istDateOffset(-2),
      updatedAt: serverTs(),
    })
  );

  // SSE CAN modify and cancel back-dated leaves
  await assertSucceeds(
    sseDepot.collection("leaves").doc("lv_tech_backdated_approved").update({
      notes: "SSE corrected back-dated record",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(sseDepot.collection("leaves").doc("lv_tech_backdated_approved").delete());

  // Admin CAN modify and cancel back-dated leaves
  await assertSucceeds(
    adminDepot.collection("leaves").doc("lv_tech_backdated_admin").update({
      status: "CANCELLED",
      notes: "Admin cancelled back-dated record",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(adminDepot.collection("leaves").doc("lv_tech_backdated_admin").delete());
});

test("Daily rakeSchedules enforces 3 roads, 12-coach capacity, Basic-Unit vs Coach-Wise granularity, and RAKES permissions", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const scheduleDate = istDateOffset(0);
  const tomorrowScheduleDate = istDateOffset(1);
  const validPayload = {
    userId: DEPOT_ID,
    date: scheduleDate,
    roads: {
      ROAD_1: {
        road: "ROAD_1",
        rakeId: "rake_emu3p_1",
        rakeName: "188396-188397",
        rakeCategory: "EMU_3PHASE_12CAR",
        coachCount: 12,
        granularity: "BASIC_UNIT_WISE",
        itemSchedules: { U_1: "IA", U_2: "TRIP", U_3: "IC", U_4: "TRIP" },
        itemLabels: {
          U_1: "Unit 1 · DTC 188396 / MC 388",
          U_2: "Unit 2 · MC 389",
          U_3: "Unit 3 · MC 390",
          U_4: "Unit 4 · DTC 188397 / MC 391",
        },
        remarks: "Pit 1 inspection",
      },
      ROAD_2: {
        road: "ROAD_2",
        rakeId: "rake_conv_1",
        rakeName: "109049B-61B-52B",
        rakeCategory: "EMU_CONV_9CAR",
        coachCount: 9,
        granularity: "COACH_WISE",
        itemSchedules: { C_1: "IA", C_2: "TRIP", C_9: "IC" },
        itemLabels: { C_1: "#1 · MC 109049B", C_2: "#2 · TC 109049C", C_9: "#9 · MC 109052B" },
        remarks: "",
      },
      ROAD_3: {
        road: "ROAD_3",
        rakeId: "rake_memu_bhel_1",
        rakeName: "198870-198866-198869",
        rakeCategory: "MEMU_BHEL",
        coachCount: 12,
        granularity: "BASIC_UNIT_WISE",
        itemSchedules: { U_1: "TRIP", U_2: "IA", U_3: "IC" },
        itemLabels: {
          U_1: "Unit 1 · DMC 198870",
          U_2: "Unit 2 · DMC 198866",
          U_3: "Unit 3 · DMC 198869",
        },
        remarks: "",
      },
    },
    remarks: "Morning shed maintenance lineup",
    updatedByUid: SHIFT_INCHARGE_UID,
    updatedByName: "Shift Incharge",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Unauthenticated users CANNOT read or write rakeSchedules
  await assertFails(unauthDepot.collection("rakeSchedules").get());
  await assertFails(unauthDepot.collection("rakeSchedules").doc(scheduleDate).set(validPayload));

  // Technician CANNOT create rakeSchedules (RAKES is READ_ONLY by default)
  await assertFails(techDepot.collection("rakeSchedules").doc(scheduleDate).set(validPayload));

  // Reject > 24 coaches on any road (exceeds max complete rake formation bound)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).set({
      ...validPayload,
      roads: {
        ROAD_1: {
          ...validPayload.roads.ROAD_1,
          rakeCategory: "VANDE_BHARAT",
          coachCount: 25,
        },
      },
    })
  );

  // Allow complete 16-car Vande Bharat rake with Basic-Unit-Wise Weekly/Quarterly schedules
  await assertSucceeds(
    siDepot.collection("rakeSchedules").doc(tomorrowScheduleDate).set({
      ...validPayload,
      date: tomorrowScheduleDate,
      roads: {
        ROAD_1: {
          road: "ROAD_1",
          rakeId: "rake_vb_kcg_16",
          rakeName: "KCG VB",
          rakeCategory: "VANDE_BHARAT",
          coachCount: 16,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "QUARTERLY", U_2: "WEEKLY", U_3: "WEEKLY", U_4: "WEEKLY" },
          itemLabels: {
            U_1: "235001 + 003 + 011 + 004",
            U_2: "005 + 012 + 006 + 002",
            U_3: "003 + 007 + 013 + 008",
            U_4: "009 + 014 + 010 + 235002",
          },
          remarks: "",
        },
      },
    })
  );

  // Reject Conventional EMU marked as BASIC_UNIT_WISE (must be COACH_WISE)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).set({
      ...validPayload,
      roads: {
        ROAD_2: {
          ...validPayload.roads.ROAD_2,
          granularity: "BASIC_UNIT_WISE",
        },
      },
    })
  );

  // Reject 3-Phase EMU / MEMU / BHEL marked as COACH_WISE (must be BASIC_UNIT_WISE)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).set({
      ...validPayload,
      roads: {
        ROAD_1: {
          ...validPayload.roads.ROAD_1,
          granularity: "COACH_WISE",
        },
      },
    })
  );

  // Reject invalid 5th road key (ROAD_5 is not allowed)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).set({
      ...validPayload,
      roads: {
        ...validPayload.roads,
        ROAD_5: { ...validPayload.roads.ROAD_1, road: "ROAD_5" },
      },
    })
  );

  // Reject invalid extensionOf target (cannot extend ROAD_4)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).set({
      ...validPayload,
      roads: {
        ...validPayload.roads,
        ROAD_4: {
          ...validPayload.roads.ROAD_1,
          road: "ROAD_4",
          rakeId: "rake_memu_ext",
          rakeName: "67776 MEMU",
          extensionOf: "ROAD_4",
        },
      },
    })
  );

  // ShiftIncharge (RAKES FULL_CONTROL) CAN create valid 4-road schedule with ROAD_4 extending ROAD_2
  const valid4RoadPayload = {
    ...validPayload,
    roads: {
      ...validPayload.roads,
      ROAD_4: {
        ...validPayload.roads.ROAD_1,
        road: "ROAD_4",
        rakeId: "rake_memu_ext",
        rakeName: "67776 MEMU",
        extensionOf: "ROAD_2",
      },
    },
  };
  await assertSucceeds(siDepot.collection("rakeSchedules").doc(scheduleDate).set(valid4RoadPayload));

  // Technician CAN read/list rakeSchedules
  await assertSucceeds(techDepot.collection("rakeSchedules").get());
  await assertSucceeds(techDepot.collection("rakeSchedules").doc(scheduleDate).get());

  // Supervisor CAN update full 4-road schedule (including ROAD_4 extensionOf change) within Firestore expression limits
  await assertSucceeds(
    supDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: {
        ...valid4RoadPayload.roads,
        ROAD_1: {
          ...validPayload.roads.ROAD_1,
          itemSchedules: { U_1: "APOH", U_2: "SPECIAL_ATTENTION", U_3: "IC", U_4: "TRIP" },
          startEnd: "KZJ",
          finishEnd: "SC",
        },
        ROAD_2: {
          ...validPayload.roads.ROAD_2,
          itemSchedules: { C_1: "IC", C_2: "IA", C_9: "TRIP" },
          startEnd: "SC",
        },
        ROAD_4: {
          ...valid4RoadPayload.roads.ROAD_4,
          extensionOf: "ROAD_3",
          startEnd: "KZJ",
          finishEnd: "SC",
        },
      },
      remarks: "Updated 4-road schedule with Road 3 extension",
      updatedByUid: SUP_UID,
      updatedByName: "VENKATA KRISHNA",
      updatedAt: serverTs(),
    })
  );

  // Reject overlapping extension keys (cannot have both ROAD_4 and ROAD_EXT in the same document)
  await assertFails(
    siDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: {
        ROAD_1: validPayload.roads.ROAD_1,
        ROAD_2: validPayload.roads.ROAD_2,
        ROAD_4: valid4RoadPayload.roads.ROAD_4,
        ROAD_EXT: {
          ...validPayload.roads.ROAD_1,
          road: "ROAD_EXT",
          rakeId: "rake_memu_ext_2",
          rakeName: "67785 MEMU",
          parentRoad: "ROAD_1",
        },
      },
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "K. SURESH",
      updatedAt: serverTs(),
    })
  );

  // PWA compatibility: ROAD_EXT with parentRoad is also accepted without overlapping ROAD_1..ROAD_3
  await assertSucceeds(
    siDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: {
        ...validPayload.roads,
        ROAD_EXT: {
          ...validPayload.roads.ROAD_1,
          road: "ROAD_EXT",
          rakeId: "rake_memu_ext",
          rakeName: "67776 MEMU",
          parentRoad: "ROAD_1",
        },
      },
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "K. SURESH",
      updatedAt: serverTs(),
    })
  );

  // Technician CANNOT delete; Admin CAN delete
  await assertFails(techDepot.collection("rakeSchedules").doc(scheduleDate).delete());
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(scheduleDate).delete());
});

test("On-Duty ShiftIncharge selector toggle (Admin-only) and per-shift officer selection rules", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);

  // ShiftIncharge can create initial settings/config with activeShiftIncharge selection (without setting admin-only toggle)
  await assertSucceeds(
    siDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_06_14",
      activeShiftInchargeStaffId: "staff_je_1",
      activeShiftInchargeName: "R. SRINIVAS",
      activeShiftInchargeDesignation: "JE",
      updatedByUid: SHIFT_INCHARGE_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician CAN read settings/config live to see the selected ShiftIncharge and call 79934 57328
  await assertSucceeds(techDepot.collection("settings").doc("config").get());

  // Technician and Storemate CANNOT update activeShiftIncharge or toggle shiftInchargeSelectorEnabled
  await assertFails(
    techDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_14_22",
      activeShiftInchargeStaffId: "staff_sse_1",
      activeShiftInchargeName: "VENKATA KRISHNA",
      activeShiftInchargeDesignation: "SSE",
      updatedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    storeDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_14_22",
      activeShiftInchargeStaffId: "staff_sse_1",
      activeShiftInchargeName: "VENKATA KRISHNA",
      activeShiftInchargeDesignation: "SSE",
      updatedByUid: STOREMATE_UID,
      updatedAt: serverTs(),
    })
  );

  // ShiftIncharge CANNOT toggle shiftInchargeSelectorEnabled (Admin-only in Roles Manager)
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      shiftInchargeSelectorEnabled: false,
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );

  // Invalid designation (e.g. TECH_1) or invalid shift key is rejected
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_14_22",
      activeShiftInchargeStaffId: "staff_7",
      activeShiftInchargeName: "P. RAM KUMAR",
      activeShiftInchargeDesignation: "TECH_1",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "INVALID_KEY",
      activeShiftInchargeStaffId: "staff_sse_1",
      activeShiftInchargeName: "VENKATA KRISHNA",
      activeShiftInchargeDesignation: "SSE",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );

  // ShiftIncharge & Supervisor CAN update to a valid SSE/JE officer or clear selection
  await assertSucceeds(
    supDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_14_22",
      activeShiftInchargeStaffId: "staff_sse_1",
      activeShiftInchargeName: "VENKATA KRISHNA",
      activeShiftInchargeDesignation: "SSE",
      updatedByUid: SUP_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin CAN disable shiftInchargeSelectorEnabled in Roles Manager
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      shiftInchargeSelectorEnabled: false,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );

  // When disabled by Admin, ShiftIncharge CANNOT update activeShiftIncharge
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_22_06",
      activeShiftInchargeStaffId: "staff_je_2",
      activeShiftInchargeName: "K. MAHESH",
      activeShiftInchargeDesignation: "JE",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin CAN re-enable shiftInchargeSelectorEnabled, after which ShiftIncharge can select again
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      shiftInchargeSelectorEnabled: true,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    siDepot.collection("settings").doc("config").update({
      activeShiftInchargeShiftKey: "2026-11-29_SHIFT_22_06",
      activeShiftInchargeStaffId: "staff_je_2",
      activeShiftInchargeName: "K. MAHESH",
      activeShiftInchargeDesignation: "JE",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );

  // Only Admin can toggle showKzjRakesInPositionShare (Supervisor, ShiftIncharge, Technician denied)
  await assertFails(
    supDepot.collection("settings").doc("config").update({
      showKzjRakesInPositionShare: true,
      updatedByUid: SUP_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      showKzjRakesInPositionShare: true,
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("settings").doc("config").update({
      showKzjRakesInPositionShare: true,
      updatedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      showKzjRakesInPositionShare: true,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      showKzjRakesInPositionShare: false,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );
});

test("Shift Handover logs and SSE Shunting Instructions enforce strict ShiftIncharge / SSE / Admin access", async () => {
  await seedSharedDepotBase();
  const SSE_HO_UID = "sse_handover_uid";
  const JE_HO_UID = "je_handover_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const rolesCol = ctx.firestore().collection("depots").doc(DEPOT_ID).collection("userRoles");
    await rolesCol.doc(SSE_HO_UID).set({
      uid: SSE_HO_UID,
      email: "sse.ho@rail.in",
      displayName: "SSE RAMA RAO",
      role: "SSE",
      staffId: "staff_sse_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
    await rolesCol.doc(JE_HO_UID).set({
      uid: JE_HO_UID,
      email: "je.ho@rail.in",
      displayName: "JE SRINIVAS",
      role: "JE",
      staffId: "staff_je_1",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    });
  });

  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_HO_UID, { email: "sse.ho@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const jeDepot = testEnv.authenticatedContext(JE_HO_UID, { email: "je.ho@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);

  // --- 1. Shift Handovers ---
  const handoverPayload = {
    userId: DEPOT_ID,
    date: "2026-11-29",
    fromShift: "SHIFT_06_14",
    toShift: "SHIFT_14_22",
    priority: "IMPORTANT",
    note: "Road 2 rake air brake test pending; hand over R4 pantograph check to 14/22 shift.",
    createdByUid: SHIFT_INCHARGE_UID,
    createdByName: "JE R. SRINIVAS",
    acknowledgedByUid: "",
    acknowledgedByName: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Denied for Unauthenticated, Technician, Storemate, JE, and Supervisor
  await assertFails(unauthDepot.collection("shiftHandovers").get());
  await assertFails(techDepot.collection("shiftHandovers").get());
  await assertFails(storeDepot.collection("shiftHandovers").get());
  await assertFails(jeDepot.collection("shiftHandovers").get());
  await assertFails(supDepot.collection("shiftHandovers").get());
  await assertFails(
    techDepot.collection("shiftHandovers").doc("ho_tech").set({
      ...handoverPayload,
      createdByUid: TECH_UID,
    })
  );

  // Outgoing ShiftIncharge CAN create handover note
  await assertSucceeds(siDepot.collection("shiftHandovers").doc("ho_1").set(handoverPayload));

  // ShiftIncharge, SSE, and Admin CAN read shiftHandovers
  await assertSucceeds(siDepot.collection("shiftHandovers").get());
  await assertSucceeds(sseDepot.collection("shiftHandovers").get());
  await assertSucceeds(adminDepot.collection("shiftHandovers").get());

  // Incoming ShiftIncharge / SSE CAN acknowledge handover
  await assertSucceeds(
    sseDepot.collection("shiftHandovers").doc("ho_1").update({
      acknowledgedByUid: SSE_HO_UID,
      acknowledgedByName: "SSE RAMA RAO",
      updatedAt: serverTs(),
    })
  );

  // Technician CANNOT read or delete handover doc
  await assertFails(techDepot.collection("shiftHandovers").doc("ho_1").get());
  await assertFails(techDepot.collection("shiftHandovers").doc("ho_1").delete());

  // --- 2. SSE Shunting Instructions ---
  const shuntingPayload = {
    userId: DEPOT_ID,
    date: "2026-11-30",
    shiftType: "SHIFT_14_22",
    priority: "URGENT",
    instructions: "Shunt R4 from Yard Line 3 to Road 1 after 15:00 release; stable MEMU 67785 on Line 5.",
    createdByUid: SSE_HO_UID,
    createdByName: "SSE RAMA RAO",
    createdByRole: "SSE",
    completedByUid: "",
    completedByName: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // ShiftIncharge, Technician, Storemate, JE, Supervisor CANNOT create shunting instructions
  await assertFails(
    siDepot.collection("shuntingInstructions").doc("shunt_si").set({
      ...shuntingPayload,
      createdByUid: SHIFT_INCHARGE_UID,
      createdByRole: "SSE",
    })
  );
  await assertFails(techDepot.collection("shuntingInstructions").get());
  await assertFails(storeDepot.collection("shuntingInstructions").get());
  await assertFails(jeDepot.collection("shuntingInstructions").get());
  await assertFails(supDepot.collection("shuntingInstructions").get());

  // SSE CAN create shunting instructions for a chosen date and shift
  await assertSucceeds(sseDepot.collection("shuntingInstructions").doc("shunt_1").set(shuntingPayload));

  // Admin CAN also create shunting instructions
  await assertSucceeds(
    adminDepot.collection("shuntingInstructions").doc("shunt_admin").set({
      ...shuntingPayload,
      date: "2026-11-30",
      shiftType: "SHIFT_22_06",
      createdByUid: ADMIN_UID,
      createdByName: "VINOD ADMIN",
      createdByRole: "ADMIN",
    })
  );

  // ShiftIncharge CAN read shunting instructions and mark execution completed, but CANNOT alter text or delete
  await assertSucceeds(siDepot.collection("shuntingInstructions").get());
  await assertFails(
    siDepot.collection("shuntingInstructions").doc("shunt_1").update({
      instructions: "Tampered shunting order",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    siDepot.collection("shuntingInstructions").doc("shunt_1").update({
      completedByUid: SHIFT_INCHARGE_UID,
      completedByName: "JE R. SRINIVAS",
      updatedAt: serverTs(),
    })
  );
  await assertFails(siDepot.collection("shuntingInstructions").doc("shunt_1").delete());

  // SSE and Admin CAN edit and delete shunting instructions, and delete handovers
  await assertSucceeds(
    sseDepot.collection("shuntingInstructions").doc("shunt_1").update({
      date: "2026-12-01",
      shiftType: "SHIFT_06_14",
      priority: "IMPORTANT",
      instructions: "Updated: shunt R4 to Road 2 at 07:30.",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(sseDepot.collection("shuntingInstructions").doc("shunt_1").delete());
  await assertSucceeds(adminDepot.collection("shuntingInstructions").doc("shunt_admin").delete());
  await assertSucceeds(adminDepot.collection("shiftHandovers").doc("ho_1").delete());
});

test("Admin Roles Manager toggle controls Shift Handover & SSE Shunting Instructions access", async () => {
  await seedSharedDepotBase();
  const SSE_TOGGLE_UID = "sse-handover-toggle-uid";
  const nowTs = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("depots").doc(DEPOT_ID).collection("userRoles").doc(SSE_TOGGLE_UID).set({
      uid: SSE_TOGGLE_UID,
      email: "sse.toggle@example.com",
      displayName: "SSE TOGGLE",
      role: "SSE",
      staffId: "staff_sse_toggle",
      updatedByUid: ADMIN_UID,
      createdAt: nowTs,
      updatedAt: nowTs,
    });
    await db.collection("depots").doc(DEPOT_ID).collection("settings").doc("config").set({
      allowTechnicianShare: true,
      showShunterForTechnicians: false,
      includeShunterInExport: false,
      shiftInchargeSelectorEnabled: true,
      shiftHandoverAndShuntingEnabled: true,
      updatedByUid: ADMIN_UID,
      createdAt: nowTs,
      updatedAt: nowTs,
    });
  });

  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_TOGGLE_UID, { email: "sse.toggle@example.com", email_verified: true }).firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  // Non-admin roles (SSE, ShiftIncharge, Technician) CANNOT toggle shiftHandoverAndShuntingEnabled
  await assertFails(
    sseDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: false,
      updatedByUid: SSE_TOGGLE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    siDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: false,
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: false,
      updatedByUid: TECH_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin CANNOT write non-boolean value
  await assertFails(
    adminDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: "false",
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );

  // Admin CAN disable the Shift Handover & Shunting feature
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: false,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );

  const handoverPayload = {
    userId: DEPOT_ID,
    date: "2026-11-30",
    fromShift: "SHIFT_06_14",
    toShift: "SHIFT_14_22",
    priority: "NORMAL",
    note: "Disabled test handover note",
    createdByUid: SHIFT_INCHARGE_UID,
    createdByName: "JE TEST",
    acknowledgedByUid: "",
    acknowledgedByName: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  const shuntingPayload = {
    userId: DEPOT_ID,
    date: "2026-11-30",
    shiftType: "SHIFT_14_22",
    priority: "IMPORTANT",
    instructions: "Disabled test shunting instruction",
    createdByUid: SSE_TOGGLE_UID,
    createdByName: "SSE TOGGLE",
    createdByRole: "SSE",
    completedByUid: "",
    completedByName: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // While disabled, ShiftIncharge, SSE, and Admin CANNOT read or write shiftHandovers or shuntingInstructions
  await assertFails(siDepot.collection("shiftHandovers").get());
  await assertFails(sseDepot.collection("shiftHandovers").get());
  await assertFails(adminDepot.collection("shiftHandovers").get());
  await assertFails(siDepot.collection("shiftHandovers").doc("ho_disabled").set(handoverPayload));
  await assertFails(siDepot.collection("shuntingInstructions").get());
  await assertFails(sseDepot.collection("shuntingInstructions").get());
  await assertFails(sseDepot.collection("shuntingInstructions").doc("shunt_disabled").set(shuntingPayload));

  // Admin CAN re-enable the feature, immediately restoring ShiftIncharge, SSE, and Admin access
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").update({
      shiftHandoverAndShuntingEnabled: true,
      updatedByUid: ADMIN_UID,
      updatedAt: serverTs(),
    })
  );

  await assertSucceeds(siDepot.collection("shiftHandovers").doc("ho_enabled").set(handoverPayload));
  await assertSucceeds(sseDepot.collection("shuntingInstructions").doc("shunt_enabled").set(shuntingPayload));
  await assertSucceeds(siDepot.collection("shuntingInstructions").get());
  await assertSucceeds(sseDepot.collection("shiftHandovers").get());

  // ShiftIncharge CAN forward both handover notes and shunting instructions to next shift when enabled
  await assertSucceeds(
    siDepot.collection("shiftHandovers").doc("ho_enabled").update({
      forwardedToDate: "2026-11-30",
      forwardedToShift: "SHIFT_22_06",
      forwardedByUid: SHIFT_INCHARGE_UID,
      forwardedByName: "JE TEST",
      acknowledgedByUid: "",
      acknowledgedByName: "",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    siDepot.collection("shuntingInstructions").doc("shunt_enabled").update({
      forwardedToDate: "2026-11-30",
      forwardedToShift: "SHIFT_22_06",
      forwardedByUid: SHIFT_INCHARGE_UID,
      forwardedByName: "JE TEST",
      completedByUid: "",
      completedByName: "",
      updatedAt: serverTs(),
    })
  );

  // Cleanup
  await assertSucceeds(adminDepot.collection("shiftHandovers").doc("ho_enabled").delete());
  await assertSucceeds(adminDepot.collection("shuntingInstructions").doc("shunt_enabled").delete());
});

test("RakeFormation validates optional lastIaDate, lastIcDate, and lastPohDate ISO dates on create and update", async () => {
  await seedSharedDepotBase();
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const rakeDoc = siDepot.collection("rakes").doc("rake_maint_dates_1");
  const validRake = {
    userId: DEPOT_ID,
    rakeName: "188401-188402",
    category: "EMU_3PHASE_12CAR",
    make: "MEDHA",
    tcasFitted: true,
    startEnd: "HYB",
    finishEnd: "LPI",
    remarks: "Maintenance history tracked",
    sortOrder: 10,
    coaches: [
      { position: 1, coachNumber: "188401", coachType: "DTC", altNumber: "", endTag: "HYB" },
      { position: 2, coachNumber: "188402", coachType: "MC", altNumber: "", endTag: "" },
    ],
    lastIaDate: "2026-11-29",
    lastIcDate: "2026-10-15",
    lastPohDate: "2025-07-20",
    updatedByUid: SHIFT_INCHARGE_UID,
    updatedByName: "Shift Incharge",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // ShiftIncharge can create rake with valid ISO maintenance dates
  await assertSucceeds(rakeDoc.set(validRake));

  // Technician can read rake including maintenance dates
  await assertSucceeds(techDepot.collection("rakes").doc("rake_maint_dates_1").get());

  // ShiftIncharge can update lastIaDate/lastIcDate/lastPohDate with valid ISO dates or empty string
  await assertSucceeds(
    rakeDoc.update({
      lastIaDate: "2026-11-30",
      lastIcDate: "",
      lastPohDate: "2025-07-20",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );

  // Reject malformed non-ISO date format on update
  await assertFails(
    rakeDoc.update({
      lastIaDate: "30-11-2026",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );

  // Reject malformed POH date on create
  await assertFails(
    siDepot.collection("rakes").doc("rake_maint_dates_bad").set({
      ...validRake,
      lastPohDate: "20/07/2025",
    })
  );

  // Vande Bharat rake validates optional lastMonthlyDate, lastQuarterlyDate, lastNinthMonthlyDate, and lastSs1Date
  const vbRakeDoc = siDepot.collection("rakes").doc("rake_vb_maint_dates_1");
  const validVbRake = {
    ...validRake,
    rakeName: "20833-20834 VB",
    category: "VANDE_BHARAT",
    lastIaDate: "",
    lastIcDate: "",
    lastPohDate: "",
    lastMonthlyDate: "2026-11-10",
    lastQuarterlyDate: "2026-10-05",
    lastNinthMonthlyDate: "2026-08-20",
    lastSs1Date: "2025-12-15",
  };
  await assertSucceeds(vbRakeDoc.set(validVbRake));
  await assertSucceeds(
    vbRakeDoc.update({
      lastMonthlyDate: "2026-12-01",
      lastNinthMonthlyDate: "",
      lastSs1Date: "2026-01-10",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    vbRakeDoc.update({
      lastSs1Date: "10-01-2026",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );

  // Cleanup
  await assertSucceeds(adminDepot.collection("rakes").doc("rake_maint_dates_1").delete());
  await assertSucceeds(adminDepot.collection("rakes").doc("rake_vb_maint_dates_1").delete());
});

test("ShiftIncharge, SSE, and Admin can reassign daily rakeSchedule road numbers (including IC2) even when RAKES menu is READ_ONLY", async () => {
  await seedSharedDepotBase();
  const SSE_ROAD_UID = "sse-road-swap-uid";
  const nowTs = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("depots").doc(DEPOT_ID).collection("userRoles").doc(SSE_ROAD_UID).set({
      uid: SSE_ROAD_UID,
      email: "sse.road@example.com",
      displayName: "SSE Officer",
      role: "SSE",
      staffId: "staff_sse_road",
      updatedByUid: ADMIN_UID,
      createdAt: nowTs,
      updatedAt: nowTs,
    });
  });

  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_ROAD_UID, { email: "sse.road@example.com", email_verified: true }).firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  const scheduleDate = istDateOffset(1);
  const initialRoads = {
    ROAD_1: {
      road: "ROAD_1",
      rakeId: "rake_emu3p_1",
      rakeName: "188396-188397",
      rakeCategory: "EMU_3PHASE_12CAR",
      coachCount: 12,
      granularity: "BASIC_UNIT_WISE",
      itemSchedules: { U_1: "IA", U_2: "IC2", U_3: "IC", U_4: "TRIP" },
      itemLabels: { U_1: "Unit 1", U_2: "Unit 2", U_3: "Unit 3", U_4: "Unit 4" },
      remarks: "Planned on Road 1",
    },
    ROAD_2: {
      road: "ROAD_2",
      rakeId: "rake_vb_1",
      rakeName: "KCG VB",
      rakeCategory: "VANDE_BHARAT",
      coachCount: 16,
      granularity: "BASIC_UNIT_WISE",
      itemSchedules: { U_1: "WEEKLY", U_2: "MONTHLY", U_3: "QUARTERLY", U_4: "NINTH_MONTHLY" },
      itemLabels: { U_1: "Unit 1", U_2: "Unit 2", U_3: "Unit 3", U_4: "Unit 4" },
      remarks: "Planned on Road 2",
    },
  };

  // Supervisor saves schedule a day before with IC2 on EMU and Weekly/Monthly/Quarterly/9th MONTHLY on Vande Bharat
  await assertSucceeds(
    supDepot.collection("rakeSchedules").doc(scheduleDate).set({
      userId: DEPOT_ID,
      date: scheduleDate,
      roads: initialRoads,
      remarks: "Night planning",
      updatedByUid: SUP_UID,
      updatedByName: "Supervisor",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Restrict ShiftIncharge RAKES menu override to READ_ONLY — ShiftIncharge must STILL be allowed to swap road numbers
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: { SHIFT_INCHARGE: { RAKES: "READ_ONLY" } },
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  const swappedRoads = {
    ROAD_1: { ...initialRoads.ROAD_2, road: "ROAD_1" },
    ROAD_2: { ...initialRoads.ROAD_1, road: "ROAD_2" },
  };

  // ShiftIncharge CAN swap Road 1 <-> Road 2
  await assertSucceeds(
    siDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: swappedRoads,
      remarks: "Night planning",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );

  // SSE CAN move Road 2 -> Road 3
  const movedRoads = {
    ROAD_1: swappedRoads.ROAD_1,
    ROAD_3: { ...swappedRoads.ROAD_2, road: "ROAD_3" },
  };
  await assertSucceeds(
    sseDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: movedRoads,
      remarks: "Night planning",
      updatedByUid: SSE_ROAD_UID,
      updatedByName: "SSE Officer",
      updatedAt: serverTs(),
    })
  );

  // Technician STILL CANNOT modify road numbers
  await assertFails(
    techDepot.collection("rakeSchedules").doc(scheduleDate).update({
      roads: initialRoads,
      remarks: "Unauthorized swap",
      updatedByUid: TECH_UID,
      updatedByName: "Technician",
      updatedAt: serverTs(),
    })
  );

  // Cleanup
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(scheduleDate).delete());
});

test("Rake Position & Schedule updates mirror Kotlin full updateFields and safely heal legacy docs lacking createdAt/userId", async () => {
  await seedSharedDepotBase();
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);

  const legacyPosId = "2026-12-04_EVENING";
  const legacySchedId = "2026-12-04";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const depot = ctx.firestore().collection("depots").doc(DEPOT_ID);
    await depot.collection("rakePositions").doc(legacyPosId).set({
      userId: "legacy_uid_123",
      date: "",
      session: "Evening",
      positions: { R1: "rake_emu3p_1" },
      positionLabels: { R1: "188396-188397" },
      remarks: "",
      updatedByUid: ADMIN_UID,
      updatedByName: "Vinod Chinthawar",
      createdAt: 1733300000000,
      updatedAt: new Date(Date.now() - 60000),
    });
    await depot.collection("rakeSchedules").doc(legacySchedId).set({
      date: legacySchedId,
      roads: {},
      remarks: "",
      updatedByUid: ADMIN_UID,
      updatedByName: "Vinod Chinthawar",
    });
  });

  // Kotlin saveRakePosition updateFields (with userId, date, session, trainNumbers, tmrNumbers) succeeds and heals legacy fields
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(legacyPosId).update({
      userId: DEPOT_ID,
      date: "2026-12-04",
      session: "EVENING",
      positions: { R1: "rake_emu3p_1", R2: "rake_emu3p_2" },
      positionLabels: { R1: "188396-188397", R2: "188398-188399" },
      trainNumbers: {},
      tmrNumbers: {},
      remarks: "Updated evening links",
      updatedByUid: ADMIN_UID,
      updatedByName: "Vinod Chinthawar",
      updatedAt: serverTs(),
    })
  );

  // Subsequent update continues to succeed cleanly while immutable date/session/userId remain protected
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(legacyPosId).update({
      userId: DEPOT_ID,
      date: "2026-12-04",
      session: "EVENING",
      positions: { R1: "rake_emu3p_1" },
      positionLabels: { R1: "188396-188397" },
      trainNumbers: { R1: "47101" },
      tmrNumbers: {},
      remarks: "Re-saved evening link",
      updatedByUid: ADMIN_UID,
      updatedByName: "Vinod Chinthawar",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    adminDepot.collection("rakePositions").doc(legacyPosId).update({
      userId: "other_depot",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("rakePositions").doc(legacyPosId).update({
      remarks: "Unauthorized tech update",
      updatedAt: serverTs(),
    })
  );

  // Kotlin saveDailyRakeSchedule updateFields heals legacy schedule lacking userId/createdAt
  await assertSucceeds(
    adminDepot.collection("rakeSchedules").doc(legacySchedId).update({
      userId: DEPOT_ID,
      date: legacySchedId,
      roads: {},
      remarks: "Healed daily schedule",
      updatedByUid: ADMIN_UID,
      updatedByName: "Vinod Chinthawar",
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    techDepot.collection("rakeSchedules").doc(legacySchedId).update({
      remarks: "Unauthorized schedule edit",
      updatedAt: serverTs(),
    })
  );

  // Cleanup
  await assertSucceeds(adminDepot.collection("rakePositions").doc(legacyPosId).delete());
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(legacySchedId).delete());
});

test("Past-date Rake Positions and Daily Rake Schedules are locked for ALL non-Admin roles; Admin retains full edit/clear/delete control, while current date allows authorized edits/clears", async () => {
  await seedSharedDepotBase();
  const JE_LOCK_UID = "je-past-lock-uid";
  const SSE_LOCK_UID = "sse-past-lock-uid";
  const STN_LOCK_UID = "stn-0614-past-lock-uid";
  const todayDate = istDateOffset(0);
  const pastDate = istDateOffset(-1);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const depot = ctx.firestore().collection("depots").doc(DEPOT_ID);
    const seedRole = (uid, email, displayName, role, staffId) =>
      depot.collection("userRoles").doc(uid).set({
        uid,
        email,
        displayName,
        role,
        staffId,
        updatedByUid: ADMIN_UID,
        createdAt: serverTs(),
        updatedAt: serverTs(),
      });
    await seedRole(JE_LOCK_UID, "je.lock@rail.in", "JE Officer", "JE", "staff_je_lock");
    await seedRole(SSE_LOCK_UID, "sse.lock@rail.in", "SSE Officer", "SSE", "staff_sse_lock");
    await seedRole(STN_LOCK_UID, "stn.lock@rail.in", "Station SC 0614", "TECHNICIAN", "staff_stn_lock");

    // Assign station staff to BOTH pastDate and todayDate Morning 06_14 Station SC slot
    for (const d of [pastDate, todayDate]) {
      await depot.collection("assignments").doc(`${d}_SHIFT_06_14_STATION_SC_0`).set({
        userId: DEPOT_ID,
        date: d,
        shiftType: "SHIFT_06_14",
        dutyArea: "STATION_SC",
        roleType: "GENERAL_DUTY",
        slotIndex: 0,
        staffId: "staff_stn_lock",
        staffName: "Station SC 0614",
        isEmergencyOverride: false,
        overrideReason: "",
        createdAt: serverTs(),
        updatedAt: serverTs(),
      });
    }
  });

  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const sseDepot = testEnv.authenticatedContext(SSE_LOCK_UID, { email: "sse.lock@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const jeDepot = testEnv.authenticatedContext(JE_LOCK_UID, { email: "je.lock@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);
  const siDepot = shiftInchargeContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const stnDepot = testEnv.authenticatedContext(STN_LOCK_UID, { email: "stn.lock@rail.in", email_verified: true })
    .firestore().collection("depots").doc(DEPOT_ID);

  const pastPosId = `${pastDate}_MORNING`;
  const todayPosId = `${todayDate}_MORNING`;
  const newPastPosId = `${istDateOffset(-2)}_EVENING`;

  const makePosPayload = (date, session, uid, name, positions, labels) => ({
    userId: DEPOT_ID,
    date,
    session,
    positions,
    positionLabels: labels,
    trainNumbers: {},
    tmrNumbers: {},
    remarks: `${session} remarks`,
    updatedByUid: uid,
    updatedByName: name,
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });

  const makeSchedPayload = (date, uid, name) => ({
    userId: DEPOT_ID,
    date,
    roads: {
      ROAD_1: {
        road: "ROAD_1",
        rakeId: "rake_emu3p_1",
        rakeName: "188396-188397",
        rakeCategory: "EMU_3PHASE_12CAR",
        coachCount: 12,
        granularity: "BASIC_UNIT_WISE",
        itemSchedules: { U_1: "IA", U_2: "TRIP" },
        itemLabels: { U_1: "Unit 1", U_2: "Unit 2" },
        remarks: "Pit 1",
      },
    },
    remarks: "Daily schedule",
    updatedByUid: uid,
    updatedByName: name,
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });

  // Seed saved past-date documents as Admin
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(pastPosId).set(
      makePosPayload(pastDate, "MORNING", ADMIN_UID, "Admin", { R1: "rake_emu3p_1" }, { R1: "188396-188397" })
    )
  );
  await assertSucceeds(
    adminDepot.collection("rakeSchedules").doc(pastDate).set(
      makeSchedPayload(pastDate, ADMIN_UID, "Admin")
    )
  );

  // Authorized staff CAN create, edit, and clear on CURRENT date (todayDate)
  await assertSucceeds(
    stnDepot.collection("rakePositions").doc(todayPosId).set(
      makePosPayload(todayDate, "MORNING", STN_LOCK_UID, "Station SC 0614", { R1: "rake_emu3p_1" }, { R1: "188396-188397" })
    )
  );
  await assertSucceeds(
    stnDepot.collection("rakePositions").doc(todayPosId).update({
      positions: {},
      positionLabels: {},
      remarks: "Cleared on current date",
      updatedByUid: STN_LOCK_UID,
      updatedByName: "Station SC 0614",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    supDepot.collection("rakeSchedules").doc(todayDate).set(
      makeSchedPayload(todayDate, SUP_UID, "Supervisor")
    )
  );
  await assertSucceeds(
    siDepot.collection("rakeSchedules").doc(todayDate).update({
      roads: {},
      remarks: "Cleared on current date",
      updatedByUid: SHIFT_INCHARGE_UID,
      updatedByName: "Shift Incharge",
      updatedAt: serverTs(),
    })
  );

  // On PAST date: ALL non-Admin roles (Supervisor, SSE, JE, ShiftIncharge, Assigned Station Staff, Technician) are DENIED create, update, clear, road swap, and delete
  for (const [label, depot, uid] of [
    ["Supervisor", supDepot, SUP_UID],
    ["SSE", sseDepot, SSE_LOCK_UID],
    ["JE", jeDepot, JE_LOCK_UID],
    ["ShiftIncharge", siDepot, SHIFT_INCHARGE_UID],
    ["AssignedStation", stnDepot, STN_LOCK_UID],
    ["Technician", techDepot, TECH_UID],
  ]) {
    await assertFails(
      depot.collection("rakePositions").doc(newPastPosId).set(
        makePosPayload(istDateOffset(-2), "EVENING", uid, label, { R1: "rake_emu3p_1" }, { R1: "188396-188397" })
      )
    );
    await assertFails(
      depot.collection("rakePositions").doc(pastPosId).update({
        positions: {},
        positionLabels: {},
        remarks: `${label} attempted clear on past date`,
        updatedByUid: uid,
        updatedByName: label,
        updatedAt: serverTs(),
      })
    );
    await assertFails(depot.collection("rakePositions").doc(pastPosId).delete());

    await assertFails(
      depot.collection("rakeSchedules").doc(istDateOffset(-2)).set(
        makeSchedPayload(istDateOffset(-2), uid, label)
      )
    );
    await assertFails(
      depot.collection("rakeSchedules").doc(pastDate).update({
        roads: {},
        remarks: `${label} attempted schedule clear on past date`,
        updatedByUid: uid,
        updatedByName: label,
        updatedAt: serverTs(),
      })
    );
    await assertFails(depot.collection("rakeSchedules").doc(pastDate).delete());
  }

  // On PAST date: Admin CAN edit, clear, and delete both rakePositions and rakeSchedules
  await assertSucceeds(
    adminDepot.collection("rakePositions").doc(pastPosId).update({
      positions: {},
      positionLabels: {},
      remarks: "Cleared by Admin on past date",
      updatedByUid: ADMIN_UID,
      updatedByName: "Admin",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDepot.collection("rakeSchedules").doc(pastDate).update({
      roads: {},
      remarks: "Cleared by Admin on past date",
      updatedByUid: ADMIN_UID,
      updatedByName: "Admin",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(adminDepot.collection("rakePositions").doc(pastPosId).delete());
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(pastDate).delete());
  await assertSucceeds(adminDepot.collection("rakePositions").doc(todayPosId).delete());
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(todayDate).delete());
});

test("Storemate dutyDrafts accept valid unassignedDispositions, reject oversized lists, and allow Supervisor approval", async () => {
  await seedSharedDepotBase();
  const storeDepot = storemateContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);

  // Valid dutyDraft with unassignedDispositions succeeds for Storemate
  await assertSucceeds(
    storeDepot.collection("dutyDrafts").doc("draft_dispositions_ok").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-12-10",
      status: "PENDING",
      submittedByUid: STOREMATE_UID,
      submittedByName: "Depot Storemate",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [
        {
          slotId: "2026-12-10_SHIFT_06_14_SHED_0",
          date: "2026-12-10",
          shiftType: "SHIFT_06_14",
          dutyArea: "SHED",
          roleType: "POINTSMAN",
          slotIndex: 0,
          staffId: "staff_29",
          staffName: "G. RAJESH",
        },
      ],
      unassignedDispositions: [
        { staffId: "staff_7", staffName: "P. RAM KUMAR", disposition: "LEAVE" },
        { staffId: "staff_8", staffName: "K. DANIEL RAJ", disposition: "REST" },
      ],
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Storemate can update pending draft's unassignedDispositions
  await assertSucceeds(
    storeDepot.collection("dutyDrafts").doc("draft_dispositions_ok").update({
      unassignedDispositions: [
        { staffId: "staff_7", staffName: "P. RAM KUMAR", disposition: "REST" },
      ],
      updatedAt: serverTs(),
    })
  );

  // Oversized unassignedDispositions (> 100 entries) is rejected
  const oversized = Array.from({ length: 101 }, (_, i) => ({
    staffId: `staff_${i}`,
    staffName: `Staff ${i}`,
    disposition: "REST",
  }));
  await assertFails(
    storeDepot.collection("dutyDrafts").doc("draft_dispositions_bad").set({
      depotId: DEPOT_ID,
      dutyDate: "2026-12-11",
      status: "PENDING",
      submittedByUid: STOREMATE_UID,
      submittedByName: "Depot Storemate",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      proposedSlots: [
        {
          slotId: "2026-12-11_SHIFT_06_14_SHED_0",
          date: "2026-12-11",
          shiftType: "SHIFT_06_14",
          dutyArea: "SHED",
          roleType: "POINTSMAN",
          slotIndex: 0,
          staffId: "staff_29",
          staffName: "G. RAJESH",
        },
      ],
      unassignedDispositions: oversized,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Supervisor can approve the draft
  await assertSucceeds(
    supDepot.collection("dutyDrafts").doc("draft_dispositions_ok").update({
      status: "APPROVED",
      reviewedByUid: SUP_UID,
      reviewedByName: "VENKATA KRISHNA",
      reviewNotes: "Approved with Leave/Rest",
      updatedAt: serverTs(),
    })
  );
});

test("Storemate defaults to EDIT_WITH_APPROVAL for RAKES: cannot directly edit rakeSchedules, can submit/update PENDING rakeDrafts, and Supervisor can batch-approve or return", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const storeDb = storemateContext().firestore();
  const storeDepot = storeDb.collection("depots").doc(DEPOT_ID);
  const supDb = supervisorContext().firestore();
  const supDepot = supDb.collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const targetDate = istDateOffset(1);
  const pastDate = istDateOffset(-1);
  const roadsPayload = {
    ROAD_1: {
      road: "ROAD_1",
      rakeId: "rake_emu3p_1",
      rakeName: "188396-188397",
      rakeCategory: "EMU_3PHASE_12CAR",
      coachCount: 12,
      granularity: "BASIC_UNIT_WISE",
      itemSchedules: { U_1: "IA", U_2: "TRIP" },
      itemLabels: { U_1: "Unit 1", U_2: "Unit 2" },
      remarks: "Storemate planned IA & Trip",
    },
  };

  const makeDraftDoc = (date, uid, name, overrides = {}) => ({
    depotId: DEPOT_ID,
    userId: DEPOT_ID,
    scheduleDate: date,
    date,
    status: "PENDING",
    roads: roadsPayload,
    remarks: "Draft schedule submitted for approval",
    submittedByUid: uid,
    submittedByName: name,
    reviewedByUid: "",
    reviewedByName: "",
    reviewNotes: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
    ...overrides,
  });

  // Unauthenticated cannot read or create rakeDrafts
  await assertFails(unauthDepot.collection("rakeDrafts").get());
  await assertFails(
    unauthDepot.collection("rakeDrafts").doc("rake_draft_unauth").set(
      makeDraftDoc(targetDate, STOREMATE_UID, "Depot Storemate")
    )
  );

  // Storemate can read rakeSchedules & rakeDrafts, CANNOT directly write rakeSchedules
  await assertSucceeds(storeDepot.collection("rakeSchedules").get());
  await assertSucceeds(storeDepot.collection("rakeDrafts").get());
  await assertFails(
    storeDepot.collection("rakeSchedules").doc(targetDate).set({
      userId: DEPOT_ID,
      date: targetDate,
      roads: roadsPayload,
      remarks: "Direct write attempt",
      updatedByUid: STOREMATE_UID,
      updatedByName: "Depot Storemate",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Technician (READ_ONLY by default) CANNOT create rakeDrafts
  await assertFails(
    techDepot.collection("rakeDrafts").doc("rake_draft_tech_denied").set(
      makeDraftDoc(targetDate, TECH_UID, "P. RAM KUMAR")
    )
  );

  // Storemate CANNOT submit a past-date draft, self-approve on create, or spoof submittedByUid
  await assertFails(
    storeDepot.collection("rakeDrafts").doc("rake_draft_past").set(
      makeDraftDoc(pastDate, STOREMATE_UID, "Depot Storemate")
    )
  );
  await assertFails(
    storeDepot.collection("rakeDrafts").doc("rake_draft_self_approve").set(
      makeDraftDoc(targetDate, STOREMATE_UID, "Depot Storemate", { status: "APPROVED" })
    )
  );
  await assertFails(
    storeDepot.collection("rakeDrafts").doc("rake_draft_spoof").set(
      makeDraftDoc(targetDate, SUP_UID, "VENKATA KRISHNA")
    )
  );

  // Storemate CAN submit a valid PENDING draft and update their own PENDING draft
  const draftId = "rake_draft_storemate_1";
  await assertSucceeds(
    storeDepot.collection("rakeDrafts").doc(draftId).set(
      makeDraftDoc(targetDate, STOREMATE_UID, "Depot Storemate")
    )
  );
  await assertSucceeds(
    storeDepot.collection("rakeDrafts").doc(draftId).update({
      roads: {
        ...roadsPayload,
        ROAD_2: {
          road: "ROAD_2",
          rakeId: "rake_vb_1",
          rakeName: "KCG VB",
          rakeCategory: "VANDE_BHARAT",
          coachCount: 16,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "WEEKLY" },
          itemLabels: { U_1: "Unit 1" },
          remarks: "Updated road 2",
        },
      },
      remarks: "Updated draft remarks",
      submittedByName: "Depot Storemate",
      updatedAt: serverTs(),
    })
  );

  // Storemate CANNOT self-approve or reject via update
  await assertFails(
    storeDepot.collection("rakeDrafts").doc(draftId).update({
      status: "APPROVED",
      reviewedByUid: STOREMATE_UID,
      reviewedByName: "Depot Storemate",
      updatedAt: serverTs(),
    })
  );

  // Supervisor (FULL_CONTROL) CAN atomically approve via batch: write rakeSchedules/{date} + mark draft APPROVED
  const batch = supDb.batch();
  batch.set(supDepot.collection("rakeSchedules").doc(targetDate), {
    userId: DEPOT_ID,
    date: targetDate,
    roads: roadsPayload,
    remarks: "Updated draft remarks",
    updatedByUid: SUP_UID,
    updatedByName: "VENKATA KRISHNA",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.update(supDepot.collection("rakeDrafts").doc(draftId), {
    status: "APPROVED",
    reviewedByUid: SUP_UID,
    reviewedByName: "VENKATA KRISHNA",
    reviewNotes: "Approved and published to Today's Schedule.",
    updatedAt: serverTs(),
  });
  await assertSucceeds(batch.commit());

  // Once APPROVED, Storemate CANNOT edit or delete the finalized draft
  await assertFails(
    storeDepot.collection("rakeDrafts").doc(draftId).update({
      remarks: "Post-approval tamper",
      updatedAt: serverTs(),
    })
  );
  await assertFails(storeDepot.collection("rakeDrafts").doc(draftId).delete());

  // Storemate submits a 2nd draft; Supervisor returns it with REJECTED status and reviewNotes
  const draftId2 = "rake_draft_storemate_2";
  await assertSucceeds(
    storeDepot.collection("rakeDrafts").doc(draftId2).set(
      makeDraftDoc(targetDate, STOREMATE_UID, "Depot Storemate")
    )
  );
  await assertSucceeds(
    supDepot.collection("rakeDrafts").doc(draftId2).update({
      status: "REJECTED",
      reviewedByUid: SUP_UID,
      reviewedByName: "VENKATA KRISHNA",
      reviewNotes: "Shift Road 1 rake to Road 3",
      updatedAt: serverTs(),
    })
  );

  // Storemate can withdraw/delete own PENDING draft
  const draftId3 = "rake_draft_storemate_3";
  await assertSucceeds(
    storeDepot.collection("rakeDrafts").doc(draftId3).set(
      makeDraftDoc(targetDate, STOREMATE_UID, "Depot Storemate")
    )
  );
  await assertSucceeds(storeDepot.collection("rakeDrafts").doc(draftId3).delete());

  // Dynamic roleMenuAccess override: granting TECHNICIAN RAKES = EDIT_WITH_APPROVAL lets Technician submit rakeDrafts
  await assertSucceeds(
    adminDepot.collection("settings").doc("config").set({
      allowTechnicianShare: true,
      roleMenuAccess: { TECHNICIAN: { RAKES: "EDIT_WITH_APPROVAL" } },
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    techDepot.collection("rakeDrafts").doc("rake_draft_tech_allowed").set(
      makeDraftDoc(targetDate, TECH_UID, "P. RAM KUMAR")
    )
  );

  // Storemate can revise and resubmit their REJECTED draft back to PENDING (clearing reviewNotes)
  await assertSucceeds(
    storeDepot.collection("rakeDrafts").doc(draftId2).update({
      status: "PENDING",
      remarks: "Fixed Road 1 to Road 3",
      reviewedByUid: "",
      reviewedByName: "",
      reviewNotes: "",
      updatedAt: serverTs(),
    })
  );
  // Cannot inject fake reviewNotes when resubmitting
  await assertFails(
    storeDepot.collection("rakeDrafts").doc(draftId2).update({
      status: "PENDING",
      reviewNotes: "Self-cleared with fake note",
      updatedAt: serverTs(),
    })
  );

  // PWA compatibility: verified user invited as STOREMATE via roleInvites (no userRoles/{uid} doc yet) can submit PWA rakeDraft
  const PWA_STOREMATE_UID = "pwa_storemate_invited_uid";
  const PWA_STOREMATE_EMAIL = "pwa.storemate@example.com";
  await assertSucceeds(
    adminDepot.collection("roleInvites").doc(PWA_STOREMATE_EMAIL).set({
      email: PWA_STOREMATE_EMAIL,
      displayName: "PWA Storemate",
      role: "STOREMATE",
      staffId: "",
      updatedByUid: ADMIN_UID,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  const pwaStoremateDepot = testEnv.authenticatedContext(PWA_STOREMATE_UID, {
    email: PWA_STOREMATE_EMAIL,
    email_verified: true,
  }).firestore().collection("depots").doc(DEPOT_ID);
  await assertSucceeds(
    pwaStoremateDepot.collection("rakeDrafts").doc("rake_draft_pwa_invite").set({
      date: targetDate,
      status: "PENDING",
      roads: {
        ROAD_1: {
          road: "ROAD_1",
          rakeId: "rake_emu3p_1",
          rakeName: "188396-188397",
          rakeCategory: "EMU_3PHASE_12CAR",
          coachCount: 12,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "IA" },
        },
      },
      remarks: "Submitted from PWA",
      submittedByUid: PWA_STOREMATE_UID,
      submittedByName: "PWA Storemate",
      submittedByRole: "STOREMATE",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    pwaStoremateDepot.collection("rakeDrafts").doc("rake_draft_pwa_invite").update({
      roads: {
        ROAD_1: {
          road: "ROAD_1",
          rakeId: "rake_emu3p_1",
          rakeName: "188396-188397",
          rakeCategory: "EMU_3PHASE_12CAR",
          coachCount: 12,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "IA" },
        },
        ROAD_2: {
          road: "ROAD_2",
          rakeId: "rake_conv_1",
          rakeName: "109049B-61B-52B",
          rakeCategory: "EMU_CONV_9CAR",
          coachCount: 9,
          granularity: "COACH_WISE",
          itemSchedules: { C_1: "TRIP" },
        },
        ROAD_3: {
          road: "ROAD_3",
          rakeId: "rake_memu_1",
          rakeName: "198870-198866",
          rakeCategory: "MEMU_BHEL",
          coachCount: 12,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "IC" },
        },
        ROAD_4: {
          road: "ROAD_4",
          rakeId: "rake_vb_1",
          rakeName: "KCG VB",
          rakeCategory: "VANDE_BHARAT",
          coachCount: 16,
          granularity: "BASIC_UNIT_WISE",
          itemSchedules: { U_1: "WEEKLY" },
          extensionOf: "ROAD_1",
        },
      },
      remarks: "Updated 4 roads from PWA",
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    supDepot.collection("rakeDrafts").doc("rake_draft_pwa_invite").update({
      status: "APPROVED",
      reviewedByUid: SUP_UID,
      reviewedByName: "VENKATA KRISHNA",
      reviewNotes: "Approved PWA draft",
      updatedAt: serverTs(),
    })
  );

  // PWA flexible schema compatibility: setDoc upsert with extra PWA keys (id, note, targetDate, proposedSchedule),
  // null review fields, ISO timestamp strings, and 4 roads without granularity
  const pwaDocId = `schedule.${istDateOffset(0)}:${PWA_STOREMATE_UID}`;
  await assertSucceeds(
    pwaStoremateDepot.collection("rakeDrafts").doc(pwaDocId).set({
      id: pwaDocId,
      targetDate: istDateOffset(0),
      status: "PENDING",
      note: "Please approve 4 roads for today",
      roads: {
        ROAD_1: { road: "ROAD_1", rakeId: "r1", rakeName: "188396", itemSchedules: { U_1: "IA" } },
        ROAD_2: { road: "ROAD_2", rakeId: "r2", rakeName: "109049", itemSchedules: { C_1: "TRIP" } },
        ROAD_3: { road: "ROAD_3", rakeId: "r3", rakeName: "198870", itemSchedules: { U_1: "IC" } },
        ROAD_4: { road: "ROAD_4", rakeId: "r4", rakeName: "KCG VB", itemSchedules: { U_1: "WEEKLY" } },
      },
      submittedByUid: PWA_STOREMATE_UID,
      submittedByName: "tester",
      submittedByRole: "STOREMATE",
      reviewedByUid: null,
      reviewedByName: null,
      reviewNotes: null,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    })
  );
  // Second setDoc upsert on same doc (triggers allow update with full payload including createdAt)
  await assertSucceeds(
    pwaStoremateDepot.collection("rakeDrafts").doc(pwaDocId).set({
      id: pwaDocId,
      targetDate: istDateOffset(0),
      status: "PENDING",
      note: "Updated note before approval",
      roads: {
        ROAD_1: { road: "ROAD_1", rakeId: "r1", rakeName: "188396", itemSchedules: { U_1: "TRIP" } },
      },
      submittedByUid: PWA_STOREMATE_UID,
      submittedByName: "tester",
      submittedByRole: "STOREMATE",
      reviewedByUid: null,
      reviewedByName: null,
      reviewNotes: null,
      createdAt: new Date().toISOString(),
      updatedAt: serverTs(),
    })
  );

  // Cleanup
  await assertSucceeds(adminDepot.collection("rakeDrafts").doc(draftId).delete());
  await assertSucceeds(adminDepot.collection("rakeDrafts").doc(draftId2).delete());
  await assertSucceeds(adminDepot.collection("rakeDrafts").doc("rake_draft_tech_allowed").delete());
  await assertSucceeds(adminDepot.collection("rakeDrafts").doc("rake_draft_pwa_invite").delete());
  await assertSucceeds(adminDepot.collection("rakeDrafts").doc(pwaDocId).delete());
  await assertSucceeds(adminDepot.collection("roleInvites").doc(PWA_STOREMATE_EMAIL).delete());
  await assertSucceeds(adminDepot.collection("rakeSchedules").doc(targetDate).delete());
});

test("Coach Master collection enforces depot read, RAKES edit/full control write, and valid POH/IA/IC schema", async () => {
  await seedSharedDepotBase();
  const unauthDepot = testEnv.unauthenticatedContext().firestore().collection("depots").doc(DEPOT_ID);
  const techDepot = techContext().firestore().collection("depots").doc(DEPOT_ID);
  const supDepot = supervisorContext().firestore().collection("depots").doc(DEPOT_ID);
  const adminDepot = adminContext().firestore().collection("depots").doc(DEPOT_ID);

  const validCoach = {
    userId: DEPOT_ID,
    coachNumber: "26B",
    fullCoachNumber: "401026B",
    coachType: "TC",
    rakeCategory: "EMU_CONV_9CAR",
    altNumber: "13B",
    make: "ICF",
    tcasFitted: false,
    endTag: "KZJ",
    lastPohDate: "2026-01-15",
    pohDueDate: "2027-07-15",
    lastIaDate: "2026-10-10",
    lastIcDate: "2026-09-01",
    remarks: "Duplicate short no test",
    updatedByUid: ADMIN_UID,
    updatedByName: "Vinod Chinthawar",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  };

  // Unauthenticated cannot read or write
  await assertFails(unauthDepot.collection("coachMaster").get());
  await assertFails(unauthDepot.collection("coachMaster").doc("cm_26b_401026b").set(validCoach));

  // Admin can create and read
  await assertSucceeds(adminDepot.collection("coachMaster").doc("cm_26b_401026b").set(validCoach));
  await assertSucceeds(techDepot.collection("coachMaster").get());
  await assertSucceeds(supDepot.collection("coachMaster").doc("cm_26b_401026b").get());

  // Technician cannot create, update, or delete
  await assertFails(techDepot.collection("coachMaster").doc("cm_26b_104626b").set({
    ...validCoach,
    fullCoachNumber: "104626B",
    updatedByUid: TECH_UID,
    updatedByName: "P. RAM KUMAR",
  }));
  await assertFails(techDepot.collection("coachMaster").doc("cm_26b_401026b").update({
    remarks: "Unauthorized edit",
    updatedByUid: TECH_UID,
    updatedByName: "P. RAM KUMAR",
    updatedAt: serverTs(),
  }));
  await assertFails(techDepot.collection("coachMaster").doc("cm_26b_401026b").delete());

  // Invalid date format rejected even for Admin
  await assertFails(adminDepot.collection("coachMaster").doc("cm_bad_date").set({
    ...validCoach,
    pohDueDate: "15-07-2027",
  }));

  // Supervisor (full control on RAKES) can update and delete
  await assertSucceeds(supDepot.collection("coachMaster").doc("cm_26b_401026b").update({
    pohDueDate: "2027-08-01",
    updatedByUid: SUP_UID,
    updatedByName: "VENKATA KRISHNA",
    updatedAt: serverTs(),
  }));
  await assertSucceeds(supDepot.collection("coachMaster").doc("cm_26b_401026b").delete());
});


