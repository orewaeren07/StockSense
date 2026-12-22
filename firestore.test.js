const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_1";
const BOB_UID = "bob_shop_2";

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

test("Unauthenticated users cannot read or write any StockSense collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Tea",
      category: "Beverages",
      unitPrice: 5.5,
      costPrice: 3.0,
      quantity: 10,
      reorderLevel: 5,
      unit: "box",
      totalSold: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sales").get());
});

test("Owner can create, list, update, and delete products with Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const productsCol = aliceDb.collection("users").doc(ALICE_UID).collection("products");

  await assertSucceeds(productsCol.get());

  await assertSucceeds(
    productsCol.doc("prod_1").set({
      userId: ALICE_UID,
      name: "Arabica Coffee Beans",
      sku: "COF-001",
      category: "Beverages",
      unitPrice: 14.5,
      costPrice: 8.2,
      quantity: 20,
      reorderLevel: 6,
      unit: "bag",
      supplier: "Roast House",
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial sale stock update
  await assertSucceeds(
    productsCol.doc("prod_1").update({
      quantity: 18,
      totalSold: 2,
      updatedAt: updated,
    })
  );

  // Partial metadata update
  await assertSucceeds(
    productsCol.doc("prod_1").update({
      name: "Organic Arabica Beans",
      unitPrice: 15.0,
      reorderLevel: 8,
      updatedAt: updated,
    })
  );

  // Reject ghost field
  await assertFails(
    productsCol.doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Ghost Field Item",
      category: "General",
      unitPrice: 10.0,
      costPrice: 5.0,
      quantity: 5,
      reorderLevel: 2,
      unit: "pcs",
      totalSold: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    productsCol.doc("prod_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject negative stock
  await assertFails(
    productsCol.doc("prod_1").update({
      quantity: -1,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    productsCol.doc("prod_3").set({
      userId: ALICE_UID,
      name: "Future Item",
      category: "General",
      unitPrice: 10.0,
      costPrice: 5.0,
      quantity: 5,
      reorderLevel: 2,
      unit: "pcs",
      totalSold: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(productsCol.doc("prod_1").delete());
});

test("Cross-user isolation denies reading or modifying another shop's data", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("products").doc("bob_item").set({
      userId: BOB_UID,
      name: "Bob Secret Item",
      category: "General",
      unitPrice: 20.0,
      costPrice: 12.0,
      quantity: 10,
      reorderLevel: 3,
      unit: "pcs",
      totalSold: 1,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("products").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("products").doc("bob_item").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("products").doc("bob_item").update({
      quantity: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("sales").get());
});

test("Sales and restock logs enforce immutable ledger rules and valid enum/date formats", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const salesCol = aliceDb.collection("users").doc(ALICE_UID).collection("sales");
  const logsCol = aliceDb.collection("users").doc(ALICE_UID).collection("restockLogs");

  await assertSucceeds(
    salesCol.doc("sale_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Arabica Coffee Beans",
      category: "Beverages",
      quantity: 2,
      unitPrice: 14.5,
      costPrice: 8.2,
      totalAmount: 29.0,
      profitAmount: 12.6,
      paymentMethod: "CARD",
      note: "Morning customer",
      saleDate: "2026-12-21",
      createdAt: past,
    })
  );

  // Reject updates to sales ledger entries
  await assertFails(salesCol.doc("sale_1").update({ quantity: 5 }));

  // Reject invalid paymentMethod
  await assertFails(
    salesCol.doc("sale_bad").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Coffee",
      category: "Beverages",
      quantity: 1,
      unitPrice: 10.0,
      costPrice: 5.0,
      totalAmount: 10.0,
      profitAmount: 5.0,
      paymentMethod: "CRYPTO",
      saleDate: "2026-12-21",
      createdAt: past,
    })
  );

  // Reject bad saleDate format
  await assertFails(
    salesCol.doc("sale_baddate").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Coffee",
      category: "Beverages",
      quantity: 1,
      unitPrice: 10.0,
      costPrice: 5.0,
      totalAmount: 10.0,
      profitAmount: 5.0,
      paymentMethod: "CASH",
      saleDate: "12/21/2026",
      createdAt: past,
    })
  );

  await assertSucceeds(
    logsCol.doc("log_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Arabica Coffee Beans",
      delta: 15,
      previousQty: 5,
      newQty: 20,
      reason: "RESTOCK",
      note: "Weekly delivery",
      createdAt: past,
    })
  );

  await assertFails(logsCol.doc("log_1").update({ delta: 99 }));
  await assertSucceeds(salesCol.doc("sale_1").delete());
});

test("Shop profile allows owner create and partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID).collection("profile").doc("shop");

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      shopName: "Corner Pantry",
      currencySymbol: "$",
      ownerName: "Alice",
      lowStockAlertEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    profileRef.update({
      shopName: "Corner Pantry Market",
      currencySymbol: "₹",
      updatedAt: updated,
    })
  );

  await assertFails(
    profileRef.update({
      shopName: "",
      updatedAt: updated,
    })
  );
});
