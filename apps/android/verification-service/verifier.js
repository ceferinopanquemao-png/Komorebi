import { createHash, sign } from "node:crypto";
export function createVerifier({
  lookup,
  acknowledge,
  privateKey,
  packageName = "app.komorebi.journal",
  productId = "komorebi_remove_ads",
  now = () => Math.floor(Date.now() / 1000),
}) {
  return async function verify(input) {
    if (
      !input ||
      input.packageName !== packageName ||
      input.productId !== productId ||
      typeof input.purchaseToken !== "string" ||
      input.purchaseToken.length < 10 ||
      input.purchaseToken.length > 4096 ||
      typeof input.nonce !== "string" ||
      !/^[a-zA-Z0-9-]{16,80}$/.test(input.nonce)
    )
      throw Object.assign(Error("Invalid request"), { status: 400 });
    const purchase = await lookup(input.purchaseToken);
    if (![0, 1, 2].includes(purchase.purchaseState))
      throw Error("Unknown purchase state");
    if (purchase.purchaseState === 0 && purchase.acknowledgementState !== 1)
      await acknowledge(input.purchaseToken);
    const payload = Buffer.from(
      JSON.stringify({
        packageName,
        productId,
        purchaseTokenHash: createHash("sha256")
          .update(input.purchaseToken)
          .digest("hex"),
        active: purchase.purchaseState === 0,
        issuedAt: now(),
        refreshAfter: now() + 86400,
        nonce: input.nonce,
      }),
    );
    return {
      payload: payload.toString("base64"),
      signature: sign("RSA-SHA256", payload, privateKey).toString("base64"),
    };
  };
}
