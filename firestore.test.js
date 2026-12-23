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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot access any user collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("accounts").get());
});

test("UserProfile: owner create, partial update, cross-user denial, and immutable checks", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Sharma Family",
      email: "sharma@example.com",
      language: "en",
      themeMode: "LIGHT",
      overallMonthlyBudget: 50000,
      currency: "INR",
      sampleDataSeeded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      language: "hi",
      overallMonthlyBudget: 60000,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ language: "en", updatedAt: pastDate(500) }));

  // Immutable createdAt change denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Accounts, FamilyMembers, Categories: Kotlin-aligned CRUD and ghost-field rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(8000);

  // Account
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_sbi").set({
      userId: ALICE_UID,
      name: "SBI Savings",
      accountType: "BANK",
      openingBalance: 120000,
      bankName: "State Bank of India",
      accountLast4: "4821",
      colorHex: "#1E40AF",
      iconName: "AccountBalance",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("accounts").get());
  // Ghost `id` field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad").set({
      id: "acc_bad",
      userId: ALICE_UID,
      name: "Bad",
      accountType: "CASH",
      openingBalance: 0,
      colorHex: "#10B981",
      iconName: "Wallet",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // FamilyMember
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("familyMembers").doc("mem_1").set({
      userId: ALICE_UID,
      name: "Rajesh Sharma",
      relationship: "Father",
      role: "ADMIN",
      monthlyIncome: 85000,
      avatarColorHex: "#0A1E3D",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Category
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("categories").doc("cat_grocery").set({
      userId: ALICE_UID,
      nameEn: "Grocery & Ration",
      nameHi: "किराना और राशन",
      type: "EXPENSE",
      iconName: "ShoppingCart",
      colorHex: "#10B981",
      monthlyBudget: 12000,
      subcategories: ["Atta & Rice", "Pulses", "Oil"],
      favorite: true,
      defaultCategory: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("categories").doc("cat_grocery").update({
      monthlyBudget: 15000,
      favorite: false,
      updatedAt: pastDate(1000),
    })
  );
});

test("Transactions: create, transfer, partial update, invalid amount rejection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(8000);
  const txCol = alice.collection("users").doc(ALICE_UID).collection("transactions");

  await assertSucceeds(
    txCol.doc("tx_1").set({
      userId: ALICE_UID,
      title: "Monthly Grocery",
      amount: 4250.5,
      type: "EXPENSE",
      categoryId: "cat_grocery",
      categoryName: "Grocery & Ration",
      subcategory: "Pulses",
      accountId: "acc_sbi",
      accountName: "SBI Savings",
      memberId: "mem_1",
      memberName: "Rajesh Sharma",
      paymentMethod: "UPI",
      txDateMillis: Date.now() - 3600000,
      partyName: "D-Mart",
      description: "Weekly ration",
      notes: "Paid via GPay",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Internal transfer
  await assertSucceeds(
    txCol.doc("tx_2").set({
      userId: ALICE_UID,
      title: "ATM Withdrawal",
      amount: 5000,
      type: "TRANSFER",
      categoryId: "transfer",
      categoryName: "Internal Transfer",
      accountId: "acc_sbi",
      accountName: "SBI Savings",
      toAccountId: "acc_cash",
      toAccountName: "Cash Wallet",
      memberId: "mem_1",
      memberName: "Rajesh Sharma",
      paymentMethod: "BANK_TRANSFER",
      txDateMillis: Date.now() - 1800000,
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update
  await assertSucceeds(
    txCol.doc("tx_1").update({
      amount: 4500,
      notes: "Updated bill",
      updatedAt: pastDate(500),
    })
  );

  // Non-positive amount rejected
  await assertFails(
    txCol.doc("tx_bad").set({
      userId: ALICE_UID,
      title: "Zero",
      amount: 0,
      type: "EXPENSE",
      categoryId: "cat_1",
      categoryName: "Other",
      accountId: "acc_1",
      accountName: "Cash",
      memberId: "mem_1",
      memberName: "Self",
      paymentMethod: "CASH",
      txDateMillis: Date.now(),
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Empty subcollection list works cleanly
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(bob.collection("users").doc(BOB_UID).collection("transactions").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("transactions").get());
});

test("Loans, RecurringBills, and SavingsGoals: Kotlin-aligned CRUD and updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(8000);
  const now = Date.now();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("loans").doc("loan_1").set({
      userId: ALICE_UID,
      partyName: "HDFC Home Loan",
      direction: "BORROWED",
      principalAmount: 2500000,
      interestRate: 8.5,
      paidAmount: 450000,
      emiAmount: 24500,
      loanDateMillis: now - 86400000 * 365,
      dueDateMillis: now + 86400000 * 365 * 10,
      status: "ACTIVE",
      notes: "Home mortgage",
      paymentHistory: ["24500|" + now + "|EMI paid"],
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set({
      userId: ALICE_UID,
      title: "Electricity Bill",
      amount: 2850,
      categoryName: "Electricity Bill",
      accountId: "acc_sbi",
      accountName: "SBI Savings",
      frequency: "MONTHLY",
      dueDayOfMonth: 15,
      nextDueMillis: now + 86400000 * 5,
      billType: "BILL",
      paidCurrentCycle: false,
      reminderEnabled: true,
      notes: "Auto reminder",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Emergency Fund",
      targetAmount: 300000,
      savedAmount: 145000,
      targetDateMillis: now + 86400000 * 300,
      category: "EMERGENCY",
      notes: "6 months expenses",
      sampleRecord: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").update({
      savedAmount: 160000,
      updatedAt: pastDate(500),
    })
  );
});
