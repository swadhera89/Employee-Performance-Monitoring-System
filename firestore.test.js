const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SUPER_ADMIN_UID = "super_admin_1";
const SUPER_ADMIN_EMAIL = "it.helpdesk@nationalindustries.in";
const DEPT_ADMIN_UID = "dept_admin_sales";
const EMP_ALICE_UID = "emp_alice_uid";
const EMP_BOB_UID = "emp_bob_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

async function seedRoles() {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(SUPER_ADMIN_UID).set({
      uid: SUPER_ADMIN_UID,
      email: SUPER_ADMIN_EMAIL,
      displayName: "Vikram Mehta",
      role: "SUPER_ADMIN",
      employeeId: "NI000",
      departmentId: "admin",
      departmentName: "Administration",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(DEPT_ADMIN_UID).set({
      uid: DEPT_ADMIN_UID,
      email: "sales.lead@nationalindustries.in",
      displayName: "Priya Nair",
      role: "DEPARTMENT_ADMIN",
      employeeId: "NI010",
      departmentId: "sales",
      departmentName: "Sales",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(EMP_ALICE_UID).set({
      uid: EMP_ALICE_UID,
      email: "amit.kumar@nationalindustries.in",
      displayName: "Amit Kumar",
      role: "EMPLOYEE",
      employeeId: "NI001",
      departmentId: "sales",
      departmentName: "Sales",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(EMP_BOB_UID).set({
      uid: EMP_BOB_UID,
      email: "rajesh.kumar@nationalindustries.in",
      displayName: "Rajesh Kumar",
      role: "EMPLOYEE",
      employeeId: "NI002",
      departmentId: "production",
      departmentName: "Production",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("employees").get());
  await assertFails(unauth.collection("sales_targets").get());
  await assertFails(unauth.collection("departments").get());
  await assertFails(
    unauth.collection("users").doc("x").set({
      uid: "x",
      email: "x@test.com",
      displayName: "X",
      role: "EMPLOYEE",
      employeeId: "",
      departmentId: "",
      departmentName: "",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Zero-trust role provisioning: employee cannot self-assign SUPER_ADMIN or spoof bootstrapped email", async () => {
  const aliceDb = testEnv.authenticatedContext(EMP_ALICE_UID, {
    email: "amit.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();

  // Self-assigning SUPER_ADMIN fails
  await assertFails(
    aliceDb.collection("users").doc(EMP_ALICE_UID).set({
      uid: EMP_ALICE_UID,
      email: "amit.kumar@nationalindustries.in",
      displayName: "Amit Kumar",
      role: "SUPER_ADMIN",
      employeeId: "NI001",
      departmentId: "sales",
      departmentName: "Sales",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Unverified bootstrapped email spoof fails
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      uid: "spoof_uid",
      email: SUPER_ADMIN_EMAIL,
      displayName: "Spoof",
      role: "SUPER_ADMIN",
      employeeId: "NI000",
      departmentId: "admin",
      departmentName: "Administration",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Valid EMPLOYEE registration succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(EMP_ALICE_UID).set({
      uid: EMP_ALICE_UID,
      email: "amit.kumar@nationalindustries.in",
      displayName: "Amit Kumar",
      role: "EMPLOYEE",
      employeeId: "NI001",
      departmentId: "sales",
      departmentName: "Sales",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Cannot escalate role on update
  await assertFails(
    aliceDb.collection("users").doc(EMP_ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Verified second Super Admin (hrm-u3@nationalindustries.in) can provision SUPER_ADMIN
  const hrmDb = testEnv.authenticatedContext("hrm_u3_uid", {
    email: "hrm-u3@nationalindustries.in",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    hrmDb.collection("users").doc("hrm_u3_uid").set({
      uid: "hrm_u3_uid",
      email: "hrm-u3@nationalindustries.in",
      displayName: "HRM Admin",
      role: "SUPER_ADMIN",
      employeeId: "NI000",
      departmentId: "admin",
      departmentName: "Administration",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Unverified spoof of hrm-u3@nationalindustries.in fails
  const hrmSpoofDb = testEnv.authenticatedContext("hrm_spoof_uid", {
    email: "hrm-u3@nationalindustries.in",
    email_verified: false,
  }).firestore();
  await assertFails(
    hrmSpoofDb.collection("users").doc("hrm_spoof_uid").set({
      uid: "hrm_spoof_uid",
      email: "hrm-u3@nationalindustries.in",
      displayName: "Spoof HRM",
      role: "SUPER_ADMIN",
      employeeId: "NI000",
      departmentId: "admin",
      departmentName: "Administration",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Mixed-case verified bootstrapped email & promotion from existing EMPLOYEE role
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc("hrm_existing_emp").set({
      uid: "hrm_existing_emp",
      email: "hrm-u3@nationalindustries.in",
      displayName: "HRM Staff",
      role: "EMPLOYEE",
      employeeId: "NI099",
      departmentId: "sales",
      departmentName: "Sales",
      accountStatus: "ACTIVE",
      preferredLanguage: "en",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("employees").doc("emp_hrm_existing").set({
      employeeCode: "NI099",
      uid: "hrm_existing_emp",
      name: "HRM Staff",
      mobileNumber: "+919800000099",
      email: "hrm-u3@nationalindustries.in",
      departmentId: "sales",
      departmentName: "Sales",
      designation: "HR Executive",
      category: "Administration",
      reportingManagerId: "NI000",
      reportingManagerName: "HQ",
      dateOfJoining: "2024-01-01",
      loginId: "hrm-u3@nationalindustries.in",
      role: "EMPLOYEE",
      accountStatus: "ACTIVE",
      demoData: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
      createdBy: "hrm_existing_emp",
      updatedBy: "hrm_existing_emp",
    });
  });

  const superUpperDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: "IT.Helpdesk@nationalindustries.in",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    superUpperDb.collection("users").doc("hrm_existing_emp").update({
      role: "SUPER_ADMIN",
      departmentId: "admin",
      departmentName: "Administration",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    superUpperDb.collection("employees").doc("emp_hrm_existing").update({
      role: "SUPER_ADMIN",
      departmentId: "admin",
      departmentName: "Administration",
      updatedAt: pastDate(500),
      updatedBy: SUPER_ADMIN_UID,
    })
  );
});

test("PII isolation on employees and filtered queries", async () => {
  await seedRoles();
  const now = pastDate(5000);
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    superDb.collection("employees").doc("emp_ni001").set({
      employeeCode: "NI001",
      uid: EMP_ALICE_UID,
      name: "Amit Kumar",
      mobileNumber: "+919876543210",
      email: "amit.kumar@nationalindustries.in",
      departmentId: "sales",
      departmentName: "Sales",
      designation: "Senior Sales Executive",
      category: "Sales Staff",
      reportingManagerId: "NI010",
      reportingManagerName: "Priya Nair",
      dateOfJoining: "2024-04-01",
      loginId: "amit.kumar@nationalindustries.in",
      role: "EMPLOYEE",
      accountStatus: "ACTIVE",
      demoData: false,
      createdAt: now,
      updatedAt: now,
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_UID,
    })
  );

  // Bob (Production) cannot read Alice (Sales) PII
  const bobDb = testEnv.authenticatedContext(EMP_BOB_UID, {
    email: "rajesh.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.collection("employees").doc("emp_ni001").get());
  await assertFails(bobDb.collection("employees").get());

  // Alice can query her own record
  const aliceDb = testEnv.authenticatedContext(EMP_ALICE_UID, {
    email: "amit.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    aliceDb.collection("employees").where("uid", "==", EMP_ALICE_UID).get()
  );

  // Sales Dept Admin can list sales employees, but not unfiltered
  const deptDb = testEnv.authenticatedContext(DEPT_ADMIN_UID, {
    email: "sales.lead@nationalindustries.in",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    deptDb.collection("employees").where("departmentId", "==", "sales").get()
  );
  await assertFails(deptDb.collection("employees").get());
});

test("Sales targets: Employee can update actuals, but CANNOT modify targetSalesAmount or endDate", async () => {
  await seedRoles();
  const now = pastDate(5000);
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    superDb.collection("sales_targets").doc("st_001").set({
      targetCode: "ST-2026-01",
      employeeUid: EMP_ALICE_UID,
      employeeId: "NI001",
      employeeName: "Amit Kumar",
      employeeEmail: "amit.kumar@nationalindustries.in",
      departmentId: "sales",
      departmentName: "Sales",
      customerName: "Apex Motors",
      productName: "Hydraulic Valves",
      targetQuantity: 100,
      targetSalesAmount: 500000,
      actualSalesQuantity: 0,
      actualSalesAmount: 0,
      startDate: 1764547200000,
      endDate: 1767139200000,
      reportingFrequency: "MONTHLY",
      status: "IN_PROGRESS",
      demoData: false,
      createdAt: now,
      updatedAt: now,
      createdBy: SUPER_ADMIN_UID,
      updatedBy: SUPER_ADMIN_UID,
    })
  );

  const aliceDb = testEnv.authenticatedContext(EMP_ALICE_UID, {
    email: "amit.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();

  // Valid actual sales update succeeds
  await assertSucceeds(
    aliceDb.collection("sales_targets").doc("st_001").update({
      actualSalesAmount: 350000,
      actualSalesQuantity: 70,
      status: "IN_PROGRESS",
      updatedAt: pastDate(500),
      updatedBy: EMP_ALICE_UID,
    })
  );

  // Attempting to lower assigned targetSalesAmount fails
  await assertFails(
    aliceDb.collection("sales_targets").doc("st_001").update({
      targetSalesAmount: 100000,
      updatedAt: pastDate(400),
      updatedBy: EMP_ALICE_UID,
    })
  );

  // Attempting to extend deadline fails
  await assertFails(
    aliceDb.collection("sales_targets").doc("st_001").update({
      endDate: 1770000000000,
      updatedAt: pastDate(400),
      updatedBy: EMP_ALICE_UID,
    })
  );
});

test("Tasks & Change Requests: Employee cannot self-complete task; must submit PENDING_APPROVAL", async () => {
  await seedRoles();
  const now = pastDate(5000);
  const deptDb = testEnv.authenticatedContext(DEPT_ADMIN_UID, {
    email: "sales.lead@nationalindustries.in",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    deptDb.collection("tasks").doc("task_001").set({
      taskCode: "TSK-001",
      title: "Q4 Dealer Audit",
      description: "Complete regional dealer visits",
      assignedEmployeeUid: EMP_ALICE_UID,
      assignedEmployeeId: "NI001",
      assignedEmployeeName: "Amit Kumar",
      assignedEmployeeEmail: "amit.kumar@nationalindustries.in",
      departmentId: "sales",
      departmentName: "Sales",
      priority: "HIGH",
      assignedDate: 1764547200000,
      startDate: 1764547200000,
      deadline: 1767139200000,
      estimatedHours: 16,
      actualHours: 0,
      progressPercentage: 0,
      status: "NOT_STARTED",
      attachmentCount: 0,
      demoData: false,
      createdAt: now,
      updatedAt: now,
      createdBy: DEPT_ADMIN_UID,
      updatedBy: DEPT_ADMIN_UID,
    })
  );

  const aliceDb = testEnv.authenticatedContext(EMP_ALICE_UID, {
    email: "amit.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();

  // Employee CANNOT mark COMPLETED directly
  await assertFails(
    aliceDb.collection("tasks").doc("task_001").update({
      progressPercentage: 100,
      status: "COMPLETED",
      updatedAt: pastDate(500),
      updatedBy: EMP_ALICE_UID,
    })
  );

  // Employee CAN submit PENDING_APPROVAL
  await assertSucceeds(
    aliceDb.collection("tasks").doc("task_001").update({
      actualHours: 14.5,
      progressPercentage: 100,
      status: "PENDING_APPROVAL",
      employeeRemarks: "All 12 dealers audited",
      updatedAt: pastDate(400),
      updatedBy: EMP_ALICE_UID,
    })
  );

  // Supervisor approves and marks COMPLETED
  await assertSucceeds(
    deptDb.collection("tasks").doc("task_001").update({
      status: "COMPLETED",
      supervisorRemarks: "Verified reports",
      completionDate: Date.now(),
      updatedAt: pastDate(300),
      updatedBy: DEPT_ADMIN_UID,
    })
  );

  // Employee can submit change request, cannot approve own change request
  await assertSucceeds(
    aliceDb.collection("target_change_requests").doc("cr_001").set({
      targetType: "SALES",
      targetId: "st_001",
      targetTitle: "ST-2026-01",
      employeeUid: EMP_ALICE_UID,
      employeeId: "NI001",
      employeeName: "Amit Kumar",
      departmentId: "sales",
      requestedField: "End Date",
      currentValue: "31-12-2026",
      requestedValue: "07-01-2027",
      reason: "Year-end plant shutdown delayed dispatch",
      status: "PENDING",
      demoData: false,
      createdAt: now,
      updatedAt: now,
      createdBy: EMP_ALICE_UID,
      updatedBy: EMP_ALICE_UID,
    })
  );

  await assertFails(
    aliceDb.collection("target_change_requests").doc("cr_001").update({
      status: "APPROVED",
      updatedAt: pastDate(200),
      updatedBy: EMP_ALICE_UID,
    })
  );
});

test("Immutable audit_logs & timestamp upper-bound enforcement", async () => {
  await seedRoles();
  const aliceDb = testEnv.authenticatedContext(EMP_ALICE_UID, {
    email: "amit.kumar@nationalindustries.in",
    email_verified: true,
  }).firestore();

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("audit_logs").doc("log_future").set({
      entityType: "DAILY_PROGRESS",
      entityId: "dp_1",
      action: "EDIT_PROGRESS",
      fieldChanged: "todaySalesAmount",
      originalValue: "10000",
      updatedValue: "15000",
      actorUid: EMP_ALICE_UID,
      actorName: "Amit Kumar",
      employeeId: "NI001",
      departmentId: "sales",
      demoData: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
      createdBy: EMP_ALICE_UID,
      updatedBy: EMP_ALICE_UID,
    })
  );

  // Valid audit log succeeds, update/delete fail
  await assertSucceeds(
    aliceDb.collection("audit_logs").doc("log_1").set({
      entityType: "DAILY_PROGRESS",
      entityId: "dp_1",
      action: "EDIT_PROGRESS",
      fieldChanged: "todaySalesAmount",
      originalValue: "10000",
      updatedValue: "15000",
      actorUid: EMP_ALICE_UID,
      actorName: "Amit Kumar",
      employeeId: "NI001",
      departmentId: "sales",
      demoData: false,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
      createdBy: EMP_ALICE_UID,
      updatedBy: EMP_ALICE_UID,
    })
  );

  await assertFails(
    aliceDb.collection("audit_logs").doc("log_1").update({ updatedValue: "0" })
  );
  await assertFails(aliceDb.collection("audit_logs").doc("log_1").delete());
});
