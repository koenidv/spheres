/** Unlocking Unlimited, with pretend stores: `npm run test:emulator`. */
const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("crypto");
const admin = require("firebase-admin");
const { StoreUnavailable, storeChecks, verifyPurchaseHandler } = require("../purchases");

if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Refusing to run without the Firestore emulator");

const app = admin.initializeApp({ projectId: "demo-spheres" }, "purchases");
const db = app.firestore();
test.after(() => app.delete());

const { privateKey, publicKey } = crypto.generateKeyPairSync("ec", { namedCurve: "P-256" });
const appleKey = () => ({ keyId: "KEY", issuerId: "ISSUER", privateKey: privateKey.export({ type: "pkcs8", format: "pem" }) });
const part = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
const answer = (status, body = {}) => ({ status, ok: status < 300, json: async () => body });
const apple = (tx) =>
  answer(200, {
    signedTransactionInfo: `${part({})}.${part({
      bundleId: "dev.koeni.spheres", productId: "unlimited", transactionId: "200", originalTransactionId: "100", ...tx,
    })}.x`,
  });
const stores = (fetcher) => storeChecks({ playToken: async () => "play", appleKey, fetcher: async (...a) => fetcher(...a) });

let n = 0;
async function claim(fetcher, body, uid = `buyer${Date.now()}${n++}`) {
  const revoked = [];
  const res = { status(code) { this.code = code; return this; }, json(b) { this.body = b; }, send(b) { this.body = b; } };
  await verifyPurchaseHandler({
    db, authenticate: async () => uid, checks: stores(fetcher), revoke: async (token) => void revoked.push(token),
  })({ method: "POST", body: { productId: "unlimited", ...body } }, res);
  const billing = (await db.doc(`users/${uid}/billing/unlimited`).get()).data();
  return { uid, code: res.code, status: res.body.status, unlocked: billing?.unlocked === true, billing, revoked };
}
const android = (purchaseToken, extra) => ({ platform: "android", purchaseToken, ...extra });
const ios = (purchaseToken, extra) => ({ platform: "ios", purchaseToken, ...extra });

test("purchases the store confirms unlock", async () => {
  const a = await claim(() => answer(200, { purchaseState: 0 }), android(`real${Date.now()}`));
  assert.deepEqual([a.code, a.status, a.unlocked], [200, "claimed", true]);
  const i = await claim(() => apple({ originalTransactionId: `1${Date.now()}` }), ios("200"));
  assert.deepEqual([i.code, i.unlocked], [200, true]);
});

test("made-up purchases don't unlock", async () => {
  for (const status of [400, 404, 410]) {
    const a = await claim(() => answer(status), android("fake"));
    assert.deepEqual([a.code, a.unlocked], [403, false]);
  }
  const i = await claim(() => answer(404), ios("12345"));
  assert.deepEqual([i.code, i.unlocked], [403, false]);
  const path = await claim(() => assert.fail("shouldn't ask"), ios("../../x"));
  assert.deepEqual([path.code, path.unlocked], [403, false]);
});

test("nothing unlocks while the store can't be asked", async () => {
  for (const body of [android("t"), ios("1")]) {
    for (const fetcher of [() => answer(401), () => answer(403), () => answer(500), () => { throw new Error("offline"); }]) {
      const r = await claim(fetcher, body);
      assert.deepEqual([r.code, r.unlocked, r.revoked.length], [503, false, 0]);
    }
  }
  const noKey = storeChecks({ playToken: async () => "p", appleKey: () => JSON.parse(""), fetcher: async () => apple() });
  await assert.rejects(noKey.ios("1"), StoreUnavailable);
});

test("refunded, canceled and pending purchases don't unlock", async () => {
  for (const purchaseState of [1, 2]) {
    const a = await claim(() => answer(200, { purchaseState }), android("back"));
    assert.deepEqual([a.code, a.unlocked, a.revoked], [403, false, ["back"]]);
  }
  const i = await claim(() => apple({ revocationDate: 1 }), ios("200"));
  assert.deepEqual([i.code, i.unlocked, i.revoked], [403, false, ["100"]]);
});

test("purchases of something else don't unlock", async () => {
  assert.equal((await claim(() => apple({ bundleId: "com.other" }), ios("200"))).unlocked, false);
  assert.equal((await claim(() => apple({ productId: "tip" }), ios("200"))).unlocked, false);
  const other = await claim(() => assert.fail("shouldn't ask"), android("t", { productId: "tip" }));
  assert.deepEqual([other.code, other.unlocked], [400, false]);
});

test("Apple's sandbox is asked second, with a valid key", async () => {
  const asked = [];
  const r = await claim((url, { headers }) => {
    asked.push(new URL(url).host);
    const [h, b, s] = headers.Authorization.slice(7).split(".");
    assert.ok(crypto.verify("sha256", Buffer.from(`${h}.${b}`), { key: publicKey, dsaEncoding: "ieee-p1363" }, Buffer.from(s, "base64url")));
    return asked.length === 1 ? answer(404) : apple({ originalTransactionId: `2${Date.now()}` });
  }, ios("200"));
  assert.deepEqual(asked, ["api.storekit.itunes.apple.com", "api.storekit-sandbox.itunes.apple.com"]);
  assert.equal(r.unlocked, true);
});

test("one purchase unlocks one account, whichever of its ids is sent", async () => {
  const store = ((id) => () => apple({ originalTransactionId: id }))(`3${Date.now()}`);
  const first = await claim(store, ios("200"));
  const second = await claim(store, ios("201"));
  assert.deepEqual([second.code, second.status, second.unlocked], [409, "owned_by_other", false]);
  const moved = await claim(store, ios("201", { allowTransfer: true }), second.uid);
  assert.deepEqual([moved.status, moved.unlocked], ["transferred", true]);
  assert.equal((await db.doc(`users/${first.uid}/billing/unlimited`).get()).data().unlocked, false);
});
