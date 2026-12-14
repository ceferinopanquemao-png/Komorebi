import http from "node:http";
import { GoogleAuth } from "google-auth-library";
import { createPrivateKey } from "node:crypto";
import { createVerifier } from "./verifier.js";
const privateKey = createPrivateKey(process.env.ENTITLEMENT_PRIVATE_KEY || "");
if (
  privateKey.asymmetricKeyType !== "rsa" ||
  privateKey.asymmetricKeyDetails.modulusLength < 2048
)
  throw Error("RSA key of at least 2048 bits required");
const packageName = process.env.PLAY_PACKAGE_NAME || "app.komorebi.journal",
  productId = "komorebi_remove_ads";
const auth = new GoogleAuth({
  scopes: ["https://www.googleapis.com/auth/androidpublisher"],
});
const client = await auth.getClient();
const url = (token) =>
  `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(packageName)}/purchases/products/${productId}/tokens/${encodeURIComponent(token)}`;
const verify = createVerifier({
  privateKey,
  packageName,
  productId,
  lookup: async (token) =>
    (await client.request({ url: url(token), timeout: 15000 })).data,
  acknowledge: async (token) => {
    await client.request({
      url: url(token) + ":acknowledge",
      method: "POST",
      data: {},
      timeout: 15000,
    });
  },
});
// Bounded per-instance protection. Add edge rate limits/quotas for public production deployments.
const limits = new Map();
let concurrent = 0;
const server = http.createServer(async (req, res) => {
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Content-Type", "application/json");
  const send = (status, value) => {
    res.writeHead(status);
    res.end(JSON.stringify(value));
  };
  if (req.method === "GET" && req.url === "/healthz")
    return send(200, { ok: true });
  if (req.method !== "POST" || req.url !== "/verify")
    return send(404, { error: "Not found" });
  const key = req.socket.remoteAddress,
    minute = Math.floor(Date.now() / 60000);
  if (limits.size > 10000) limits.clear();
  const previous = limits.get(key);
  const count = previous?.minute === minute ? previous.count + 1 : 1;
  limits.set(key, { minute, count });
  if (count > 120 || concurrent >= 32) return send(429, { error: "Try later" });
  concurrent++;
  try {
    let size = 0;
    const chunks = [];
    for await (const chunk of req) {
      size += chunk.length;
      if (size > 8192) {
        send(413, { error: "Request too large" });
        return;
      }
      chunks.push(chunk);
    }
    let input;
    try {
      input = JSON.parse(Buffer.concat(chunks).toString("utf8"));
    } catch {
      send(400, { error: "Invalid JSON" });
      return;
    }
    send(200, await verify(input));
  } catch (error) {
    send(error.status === 400 ? 400 : 502, {
      error:
        error.status === 400
          ? "Invalid request"
          : "Purchase verification unavailable",
    });
  } finally {
    concurrent--;
  }
});
server.requestTimeout = 20000;
server.headersTimeout = 10000;
server.keepAliveTimeout = 5000;
server.listen(Number(process.env.PORT || 8080), "0.0.0.0");
