# Privacy policy draft and Play Data Safety worksheet

**Publisher action required:** replace every bracketed field, publish a publicly accessible HTTPS HTML privacy policy, and review it against the actual shipped SDK versions and your AdMob settings. This is a draft, not a completed legal declaration. The policy must identify Komorebi and match the Play listing publisher.

## Suggested policy text

Komorebi is published by [LEGAL PUBLISHER], reachable at [SUPPORT EMAIL] and [ADDRESS/WEBSITE]. Effective date: [DATE].

Your journal is stored on your device in password-encrypted form. We cannot recover a forgotten password. We do not operate a journal content server. If you enable synchronization, the app sends encrypted journal files to the HTTPS storage provider you choose (WebDAV, Amazon S3, S3-compatible storage or Azure Blob). That provider receives connection metadata and handles your storage account under its own terms. Exported backups remain under your control. Device files have additional Android Keystore encryption; Android OS backup/transfer is disabled.

The free Android app can show Google AdMob advertisements. Google and its partners may process device/app identifiers, IP-derived approximate location, app interactions, advertising events and diagnostics for delivering ads, fraud prevention and measurement. Our ad requests are non-personalized; that does not make them data-free. We do not provide journal text, dates, moods, titles, storage credentials or encryption passwords to advertising services. Where required we ask for consent and provide ad privacy choices in Settings → Ad-free purchase & privacy. Actual available choices depend on your location and Google's consent configuration. [Link Google's privacy policy and advertising data information.]

Google Play handles payments. Our purchase verification service sends your purchase token, package/product identifiers and a random request nonce to Google to verify and acknowledge the purchase. It returns a signed entitlement. No journal content is included. [Describe hosting region, processor, network-log retention, monitoring and contact; the starter keeps no purchase database.] Google retains its own transaction records under its policies. Previously verified purchases remain ad-free offline. A reinstall requires online restoration using the purchasing Google account. Removing ads prevents subsequent banner requests; it does not delete Google's historical transaction or ad records.

You may delete local data by clearing Komorebi's app storage or uninstalling it. Export first if you need a backup. Delete remote journal objects and their version history/backups in your own storage account; uninstalling the app does not delete them. Export files also remain until you delete them. No Komorebi user account is created. Contact [EMAIL] for privacy requests relating to publisher-controlled operational records. [State rights, international transfers, retention, lawful bases and complaint authority applicable to your users.]

Komorebi is intended for [HONEST TARGET AGE GROUP]. [State children's policy matching your actual audience and Play declarations; do not claim a child audience without implementing Families requirements.] We may update this policy at [PUBLIC POLICY URL].

## Data Safety worksheet (complete in Console after testing)

| Flow | Data to assess | Purpose / handling |
|---|---|---|
| Local-only journal | Personal/user-generated text, dates/moods | Remains on device; local processing alone is not off-device collection. Never describe all app data as “not collected” while ad/payment SDKs transmit data. |
| User-directed encrypted sync | Encrypted user content; remote credentials transmitted to chosen provider | Review Google's current definitions and end-to-end-encryption/user-initiated-transfer exceptions rather than automatically checking every category. Provider sees metadata. |
| AdMob/UMP | Device or other IDs, approximate location from IP, app interactions, diagnostics and other SDK-declared fields | Ads, analytics/measurement, fraud/security; assess required/optional and sharing against current SDK disclosure page. Non-personalized ads still process data. |
| Purchase verifier / Google Play | Purchase history/token, product/package, request nonce; server network metadata | App functionality, purchase management/fraud prevention; HTTPS. Set and disclose server access-log retention. No journal text. |

The manifest removes the advertising ID permission. Verify it remains absent in the **merged release manifest**, but assess other identifiers (for example app-set identifiers) used by SDKs. Do not equate absence of Advertising ID with absence of tracking or data collection. Never log signed cloud URLs, purchase tokens or encryption credentials.

There is no app account, so Google's account-deletion flow is not triggered by an account feature here. If you later add registration, implement the required in-app and web account-deletion routes and update the declarations. Export/delete local and remote data instructions should still be accessible today.

Sources: [AdMob SDK disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure), [Google privacy policy](https://policies.google.com/privacy), [Play Data Safety guidance](https://support.google.com/googleplay/android-developer/answer/10787469).
