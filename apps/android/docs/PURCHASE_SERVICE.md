# Purchase verification service

This small Node service is required for production ad-free purchases. No journal content or cloud-sync credentials go through it. Its only persistent secret is an RSA signing key; Google Play access uses Application Default Credentials. It does not need a customer database for the current model. Purchase tokens are bearer-like sensitive data: do not log bodies, URLs containing tokens, Google API errors or responses.

1. Enable the Google Play Android Developer API in a Google Cloud project. Create a dedicated service account and invite its email in **Play Console → Users and permissions**, restricting access to Komorebi and the minimum order/purchase management permissions needed to read and acknowledge purchases. Test the actual permissions; Google Cloud IAM roles alone do not grant Play Console access. Use an attached service account/workload identity on Google Cloud, or a protected ADC credential file on a VPS. Never ship service-account JSON in the app.
2. Generate an RSA private key and corresponding base64 DER SubjectPublicKeyInfo public key:

   ```sh
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out entitlement-private.pem
   openssl pkey -in entitlement-private.pem -pubout -outform DER | openssl base64 -A
   ```

   Store the private PEM in your cloud secret manager, or a root-readable service environment file on a VPS. Back it up securely. The public output becomes `KOMOREBI_ENTITLEMENT_PUBLIC_KEY`. Do not commit the PEM. Rotating it requires a coordinated app update; older cached proofs use the old key.
3. Set service environment variables:

   - `ENTITLEMENT_PRIVATE_KEY`: complete private PEM, preserving newlines.
   - `PLAY_PACKAGE_NAME=app.komorebi.journal` (must match the released app).
   - `PORT=8080` (or your platform port).
   - On a VPS only, `GOOGLE_APPLICATION_CREDENTIALS`: absolute path to the protected service-account JSON, unless workload identity is configured.

4. From `apps/android/verification-service`, run `npm ci`, `npm test`, `npm start`. `GET /healthz` returns health. `POST /verify` accepts only the pinned package/product, a purchase token and request nonce. It checks the Google Publisher products purchase API and acknowledges purchased items before returning a signed receipt. Unknown API states, permission errors, unrecognized tokens and outages never produce a signed entitlement. Google errors also do not revoke an existing offline entitlement.
5. Deploy the included Dockerfile on Cloud Run with the attached account, secret environment injection and an HTTPS public service URL; alternatively build/run the container on a VPS behind Caddy/nginx HTTPS, proxying `/verify` to port 8080. Bind VPS container ports to loopback. Keep the service's port private behind that proxy. Do not use HTTP in release configuration. Set `KOMOREBI_VERIFY_URL=https://YOUR-DOMAIN/verify` in Android build settings.
6. Add edge rate limits, concurrency/instance caps, request timeout and billing alerts before production. Built-in per-instance throttling is only a fallback; a reverse proxy may present one shared IP. The endpoint must be reachable by purchased apps, so an embedded static API key would not secure it. Never trust a client-supplied price, purchased flag or package/product selection. Monitor Google quota and acknowledgement failures without storing tokens in logs.
7. Test a Play license-tester purchase, pending payment, purchase cancellation, repeated callback, acknowledgement retry, fresh-install restore, offline restart, refund followed by restore and service outage. Completed purchases must be acknowledged within Google's deadline (normally three days, shorter in license tests), or Play can refund them. Client retries happen on app resume/restore. For stronger operational reliability, add Real-time Developer Notifications (Pub/Sub), durable retry jobs and a token registry with a defined retention policy before scaling. This starter is deliberately stateless; refunds become visible when the device verifies again, not instantly while offline.

The native app checks an RSA signature, package, product, token hash and request nonce. It stores a signed, non-expiring offline entitlement; `refreshAfter` is advisory and does not turn a lifetime purchase into a subscription. This balances offline use against delayed refund revocation. A rooted/patched client can bypass local checks; no client-only scheme eliminates that risk. The server verifies each token with Google rather than trusting a client Boolean.

References: [backend billing integration](https://developer.android.com/google/play/billing/backend), [purchase lifecycle](https://developer.android.com/google/play/billing/lifecycle/one-time), [products.get](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.products/get), [acknowledge](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.products/acknowledge).

## Cloud Run command example

Run these as your authorized deployment administrator, substituting your project ID and private-key file. Billing must be enabled. Commands create billable resources; review project quotas and budgets. This is a deployment recipe, not an instruction to put cloud credentials in source.

```sh
gcloud config set project YOUR_PROJECT_ID
gcloud services enable run.googleapis.com cloudbuild.googleapis.com \
  artifactregistry.googleapis.com secretmanager.googleapis.com androidpublisher.googleapis.com
gcloud iam service-accounts create komorebi-play --display-name='Komorebi Play verifier'
gcloud secrets create komorebi-entitlement-key --data-file=/SECURE-PATH/entitlement-private.pem
gcloud secrets add-iam-policy-binding komorebi-entitlement-key \
  --member=serviceAccount:komorebi-play@YOUR_PROJECT_ID.iam.gserviceaccount.com \
  --role=roles/secretmanager.secretAccessor
cd apps/android/verification-service
gcloud run deploy komorebi-purchase-verifier --source . --region=europe-west1 \
  --service-account=komorebi-play@YOUR_PROJECT_ID.iam.gserviceaccount.com \
  --allow-unauthenticated --min-instances=0 --max-instances=2 --concurrency=16 \
  --timeout=30s --memory=512Mi \
  --set-secrets=ENTITLEMENT_PRIVATE_KEY=komorebi-entitlement-key:latest \
  --set-env-vars=PLAY_PACKAGE_NAME=app.komorebi.journal
```

The deployer/build service account needs your organization's normal source-deployment permissions (Cloud Run, build and Artifact Registry, plus permission to act as the runtime service account). Do not grant the runtime account project Owner. Add the runtime email separately to Play Console with Komorebi-scoped permissions; current labels include **View financial data, orders, and cancellation survey responses** and **Manage orders and subscriptions**. Confirm Google's current API permissions in your Console. The resulting HTTPS service URL plus `/verify` is the Android verifier URL. Check `/healthz`, then use an actual license-test purchase; health alone does not establish Play authorization.

Set an explicit operational retention policy for Cloud Run/proxy logs. Keep request bodies and Google Publisher token-bearing URLs out of error reporting. The starter catches API errors without printing their credential-bearing details. Enable abuse protection/rate limits appropriate to your public endpoint and remember that a budget alert is not a hard spending cap.
