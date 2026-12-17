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
const ADMIN_EMAIL = "mayurpawale72@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated access is denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("businesses").get());
  await assertFails(unauthDb.collection("customers").get());
  await assertFails(unauthDb.collection("leads").get());
  await assertFails(unauthDb.collection("subscription_plans").get());
});

test("User profile: owner create/update allowed, privilege escalation & spoofing blocked", async () => {
  const now = new Date(Date.now() - 2000);
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      language: "en",
      darkMode: false,
      subscriptionPlanId: "free_trial",
      subscriptionStatus: "TRIAL",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // User can switch language to Marathi
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "mr",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // User CANNOT self-upgrade subscriptionStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionPlanId: "enterprise",
      subscriptionStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unverified spoofed admin email cannot list all users
  const spoofDb = testEnv
    .authenticatedContext("spoof_999", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofDb.collection("users").get());
});

test("Multi-business isolation: Alice owns business and CRM records; Bob cannot read/write or attach to Alice business", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice creates Business 1
  await assertSucceeds(
    aliceDb.collection("businesses").doc("biz_1").set({
      ownerId: ALICE_UID,
      name: "Sahyadri Travels",
      category: "Tours & Travels",
      phone: "+919876543210",
      brandColorHex: "#2563EB",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates Customer in biz_1 (without @DocumentId "id" key)
  await assertSucceeds(
    aliceDb.collection("customers").doc("cust_1").set({
      businessId: "biz_1",
      ownerId: ALICE_UID,
      name: "Rohan Deshmukh",
      phone: "+919811122233",
      labelIds: ["lbl_vip"],
      totalPurchases: 15000,
      purchaseCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates Lead in biz_1
  await assertSucceeds(
    aliceDb.collection("leads").doc("lead_1").set({
      businessId: "biz_1",
      ownerId: ALICE_UID,
      name: "Sneha Kulkarni",
      phone: "+919822233344",
      source: "WhatsApp",
      priority: "HIGH",
      estimatedValue: 45000,
      stageName: "New Lead",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on lead works
  await assertSucceeds(
    aliceDb.collection("leads").doc("lead_1").update({
      stageName: "Interested",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered Kotlin query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb
      .collection("customers")
      .where("businessId", "==", "biz_1")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("customers").get());

  // Bob cannot read or hijack Alice's customer
  await assertFails(bobDb.collection("customers").doc("cust_1").get());
  await assertFails(
    bobDb.collection("customers").doc("cust_1").update({ name: "Hijacked" })
  );

  // Bob cannot create a lead attached to Alice's business
  await assertFails(
    bobDb.collection("leads").doc("lead_bob").set({
      businessId: "biz_1",
      ownerId: BOB_UID,
      name: "Orphan Lead",
      phone: "+919999999999",
      source: "Manual",
      priority: "LOW",
      stageName: "New Lead",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Shadow update, ghost field, future timestamp, and @DocumentId id field injection fail", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("businesses").doc("biz_shadow").set({
      ownerId: ALICE_UID,
      name: "Pune Realty",
      category: "Real Estate",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field "id"
  await assertFails(
    aliceDb.collection("labels").doc("lbl_1").set({
      id: "lbl_1",
      businessId: "biz_shadow",
      ownerId: ALICE_UID,
      name: "Hot Lead",
      colorHex: "#EF4444",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("labels").doc("lbl_2").set({
      businessId: "biz_shadow",
      ownerId: ALICE_UID,
      name: "Hot Lead",
      colorHex: "#EF4444",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});

test("Payments cannot self-approve PAID status; Super Admin verified email can manage plans", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Super Admin creates a plan
  await assertSucceeds(
    adminDb.collection("subscription_plans").doc("pro").set({
      name: "Professional",
      priceInr: 999,
      durationDays: 30,
      maxBusinesses: 3,
      maxContacts: 10000,
      maxTeamMembers: 10,
      features: "WhatsApp Automation, Meta & Google Ads, AI Studio",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot create/edit plans
  await assertFails(
    aliceDb.collection("subscription_plans").doc("free_hack").set({
      name: "Free Enterprise",
      priceInr: 0,
      durationDays: 9999,
      maxBusinesses: 99,
      maxContacts: 99999,
      maxTeamMembers: 99,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user can read plans
  await assertSucceeds(aliceDb.collection("subscription_plans").get());

  // Regular user CANNOT create a payment directly marked PAID
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").set({
      ownerId: ALICE_UID,
      planId: "pro",
      planName: "Professional",
      billingCycle: "MONTHLY",
      amountInr: 999,
      status: "PAID",
      createdAt: now,
    })
  );

  // Regular user CAN create PENDING_BACKEND_VERIFICATION payment request
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_2").set({
      ownerId: ALICE_UID,
      planId: "pro",
      planName: "Professional",
      billingCycle: "MONTHLY",
      amountInr: 999,
      status: "PENDING_BACKEND_VERIFICATION",
      createdAt: now,
    })
  );
});
