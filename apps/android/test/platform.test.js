import test from "node:test";
import assert from "node:assert/strict";
import { getDocument, putDocument } from "../../firefox/src/db.js";
import { preferences } from "../../firefox/src/preferences.js";
test("native vault writes are awaited and failures reach the editor", async () => {
  let saved;
  globalThis.komorebiPlatform = {
    vaultStore: {
      async read() {
        return saved;
      },
      async write(value) {
        saved = value;
      },
    },
  };
  const doc = {
    vault: { encrypted: "opaque" },
    control: { encrypted: "opaque" },
  };
  await putDocument(doc);
  assert.deepEqual(await getDocument(), doc);
  globalThis.komorebiPlatform.vaultStore.write = async () => {
    throw Error("disk full");
  };
  await assert.rejects(putDocument(doc), /disk full/);
  delete globalThis.komorebiPlatform;
});
test("native preferences do not require extension APIs", async () => {
  let recorded;
  globalThis.komorebiPlatform = {
    preferences: {
      async load() {
        return { paper: "grid" };
      },
      set(k, v) {
        recorded = [k, v];
      },
    },
  };
  await preferences.load();
  assert.equal(preferences.get("paper"), "grid");
  preferences.set("paper", "plain");
  assert.deepEqual(recorded, ["paper", "plain"]);
  delete globalThis.komorebiPlatform;
});
