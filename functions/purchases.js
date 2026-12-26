const crypto = require("crypto");
const logger = require("firebase-functions/logger");

const APP_ID = "dev.koeni.spheres";
const UNLIMITED = "unlimited";
const PLAY_API = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${APP_ID}/purchases`;
// Apple reviews apps and TestFlight builds buy in the sandbox, so it's asked when the real store doesn't know a purchase
const APPLE_HOSTS = ["https://api.storekit.itunes.apple.com", "https://api.storekit-sandbox.itunes.apple.com"];

/** The store gave no usable answer. That says nothing about the purchase, so nothing may be unlocked or taken away. */
class StoreUnavailable extends Error {}

function decodeJwsPayload(jws) {
  const parts = typeof jws === "string" ? jws.split(".") : [];
  if (parts.length !== 3) return null;
  try {
    return JSON.parse(Buffer.from(parts[1], "base64url").toString("utf8"));
  } catch {
    return null;
  }
}

function appleToken({ keyId, issuerId, privateKey }) {
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const now = Math.floor(Date.now() / 1000);
  const head = encode({ alg: "ES256", kid: keyId, typ: "JWT" });
  const body = encode({ iss: issuerId, iat: now, exp: now + 300, aud: "appstoreconnect-v1", bid: APP_ID });
  const signature = crypto.sign("sha256", Buffer.from(`${head}.${body}`), { key: privateKey, dsaEncoding: "ieee-p1363" });
  return `${head}.${body}.${signature.toString("base64url")}`;
}

async function ask(fetcher, url, token) {
  try {
    return await fetcher(url, { headers: { Authorization: `Bearer ${token}` }, signal: AbortSignal.timeout(10_000) });
  } catch (err) {
    throw new StoreUnavailable(err?.message);
  }
}

/**
 * Asks the stores about purchases. Each check returns `{ valid, token }`, where `token` is the store's own name for the
 * purchase, or throws [StoreUnavailable].
 */
function storeChecks({ playToken, appleKey, fetcher = fetch }) {
  async function android(purchaseToken) {
    let access;
    try {
      access = await playToken();
    } catch (err) {
      throw new StoreUnavailable(err?.message);
    }
    const res = await ask(fetcher, `${PLAY_API}/products/${UNLIMITED}/tokens/${encodeURIComponent(purchaseToken)}`, access);
    if ([400, 404, 410].includes(res.status)) return { valid: false };
    if (!res.ok) throw new StoreUnavailable(`Google Play answered ${res.status}`);
    // 0 = purchased, 1 = canceled, 2 = pending
    const purchase = await res.json();
    return { valid: purchase.purchaseState === 0, token: purchaseToken };
  }

  async function ios(transactionId) {
    if (!/^\d{1,32}$/.test(transactionId)) return { valid: false };
    let access;
    try {
      access = appleToken(appleKey());
    } catch (err) {
      throw new StoreUnavailable(err?.message);
    }
    for (const host of APPLE_HOSTS) {
      const res = await ask(fetcher, `${host}/inApps/v1/transactions/${transactionId}`, access);
      if (res.status === 404 || res.status === 400) continue;
      if (!res.ok) throw new StoreUnavailable(`The App Store answered ${res.status}`);
      // Straight from Apple over TLS, so there's no need to check the signature as well
      const tx = decodeJwsPayload((await res.json()).signedTransactionInfo);
      if (!tx) throw new StoreUnavailable("The App Store sent no transaction");
      return {
        valid: tx.bundleId === APP_ID && tx.productId === UNLIMITED && !tx.revocationDate,
        // Restoring gives a purchase new ids. Only the first one stays the same
        token: String(tx.originalTransactionId),
      };
    }
    return { valid: false };
  }

  return { android, ios };
}

/** Gives a purchase to an account. Each purchase belongs to one account at most. */
async function claim(db, { uid, platform, purchaseToken, allowTransfer }) {
  const id = crypto.createHash("sha256").update(`${platform}:${purchaseToken}`).digest("hex");
  const claimRef = db.doc(`billing_claims/${id}`);
  const billing = (owner) => db.doc(`users/${owner}/billing/unlimited`);
  const now = Date.now();

  return db.runTransaction(async (tx) => {
    const owner = (await tx.get(claimRef)).data()?.ownerUid;
    const transfer = Boolean(owner) && owner !== uid;
    if (transfer && !allowTransfer) return { status: "owned_by_other", unlocked: false };
    if (transfer) {
      tx.set(
        billing(owner),
        { unlocked: false, revokedAt: now, revocationReason: "transferred_to_other_account" },
        { merge: true }
      );
    }
    const purchase = { platform, productId: UNLIMITED, purchaseToken };
    tx.set(
      claimRef,
      { ...purchase, ownerUid: uid, claimedAt: now, ...(transfer ? { transferredFrom: owner } : {}) },
      { merge: true }
    );
    tx.set(billing(uid), { ...purchase, unlocked: true, unlockedAt: now, revokedAt: null }, { merge: true });
    return { status: transfer ? "transferred" : "claimed", unlocked: true };
  });
}

/** Unlocks Unlimited for the caller, but only once the store has confirmed the purchase. */
function verifyPurchaseHandler({ db, authenticate, checks, revoke }) {
  return async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }
    const uid = await authenticate(req, res);
    if (!uid) return;

    const { platform, productId, purchaseToken, allowTransfer } = req.body || {};
    const known = platform === "android" || platform === "ios";
    if (!known || productId !== UNLIMITED || typeof purchaseToken !== "string" || !purchaseToken) {
      res.status(400).json({ error: "platform ('android'|'ios'), productId, and purchaseToken are required" });
      return;
    }

    let result;
    try {
      result = await checks[platform](purchaseToken);
    } catch (err) {
      if (!(err instanceof StoreUnavailable)) throw err;
      logger.error("Purchase could not be checked", { platform, reason: err.message });
      res.status(503).json({
        status: "store_unavailable",
        unlocked: false,
        error: "Couldn't confirm your purchase right now. Please try again later.",
      });
      return;
    }

    if (!result.valid) {
      await revoke(result.token, "store_verify_not_purchased");
      logger.warn("Purchase refused", { platform });
      res.status(403).json({
        status: "invalid_purchase",
        unlocked: false,
        error: "The store doesn't know this purchase.",
      });
      return;
    }

    const outcome = await claim(db, { uid, platform, purchaseToken: result.token, allowTransfer: allowTransfer === true });
    res.status(outcome.unlocked ? 200 : 409).json(outcome);
  };
}

module.exports = { StoreUnavailable, storeChecks, verifyPurchaseHandler, decodeJwsPayload };
