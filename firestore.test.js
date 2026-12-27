const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_landlord_123";
const BOB_UID = "bob_landlord_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validPropertyPayload(uid = ALICE_UID, ts = pastTimestamp()) {
  return {
    userId: uid,
    name: "Maple Court",
    address: "120 Maple Ave",
    propertyType: "APARTMENT",
    notes: "Corner lot",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validUnitPayload(uid = ALICE_UID, propertyId = "prop_1", ts = pastTimestamp()) {
  return {
    userId: uid,
    propertyId,
    unitLabel: "Apt 2B",
    monthlyRentCents: 150000,
    dueDayOfMonth: 1,
    securityDepositCents: 150000,
    notes: "Second floor",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeasePayload(
  uid = ALICE_UID,
  propertyId = "prop_1",
  unitId = "unit_1",
  ts = pastTimestamp()
) {
  return {
    userId: uid,
    propertyId,
    unitId,
    tenantName: "Alex Rivera",
    phone: "+15551234567",
    email: "alex@example.com",
    leaseStartEpochDay: 20454,
    leaseEndEpochDay: 20819,
    active: true,
    notes: "12 month lease",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPaymentPayload(
  uid = ALICE_UID,
  propertyId = "prop_1",
  unitId = "unit_1",
  leaseId = "lease_1",
  ts = pastTimestamp()
) {
  return {
    userId: uid,
    propertyId,
    unitId,
    leaseId,
    billingYear: 2026,
    billingMonth: 12,
    amountPaidCents: 150000,
    paidDateEpochDay: 20800,
    paymentMethod: "BANK_TRANSFER",
    receiptNumber: "RL-202612-0001",
    note: "December rent",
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

// --- 1. UNAUTHENTICATED DENIAL ---

test("Unauthenticated user: denied all reads and writes across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const base = unauthDb.collection("users").doc(ALICE_UID);

  await assertFails(base.get());
  await assertFails(base.collection("properties").get());
  await assertFails(base.collection("units").get());
  await assertFails(base.collection("leases").where("active", "==", true).get());
  await assertFails(base.collection("payments").get());
  await assertFails(base.collection("properties").doc("prop_1").set(validPropertyPayload()));
});

// --- 2. KOTLIN-MIRRORED FULL LIFECYCLE (CREATE, QUERY, UPDATE, VACATE, DELETE) ---

test("Authenticated landlord: full Kotlin-mirrored CRUD lifecycle succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceBase = aliceDb.collection("users").doc(ALICE_UID);

  // Empty collection list queries (matches RentLedgerRepository observe* flows)
  await assertSucceeds(aliceBase.collection("properties").get());
  await assertSucceeds(aliceBase.collection("units").get());
  await assertSucceeds(aliceBase.collection("leases").where("active", "==", true).get());
  await assertSucceeds(aliceBase.collection("payments").get());

  // 1. Create Property (no @DocumentId 'id' field in payload)
  await assertSucceeds(
    aliceBase.collection("properties").doc("prop_1").set(validPropertyPayload())
  );

  // Partial update property (matches saveProperty update)
  await assertSucceeds(
    aliceBase.collection("properties").doc("prop_1").update({
      name: "Maple Court Residences",
      address: "120 Maple Ave",
      propertyType: "APARTMENT",
      notes: "Updated notes",
      updatedAt: pastTimestamp(1000),
    })
  );

  // 2. Create Unit referencing existing property
  await assertSucceeds(
    aliceBase.collection("units").doc("unit_1").set(validUnitPayload())
  );

  // Partial update unit (edit details)
  await assertSucceeds(
    aliceBase.collection("units").doc("unit_1").update({
      unitLabel: "Apt 2B Deluxe",
      monthlyRentCents: 160000,
      dueDayOfMonth: 5,
      securityDepositCents: 160000,
      notes: "Renovated",
      updatedAt: pastTimestamp(1000),
    })
  );

  // 3. Create Active Lease referencing existing property & unit
  await assertSucceeds(
    aliceBase.collection("leases").doc("lease_1").set(validLeasePayload())
  );

  // Partial update active lease (edit lease)
  await assertSucceeds(
    aliceBase.collection("leases").doc("lease_1").update({
      tenantName: "Alex M. Rivera",
      phone: "+15551234567",
      email: "alex.rivera@example.com",
      leaseStartEpochDay: 20454,
      leaseEndEpochDay: 20900,
      notes: "Updated contact",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Batched renewal: leaseEndEpochDay + unit monthlyRentCents
  const renewBatch = aliceDb.batch();
  renewBatch.update(aliceBase.collection("leases").doc("lease_1"), {
    leaseEndEpochDay: 21184,
    updatedAt: pastTimestamp(1000),
  });
  renewBatch.update(aliceBase.collection("units").doc("unit_1"), {
    monthlyRentCents: 165000,
    updatedAt: pastTimestamp(1000),
  });
  await assertSucceeds(renewBatch.commit());

  // 4. Record Payment referencing existing property, unit, lease
  await assertSucceeds(
    aliceBase.collection("payments").doc("pay_1").set(validPaymentPayload())
  );

  // Query payments by billingYear (matches recordPayment receipt sequence query)
  await assertSucceeds(
    aliceBase.collection("payments").where("billingYear", "==", 2026).get()
  );

  // Query leases by unitId (matches vacateUnit / saveActiveLease query)
  await assertSucceeds(
    aliceBase.collection("leases").where("unitId", "==", "unit_1").get()
  );

  // Query child collections by propertyId (matches deleteProperty cascade)
  await assertSucceeds(
    aliceBase.collection("units").where("propertyId", "==", "prop_1").get()
  );
  await assertSucceeds(
    aliceBase.collection("leases").where("propertyId", "==", "prop_1").get()
  );
  await assertSucceeds(
    aliceBase.collection("payments").where("propertyId", "==", "prop_1").get()
  );

  // 5. Vacate Unit (terminal transition: active true -> false)
  await assertSucceeds(
    aliceBase.collection("leases").doc("lease_1").update({
      active: false,
      updatedAt: pastTimestamp(500),
    })
  );

  // 6. Delete payment, lease, unit, property
  await assertSucceeds(aliceBase.collection("payments").doc("pay_1").delete());
  await assertSucceeds(aliceBase.collection("leases").doc("lease_1").delete());
  await assertSucceeds(aliceBase.collection("units").doc("unit_1").delete());
  await assertSucceeds(aliceBase.collection("properties").doc("prop_1").delete());
});

// --- 3. MULTI-TENANT CROSS-USER ISOLATION ---

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's ledger", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = db.collection("users").doc(ALICE_UID);
    await base.collection("properties").doc("prop_1").set(validPropertyPayload());
    await base.collection("units").doc("unit_1").set(validUnitPayload());
    await base.collection("leases").doc("lease_1").set(validLeasePayload());
    await base.collection("payments").doc("pay_1").set(validPaymentPayload());
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceBaseFromBob = bobDb.collection("users").doc(ALICE_UID);

  await assertFails(aliceBaseFromBob.collection("properties").get());
  await assertFails(aliceBaseFromBob.collection("properties").doc("prop_1").get());
  await assertFails(
    aliceBaseFromBob.collection("properties").doc("prop_1").update({
      name: "Hijacked",
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(aliceBaseFromBob.collection("properties").doc("prop_1").delete());
  await assertFails(aliceBaseFromBob.collection("units").doc("unit_1").get());
  await assertFails(aliceBaseFromBob.collection("leases").doc("lease_1").get());
  await assertFails(aliceBaseFromBob.collection("payments").doc("pay_1").get());

  // Identity spoofing inside Bob's own namespace (userId != BOB_UID)
  const bobBase = bobDb.collection("users").doc(BOB_UID);
  await assertFails(
    bobBase.collection("properties").doc("prop_spoof").set(validPropertyPayload(ALICE_UID))
  );
});

// --- 4. RED TEAM ADVERSARIAL SECURITY TESTS ---

test("Red Team: rejects ghost fields, @DocumentId 'id' injection, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceBase = aliceDb.collection("users").doc(ALICE_UID);

  // Reject @DocumentId 'id' written into payload
  await assertFails(
    aliceBase.collection("properties").doc("prop_with_id").set({
      ...validPropertyPayload(),
      id: "prop_with_id",
    })
  );

  // Reject Shadow Update / Ghost Field on create
  await assertFails(
    aliceBase.collection("properties").doc("prop_ghost").set({
      ...validPropertyPayload(),
      isAdmin: true,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceBase.collection("properties").doc("prop_future").set(
      validPropertyPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject invalid enum value
  await assertFails(
    aliceBase.collection("properties").doc("prop_bad_enum").set({
      ...validPropertyPayload(),
      propertyType: "CASTLE",
    })
  );

  // Reject oversized string (> 120 chars)
  await assertFails(
    aliceBase.collection("properties").doc("prop_huge").set({
      ...validPropertyPayload(),
      name: "A".repeat(121),
    })
  );

  // Seed valid property to test update guards
  await assertSucceeds(
    aliceBase.collection("properties").doc("prop_1").set(validPropertyPayload())
  );

  // Reject mutating immutable createdAt
  await assertFails(
    aliceBase.collection("properties").doc("prop_1").update({
      createdAt: pastTimestamp(500),
      updatedAt: pastTimestamp(500),
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceBase.collection("properties").doc("prop_1").update({
      name: "Valid Name",
      ghostField: "hack",
      updatedAt: pastTimestamp(500),
    })
  );

  // Reject invalid document ID (ID poisoning)
  await assertFails(
    aliceBase.collection("properties").doc("bad id!@#").set(validPropertyPayload())
  );
});

test("Red Team: relational integrity, terminal lease locking, and payment immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceBase = aliceDb.collection("users").doc(ALICE_UID);

  // Reject orphaned unit creation when parent property does not exist
  await assertFails(
    aliceBase.collection("units").doc("unit_orphan").set(validUnitPayload(ALICE_UID, "missing_prop"))
  );

  // Seed property + unit + lease + payment
  await assertSucceeds(
    aliceBase.collection("properties").doc("prop_1").set(validPropertyPayload())
  );
  await assertSucceeds(
    aliceBase.collection("units").doc("unit_1").set(validUnitPayload())
  );

  // Reject invalid lease date range (end <= start)
  await assertFails(
    aliceBase.collection("leases").doc("lease_bad_dates").set({
      ...validLeasePayload(),
      leaseEndEpochDay: 20454,
    })
  );

  // Reject creating an already-inactive lease
  await assertFails(
    aliceBase.collection("leases").doc("lease_inactive").set({
      ...validLeasePayload(),
      active: false,
    })
  );

  await assertSucceeds(
    aliceBase.collection("leases").doc("lease_1").set(validLeasePayload())
  );
  await assertSucceeds(
    aliceBase.collection("payments").doc("pay_1").set(validPaymentPayload())
  );

  // Payment receipts must be immutable (update always denied)
  await assertFails(
    aliceBase.collection("payments").doc("pay_1").update({
      amountPaidCents: 1,
      updatedAt: pastTimestamp(500),
    })
  );

  // Vacate lease (terminal transition active: true -> false)
  await assertSucceeds(
    aliceBase.collection("leases").doc("lease_1").update({
      active: false,
      updatedAt: pastTimestamp(500),
    })
  );

  // Terminal state lock: once archived (active == false), lease cannot be re-activated or mutated
  await assertFails(
    aliceBase.collection("leases").doc("lease_1").update({
      active: true,
      updatedAt: pastTimestamp(200),
    })
  );
  await assertFails(
    aliceBase.collection("leases").doc("lease_1").update({
      leaseEndEpochDay: 22000,
      updatedAt: pastTimestamp(200),
    })
  );
});
