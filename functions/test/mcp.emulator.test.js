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

test("lists, list items, important dates and interaction types", async () => {
  const { id: personId } = await call(alice, "add_person", { name: "Lena", birthday: { month: 5, day: 5 } });
  const { id: otherId } = await call(alice, "add_person", { name: "Max" });

  // Without Customize there are no lists, and the person has nothing extra
  const empty = await call(alice, "list_spheres_and_events");
  assert.deepEqual([empty.lists, empty.text_blocks, empty.date_blocks, empty.interaction_types], [[], [], [], []]);
  const before = await call(alice, "get_person", { person_id: personId });
  assert.deepEqual([before.list_items, before.important_dates], [[], []]);
  const noList = await call(alice, "update_person", { person_id: personId, add_list_items: [{ list_id: "promises", text: "x" }] });
  assert.match(noList.error, /no lists yet/);

  await db.doc("users/alice/settings/customize").set({
    id: "customize",
    blocks: [
      { id: "promises", type: "list", name: "Promises", icon: "heart", color: "#9d7ce7", always: false },
      { id: "lent", type: "list", name: "Lent out", icon: "box", color: "#9d7ce7", always: true },
      { id: "details", type: "details", name: "Details", icon: "user", color: "#5b9cf0", always: false },
    ],
    details: [],
    interactionTypes: [{ id: "coffee", label: "Coffee", icon: "cup", color: "#9d7ce7" }],
  });
  const overview = await call(alice, "list_spheres_and_events");
  assert.deepEqual(overview.lists, [{ id: "promises", name: "Promises" }, { id: "lent", name: "Lent out" }]);
  assert.deepEqual(overview.interaction_types, [{ id: "coffee", label: "Coffee" }]);

  // Unknown ids name the available ones and change nothing
  const bad = await call(alice, "update_person", {
    person_id: personId,
    city: "Nowhere",
    add_list_items: [{ list_id: "promises", text: "ok" }, { list_id: "nope", text: "bad" }],
  });
  assert.match(bad.error, /No list with id "nope"\. Available lists: promises \(Promises\), lent \(Lent out\)/);
  assert.equal((await call(alice, "get_person", { person_id: personId })).city, null);
  assert.equal((await call(alice, "get_person", { person_id: personId })).list_items.length, 0);

  const added = await call(alice, "update_person", {
    person_id: personId,
    add_list_items: [
      { list_id: "promises", text: "Send the photos", due_on: "2999-03-04" },
      { list_id: "lent", text: "Climbing rope" },
    ],
    add_important_dates: [{ label: "Anniversary", month: 6, day: 1, year: 2015 }],
  });
  const byText = (items) => [...items].sort((a, b) => a.text.localeCompare(b.text));
  added.list_items = byText(added.list_items);
  assert.deepEqual(added.list_items.map((i) => [i.list, i.text, i.done, i.due_on]), [
    ["Lent out", "Climbing rope", false, null],
    ["Promises", "Send the photos", false, "2999-03-04"],
  ]);
  assert.deepEqual(added.important_dates.map(({ id, ...d }) => d), [
    { block_id: null, label: "Anniversary", month: 6, day: 1, year: 2015 },
  ]);
  // Stored the way the app reads them
  const stored = (await db.doc(`users/alice/items/${added.list_items[0].id}`).get()).data();
  assert.deepEqual([stored.personId, stored.listId, stored.done, typeof stored.dueAt, typeof stored.createdAt], [personId, "lent", false, "object", "number"]);

  const [rope, photos] = added.list_items;
  const edited = await call(alice, "update_person", {
    person_id: personId,
    update_list_items: [{ item_id: photos.id, done: true }, { item_id: rope.id, text: "Rope and harness", due_on: "2999-01-01" }],
  });
  assert.deepEqual(byText(edited.list_items).map((i) => [i.text, i.done, i.due_on]), [
    ["Rope and harness", false, "2999-01-01"],
    ["Send the photos", true, "2999-03-04"],
  ]);
  const cleared = await call(alice, "update_person", { person_id: personId, update_list_items: [{ item_id: photos.id, done: false, due_on: null }] });
  const cleared1 = cleared.list_items.find((i) => i.id === photos.id);
  assert.deepEqual([cleared1.done, cleared1.due_on], [false, null]);

  // Items of somebody else can't be reached through this person
  const foreign = await call(alice, "update_person", { person_id: otherId, update_list_items: [{ item_id: photos.id, done: true }] });
  assert.match(foreign.error, /No list item of this person/);
  assert.match((await call(alice, "update_person", { person_id: personId, delete_list_items: ["nope"] })).error, /No list item/);
  assert.match((await call(alice, "update_person", { person_id: personId, delete_important_dates: ["nope"] })).error, /No important date/);
  assert.ok((await call(alice, "update_person", { person_id: personId, add_important_dates: [{ label: "x", month: 2, day: 30 }] })).error);

  // Due soon
  const upcoming = await call(alice, "get_upcoming", { days: 366 });
  assert.ok(upcoming.important_dates.some((d) => d.person_id === personId && d.label === "Anniversary" && d.date.endsWith("-06-01")));
  assert.equal(upcoming.list_items_due.length, 0, "due in 2999");
  await db.doc(`users/alice/items/${rope.id}`).update({ dueAt: Date.now() - 2 * DAY });
  const due = (await call(alice, "get_upcoming", { days: 7 })).list_items_due;
  assert.deepEqual(due.map((i) => [i.text, i.name, i.list]), [["Rope and harness", "Lena", "Lent out"]]);
  await db.doc(`users/alice/items/${rope.id}`).update({ done: true });
  assert.equal((await call(alice, "get_upcoming", { days: 7 })).list_items_due.length, 0);

  const removed = await call(alice, "update_person", {
    person_id: personId,
    delete_list_items: [photos.id, rope.id],
    delete_important_dates: [added.important_dates[0].id],
  });
  assert.deepEqual([removed.list_items, removed.important_dates], [[], []]);

  // Interaction types
  const { logged } = await call(alice, "log_entry", { person_ids: [personId], kind: "other", type_id: "coffee", text: "Flat white" });
  const entry = (await call(alice, "get_person", { person_id: personId })).entries[0];
  assert.deepEqual([entry.kind, entry.type_id, entry.type_label], ["other", "coffee", "Coffee"]);
  assert.equal((await db.doc(`users/alice/entries/${logged[0].entry_id}`).get()).data().typeId, "coffee");
  assert.match((await call(alice, "log_entry", { person_ids: [personId], kind: "other", type_id: "tea" })).error, /No interaction type with id "tea"\. Available types: coffee \(Coffee\)/);
  assert.match((await call(alice, "log_entry", { person_ids: [personId], kind: "call", type_id: "coffee" })).error, /kind "other"/);
  assert.match((await call(alice, "update_entry", { entry_id: logged[0].entry_id, type_id: "tea" })).error, /No interaction type/);
  assert.match((await call(alice, "update_entry", { entry_id: logged[0].entry_id, kind: "call", type_id: "coffee" })).error, /kind "other"/);

  const renamed = await call(alice, "update_entry", { entry_id: logged[0].entry_id, text: "Two flat whites" });
  assert.equal(renamed.type_label, "Coffee");
  const asCall = await call(alice, "update_entry", { entry_id: logged[0].entry_id, kind: "call" });
  assert.deepEqual([asCall.kind, asCall.type_id, asCall.type_label], ["call", null, null]);
  assert.equal((await db.doc(`users/alice/entries/${logged[0].entry_id}`).get()).data().typeId, null);
  const typed = await call(alice, "update_entry", { entry_id: logged[0].entry_id, kind: "other", type_id: "coffee" });
  assert.equal(typed.type_id, "coffee");
  assert.equal((await call(alice, "update_entry", { entry_id: logged[0].entry_id, type_id: null })).type_id, null);
});

test("list items of one account are invisible to another", async () => {
  const { id } = await call(alice, "add_person", { name: "Shared name" });
  await db.doc("users/alice/items/secret").set({ personId: id, listId: "x", text: "secret", done: false, dueAt: null, createdAt: 1 });
  assert.ok(!JSON.stringify(await call(bob, "get_upcoming", { days: 366 })).includes("secret"));
  assert.match((await call(bob, "update_person", { person_id: id, delete_list_items: ["secret"] })).error, /No person/);
});

const customizeWith = (blocks, extra = {}) =>
  db.doc("users/alice/settings/customize").set({ id: "customize", blocks, details: [], ...extra });
const block = (id, type, name = id) => ({ id, type, name, icon: "star", color: "#9d7ce7", always: false });
const builtIns = [block("birthday", "date"), block("gifts", "list"), block("about", "text"), block("details", "details")];

test("text blocks", async () => {
  const { id: personId } = await call(alice, "add_person", { name: "Texty" });
  await customizeWith([...builtIns, block("hobbies", "text", "Hobbies"), block("promises", "list", "Promises")]);
  const overview = await call(alice, "list_spheres_and_events");
  assert.deepEqual([overview.lists, overview.text_blocks, overview.date_blocks], [
    [{ id: "promises", name: "Promises" }],
    [{ id: "hobbies", name: "Hobbies" }],
    [],
  ]);

  assert.deepEqual((await call(alice, "get_person", { person_id: personId })).texts, []);
  // Unknown and list blocks are refused, and nothing is written
  const bad = await call(alice, "update_person", {
    person_id: personId,
    city: "Nowhere",
    set_texts: [{ block_id: "hobbies", text: "ok" }, { block_id: "promises", text: "bad" }],
  });
  assert.match(bad.error, /No text block with id "promises"\. Available text blocks: hobbies \(Hobbies\)/);
  assert.equal((await call(alice, "get_person", { person_id: personId })).city, null);
  assert.equal((await db.doc(`users/alice/items/hobbies_${personId}`).get()).exists, false);

  const set = await call(alice, "update_person", { person_id: personId, set_texts: [{ block_id: "hobbies", text: "Climbing and chess" }] });
  assert.deepEqual(set.texts, [{ block_id: "hobbies", name: "Hobbies", text: "Climbing and chess" }]);
  assert.deepEqual(set.list_items, [], "a text is not a list item");
  const ref = db.doc(`users/alice/items/hobbies_${personId}`);
  const first = (await ref.get()).data();
  assert.deepEqual(
    [first.personId, first.listId, first.text, first.done, first.dueAt, typeof first.createdAt],
    [personId, "hobbies", "Climbing and chess", false, null, "number"]
  );

  await db.doc(`users/alice/items/hobbies_${personId}`).update({ createdAt: 42, dueAt: Date.now() - 2 * DAY });
  const over = await call(alice, "update_person", { person_id: personId, set_texts: [{ block_id: "hobbies", text: "Only chess" }] });
  assert.equal(over.texts[0].text, "Only chess");
  const second = (await ref.get()).data();
  assert.deepEqual([second.createdAt, second.dueAt], [42, null]);
  assert.equal((await db.collection("users/alice/items").where("personId", "==", personId).get()).size, 1);
  // Never due, even with a due day
  await ref.update({ dueAt: Date.now() - 2 * DAY });
  assert.equal((await call(alice, "get_upcoming", { days: 7 })).list_items_due.length, 0);

  const cleared = await call(alice, "update_person", { person_id: personId, set_texts: [{ block_id: "hobbies", text: "  " }] });
  assert.deepEqual(cleared.texts, []);
  assert.equal((await ref.get()).exists, false);

  // A text whose block was removed is left out
  await call(alice, "update_person", { person_id: personId, set_texts: [{ block_id: "hobbies", text: "Again" }] });
  await customizeWith(builtIns);
  assert.deepEqual((await call(alice, "get_person", { person_id: personId })).texts, []);
});

test("date blocks", async () => {
  const { id: personId } = await call(alice, "add_person", { name: "Dated" });
  await customizeWith([...builtIns, block("wedding", "date", "Wedding day"), block("hobbies", "text")]);
  assert.deepEqual((await call(alice, "list_spheres_and_events")).date_blocks, [{ id: "wedding", name: "Wedding day" }]);

  const bad = await call(alice, "update_person", {
    person_id: personId,
    set_dates: [{ block_id: "wedding", date: { month: 6, day: 1 } }, { block_id: "hobbies", date: { month: 1, day: 1 } }],
  });
  assert.match(bad.error, /No date block with id "hobbies"\. Available date blocks: wedding \(Wedding day\)/);
  assert.equal((await db.doc(`users/alice/dates/wedding_${personId}`).get()).exists, false);
  assert.ok((await call(alice, "update_person", { person_id: personId, set_dates: [{ block_id: "wedding", date: { month: 2, day: 30 } }] })).error);

  const set = await call(alice, "update_person", {
    person_id: personId,
    set_dates: [{ block_id: "wedding", date: { month: 6, day: 1, year: 2015 } }],
    add_important_dates: [{ label: "Moved", month: 3, day: 3 }],
  });
  assert.deepEqual(set.important_dates.map(({ id, ...d }) => d), [
    { block_id: null, label: "Moved", month: 3, day: 3, year: null },
    { block_id: "wedding", label: "Wedding day", month: 6, day: 1, year: 2015 },
  ]);
  const ref = db.doc(`users/alice/dates/wedding_${personId}`);
  const stored = (await ref.get()).data();
  assert.deepEqual(
    [stored.personId, stored.blockId, stored.label, stored.month, stored.day, stored.year, typeof stored.createdAt],
    [personId, "wedding", "Wedding day", 6, 1, 2015, "number"]
  );

  await ref.update({ createdAt: 42 });
  const moved = await call(alice, "update_person", { person_id: personId, set_dates: [{ block_id: "wedding", date: { month: 7, day: 2, year: null } }] });
  assert.deepEqual(moved.important_dates.find((d) => d.block_id === "wedding").year, null);
  assert.equal((await ref.get()).data().createdAt, 42);

  // The block's current name is the label, also when due
  await customizeWith([...builtIns, block("wedding", "date", "Anniversary")]);
  const view = await call(alice, "get_person", { person_id: personId });
  assert.equal(view.important_dates.find((d) => d.block_id === "wedding").label, "Anniversary");
  const upcoming = await call(alice, "get_upcoming", { days: 366 });
  const due = upcoming.important_dates.filter((d) => d.person_id === personId);
  assert.deepEqual(due.map((d) => [d.block_id, d.label]).sort(), [[null, "Moved"], ["wedding", "Anniversary"]]);

  const cleared = await call(alice, "update_person", { person_id: personId, set_dates: [{ block_id: "wedding", date: null }] });
  assert.deepEqual(cleared.important_dates.map((d) => d.label), ["Moved"]);
  assert.equal((await ref.get()).exists, false);

  // Block dates can be deleted by id, and dates of removed blocks are left out
  await call(alice, "update_person", { person_id: personId, set_dates: [{ block_id: "wedding", date: { month: 7, day: 2 } }] });
  await customizeWith(builtIns);
  assert.deepEqual((await call(alice, "get_person", { person_id: personId })).important_dates.map((d) => d.label), ["Moved"]);
  assert.ok(!(await call(alice, "get_upcoming", { days: 366 })).important_dates.some((d) => d.block_id === "wedding"));
  await ref.set({ ...stored, blockId: "wedding" });
  assert.equal((await call(alice, "update_person", { person_id: personId, delete_important_dates: [ref.id] })).error, undefined);
  assert.equal((await ref.get()).exists, false);
});

test("built-in block ids are not accepted", async () => {
  const { id: personId } = await call(alice, "add_person", { name: "Builtin" });
  await customizeWith([...builtIns, block("hobbies", "text")]);
  const overview = await call(alice, "list_spheres_and_events");
  assert.deepEqual([overview.lists, overview.text_blocks, overview.date_blocks].map((l) => l.length), [0, 1, 0]);
  for (const blockId of ["birthday", "gifts", "about", "details"]) {
    assert.match((await call(alice, "update_person", { person_id: personId, add_list_items: [{ list_id: blockId, text: "x" }] })).error, /No list with id/);
    assert.match((await call(alice, "update_person", { person_id: personId, set_texts: [{ block_id: blockId, text: "x" }] })).error, /No text block with id/);
    assert.match(
      (await call(alice, "update_person", { person_id: personId, set_dates: [{ block_id: blockId, date: { month: 1, day: 1 } }] })).error,
      /No date block with id/
    );
  }
  // Even a document that wrongly holds them
  await customizeWith([block("about", "text"), block("gifts", "list")]);
  const wrong = await call(alice, "list_spheres_and_events");
  assert.deepEqual([wrong.lists, wrong.text_blocks], [[], []]);
});

test("birthdays are left out of what is due once the user removed them", async () => {
  const soon = new Date(Date.now() + 3 * DAY);
  const { id: personId } = await call(alice, "add_person", {
    name: "Birthday Child",
    birthday: { month: soon.getUTCMonth() + 1, day: soon.getUTCDate() },
  });
  const birthdays = async () => (await call(alice, "get_upcoming", { days: 14 })).birthdays.filter((b) => b.id === personId);
  await db.doc("users/alice/settings/customize").delete();
  assert.equal((await birthdays()).length, 1, "no customize document");
  await customizeWith([]);
  assert.equal((await birthdays()).length, 0, "all blocks removed");
  await customizeWith(builtIns);
  assert.equal((await birthdays()).length, 1, "birthday block there");
  const dates = async () => (await call(alice, "get_upcoming", { days: 14 })).important_dates.filter((d) => d.person_id === personId);
  await call(alice, "update_person", {
    person_id: personId,
    add_important_dates: [{ label: "Name day", month: soon.getUTCMonth() + 1, day: soon.getUTCDate() }],
  });
  assert.equal((await dates()).length, 1, "details block there");
  await customizeWith([block("gifts", "list"), block("about", "text")]);
  assert.equal((await dates()).length, 0, "details block removed");
  assert.equal((await birthdays()).length, 0, "birthday block removed");
  assert.deepEqual((await call(alice, "get_person", { person_id: personId })).birthday.month, soon.getUTCMonth() + 1);
  await db.doc("users/alice/settings/customize").delete();
});
