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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Alice Sharma",
    email: "alice@example.com",
    ownerName: "Alice Sharma",
    businessEmail: "billing@alice.co",
    invoicePrefix: "INV",
    nextInvoiceSeq: 1,
    currencySymbol: "₹",
    createdAt: now,
    updatedAt: now,
  };
}

function validInvoicePayload(uid, seq = 1) {
  const now = new Date(Date.now() - 2000);
  const due = new Date(Date.now() + 86400000 * 14);
  return {
    userId: uid,
    invoiceNumber: `INV-2026-${String(seq).padStart(4, "0")}`,
    invoiceSeq: seq,
    customerName: "Acme Corp",
    customerPhone: "9876543210",
    customerEmail: "accounts@acme.com",
    customerAddress: "123 Market St",
    invoiceDate: now,
    dueDate: due,
    items: [
      {
        name: "Consulting",
        description: "Monthly retainer",
        quantity: 2,
        unitPrice: 5000,
        lineTotal: 10000,
      },
    ],
    subtotal: 10000,
    discount: 1000,
    gstPercent: 18,
    tax: 1620,
    grandTotal: 10620,
    paymentStatus: "PENDING",
    notes: "Net 14",
    currencySymbol: "₹",
    businessName: "Alice Studio",
    businessAddress: "42 Park Ave",
    businessPhone: "9999988888",
    businessEmail: "billing@alice.co",
    businessGstin: "29ABCDE1234F1Z5",
    searchTokens: ["inv", "acme", "9876543210"],
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user is denied access to profiles and invoices", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("invoices").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
});

test("Owner can create, update business profile, and monotonically increment sequence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    profileRef.update({
      businessName: "Alice Studio",
      businessPhone: "9999988888",
      gstin: "29ABCDE1234F1Z5",
      logoBase64: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Monotonic sequence increment succeeds
  await assertSucceeds(
    profileRef.update({
      nextInvoiceSeq: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Decrementing sequence MUST fail
  await assertFails(
    profileRef.update({
      nextInvoiceSeq: 1,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Listing /users collection MUST fail
  await assertFails(aliceDb.collection("users").get());
  // Future timestamp MUST fail
  await assertFails(
    profileRef.update({
      businessName: "Future Corp",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Owner can create, list (paginated), update, change status, and delete invoices", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const invRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("invoices")
    .doc("inv_doc_1");

  await assertSucceeds(invRef.set(validInvoicePayload(ALICE_UID, 1)));

  // Matches HistoryViewModel pagination query
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("invoices")
      .orderBy("invoiceDate", "desc")
      .limit(20)
      .get()
  );

  // Quick status update
  await assertSucceeds(
    invRef.update({
      paymentStatus: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Editing customer & totals preserves invoiceNumber/invoiceSeq/createdAt
  await assertSucceeds(
    invRef.update({
      customerName: "Acme Global",
      subtotal: 12000,
      grandTotal: 14160,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Mutating immutable invoiceNumber MUST fail
  await assertFails(
    invRef.update({
      invoiceNumber: "INV-2026-9999",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Invalid status MUST fail
  await assertFails(
    invRef.update({
      paymentStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner cannot inject @DocumentId `id` key on create
  const badRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("invoices")
    .doc("inv_doc_bad");
  await assertFails(
    badRef.set({ ...validInvoicePayload(ALICE_UID, 2), id: "inv_doc_bad" })
  );

  // Owner delete succeeds
  await assertSucceeds(invRef.delete());
});

test("Cross-user access to profiles and invoices is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("invoices")
      .doc("bob_inv_1")
      .set(validInvoicePayload(BOB_UID, 1));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("invoices").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("invoices")
      .doc("bob_inv_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("invoices")
      .doc("bob_inv_1")
      .update({ paymentStatus: "PAID", updatedAt: new Date(Date.now() - 200) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("invoices")
      .doc("bob_inv_1")
      .delete()
  );
});
