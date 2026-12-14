# Komorebi for Android

Native Android shell (Capacitor 8 / Java 21) around Komorebi's existing TipTap journal. The editor, password encryption, calendar, moods, backups and WebDAV/S3/S3-compatible/Azure Blob synchronization reuse `../firefox/src`; build from the complete repository. It is not a Firefox add-on inside Android and does not embed Typora's proprietary code.

## Build and run

Requirements: Node.js 22+ (tested with 24), npm, JDK 21, Android Studio with Android SDK Platform 36, Build Tools 36.0.0, Platform Tools. Set `ANDROID_HOME` to your SDK directory and accept its SDK licenses with `sdkmanager --licenses`. Minimum device: Android 7 (API 24), current Android System WebView supporting Web Crypto and Web Locks (Chromium 110+). Devices without Google Play can journal/sync but cannot buy or restore Play purchases.

```sh
cd apps/android
npm ci
npm run sync
npm run android
# Or build a sideloadable debug APK:
npm run apk
# android/app/build/outputs/apk/debug/app-debug.apk
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

`npm run dev` offers a browser preview of the mobile editor, without native storage, ads or purchases. `npm test` checks native adapter hooks. Run `npm ci && npm test` in `../firefox` for the shared encryption/sync regression suite. Run `npm ci && npm test` in `verification-service` for purchase-verifier tests.

The [Android debug build workflow](../../.github/workflows/android.yml) also builds an APK on GitHub Actions. After a successful run, open the repository **Actions → Android debug build → run → Artifacts → komorebi-android-debug** and unzip the download. GitHub may require you to sign in; artifacts expire after 14 days. This is a test build, not a Play release.

## Storage and privacy

The existing password-encrypted journal is saved atomically in app-private storage, additionally wrapped by Android Keystore AES-GCM. Passwords and unlocked journal keys are not persisted. App backgrounding locks the editor; secure-window flags block screenshots and recent-task previews. OS cloud/device-transfer backup is disabled. **Export an encrypted `.vault` backup before uninstalling, clearing app data or replacing the device.** There is no password recovery. Do not rely on the Android Keystore as your only backup.

Import uses Android's file picker. Export uses Create Document; exported backups are password encrypted and portable to the current Firefox version. Original desktop scrypt backups can be imported; the older desktop app may not read the newer browser-format exports. Save/export before switching devices and test restoring.

Sync runs while the app is open and unlocked; there is no background sync service. Each remote HTTPS origin requires explicit native approval. Redirects and HTTP are blocked, uploads/downloads are capped at 50 MB. Native networking preserves conditional writes and existing cloud signing, without requiring browser CORS. Storage credentials remain inside the password-encrypted control document. Scope credentials to one journal object, never embed publisher AWS/Azure keys. User-selected sync providers see encrypted objects and network metadata.

## Advertising and ad-free purchase

A small native 320×50 AdMob banner sits below the editor, outside the WebView, hidden while the keyboard is open. UMP consent is obtained before requesting ads. Requests specify non-personalized ads; this still requires privacy disclosures and, where applicable, consent. Journal text, moods, dates, storage credentials and encryption keys are never sent to AdMob or the purchase service.

Debug builds use Google's official test ad IDs. Production builds require your own IDs. Ads stay suppressed if UMP cannot authorize requests (including unconfigured consent messaging); a missing debug banner is not proof of a journal error. Validate consent and serving with your configured AdMob app in Play testing. Purchase UI is in **Settings → Ad-free purchase & privacy**, alongside Restore purchase, ad privacy choices and reset storage-host permissions.

`komorebi_remove_ads` is a one-time, non-consumable Google Play product. The price comes from Play, not a hardcoded currency. A server checks purchases and acknowledges completed payments before signing an entitlement. The device validates the signature and caches the result in Keystore-protected storage. Pending payments do not unlock. Verified users retain access offline; confirmed refunds/cancellations revoke it on later verification. A fresh installation needs Google Play and the verifier online to restore. Never consume this product.

Release builds fail until real AdMob IDs, an HTTPS verifier, its RSA public key and signing settings are supplied. Accounts, production product activation, real payments, consent geography, device lifecycle and Play review require publisher testing. See:

- [Google Play publication guide](docs/GOOGLE_PLAY.md)
- [Purchase service deployment](docs/PURCHASE_SERVICE.md)
- [300–500 CZK pricing evaluation](docs/MONETIZATION.md)
- [Privacy policy draft and Data Safety worksheet](docs/PRIVACY.md)

This directory retains the application MIT license. The repository root retains its existing GPLv3 license; shared source remains in its existing location. Preserve all third-party notices when distributing.
