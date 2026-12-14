import { Capacitor, registerPlugin } from "@capacitor/core";
import { App } from "@capacitor/app";
import { Preferences } from "@capacitor/preferences";
const Native = registerPlugin("KomorebiNative");
const native = Capacitor.isNativePlatform();
let hooks,
  backgrounded = false,
  navOpen = false;
let preferenceWrite = Promise.resolve();
function textButton(label, fn) {
  const b = document.createElement("button");
  b.type = "button";
  b.className = "secondary";
  b.textContent = label;
  b.onclick = fn;
  return b;
}
function closeNav() {
  navOpen = false;
  document.body.classList.remove("navigation-open");
  document.querySelector("#mobile-shade")?.remove();
}
async function lockOnReturn() {
  if (backgrounded && hooks) {
    await hooks.lock();
    backgrounded = false;
  }
  if (native) await Native.foregroundReady();
}
function showMessage(message) {
  const t = document.querySelector("#toast");
  if (t) {
    t.textContent = message;
    t.classList.add("visible");
    setTimeout(() => t.classList.remove("visible"), 7000);
  }
}
async function commerceDialog() {
  const d = document.createElement("dialog");
  d.className = "extension-dialog android-commerce";
  const title = document.createElement("h2");
  title.textContent = "Komorebi without ads";
  d.append(title);
  const desc = document.createElement("p");
  desc.textContent =
    "Keep every journal feature. Remove the small banner with one purchase, restored through your Google Play account. Your journal is never shared with advertisers.";
  d.append(desc);
  const status = document.createElement("p");
  status.setAttribute("role", "status");
  d.append(status);
  const buy = textButton("Checking Google Play…", async () => {
    try {
      buy.disabled = true;
      const r = await Native.purchaseAdFree();
      status.textContent = r.message || "Complete the purchase in Google Play.";
    } catch (e) {
      status.textContent = e.message;
    } finally {
      await refresh();
    }
  });
  d.append(buy);
  d.append(
    textButton("Restore purchase", async () => {
      try {
        status.textContent = "Checking purchases…";
        await Native.restorePurchases();
        await refresh();
      } catch (e) {
        status.textContent = e.message;
      }
    }),
  );
  d.append(
    textButton("Ad privacy choices", async () => {
      try {
        await Native.showPrivacyOptions();
      } catch (e) {
        status.textContent = e.message;
      }
    }),
  );
  d.append(
    textButton("Reset storage host permissions", async () => {
      if (
        confirm(
          "Require permission again before contacting any remote storage host?",
        )
      ) {
        await Native.resetRemoteHosts();
        status.textContent =
          "Permissions reset. Reconnect storage in journal settings.";
      }
    }),
  );
  d.append(textButton("Close", () => d.close()));
  d.addEventListener("close", () => d.remove());
  document.body.append(d);
  d.showModal();
  async function refresh() {
    if (!native) {
      buy.disabled = true;
      buy.textContent = "Purchases require the Android app";
      status.textContent =
        "Browser preview: no advertisements or simulated purchases.";
      return;
    }
    try {
      const s = await Native.getMonetizationStatus();
      status.textContent = s.adFree
        ? "Ad-free purchase verified."
        : s.message || "A single payment removes banner ads. No subscription.";
      buy.textContent = s.adFree
        ? "Already ad-free"
        : s.formattedPrice
          ? `Remove ads · ${s.formattedPrice}`
          : "Google Play purchase unavailable";
      buy.disabled = s.adFree || !s.purchaseReady;
    } catch (e) {
      status.textContent = e.message;
      buy.disabled = true;
    }
  }
  await refresh();
  if (native) {
    const listener = await Native.addListener("monetizationChanged", refresh);
    d.addEventListener("close", () => listener.remove(), { once: true });
  }
}
globalThis.komorebiPlatform = {
  name: "Android",
  ...(native
    ? {
        vaultStore: {
          async read() {
            const r = await Native.readVault();
            return r.document ? JSON.parse(r.document) : undefined;
          },
          async write(value) {
            await Native.writeVault({ document: JSON.stringify(value) });
          },
        },
        preferences: {
          async load() {
            const r = await Preferences.get({ key: "journal-preferences" });
            try {
              return JSON.parse(r.value || "{}");
            } catch {
              return {};
            }
          },
          set(key, value) {
            preferenceWrite = preferenceWrite
              .catch(() => {})
              .then(async () => {
                const r = await Preferences.get({ key: "journal-preferences" });
                let prefs = {};
                try {
                  prefs = JSON.parse(r.value || "{}");
                } catch {}
                prefs[key] = value;
                await Preferences.set({
                  key: "journal-preferences",
                  value: JSON.stringify(prefs),
                });
              });
            return preferenceWrite;
          },
        },
        async exportVault(data, filename) {
          const r = await Native.exportVault({ data, filename });
          if (r.cancelled) throw Error("Backup export cancelled.");
        },
        async requestRemotePermission(url) {
          await Native.allowRemoteHost({ url });
        },
        async remoteFetch(url, args) {
          if (args.signal?.aborted)
            throw new DOMException("Aborted", "AbortError");
          const r = await Native.requestRemote({
            url,
            method: args.method,
            headers: args.headers,
            body: args.body || "",
          });
          if (args.signal?.aborted)
            throw new DOMException("Aborted", "AbortError");
          return new Response(r.body || null, {
            status: r.status,
            headers: r.headers,
          });
        },
      }
    : {}),
  onGate() {
    hooks = undefined;
    closeNav();
    queueMicrotask(() => {
      const gate = document.querySelector(".gate");
      if (gate && !gate.querySelector(".android-upgrade")) {
        const b = textButton("Ad-free purchase & privacy", commerceDialog);
        b.classList.add("android-upgrade");
        gate.append(b);
      }
    });
    if (native) Native.foregroundReady().catch(() => {});
  },
  onRender(value) {
    hooks = value;
    const bar = document.querySelector(".topbar>div");
    if (bar && !document.querySelector("#mobile-menu")) {
      const b = document.createElement("button");
      b.id = "mobile-menu";
      b.setAttribute("aria-label", "Open journal navigation");
      b.textContent = "☰";
      b.onclick = () => {
        if (navOpen) {
          closeNav();
          return;
        }
        navOpen = true;
        document.body.classList.add("navigation-open");
        const shade = document.createElement("button");
        shade.id = "mobile-shade";
        shade.setAttribute("aria-label", "Close navigation");
        shade.onclick = closeNav;
        document.body.append(shade);
      };
      bar.prepend(b);
      document.querySelector(".sidebar").addEventListener("click", (e) => {
        if (
          e.target.closest(
            "[data-date],[data-entry],#today,#all,#starred,#settings",
          )
        )
          closeNav();
      });
    }
    const settings = document.querySelector("#settings-dialog");
    if (settings && !settings.querySelector(".android-upgrade")) {
      const b = textButton("Ad-free purchase & privacy", commerceDialog);
      b.classList.add("android-upgrade");
      settings.append(b);
    }
  },
};
if (native) {
  await App.addListener("appStateChange", async ({ isActive }) => {
    if (!isActive) {
      backgrounded = !!hooks;
      closeNav();
      if (hooks)
        try {
          await hooks.lock();
        } catch {}
    } else
      try {
        await lockOnReturn();
      } catch {
        showMessage("Could not finish saving. Keep the app open and retry.");
      }
  });
  await App.addListener("backButton", async () => {
    const dialog = document.querySelector("dialog[open]");
    if (dialog) {
      dialog.close();
      return;
    }
    if (navOpen) {
      closeNav();
      return;
    }
    if (hooks) {
      await hooks.lock();
      return;
    }
    await App.exitApp();
  });
}
await import("../../firefox/src/main.js");
await import("./mobile.css");
