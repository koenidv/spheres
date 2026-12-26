/** End-to-end over HTTP with the official MCP client against the Firestore emulator: `npm run test:emulator`. */
const test = require("node:test");
const assert = require("node:assert/strict");
const express = require("express");
const admin = require("firebase-admin");
const { Client } = require("@modelcontextprotocol/sdk/client/index.js");
const { StreamableHTTPClientTransport } = require("@modelcontextprotocol/sdk/client/streamableHttp.js");
const { mcpHandler, mcpTokenHandler } = require("../mcp/http");

if (!process.env.FIRESTORE_EMULATOR_HOST) throw new Error("Refusing to run without the Firestore emulator");

const DAY = 86_400_000;
admin.initializeApp({ projectId: "demo-spheres" });
const db = admin.firestore();
let http, base, alice, bob;

const app = express();
app.use(express.json());
app.all("/mcp", mcpHandler({ db, paywallEnabled: true }));
// Stands in for the Firebase ID token check: the bearer value is the uid
app.all("/token", mcpTokenHandler({ db, paywallEnabled: true, authenticate: async (req) => req.headers.authorization.slice(7) }));

const tokenRequest = async (uid, method) =>
  (
    await fetch(`${base}/token`, {
      method,
      headers: { Authorization: `Bearer ${uid}`, "Content-Type": "application/json" },
      body: method === "POST" ? JSON.stringify({ timeZone: "Europe/Berlin" }) : undefined,
    })
  ).json();

async function connect(token) {
  const client = new Client({ name: "test", version: "1.0.0" });
  await client.connect(
    new StreamableHTTPClientTransport(new URL(`${base}/mcp`), {
      requestInit: { headers: { Authorization: `Bearer ${token}` } },
    })
  );
  return client;
}

async function call(client, name, args = {}) {
  const result = await client.callTool({ name, arguments: args });
  const text = result.content[0].text;
  return result.isError ? { error: text } : JSON.parse(text);
}

const setUnlimited = (uid, unlocked) => db.doc(`users/${uid}/billing/unlimited`).set({ unlocked });
const person = (uid, id) => db.doc(`users/${uid}/people/${id}`);

test.before(async () => {
  http = app.listen(0);
  await new Promise((resolve) => http.once("listening", resolve));
  base = `http://127.0.0.1:${http.address().port}`;
  for (const uid of ["alice", "bob", "carol", "dave"]) await db.recursiveDelete(db.doc(`users/${uid}`));
  for (const uid of ["alice", "bob", "carol"]) await setUnlimited(uid, true);
  alice = await connect((await tokenRequest("alice", "POST")).token);
  bob = await connect((await tokenRequest("bob", "POST")).token);
});

test.after(async () => {
  await Promise.all([alice?.close(), bob?.close()]);
  http.close();
  await admin.app().delete();
});

test("requests without a valid token are refused", async () => {
  for (const authorization of [undefined, "Bearer nope", `Bearer sph_${"a".repeat(43)}`]) {
    const res = await fetch(`${base}/mcp`, { method: "POST", headers: authorization ? { authorization } : {} });
    assert.equal(res.status, 401);
  }
});

test("tools are listed", async () => {
  const { tools } = await alice.listTools();
  assert.deepEqual(tools.map((t) => t.name).sort(), [
    "add_person",
    "delete_entry",
    "get_person",
    "get_upcoming",
    "list_spheres_and_events",
    "log_entry",
    "save_event",
    "save_sphere",
    "search_people",
    "update_entry",
    "update_person",
  ]);
});

test("people can be added, found, updated and checked in with", async () => {
  const sphere = await call(alice, "save_sphere", { name: "Climbing" });
  const added = await call(alice, "add_person", {
    name: "Zoë Example",
    interval_days: 30,
    sphere_ids: [sphere.id],
    last_contact: "2020-01-01",
    city: "Berlin",
  });
  assert.equal(added.due_status, "overdue");

  // Everything the Kotlin model needs to decode the document must be there with the right type
  const stored = (await person("alice", added.id).get()).data();
  for (const key of ["sphereIds", "eventIds", "gifts", "facts", "contactPhoneHashes"]) assert.ok(Array.isArray(stored[key]), key);
  assert.equal(typeof stored.note, "string");
  assert.ok(Number.isInteger(stored.createdAt));
  assert.ok(!("id" in stored));

  const found = await call(alice, "search_people", { query: "zoe" });
  assert.deepEqual(found.people.map((p) => p.id), [added.id]);
  assert.equal((await call(alice, "search_people", { sphere_id: sphere.id })).total, 1);
  assert.equal((await call(alice, "get_upcoming")).check_ins[0].id, added.id);

  await person("alice", added.id).update({
    lat: 52.5,
    lng: 13.4,
    photoUrl: "https://example.com/secret",
    contactPhoneHashes: ["hash"],
    followUpAt: Date.now() - DAY,
    snoozedUntil: Date.now() + DAY,
  });
  const updated = await call(alice, "update_person", {
    person_id: added.id,
    city: "Hamburg",
    set_facts: [{ label: "Job", value: "Baker" }],
    add_gifts: ["Chalk bag"],
  });
  assert.deepEqual(updated.facts, [{ label: "Job", value: "Baker" }]);
  assert.ok(!JSON.stringify(updated).includes("secret") && !JSON.stringify(updated).includes("hash"));
  const moved = (await person("alice", added.id).get()).data();
  assert.deepEqual([moved.city, moved.lat, moved.lng, moved.name], ["Hamburg", null, null, "Zoë Example"]);
  assert.deepEqual(moved.contactPhoneHashes, ["hash"]);

  const cleaned = await call(alice, "update_person", {
    person_id: added.id,
    set_facts: [{ label: "job", value: "" }],
    gifts_done: [updated.gifts[0].id],
  });
  assert.deepEqual(cleaned.facts, []);
  assert.equal(cleaned.gifts[0].done, true);

  const { logged } = await call(alice, "log_entry", { person_ids: [added.id], kind: "call", quality: "good", text: "Long chat" });
  const after = await call(alice, "get_person", { person_id: added.id });
  assert.equal(after.due_status, "ok");
  assert.equal(after.entries[0].text, "Long chat");
  assert.equal(after.entries[0].source, "assistant");
  assert.equal(after.follow_up_on, null);
  assert.equal(after.snoozed_until, null);

  const edited = await call(alice, "update_entry", { entry_id: logged[0].entry_id, kind: "meet", quality: null });
  assert.equal(edited.kind, "meet");
  assert.equal(edited.quality, null);
  assert.equal(edited.text, "Long chat");
  assert.equal(edited.source, "assistant");
  assert.match((await call(alice, "update_entry", { entry_id: logged[0].entry_id, date: "2999-01-01" })).error, /future/);

  await call(alice, "delete_entry", { entry_id: logged[0].entry_id });
  assert.equal((await call(alice, "get_person", { person_id: added.id })).entry_count, 0);
});

test("invalid input changes nothing", async () => {
  const { id } = await call(alice, "add_person", { name: "Solo" });
  assert.match((await call(alice, "log_entry", { person_ids: [id, "missing"], kind: "meet" })).error, /missing/);
  assert.equal((await call(alice, "get_person", { person_id: id })).entry_count, 0);
  assert.match((await call(alice, "log_entry", { person_ids: [id], kind: "meet", date: "2999-01-01" })).error, /future/);
  assert.match((await call(alice, "update_person", { person_id: id, add_sphere_ids: ["nope"] })).error, /No sphere/);
  assert.ok((await call(alice, "get_person", { person_id: "../../bob/people/x" })).error);
  assert.ok((await call(alice, "update_person", { person_id: id, birthday: { month: 2, day: 30 } })).error);
});

test("accounts are isolated", async () => {
  const { id } = await call(alice, "add_person", { name: "Private" });
  assert.equal((await call(bob, "search_people")).total, 0);
  assert.match((await call(bob, "get_person", { person_id: id })).error, /No person/);
  assert.match((await call(bob, "update_person", { person_id: id, name: "Hacked" })).error, /No person/);
});

test("only accounts with Unlimited can connect, and a refund ends access", async () => {
  assert.match((await tokenRequest("dave", "POST")).error, /Unlimited/);
  await setUnlimited("dave", true);
  const { token } = await tokenRequest("dave", "POST");
  const dave = await connect(token);
  assert.equal((await call(dave, "search_people")).total, 0);

  await setUnlimited("dave", false);
  await assert.rejects(dave.callTool({ name: "search_people", arguments: {} }), /Unlimited/);
  await dave.close();
  assert.equal((await tokenRequest("dave", "GET")).connected, true);
  assert.equal((await tokenRequest("dave", "DELETE")).revoked, 1);
});

test("replacing or revoking a token ends the old one's access", async () => {
  const first = (await tokenRequest("carol", "POST")).token;
  const second = (await tokenRequest("carol", "POST")).token;
  await assert.rejects(connect(first));
  await (await connect(second)).close();
  const status = await tokenRequest("carol", "GET");
  assert.equal(status.connected, true);
  assert.ok(status.lastUsedAt);
  await tokenRequest("carol", "DELETE");
  await assert.rejects(connect(second));
  assert.equal((await tokenRequest("carol", "GET")).connected, false);
});
