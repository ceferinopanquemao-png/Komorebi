import test from "node:test";
import assert from "node:assert/strict";
import { generateKeyPairSync, verify as verifySignature } from "node:crypto";
import { createVerifier } from "../verifier.js";
const { privateKey, publicKey } = generateKeyPairSync("rsa", {
  modulusLength: 2048,
});
const input = {
  packageName: "app.komorebi.journal",
  productId: "komorebi_remove_ads",
  purchaseToken: "a-real-looking-purchase-token",
  nonce: "9a94f251-45a1-468a-8dcb-f9ff68ce478b",
};
test("purchased product is acknowledged before a signed entitlement is returned", async () => {
  let acknowledged = false;
  const verify = createVerifier({
    privateKey,
    lookup: async () => ({ purchaseState: 0, acknowledgementState: 0 }),
    acknowledge: async () => {
      acknowledged = true;
    },
    now: () => 100,
  });
  const receipt = await verify(input);
  assert.ok(acknowledged);
  const bytes = Buffer.from(receipt.payload, "base64");
  assert.ok(
    verifySignature(
      "RSA-SHA256",
      bytes,
      publicKey,
      Buffer.from(receipt.signature, "base64"),
    ),
  );
  assert.equal(JSON.parse(bytes).active, true);
  assert.equal(JSON.parse(bytes).nonce, input.nonce);
  assert.equal(JSON.parse(bytes).purchaseToken, undefined);
});
for (const state of [1, 2])
  test(`state ${state} does not grant ad-free`, async () => {
    const v = createVerifier({
      privateKey,
      lookup: async () => ({ purchaseState: state }),
      acknowledge: async () => assert.fail(),
    });
    assert.equal(
      JSON.parse(Buffer.from((await v(input)).payload, "base64")).active,
      false,
    );
  });
test("acknowledgement failure cannot grant entitlement", async () => {
  const v = createVerifier({
    privateKey,
    lookup: async () => ({ purchaseState: 0 }),
    acknowledge: async () => {
      throw Error("offline");
    },
  });
  await assert.rejects(v(input));
});
test("wrong package, product and unbounded tokens are rejected before Google request", async () => {
  const v = createVerifier({ privateKey, lookup: async () => assert.fail() });
  for (const bad of [
    { packageName: "attacker" },
    { productId: "other" },
    { purchaseToken: "x".repeat(5000) },
    { nonce: "bad" },
  ])
    await assert.rejects(v({ ...input, ...bad }), { status: 400 });
});
test("unknown Google state and API errors do not become signed cancellations", async () => {
  for (const lookup of [
    async () => ({ purchaseState: 9 }),
    async () => {
      throw Error("403");
    },
  ])
    await assert.rejects(createVerifier({ privateKey, lookup })(input));
});
