# Publish Komorebi to Google Play

Prepared 14 December 2026. Google changes policy dates and Console flows; verify the linked official requirements immediately before submission. This repository provides source and a release build configuration; it does not create publisher accounts, live ad units, purchase products or submit a listing.

## 1. Accounts, identity and package

- Create/verify a [Google Play developer account](https://play.google.com/console/signup). Budget the currently advertised one-time US$25 registration fee (checkout determines local currency/tax). Choose the correct personal/organization account and complete identity, contact and device verification. Organizations may need a D-U-N-S number and supporting details. Some publisher details appear publicly.
- New personal accounts subject to Google's production-access rules normally need **at least 12 opted-in closed testers for 14 continuous days**, then a production-access application. Confirm your account-specific requirements in Console: [testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465). Do not promise release in 14 days; approval is separate.
- Reserve the application ID `app.komorebi.journal`, or choose a unique ID before the first upload. If changing it, update Capacitor config, Gradle namespace/application ID, Java package/path, manifest references, verifier package setting and Play/AdMob configuration consistently. An existing published app cannot change its package ID.
- Create an AdMob account, complete payment/tax/identity information, create the Android app and a **banner** unit. Configure Privacy & messaging (EEA/UK/Switzerland consent and relevant US-state options). Google may require store linking, app verification and `app-ads.txt` on the developer website before full serving. Provide the website in the Play listing and place AdMob's exact seller line at `https://YOUR-DOMAIN/app-ads.txt`.

## 2. Toolchain and platform requirements

Use Node 22+, JDK 21, Android Studio, Android SDK 36, Build Tools 36.0.0 and Platform Tools. The project targets Android 16/API 36 and supports Android 7/API 24+. As of the current [target-SDK schedule](https://developer.android.com/google/play/requirements/target-sdk), new apps/updates must meet the API 36 requirement effective 31 August 2026; recheck for later deadlines. Keep a current Android System WebView on test devices.

Pinned native integrations: Capacitor 8.7.1, Google Mobile Ads 25.5.0, UMP 4.0.0, Google Play Billing 9.2.1. Billing 9 exceeds the current minimum; check [Billing deprecation](https://developer.android.com/google/play/billing/deprecation-faq) and [release notes](https://developer.android.com/google/play/billing/release-notes) before updates. Do not downgrade Billing merely to match old tutorials.

New Play apps use **Android App Bundles (.aab)** and Play App Signing. Meet the 64-bit requirement for every included native library. Apps targeting modern Android must also meet the **16 KB memory-page-size** requirement where applicable. This app's Java source does not establish compliance for transitive SDKs: inspect the final AAB/APKs for `.so` files and run [Google's 16 KB checks](https://developer.android.com/guide/practices/page-sizes), including a 16 KB emulator/device. Use current compatible SDKs and check Play's pre-launch reports.

## 3. Configure the one-time purchase

1. In Console's monetization setup, configure the payments profile, merchant/tax details and countries. Upload a signed build to an internal test track so the package is recognized.
2. Create and activate **one-time product** `komorebi_remove_ads`, a non-consumable “Remove ads” purchase, not a subscription. Configure an available buy purchase option/offer in the current Console interface. Set Czech consumer price to **399 CZK** (or your chosen 300–500 CZK price). Configure other markets explicitly or review Google's conversions. Product IDs must match exactly.
3. Deploy the [purchase verifier](PURCHASE_SERVICE.md), grant its Google service account Play purchase permissions and copy its public key into the Android build settings. Do not place service-account credentials or the RSA private key in Android resources.
4. Add license testers in Console and use the internal track's opt-in/install link with their purchasing Google accounts. Sideloading a debug APK is not a substitute for testing the Play-distributed signed build. A product can be unavailable until package, account, country, track and product activation are all correct.
5. Test purchase, cancellation, pending payment, completion after app restart, acknowledgement, restore after reinstall, refund/revocation and offline use. The app does not consume purchases. Don't mark a purchase delivered based only on a client callback.

Keep the app free with an in-app purchase. A separate paid app fragments installations; a free listing generally cannot simply be converted into a paid listing later. See [setting app prices](https://support.google.com/googleplay/android-developer/answer/6334373) and [pricing evaluation](MONETIZATION.md).

## 4. Signing and release configuration

Create a private upload key (Android Studio's Generate Signed Bundle wizard is also suitable):

```sh
keytool -genkeypair -v -keystore /SECURE-PATH/komorebi-upload.jks \
  -alias komorebi-upload -keyalg RSA -keysize 3072 -validity 10000
```

Back up the key and passwords securely. Enroll in Play App Signing, keeping the upload key separate from Google's app-signing key. Never commit keystores, passwords, private PEMs, service-account JSON or credential-bearing Gradle properties.

Provide the following as protected CI environment variables or **user-level** Gradle properties (`~/.gradle/gradle.properties`, outside the repository):

```properties
KOMOREBI_ADMOB_APP_ID=ca-app-pub-YOUR-PUBLISHER~YOUR-APP
KOMOREBI_BANNER_AD_UNIT=ca-app-pub-YOUR-PUBLISHER/YOUR-BANNER
KOMOREBI_VERIFY_URL=https://YOUR-DOMAIN/verify
KOMOREBI_ENTITLEMENT_PUBLIC_KEY=BASE64_DER_RSA_SUBJECT_PUBLIC_KEY_INFO
KOMOREBI_UPLOAD_STORE_FILE=/SECURE-PATH/komorebi-upload.jks
KOMOREBI_UPLOAD_STORE_PASSWORD=YOUR-SECRET
KOMOREBI_UPLOAD_KEY_ALIAS=komorebi-upload
KOMOREBI_UPLOAD_KEY_PASSWORD=YOUR-SECRET
```

Replace placeholders, do not paste literal examples into a release. The public entitlement key and AdMob IDs are public identifiers, not credentials. The upload key/passwords and server private key are secrets.

```sh
cd apps/android
npm ci
npm test
npm run sync
cd android
./gradlew :app:lintDebug :app:testDebugUnitTest
cd ..
npm run bundle
# android/app/build/outputs/bundle/release/app-release.aab
```

`verifyPlayConfiguration` rejects missing/test production IDs, missing HTTPS verifier/public key and missing signing configuration. This checks configuration, not service reachability or Play account readiness. Increase `versionCode` in `android/app/build.gradle` for every subsequent uploaded build, and update `versionName` as appropriate. Do not regenerate the application ID to resolve an ordinary update issue.

Use Google test ad IDs in debug builds (already configured). For release-track testing, register tester devices in AdMob per the current SDK guidance. Never click live ads or encourage testers to do so. [AdMob test ads](https://developers.google.com/admob/android/test-ads).

## 5. Listing, privacy and declarations

Prepare:

- App name (up to 30 characters), short description (80), full description (4,000); localized Czech/English text as needed.
- Store icon: 512×512 PNG, up to 1 MB. Feature graphic: 1024×500 PNG/JPEG. At least two real phone screenshots meeting current Console sizes (typically 320–3840 pixels per side, longest side no more than twice the shortest). Supply tablet/other form-factor assets only for supported listings. Check current [asset specifications](https://support.google.com/googleplay/android-developer/answer/9866151).
- Public support email, developer website, publicly accessible privacy-policy URL, category/tags and countries. The included privacy draft needs publisher identity and actual data-handling details.
- Content-rating questionnaire, honest target audience, **Contains ads = Yes**, app-access instructions and Data Safety answers. No login is required: reviewer can create a local journal/password; explain that cloud storage is optional and needs the reviewer's own account. Provide purchase-test instructions through Play testing, not real secrets.
- Advertising ID declaration matching the merged manifest. This project removes the AD_ID permission; assess other SDK identifiers. Declare AdMob/UMP data practices even for non-personalized ads. Review [SDK data disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure) and the [privacy worksheet](PRIVACY.md).
- Explain user-provided encrypted sync and local deletion. There is no Komorebi account. If registration is added later, implement Google's account-deletion requirements before shipping it.
- If targeting children, separately implement Families requirements and approved SDK configuration; the current general-audience configuration is not a Families certification. Choose your actual audience rather than using an age statement to evade policy.

Store icon and feature PNGs (with editable SVG sources) are in `store-assets` at the required sizes. Replace generated framework launch icons with the supplied native Komorebi vector (included). Capture **real device/emulator screenshots** using a test journal with synthetic entries. FLAG_SECURE deliberately blocks normal screenshots; temporarily remove it in a local, non-distributed capture build, take screenshots, then restore it and rebuild the final release. Never capture someone's private journal or upload mock UI screenshots as if they were the shipped app.

Suggested listing:

> **Komorebi Journal**
>
> A calm daily journal with encrypted notes and your own cloud storage.
>
> Write a little every day. Komorebi combines a calendar, formatted notes, moods and bookmarks with password-encrypted journals. Keep notes on your Android device, export encrypted backups, or sync with your own WebDAV, Amazon S3, S3-compatible or Azure Blob storage. Sync is available while the app is open and unlocked. No Komorebi account is required. The free app includes a small advertising banner. A single optional Google Play purchase removes ads. Storage-provider charges may apply. Keep your password and backups safe: forgotten passwords cannot be recovered.

Do not claim affiliation with Hobonichi, Typora, Mozilla, Google, Amazon or Microsoft. Komorebi uses an open-source editor; it does not redistribute Typora.

## 6. Test and roll out

Before applying for production, test Android 7/current WebView and modern Android versions, small screens, keyboard/IME, edge-to-edge system bars, rotation, dark mode, TalkBack, offline cold starts, low storage, process kill/restart and app upgrade. Test encrypted backup export/import across Firefox and Android, invalid passwords, remote permission denial/revocation, AWS/Azure credential expiry, stale ETags and merge conflicts. Test real account-specific UMP flows (EEA/non-EEA and privacy-choice reopening), no-fill and ad-free restoration. Do not log journal contents during testing.

Inspect merged manifest, permissions and release AAB; run Android Lint and Play pre-launch testing; check native libraries/page sizes and signatures. Add no broad storage, contacts, location or accessibility permissions. Files use the system picker. Review transitive SDK network activity against Data Safety.

Upload to internal testing, then the required closed track. Complete all Console declarations, resolve pre-launch/policy issues, apply for production access where needed, and submit for review. Start with staged rollout and monitor crashes/ANRs, billing acknowledgements and user feedback. Continue target-SDK, SDK security and policy updates after release. Store approval, ad serving and revenue are not guaranteed by a successful build.
