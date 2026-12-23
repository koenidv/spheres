/**
 * Pure domain logic for the MCP server.
 * Mirrors composeApp/src/commonMain/kotlin/de/koenidv/spheres/domain/Logic.kt; keep the two in step.
 */
const DAY = 86_400_000;
const FREE_CONNECTIONS_LIMIT = 25;
const SPHERE_COLORS = [
  "#eb78b0",
  "#e36f73",
  "#9d7ce7",
  "#5b9cf0",
  "#3fbf9f",
  "#f0a83c",
  "#8bc34a",
  "#8a8a8a",
];

/** Thrown for problems the calling agent can fix; the message is shown to it. */
class ToolError extends Error {}

function isValidTimeZone(timeZone) {
  if (typeof timeZone !== "string" || !timeZone) return false;
  try {
    new Intl.DateTimeFormat("en-US", { timeZone });
    return true;
  } catch {
    return false;
  }
}

function zonedParts(ts, timeZone) {
  const parts = new Intl.DateTimeFormat("en-US", {
    timeZone,
    hourCycle: "h23",
    year: "numeric",
    month: "numeric",
    day: "numeric",
    hour: "numeric",
    minute: "numeric",
    second: "numeric",
  }).formatToParts(new Date(ts));
  const get = (type) => Number(parts.find((p) => p.type === type).value);
  return {
    year: get("year"),
    month: get("month"),
    day: get("day"),
    hour: get("hour"),
    minute: get("minute"),
    second: get("second"),
  };
}

/** Epoch millis of a wall-clock time in a time zone. */
function zonedMillis({ year, month, day, hour = 0, minute = 0, second = 0 }, timeZone) {
  const wall = Date.UTC(year, month - 1, day, hour, minute, second);
  let ts = wall;
  // Two passes settle the offset around daylight saving changes.
  for (let i = 0; i < 2; i++) {
    const p = zonedParts(ts, timeZone);
    ts += wall - Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute, p.second);
  }
  return ts;
}

function daysInMonth(year, month) {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

const pad = (n, width = 2) => String(n).padStart(width, "0");

function toDateString(ts, timeZone) {
  if (ts == null) return null;
  const p = zonedParts(ts, timeZone);
  return `${pad(p.year, 4)}-${pad(p.month)}-${pad(p.day)}`;
}

/**
 * Parses "YYYY-MM-DD" (at the given hour in the user's zone), "YYYY-MM-DDTHH:mm[:ss]" (user's zone)
 * or a full ISO timestamp with offset.
 */
function parseDate(input, timeZone, hour = 12) {
  const m = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.\d+)?)?(Z|[+-]\d{2}:?\d{2})?)?$/.exec(
    String(input).trim()
  );
  const fail = () => {
    throw new ToolError(`Invalid date "${input}". Use YYYY-MM-DD or an ISO 8601 timestamp.`);
  };
  if (!m) fail();
  const [year, month, day] = [Number(m[1]), Number(m[2]), Number(m[3])];
  if (year < 1900 || month < 1 || month > 12 || day < 1 || day > daysInMonth(year, month)) fail();
  if (m[4] === undefined) return zonedMillis({ year, month, day, hour }, timeZone);
  const time = { hour: Number(m[4]), minute: Number(m[5]), second: Number(m[6] ?? 0) };
  if (time.hour > 23 || time.minute > 59 || time.second > 59) fail();
  if (m[7]) {
    const ts = Date.parse(String(input).trim().replace(" ", "T"));
    if (Number.isNaN(ts)) fail();
    return ts;
  }
  return zonedMillis({ year, month, day, ...time }, timeZone);
}

/** Whole calendar days from `now` to `ts` in the user's zone; negative in the past. */
function dayDiff(ts, now, timeZone) {
  const a = zonedParts(ts, timeZone);
  const b = zonedParts(now, timeZone);
  return Math.round((Date.UTC(a.year, a.month - 1, a.day) - Date.UTC(b.year, b.month - 1, b.day)) / DAY);
}

function lastContact(person, entries = []) {
  let last = person.baseContactAt ?? null;
  for (const e of entries) {
    if (e.kind !== "note" && (last === null || e.at > last)) last = e.at;
  }
  return last;
}

function dueInfo(person, entries, now) {
  const interval = person.intervalDays;
  if (interval == null) return null;
  const last = lastContact(person, entries);
  const anchor = last ?? (person.createdAt > 0 ? person.createdAt : now);
  const dueAt = Math.max(anchor + interval * DAY, person.snoozedUntil ?? 0);
  const daysLeft = Math.ceil((dueAt - now) / DAY);
  const soonThreshold = Math.max(1, Math.round(interval * 0.2));
  const status = now >= dueAt ? "overdue" : daysLeft <= soonThreshold ? "soon" : "ok";
  return { last, dueAt, daysLeft, status };
}

function nextBirthday(birthday, now, timeZone) {
  const today = zonedParts(now, timeZone);
  const todayUtc = Date.UTC(today.year, today.month - 1, today.day);
  const inYear = (year) => {
    const day = Math.min(Math.max(birthday.day, 1), daysInMonth(year, birthday.month));
    return { year, day, utc: Date.UTC(year, birthday.month - 1, day) };
  };
  let next = inYear(today.year);
  if (next.utc < todayUtc) next = inYear(today.year + 1);
  return {
    date: `${pad(next.year, 4)}-${pad(birthday.month)}-${pad(next.day)}`,
    inDays: Math.round((next.utc - todayUtc) / DAY),
    turns: birthday.year != null ? next.year - birthday.year : null,
  };
}

function sphereIdsOf(person, events) {
  const ids = new Set(person.sphereIds ?? []);
  for (const e of events) {
    if ((person.eventIds ?? []).includes(e.id)) (e.sphereIds ?? []).forEach((id) => ids.add(id));
  }
  return [...ids];
}

function groupByPerson(entries) {
  const map = new Map();
  for (const e of entries) {
    if (!map.has(e.personId)) map.set(e.personId, []);
    map.get(e.personId).push(e);
  }
  for (const list of map.values()) list.sort((a, b) => b.at - a.at);
  return map;
}

/** Case- and accent-insensitive form for search. */
function fold(text) {
  return String(text ?? "")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .toLowerCase();
}

module.exports = {
  DAY,
  FREE_CONNECTIONS_LIMIT,
  SPHERE_COLORS,
  ToolError,
  isValidTimeZone,
  zonedParts,
  toDateString,
  parseDate,
  dayDiff,
  daysInMonth,
  lastContact,
  dueInfo,
  nextBirthday,
  sphereIdsOf,
  groupByPerson,
  fold,
};
