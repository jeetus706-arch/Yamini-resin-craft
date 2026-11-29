const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SELLER_UID = "seller_001";
const BUYER_UID = "buyer_001";
const OTHER_UID = "other_999";
const ADMIN_EMAIL = "jeetus706@gmail.com";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

// --- 1. Unauthenticated Denials ---
test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("store_settings").doc("config").get());
  await assertFails(unauth.collection("users").doc(BUYER_UID).get());
  await assertFails(unauth.collection("products").where("available", "==", true).get());
  await assertFails(unauth.collection("orders").where("buyerUid", "==", BUYER_UID).get());
  await assertFails(
    unauth.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      fullName: "Hacker",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

// --- 2. Store Settings & Email Spoofing Protection ---
test("Store settings: owner initializes config; non-owner cannot overwrite; spoofed email rejected", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const spoofAdminDb = testEnv
    .authenticatedContext(OTHER_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const verifiedAdminDb = testEnv
    .authenticatedContext(OTHER_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    sellerDb.collection("store_settings").doc("config").set({
      ownerUid: SELLER_UID,
      shopName: "ResinCraft Studio",
      sellerPayeeName: "ResinCraft Studio",
      sellerUpiId: "resincraft@okicici",
      sellerUpiNumber: "9876543210",
      sellerPhone: "9876543210",
      sellerCity: "Jaipur",
      shopTagline: "Handcrafted Ocean & Geode Resin Art",
      updatedAt: pastDate(),
    })
  );

  // Buyer can read store_settings/config to pay via UPI, but cannot list or write
  await assertSucceeds(buyerDb.collection("store_settings").doc("config").get());
  await assertFails(buyerDb.collection("store_settings").get());
  await assertFails(
    buyerDb.collection("store_settings").doc("config").update({
      sellerUpiId: "attacker@upi",
      updatedAt: pastDate(1000),
    })
  );

  // Email spoofing (email_verified: false) must be rejected
  await assertFails(
    spoofAdminDb.collection("store_settings").doc("config").update({
      sellerUpiId: "spoof@upi",
      updatedAt: pastDate(1000),
    })
  );

  // Verified bootstrap admin can update UPI settings
  await assertSucceeds(
    verifiedAdminDb.collection("store_settings").doc("config").update({
      sellerUpiId: "jeetu.resin@okaxis",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 3. User Profile PII Isolation ---
test("Users: owner creates & updates profile; other users cannot read or mutate PII", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      fullName: "Aarav Sharma",
      email: "aarav@example.com",
      phone: "9811223344",
      addressLine: "42 Rose Villa, MG Road",
      city: "Pune",
      state: "Maharashtra",
      pincode: "411001",
      buyerUpiId: "aarav@okhdfcbank",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update by owner
  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).update({
      phone: "9900112233",
      buyerUpiId: "aarav.new@ybl",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    buyerDb.collection("users").doc(BUYER_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // PII isolation: other user cannot read or list
  await assertFails(otherDb.collection("users").doc(BUYER_UID).get());
  await assertFails(otherDb.collection("users").get());
  await assertFails(
    otherDb.collection("users").doc(BUYER_UID).update({
      phone: "0000000000",
      updatedAt: pastDate(500),
    })
  );
});

// --- 4. Resin Products Catalog ---
test("Products: seller creates/updates product; buyers list available products only", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    sellerDb.collection("store_settings").doc("config").set({
      ownerUid: SELLER_UID,
      shopName: "ResinCraft Studio",
      sellerPayeeName: "ResinCraft Studio",
      sellerUpiId: "resincraft@okicici",
      updatedAt: created,
    })
  );

  // Buyer cannot create product
  await assertFails(
    buyerDb.collection("products").doc("prod_hack").set({
      sellerUid: BUYER_UID,
      title: "Fake Product",
      category: "Coasters",
      priceInr: 499,
      stock: 5,
      available: true,
      customizable: false,
      photos: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Seller creates active & hidden products
  await assertSucceeds(
    sellerDb.collection("products").doc("prod_1").set({
      sellerUid: SELLER_UID,
      title: "Ocean Wave Geode Tray",
      category: "Trays",
      priceInr: 1850.0,
      description: "Hand-poured 3-layer ocean wave tray with brass handles",
      dimensions: "14 x 9 inches",
      resinType: "UV Crystal Epoxy, High-Gloss",
      colors: "Deep Teal, Pearl White, Gold Leaf",
      weight: "620 g",
      makingTime: "5-7 days",
      careInstructions: "Wipe with damp microfiber cloth",
      stock: 6,
      available: true,
      customizable: true,
      photos: ["drawable:img_resin_tray"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    sellerDb.collection("products").doc("prod_hidden").set({
      sellerUid: SELLER_UID,
      title: "Draft Clock",
      category: "Clocks",
      priceInr: 2500.0,
      stock: 0,
      available: false,
      customizable: false,
      photos: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject Ghost Field / @DocumentId "id" field
  await assertFails(
    sellerDb.collection("products").doc("prod_ghost").set({
      id: "prod_ghost",
      sellerUid: SELLER_UID,
      title: "Ghost",
      category: "Coasters",
      priceInr: 500,
      stock: 1,
      available: true,
      customizable: false,
      photos: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Buyer filtered query succeeds; unfiltered query fails (since prod_hidden is available == false)
  await assertSucceeds(
    buyerDb.collection("products").where("available", "==", true).get()
  );
  await assertFails(buyerDb.collection("products").get());

  // Seller query scoped to sellerUid succeeds
  await assertSucceeds(
    sellerDb.collection("products").where("sellerUid", "==", SELLER_UID).get()
  );
});

// --- 5. Orders & UPI Payment Lifecycle ---
test("Orders: buyer places order, submits UPI ref; seller updates status; cross-user isolated", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    sellerDb.collection("store_settings").doc("config").set({
      ownerUid: SELLER_UID,
      shopName: "ResinCraft Studio",
      sellerPayeeName: "ResinCraft Studio",
      sellerUpiId: "resincraft@okicici",
      sellerUpiNumber: "9876543210",
      updatedAt: created,
    })
  );

  await assertSucceeds(
    sellerDb.collection("products").doc("prod_1").set({
      sellerUid: SELLER_UID,
      title: "Emerald Coaster Set",
      category: "Coasters",
      priceInr: 799.0,
      stock: 10,
      available: true,
      customizable: true,
      photos: ["drawable:img_resin_coaster"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Buyer creates order referencing existing product
  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_1").set({
      buyerUid: BUYER_UID,
      sellerUid: SELLER_UID,
      productId: "prod_1",
      productTitle: "Emerald Coaster Set",
      productPhoto: "drawable:img_resin_coaster",
      quantity: 2,
      unitPriceInr: 799.0,
      totalAmountInr: 1598.0,
      customNote: "Add extra gold flakes",
      buyerName: "Aarav Sharma",
      buyerPhone: "9811223344",
      buyerAddress: "42 Rose Villa, Pune, MH - 411001",
      buyerUpiId: "aarav@okhdfcbank",
      sellerUpiId: "resincraft@okicici",
      sellerUpiNumber: "9876543210",
      paymentMethod: "UPI",
      paymentStatus: "PENDING",
      upiTransactionRef: "",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Order referencing non-existent product must fail
  await assertFails(
    buyerDb.collection("orders").doc("ord_orphan").set({
      buyerUid: BUYER_UID,
      sellerUid: SELLER_UID,
      productId: "non_existent",
      productTitle: "Missing",
      quantity: 1,
      unitPriceInr: 100.0,
      totalAmountInr: 100.0,
      buyerName: "Aarav Sharma",
      buyerPhone: "9811223344",
      buyerAddress: "42 Rose Villa, Pune",
      paymentMethod: "UPI",
      paymentStatus: "PENDING",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Buyer submits UPI UTR reference (cannot self-verify paymentStatus to VERIFIED)
  await assertFails(
    buyerDb.collection("orders").doc("ord_1").update({
      paymentStatus: "VERIFIED",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_1").update({
      buyerUpiId: "aarav@okhdfcbank",
      upiTransactionRef: "431298765432",
      paymentStatus: "PAID_REPORTED",
      updatedAt: pastDate(2000),
    })
  );

  // Other user cannot read or list buyer's orders
  await assertFails(otherDb.collection("orders").doc("ord_1").get());
  await assertFails(otherDb.collection("orders").get());

  // Aligned buyer & seller queries succeed
  await assertSucceeds(
    buyerDb.collection("orders").where("buyerUid", "==", BUYER_UID).get()
  );
  await assertSucceeds(
    sellerDb.collection("orders").where("sellerUid", "==", SELLER_UID).get()
  );

  // Seller verifies payment and moves order to DELIVERED
  await assertSucceeds(
    sellerDb.collection("orders").doc("ord_1").update({
      paymentStatus: "VERIFIED",
      status: "DELIVERED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: buyer cannot modify order once DELIVERED
  await assertFails(
    buyerDb.collection("orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(500),
    })
  );
});
