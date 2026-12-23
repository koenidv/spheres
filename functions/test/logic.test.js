const test = require("node:test");
const assert = require("node:assert/strict");
const { DAY, ToolError, parseDate, toDateString, dayDiff, dueInfo, nextBirthday, sphereIdsOf } = require("../mcp/logic");

const TZ = "Europe/Berlin";
const NOW = Date.parse("2026-06-15T10:00:00Z");
const iso = (ts) => new Date(ts).toISOString();

test("plain dates resolve to local noon, across daylight saving", () => {
  assert.equal(iso(parseDate("2026-01-10", TZ)), "2026-01-10T11:00:00.000Z");
  assert.equal(iso(parseDate("2026-07-10", TZ)), "2026-07-10T10:00:00.000Z");
  assert.equal(iso(parseDate("2026-03-29", TZ, 9)), "2026-03-29T07:00:00.000Z");
  assert.equal(iso(parseDate("2026-07-10", "America/Los_Angeles")), "2026-07-10T19:00:00.000Z");
});

test("timestamps use their offset, or the user's zone without one", () => {
  assert.equal(iso(parseDate("2026-07-10T18:30", TZ)), "2026-07-10T16:30:00.000Z");
  assert.equal(iso(parseDate("2026-07-10T18:30:00Z", TZ)), "2026-07-10T18:30:00.000Z");
  assert.equal(iso(parseDate("2026-07-10T18:30:00+05:00", TZ)), "2026-07-10T13:30:00.000Z");
});

test("impossible dates are rejected", () => {
  for (const bad of ["2026-02-30", "2026-13-01", "yesterday", "", "2026-07-10T25:00"]) {
    assert.throws(() => parseDate(bad, TZ), ToolError, bad);
  }
});

test("dates are formatted and compared in the user's zone", () => {
  const lateEvening = Date.parse("2026-06-15T22:30:00Z");
  assert.equal(toDateString(lateEvening, TZ), "2026-06-16");
  assert.equal(toDateString(null, TZ), null);
  assert.equal(dayDiff(lateEvening, NOW, TZ), 1);
});

test("dueInfo matches the app", () => {
  const person = { intervalDays: 30, createdAt: NOW - 100 * DAY };
  const entry = (days, kind = "call") => ({ kind, at: NOW - days * DAY });
  assert.equal(dueInfo({ ...person, intervalDays: null }, [], NOW), null);
  assert.equal(dueInfo(person, [], NOW).status, "overdue");
  assert.equal(dueInfo(person, [entry(10)], NOW).status, "ok");
  assert.equal(dueInfo(person, [entry(24)], NOW).status, "soon");
  assert.equal(dueInfo(person, [entry(40), entry(1, "note")], NOW).status, "overdue");
  assert.equal(dueInfo({ ...person, snoozedUntil: NOW + 20 * DAY }, [entry(40)], NOW).daysLeft, 20);
});

test("nextBirthday rolls over and clamps leap days", () => {
  assert.deepEqual(nextBirthday({ month: 6, day: 15, year: 1990 }, NOW, TZ), { date: "2026-06-15", inDays: 0, turns: 36 });
  assert.deepEqual(nextBirthday({ month: 6, day: 14 }, NOW, TZ), { date: "2027-06-14", inDays: 364, turns: null });
  assert.equal(nextBirthday({ month: 2, day: 29 }, NOW, TZ).date, "2027-02-28");
});

test("people belong to spheres directly and through events", () => {
  const events = [{ id: "e1", sphereIds: ["s2"] }, { id: "e2", sphereIds: ["s3"] }];
  assert.deepEqual(sphereIdsOf({ sphereIds: ["s1"], eventIds: ["e1"] }, events), ["s1", "s2"]);
});
