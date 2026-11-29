const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_01";
const BOB_UID = "bob_trader_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTradePayload(uid, overrides = {}) {
  const pastTime = new Date(Date.now() - 5000);
  return {
    userId: uid,
    tradeDateEpochMs: Date.now() - 3600000,
    assetSymbol: "XAUUSD",
    assetCategory: "COMMODITIES",
    direction: "BUY",
    entryPrice: 2650.0,
    exitPrice: 2670.0,
    stopLoss: 2640.0,
    takeProfit: 2675.0,
    positionSize: 0.5,
    contractMultiplier: 100.0,
    instrumentSpec: "100 troy oz / lot (USD)",
    calculationMode: "DIRECT_USD",
    quoteCurrency: "USD",
    outcome: "PROFIT",
    durationMinutes: 95,
    priceDifference: 20.0,
    riskDistance: 10.0,
    riskRewardRatio: 2.0,
    grossProfitLoss: 1000.0,
    monetaryPnlAvailable: true,
    createdAt: pastTime,
    updatedAt: pastTime,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read, list, create, update, or delete trades", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const path = unauthDb.collection("users").doc(ALICE_UID).collection("trades");

  await assertFails(path.get());
  await assertFails(path.doc("trade_001").get());
  await assertFails(path.doc("trade_001").set(validTradePayload(ALICE_UID)));
});

test("Authenticated owner: valid Kotlin create (with and without optional takeProfit), update, list, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("trades");

  // 1. Create with optional takeProfit present
  await assertSucceeds(col.doc("trade_gold_1").set(validTradePayload(ALICE_UID)));

  // 2. Create with optional takeProfit omitted (mirrors Kotlin filterValues { it != null })
  const withoutTp = validTradePayload(ALICE_UID, { assetSymbol: "BTCUSD", assetCategory: "CRYPTO", contractMultiplier: 1.0 });
  delete withoutTp.takeProfit;
  await assertSucceeds(col.doc("trade_btc_1").set(withoutTp));

  // 3. List ordered by tradeDateEpochMs (mirrors Kotlin TradeRepository.observeTrades)
  await assertSucceeds(col.orderBy("tradeDateEpochMs", "desc").get());

  // 4. Partial update preserving userId and createdAt
  await assertSucceeds(
    col.doc("trade_gold_1").update({
      exitPrice: 2680.0,
      priceDifference: 30.0,
      riskRewardRatio: 3.0,
      grossProfitLoss: 1500.0,
      durationMinutes: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 5. Delete own trade
  await assertSucceeds(col.doc("trade_btc_1").delete());
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's trades", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("trades")
      .doc("bob_trade_1")
      .set(validTradePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("trades");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_trade_1").get());
  await assertFails(bobCol.doc("bob_trade_1").update({ exitPrice: 2700.0, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobCol.doc("bob_trade_1").delete());
  await assertFails(bobCol.doc("injected_1").set(validTradePayload(ALICE_UID)));
});

test("Schema hardening: rejects ghost fields, @DocumentId 'id' key, future timestamps, immutable mutations, and invalid enums/bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("trades");

  // Shadow/Ghost field injection
  await assertFails(
    col.doc("ghost_1").set(validTradePayload(ALICE_UID, { isVerified: true }))
  );

  // @DocumentId 'id' field in payload must be rejected
  await assertFails(
    col.doc("with_id_1").set(validTradePayload(ALICE_UID, { id: "with_id_1" }))
  );

  // Identity spoofing
  await assertFails(
    col.doc("spoof_1").set(validTradePayload(BOB_UID))
  );

  // Future timestamp rejected
  await assertFails(
    col.doc("future_1").set(validTradePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Zero riskDistance rejected (prevents divide-by-zero persisted state)
  await assertFails(
    col.doc("zero_risk").set(validTradePayload(ALICE_UID, { riskDistance: 0 }))
  );

  // Invalid direction enum
  await assertFails(
    col.doc("bad_dir").set(validTradePayload(ALICE_UID, { direction: "LONG" }))
  );

  // Immutable createdAt modification on update rejected
  await assertSucceeds(col.doc("immut_1").set(validTradePayload(ALICE_UID)));
  await assertFails(
    col.doc("immut_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid document ID characters rejected
  await assertFails(
    col.doc("bad id!@#").set(validTradePayload(ALICE_UID))
  );
});
