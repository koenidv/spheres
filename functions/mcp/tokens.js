const crypto = require("crypto");
const { isValidTimeZone } = require("./logic");

/**
 * Access tokens for the MCP endpoint, one per user.
 * Only the SHA-256 is stored, in a collection the Firestore rules don't open to clients.
 */
const COLLECTION = "mcp_tokens";
const TOKEN_PATTERN = /^sph_[A-Za-z0-9_-]{43}$/;
const LAST_USED_RESOLUTION_MS = 5 * 60_000;

const hashToken = (token) => crypto.createHash("sha256").update(token).digest("hex");

/** Creates a token and replaces any the user had before. The plain token is only ever returned here. */
async function createToken(db, uid, timeZone) {
  const token = `sph_${crypto.randomBytes(32).toString("base64url")}`;
  const existing = await db.collection(COLLECTION).where("uid", "==", uid).get();
  const batch = db.batch();
  existing.docs.forEach((doc) => batch.delete(doc.ref));
  batch.set(db.collection(COLLECTION).doc(hashToken(token)), {
    uid,
    timeZone: isValidTimeZone(timeZone) ? timeZone : "UTC",
    createdAt: Date.now(),
    lastUsedAt: null,
  });
  await batch.commit();
  return token;
}

async function revokeTokens(db, uid) {
  const existing = await db.collection(COLLECTION).where("uid", "==", uid).get();
  if (existing.empty) return 0;
  const batch = db.batch();
  existing.docs.forEach((doc) => batch.delete(doc.ref));
  await batch.commit();
  return existing.size;
}

async function tokenStatus(db, uid) {
  const snap = await db.collection(COLLECTION).where("uid", "==", uid).limit(1).get();
  if (snap.empty) return { connected: false, createdAt: null, lastUsedAt: null };
  const { createdAt, lastUsedAt } = snap.docs[0].data();
  return { connected: true, createdAt, lastUsedAt: lastUsedAt ?? null };
}

/** Resolves an Authorization header to { uid, timeZone }, or null when it isn't valid. */
async function resolveToken(db, authorization) {
  const token = /^Bearer\s+(\S+)$/i.exec(authorization || "")?.[1];
  if (!token || !TOKEN_PATTERN.test(token)) return null;
  const snap = await db.collection(COLLECTION).doc(hashToken(token)).get();
  if (!snap.exists) return null;
  const { uid, timeZone, lastUsedAt } = snap.data();
  if (Date.now() - (lastUsedAt ?? 0) > LAST_USED_RESOLUTION_MS) {
    // update() rather than set(): must not bring back a token revoked in the meantime
    await snap.ref.update({ lastUsedAt: Date.now() }).catch(() => {});
  }
  return { uid, timeZone };
}

module.exports = { createToken, revokeTokens, tokenStatus, resolveToken };
