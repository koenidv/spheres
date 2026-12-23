const { StreamableHTTPServerTransport } = require("@modelcontextprotocol/sdk/server/streamableHttp.js");
const { createSpheresServer } = require("./server");
const { createToken, resolveToken, revokeTokens, tokenStatus } = require("./tokens");

const NEEDS_UNLIMITED = "Connecting an assistant is part of Spheres Unlimited. Unlock it in the Spheres app.";

/** Checked on every request, so a refunded purchase also ends the assistant's access. */
async function hasUnlimited(db, uid) {
  return (await db.doc(`users/${uid}/billing/unlimited`).get()).data()?.unlocked === true;
}

/** MCP over Streamable HTTP. Stateless, so any function instance can answer any request. */
function mcpHandler({ db, paywallEnabled }) {
  return async (req, res) => {
    const session = await resolveToken(db, req.headers.authorization);
    if (!session) {
      res
        .status(401)
        .set("WWW-Authenticate", 'Bearer realm="Spheres"')
        .json({ error: "Missing or invalid access token. Create one in Spheres under Settings." });
      return;
    }
    if (paywallEnabled && !(await hasUnlimited(db, session.uid))) {
      res.status(403).json({ error: NEEDS_UNLIMITED });
      return;
    }
    if (req.method !== "POST") {
      // No sessions or server-initiated messages, so there is nothing to GET or DELETE.
      res.status(405).set("Allow", "POST").json({
        jsonrpc: "2.0",
        error: { code: -32000, message: "Method not allowed" },
        id: null,
      });
      return;
    }
    const server = createSpheresServer({ db, ...session });
    const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined, enableJsonResponse: true });
    res.on("close", () => {
      transport.close();
      server.close();
    });
    await server.connect(transport);
    await transport.handleRequest(req, res, req.body);
  };
}

/** Lets the signed-in app read (GET), create or replace (POST) and revoke (DELETE) the user's access token. */
function mcpTokenHandler({ db, authenticate, paywallEnabled }) {
  return async (req, res) => {
    if (!["GET", "POST", "DELETE"].includes(req.method)) {
      res.status(405).send("Method Not Allowed");
      return;
    }
    const uid = await authenticate(req, res);
    if (!uid) return;
    res.set("Cache-Control", "no-store");
    if (req.method === "GET") {
      res.status(200).json(await tokenStatus(db, uid));
    } else if (req.method === "POST") {
      if (paywallEnabled && !(await hasUnlimited(db, uid))) {
        res.status(403).json({ error: NEEDS_UNLIMITED });
        return;
      }
      res.status(200).json({ token: await createToken(db, uid, req.body?.timeZone) });
    } else {
      res.status(200).json({ revoked: await revokeTokens(db, uid) });
    }
  };
}

module.exports = { mcpHandler, mcpTokenHandler };
