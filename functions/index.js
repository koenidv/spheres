const { onRequest } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");
const admin = require("firebase-admin");
const { GoogleAuth } = require("google-auth-library");
const { mcpHandler, mcpTokenHandler } = require("./mcp/http");
const { revokeTokens } = require("./mcp/tokens");
const { onItemWritten } = require("./usage");
const { defineSecret } = require("firebase-functions/params");
const { StoreUnavailable, storeChecks, verifyPurchaseHandler, decodeJwsPayload } = require("./purchases");

admin.initializeApp();
const db = admin.firestore();

const ANDROID_PACKAGE_NAME = "dev.koeni.spheres";
const PLAY_SCOPE = "https://www.googleapis.com/auth/androidpublisher";

const googleAuth = new GoogleAuth({ scopes: [PLAY_SCOPE] });

/** An App Store Connect key for in-app purchases, as JSON: { keyId, issuerId, privateKey } */
const appleKey = defineSecret("APPLE_IAP_KEY");

const checks = storeChecks({
  playToken: async () => (await (await googleAuth.getClient()).getAccessToken()).token,
  appleKey: () => JSON.parse(appleKey.value()),
});

async function revokeByPurchaseToken(purchaseToken, reason) {
  if (!purchaseToken) return 0;
  const snap = await db
    .collectionGroup("billing")
    .where("purchaseToken", "==", purchaseToken)
    .get();

  if (snap.empty) return 0;
  const now = Date.now();
  const batch = db.batch();
  let updated = 0;
  for (const doc of snap.docs) {
    if (doc.data()?.unlocked !== true) continue;
    updated += 1;
    batch.set(
      doc.ref,
      {
        unlocked: false,
        revokedAt: now,
        revocationReason: reason,
      },
      { merge: true }
    );
  }
  if (updated > 0) {
    await batch.commit();
  }
  return updated;
}

async function fetchPlayVoidedPurchases(pageToken = null) {
  const client = await googleAuth.getClient();
  const tokenRes = await client.getAccessToken();
  const url = new URL(
    `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${ANDROID_PACKAGE_NAME}/purchases/voidedpurchases`
  );
  if (pageToken) url.searchParams.set("token", pageToken);

  const res = await fetch(url.toString(), {
    headers: { Authorization: `Bearer ${tokenRes.token}` },
  });
  if (!res.ok) {
    const body = await res.text();
    throw new Error(`Play voidedpurchases API error ${res.status}: ${body}`);
  }
  return res.json();
}

/**
 * Periodically polls Google Play's Voided Purchases API to revoke
 * refunded or charged-back one-time purchases in Firestore.
 */
exports.syncPlayVoidedPurchases = onSchedule("every 60 minutes", async () => {
  let pageToken = null;
  let revokedCount = 0;

  do {
    const data = await fetchPlayVoidedPurchases(pageToken);
    const voided = data.voidedPurchases || [];
    for (const item of voided) {
      revokedCount += await revokeByPurchaseToken(item.purchaseToken, "play_voided_purchase");
    }
    pageToken = data.tokenPagination?.nextPageToken || null;
  } while (pageToken);

  logger.info("syncPlayVoidedPurchases complete", { revokedCount });
});

/**
 * Google Play Real-Time Developer Notifications (RTDN) Pub/Sub push webhook.
 * Handles ONE_TIME_PRODUCT_CANCELED (notificationType === 2) and voidedPurchaseNotification.
 */
exports.playBillingWebhook = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return;
  }

  const encoded = req.body?.message?.data;
  if (!encoded) {
    res.status(400).send("Missing Pub/Sub message data");
    return;
  }

  let notification;
  try {
    notification = JSON.parse(Buffer.from(encoded, "base64").toString("utf8"));
  } catch {
    res.status(400).send("Invalid base64 JSON");
    return;
  }

  // Anyone can call this, so it's only a hint to ask Google
  const oneTime = notification.oneTimeProductNotification;
  const token = oneTime?.notificationType === 2 ? oneTime.purchaseToken : notification.voidedPurchaseNotification?.purchaseToken;
  if (typeof token === "string" && token) {
    if (!(await revokeUnlessValid("android", token, "play_rtdn", res))) return;
  }

  res.status(200).send("OK");
});

/**
 * Apple App Store Server Notifications v2 webhook, for refunds and purchases that were taken back.
 */
exports.appStoreWebhook = onRequest({ secrets: [appleKey] }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return;
  }

  const payload = decodeJwsPayload(req.body?.signedPayload);
  if (!payload) {
    res.status(400).send("Invalid signedPayload");
    return;
  }

  // Anyone can call this, so it's only a hint to ask Apple
  const type = payload.notificationType;
  if (type === "REFUND" || type === "REVOKE") {
    const id = decodeJwsPayload(payload.data?.signedTransactionInfo)?.originalTransactionId;
    if (id && !(await revokeUnlessValid("ios", String(id), `app_store_${type.toLowerCase()}`, res))) return;
  }

  res.status(200).send("OK");
});

/** False if the store couldn't be asked. The response is then sent, and makes the store notify again later. */
async function revokeUnlessValid(platform, purchaseToken, reason, res) {
  try {
    const { valid, token } = await checks[platform](purchaseToken);
    const revoked = valid ? 0 : await revokeByPurchaseToken(token || purchaseToken, reason);
    logger.info("Checked a purchase after a store notification", { platform, valid, revoked });
    return true;
  } catch (err) {
    if (!(err instanceof StoreUnavailable)) throw err;
    logger.error("Purchase could not be checked", { platform, reason: err.message });
    res.status(503).send("Store unavailable");
    return false;
  }
}

/**
 * Verifies the Bearer Firebase ID token on the request. Responds with 401 and returns null when invalid.
 */
async function authenticate(req, res) {
  const authHeader = req.headers.authorization || "";
  const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7) : null;
  if (!idToken) {
    res.status(401).json({ error: "Missing Bearer token" });
    return null;
  }
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    return decoded.uid;
  } catch {
    res.status(401).json({ error: "Invalid Firebase ID token" });
    return null;
  }
}

/** Checks a purchase with its store and unlocks Unlimited for the caller. */
exports.verifyPurchase = onRequest(
  { secrets: [appleKey] },
  verifyPurchaseHandler({ db, authenticate, checks, revoke: revokeByPurchaseToken })
);

/**
 * Permanently deletes the caller's account: all Firestore data, uploaded photos,
 * purchase claims (so the purchase can be restored on a new account) and the Auth user.
 */
exports.deleteAccount = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return;
  }

  const uid = await authenticate(req, res);
  if (!uid) return;

  try {
    // First, so a connected assistant can't write anything back while the data is being deleted
    await revokeTokens(db, uid);
    await db.recursiveDelete(db.doc(`users/${uid}`));

    const claims = await db.collection("billing_claims").where("ownerUid", "==", uid).get();
    if (!claims.empty) {
      const batch = db.batch();
      claims.docs.forEach((doc) => batch.delete(doc.ref));
      await batch.commit();
    }

    await admin.storage().bucket().deleteFiles({ prefix: `users/${uid}/` });
    await admin.auth().deleteUser(uid);
  } catch (err) {
    logger.error("Account deletion failed", { uid, message: err?.message });
    res.status(500).json({ error: "Account deletion failed" });
    return;
  }

  logger.info("Deleted account", { uid });
  res.status(200).json({ status: "deleted" });
});

/** Keep count for the limits of the free version, which firestore.rules enforce. Next to the database. */
const countOn = (collection) =>
  onDocumentWritten({ document: `users/{uid}/${collection}/{id}`, region: "europe-west3", maxInstances: 10 }, (event) =>
    onItemWritten(db, event)
  );
exports.countPeople = countOn("people");
exports.countSpheres = countOn("spheres");
exports.countEvents = countOn("events");

const paywallEnabled = process.env.PAYWALL_ENABLED !== "false";

/**
 * MCP server that lets the user's own AI assistant work with their data.
 * Authenticated with the access token created through mcpAccessToken.
 */
exports.mcp = onRequest({ maxInstances: 5 }, mcpHandler({ db, paywallEnabled }));

/** Creates, inspects and revokes the caller's MCP access token. Uses the Firebase ID token, like the app's other calls. */
exports.mcpAccessToken = onRequest(
  { cors: true, maxInstances: 5 },
  mcpTokenHandler({ db, authenticate, paywallEnabled })
);
