/** The limits of the free version, as an app would run into them: `npm run test:emulator`. */
const test = require("node:test");
const assert = require("node:assert/strict");
const admin = require("firebase-admin");
const { onItemWritten } = require("../usage");

if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Refusing to run without the Firestore emulator");

const HOUR = 3_600_000;
const app = admin.initializeApp({ projectId: "demo-spheres" }, "limits");
const db = app.firestore();
const base = `http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/demo-spheres/databases/(default)/documents`;

const encode = (v) => {
  if (v === null) return { nullValue: null };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(encode) } };
  if (typeof v === "boolean") return { booleanValue: v };
  if (typeof v === "number") return { integerValue: String(v) };
  if (typeof v === "object") return { mapValue: { fields: Object.fromEntries(Object.entries(v).map(([k, x]) => [k, encode(x)])) } };
  return { stringValue: v };
};
const part = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
const bearer = (uid) =>
  `Bearer ${part({ alg: "none", typ: "JWT" })}.${part({
    sub: uid, user_id: uid, aud: "demo-spheres", iss: "https://securetoken.google.com/demo-spheres",
    iat: Math.floor(Date.now() / 1000), exp: Math.floor(Date.now() / 1000) + 3600,
    firebase: { sign_in_provider: "google.com", identities: {} },
  })}.`;

/** Saves like the apps do, and returns the status. */
async function save(uid, path, data, as = uid) {
  const res = await fetch(`${base}/users/${uid}/${path}`, {
    method: "PATCH",
    headers: { Authorization: bearer(as), "Content-Type": "application/json" },
    body: JSON.stringify({ fields: Object.fromEntries(Object.entries(data).map(([k, v]) => [k, encode(v)])) }),
  });
  return res.status;
}
async function remove(uid, path) {
  return (await fetch(`${base}/users/${uid}/${path}`, { method: "DELETE", headers: { Authorization: bearer(uid) } })).status;
}

/** What the function does after a write. */
const written = (uid, id, exists) =>
  onItemWritten(db, { params: { uid, id }, data: { before: { exists: !exists }, after: { exists } } });
const usage = async (uid) => (await db.doc(`users/${uid}/server/usage`).get()).data();
const person = (extra = {}) => ({ name: "Someone", createdAt: Date.now(), eventIds: [], ...extra });

let n = 0;
async function account({ people = 0, spheres = 0 } = {}) {
  const uid = `limits${Date.now()}${n++}`;
  const batch = db.batch();
  for (let i = 0; i < people; i++) batch.set(db.doc(`users/${uid}/people/p${i}`), person());
  for (let i = 0; i < spheres; i++) batch.set(db.doc(`users/${uid}/spheres/s${i}`), { name: "Sphere", createdAt: 1 });
  await batch.commit();
  await written(uid, "p0", true);
  return uid;
}

test.after(() => app.delete());

test("free accounts are stopped, but can still change and delete what they have", async () => {
  const uid = await account({ people: 30, spheres: 5 });
  assert.equal(await save(uid, "people/new", person()), 403);
  assert.equal(await save(uid, "spheres/new", { name: "One more", createdAt: 1 }), 403);
  assert.equal(await save(uid, "people/p1", person({ name: "Renamed" })), 200);
  assert.equal(await save(uid, "spheres/s1", { name: "Renamed", createdAt: 1 }), 200);
  assert.equal(await save(uid, "entries/e", { personId: "p1", at: 1 }), 200);
  assert.equal(await remove(uid, "people/p1"), 200);
});

test("there is room below the limit, and in a new account", async () => {
  const uid = await account({ people: 24, spheres: 2 });
  assert.equal(await save(uid, "people/new", person()), 200);
  assert.equal(await save(uid, "spheres/new", { name: "Third", createdAt: 1 }), 200);
  const fresh = `limits${Date.now()}fresh`;
  assert.equal(await save(fresh, "people/first", person()), 200);
});

test("deleting makes room again", async () => {
  const uid = await account({ people: 30 });
  assert.equal(await remove(uid, "people/p1"), 200);
  await written(uid, "p1", false);
  assert.equal((await usage(uid)).people, 29);
  assert.equal(await save(uid, "people/new", person()), 200);
});

test("undo works above the limit, and only for what was deleted", async () => {
  const uid = await account({ people: 40, spheres: 8 });
  await remove(uid, "people/p1");
  await written(uid, "p1", false);
  await remove(uid, "spheres/s1");
  await written(uid, "s1", false);
  assert.equal(await save(uid, "people/p1", person()), 200);
  assert.equal(await save(uid, "spheres/s1", { name: "Back", createdAt: 1 }), 200);
  assert.equal(await save(uid, "people/other", person()), 403);
  await written(uid, "p1", true);
  assert.equal("p1" in (await usage(uid)).deleted, false);
});

test("Unlimited has no limit", async () => {
  const uid = await account({ people: 60, spheres: 20 });
  await db.doc(`users/${uid}/billing/unlimited`).set({ unlocked: true });
  assert.equal(await save(uid, "people/new", person()), 200);
  assert.equal(await save(uid, "spheres/new", { name: "More", createdAt: 1 }), 200);
});

test("nobody can unlock Unlimited or change the count by themselves", async () => {
  const uid = await account({ people: 30 });
  const unlocked = { unlocked: true, platform: "ios", purchaseToken: "made-up" };
  assert.equal(await save(uid, "billing/unlimited", unlocked), 403);
  await db.doc(`users/${uid}/billing/unlimited`).set({ unlocked: false, purchaseToken: "made-up", revokedAt: 1 });
  assert.equal(await save(uid, "billing/unlimited", unlocked), 403);
  assert.equal(await save(uid, "server/usage", { people: 0, spheres: 0 }), 403);
  assert.equal(await remove(uid, "server/usage"), 403);
  assert.equal(await save(uid, "people/x", person(), "someone-else"), 403);
});

test("apps up to 1.4 can keep saving a purchase the server knows", async () => {
  const uid = await account({ people: 1 });
  const ref = db.doc(`users/${uid}/billing/unlimited`);
  await ref.set({ unlocked: true, purchaseToken: "abc" });
  assert.equal(await save(uid, "billing/unlimited", { unlocked: true, purchaseToken: "abc", unlockedAt: 5 }), 200);
  assert.equal(await save(uid, "billing/unlimited", { unlocked: true, purchaseToken: "other" }), 403);
  await ref.set({ unlocked: true });
  assert.equal(await save(uid, "billing/unlimited", { unlocked: true, purchaseToken: "abc" }), 200);
  assert.equal(await save(uid, "billing/unlimited", { unlocked: false, purchaseToken: null }), 200);
});

test("the party bonus lasts a day and can't be faked", async () => {
  const uid = await account({ people: 40 });
  const event = (at, before) => ({ name: "Party", createdAt: at, createdBeforeLimit: before });
  await db.doc(`users/${uid}/events/today`).set(event(Date.now() - HOUR, true));
  await db.doc(`users/${uid}/events/old`).set(event(Date.now() - 25 * HOUR, true));
  await db.doc(`users/${uid}/events/late`).set(event(Date.now(), false));
  assert.equal(await save(uid, "people/a", person({ eventIds: ["today"] })), 200);
  assert.equal(await save(uid, "people/b", person({ eventIds: ["old"] })), 403);
  assert.equal(await save(uid, "people/c", person({ eventIds: ["late"] })), 403);
  assert.equal(await save(uid, "people/d", person({ eventIds: ["missing"] })), 403);
  assert.equal(await save(uid, "events/new", event(Date.now(), true)), 403);
  assert.equal(await save(uid, "events/new", event(Date.now(), false)), 200);
  assert.equal(await save(uid, "events/late", event(Date.now(), true)), 403);
  assert.equal(await save(uid, "events/old", event(Date.now(), true)), 403);
  const today = (await db.doc(`users/${uid}/events/today`).get()).data();
  assert.equal(await save(uid, "events/today", { ...today, name: "Renamed" }), 200);
});

test("nothing is left behind once an account is empty", async () => {
  const uid = await account({ people: 1 });
  assert.equal((await usage(uid)).people, 1);
  await remove(uid, "people/p0");
  await written(uid, "p0", false);
  assert.equal(await usage(uid), undefined);
});

const item = (extra = {}) => ({ personId: "p0", listId: "promises", text: "Send the photos", done: false, dueAt: null, createdAt: 1, ...extra });
const importantDate = (extra = {}) => ({ personId: "p0", label: "Anniversary", month: 6, day: 1, year: null, createdAt: 1, ...extra });
const customize = {
  blocks: [{ id: "promises", type: "list", name: "Promises", icon: "heart", color: "#9d7ce7", always: false }],
  details: [{ label: "Partner", date: false }],
  showUntracked: true,
};

test("free accounts can't add items, dates or customize, but can still tick, edit and delete", async () => {
  const uid = await account({ people: 2 });
  assert.equal(await save(uid, "items/new", item()), 403);
  assert.equal(await save(uid, "dates/new", importantDate()), 403);
  assert.equal(await save(uid, "settings/customize", customize), 403);

  // What they had before a refund
  await db.doc(`users/${uid}/items/old`).set(item());
  await db.doc(`users/${uid}/dates/old`).set(importantDate());
  await db.doc(`users/${uid}/settings/customize`).set(customize);
  assert.equal(await save(uid, "items/old", item({ done: true })), 200);
  assert.equal(await save(uid, "items/old", item({ text: "Edited", dueAt: 5 })), 200);
  assert.equal(await save(uid, "dates/old", importantDate({ label: "Edited" })), 200);
  // Moving them would be a way around the limit
  assert.equal(await save(uid, "items/old", item({ personId: "p1" })), 403);
  assert.equal(await save(uid, "items/old", item({ listId: "other" })), 403);
  assert.equal(await save(uid, "dates/old", importantDate({ personId: "p1" })), 403);
  // A missing blockId is the same as null, but a block can't be set or changed
  assert.equal(await save(uid, "dates/old", importantDate({ blockId: null })), 200);
  assert.equal(await save(uid, "dates/old", importantDate({ blockId: "wedding" })), 403);
  await db.doc(`users/${uid}/dates/block`).set(importantDate({ blockId: "wedding" }));
  assert.equal(await save(uid, "dates/block", importantDate({ blockId: "wedding", label: "Renamed" })), 200);
  assert.equal(await save(uid, "dates/block", importantDate({ blockId: "other" })), 403);
  assert.equal(await save(uid, "dates/block", importantDate({ blockId: null })), 403);
  assert.equal(await save(uid, "dates/block", importantDate()), 403);
  assert.equal(await remove(uid, "dates/block"), 200);
  assert.equal(await save(uid, "settings/customize", { ...customize, showUntracked: false }), 403);
  assert.equal(await remove(uid, "items/old"), 200);
  assert.equal(await remove(uid, "dates/old"), 200);
  assert.equal(await remove(uid, "settings/customize"), 200);
});

test("Unlimited accounts can add and change items, dates and customize", async () => {
  const uid = await account({ people: 2 });
  await db.doc(`users/${uid}/billing/unlimited`).set({ unlocked: true });
  assert.equal(await save(uid, "items/new", item()), 200);
  assert.equal(await save(uid, "items/new", item({ personId: "p1", listId: "lent" })), 200);
  assert.equal(await save(uid, "dates/new", importantDate()), 200);
  assert.equal(await save(uid, "dates/new", importantDate({ personId: "p1" })), 200);
  assert.equal(await save(uid, "dates/new", importantDate({ blockId: "wedding" })), 200);
  assert.equal(await save(uid, "dates/new", importantDate({ blockId: null })), 200);
  assert.equal(await save(uid, "settings/customize", customize), 200);
  assert.equal(await save(uid, "settings/customize", { ...customize, showUntracked: false }), 200);
});

test("other settings documents are free", async () => {
  const uid = await account({ people: 1 });
  assert.equal(await save(uid, "settings/play", { enabled: true }), 200);
  assert.equal(await save(uid, "settings/play", { enabled: false }), 200);
  assert.equal(await remove(uid, "settings/play"), 200);
});

test("nobody else can read or write items, dates and settings", async () => {
  const uid = await account({ people: 1 });
  await db.doc(`users/${uid}/billing/unlimited`).set({ unlocked: true });
  await db.doc(`users/${uid}/items/mine`).set(item());
  await db.doc(`users/${uid}/dates/mine`).set(importantDate());
  await db.doc(`users/${uid}/settings/customize`).set(customize);
  const read = async (path, as) =>
    (await fetch(`${base}/users/${uid}/${path}`, { headers: { Authorization: bearer(as) } })).status;
  for (const path of ["items/mine", "dates/mine", "settings/customize"]) {
    assert.equal(await read(path, uid), 200, path);
    assert.equal(await read(path, "someone-else"), 403, path);
    assert.equal(await remove(uid, path), 200);
    await db.doc(`users/${uid}/${path}`).set(path.startsWith("items") ? item() : path.startsWith("dates") ? importantDate() : customize);
  }
  assert.equal(await save(uid, "items/mine", item({ done: true }), "someone-else"), 403);
  assert.equal(await save(uid, "items/theirs", item(), "someone-else"), 403);
  assert.equal(await save(uid, "dates/theirs", importantDate(), "someone-else"), 403);
  assert.equal(await save(uid, "settings/customize", customize, "someone-else"), 403);
  assert.equal(await save(uid, "settings/play", { enabled: true }, "someone-else"), 403);
});

test("saving a person the old way leaves their items and dates alone", async () => {
  const uid = await account({ people: 2 });
  await db.doc(`users/${uid}/items/keep`).set(item());
  await db.doc(`users/${uid}/dates/keep`).set(importantDate());
  assert.equal(await save(uid, "people/p0", person({ name: "Full save", gifts: [], facts: [] })), 200);
  assert.equal((await db.doc(`users/${uid}/items/keep`).get()).exists, true);
  assert.equal((await db.doc(`users/${uid}/dates/keep`).get()).exists, true);
});
