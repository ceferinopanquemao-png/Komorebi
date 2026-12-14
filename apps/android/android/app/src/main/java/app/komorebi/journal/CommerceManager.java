package app.komorebi.journal;

import com.android.billingclient.api.*;
import com.getcapacitor.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class CommerceManager implements PurchasesUpdatedListener {
  private final MainActivity activity;
  private final PrivateStore files;
  private final ExecutorService io = Executors.newSingleThreadExecutor();
  private BillingClient client;
  private ProductDetails product;
  private String offerToken, price;
  private volatile String message = "Checking Google Play…";
  volatile boolean adFree = true;
  private boolean checked = false;

  CommerceManager(MainActivity a) {
    activity = a;
    files = new PrivateStore(a);
  }

  private boolean configured() {
    return BuildConfig.VERIFY_URL.startsWith("https://")
        && BuildConfig.ENTITLEMENT_PUBLIC_KEY.length() > 200;
  }

  JSObject status() {
    JSObject r = new JSObject();
    r.put("adFree", checked && adFree);
    r.put(
        "purchaseReady",
        configured() && client != null && client.isReady() && product != null && !adFree);
    r.put("message", message);
    if (price != null) r.put("formattedPrice", price);
    return r;
  }

  void start() {
    io.execute(
        () -> {
          boolean owned = false;
          try {
            String raw = files.read("commerce.enc");
            if (raw != null) {
              JSONObject c = new JSONObject(raw);
              owned =
                  proof(c.getJSONObject("receipt"), c.getString("token"), null)
                      .getBoolean("active");
            }
          } catch (Exception ignored) {
          }
          adFree = owned;
          checked = true;
          activity.changed();
        });
    client =
        BillingClient.newBuilder(activity)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build();
    client.startConnection(
        new BillingClientStateListener() {
          public void onBillingServiceDisconnected() {
            message = "Google Play unavailable; verified purchases remain active.";
            activity.changed();
          }

          public void onBillingSetupFinished(BillingResult result) {
            if (result.getResponseCode() != 0) {
              message = "Google Play unavailable on this device.";
              activity.changed();
              return;
            }
            refresh();
            client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder()
                    .setProductList(
                        List.of(
                            QueryProductDetailsParams.Product.newBuilder()
                                .setProductId(BuildConfig.AD_FREE_PRODUCT)
                                .setProductType(BillingClient.ProductType.INAPP)
                                .build()))
                    .build(),
                (r, details) -> {
                  if (!details.getProductDetailsList().isEmpty()) {
                    product = details.getProductDetailsList().get(0);
                    var offers = product.getOneTimePurchaseOfferDetailsList();
                    if (offers != null && !offers.isEmpty()) {
                      price = offers.get(0).getFormattedPrice();
                      offerToken = offers.get(0).getOfferToken();
                    }
                  }
                  message =
                      configured()
                          ? "One payment removes banner ads. No subscription."
                          : "Purchases require the publisher's verification service.";
                  activity.changed();
                });
          }
        });
  }

  void refresh() {
    if (client == null || !client.isReady()) return;
    client.queryPurchasesAsync(
        QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        (r, p) -> {
          if (r.getResponseCode() == 0) process(p);
        });
  }

  void restore(PluginCall call) {
    refresh();
    call.resolve();
  }

  void purchase(PluginCall call) {
    if (!configured() || product == null || !client.isReady()) {
      call.reject("Google Play purchase is not configured or available.");
      return;
    }
    var item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product);
    if (offerToken != null) item.setOfferToken(offerToken);
    BillingResult result =
        client.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(List.of(item.build()))
                .build());
    if (result.getResponseCode() == 7) refresh();
    if (result.getResponseCode() != 0 && result.getResponseCode() != 7) {
      call.reject("Google Play could not start the purchase.");
      return;
    }
    call.resolve();
  }

  public void onPurchasesUpdated(BillingResult r, List<Purchase> p) {
    if (r.getResponseCode() == 0 && p != null) process(p);
    else if (r.getResponseCode() == 7) refresh();
  }

  private void process(List<Purchase> purchases) {
    for (Purchase p : purchases)
      if (p.getProducts().contains(BuildConfig.AD_FREE_PRODUCT)) {
        if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) verify(p.getPurchaseToken());
        else {
          message = "Payment pending. Ad-free activates after confirmation.";
          activity.changed();
        }
      }
    io.execute(
        () -> {
          try {
            String raw = files.read("commerce.enc");
            if (raw != null) verify(new JSONObject(raw).getString("token"));
          } catch (Exception ignored) {
          }
        });
  }

  private JSONObject proof(JSONObject receipt, String token, String nonce) throws Exception {
    byte[] bytes =
        android.util.Base64.decode(receipt.getString("payload"), android.util.Base64.DEFAULT);
    Signature signature = Signature.getInstance("SHA256withRSA");
    signature.initVerify(
        KeyFactory.getInstance("RSA")
            .generatePublic(
                new X509EncodedKeySpec(
                    android.util.Base64.decode(
                        BuildConfig.ENTITLEMENT_PUBLIC_KEY, android.util.Base64.DEFAULT))));
    signature.update(bytes);
    if (!signature.verify(
        android.util.Base64.decode(receipt.getString("signature"), android.util.Base64.DEFAULT)))
      throw new SecurityException();
    JSONObject p = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    byte[] digest =
        MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    StringBuilder hash = new StringBuilder();
    for (byte b : digest) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
    if (!p.getString("packageName").equals(BuildConfig.APPLICATION_ID)
        || !p.getString("productId").equals(BuildConfig.AD_FREE_PRODUCT)
        || !p.getString("purchaseTokenHash").equals(hash.toString())
        || (nonce != null && !p.getString("nonce").equals(nonce))
        || p.getLong("issuedAt") > System.currentTimeMillis() / 1000 + 300)
      throw new SecurityException();
    return p;
  }

  private void verify(String token) {
    if (!configured()) return;
    io.execute(
        () -> {
          HttpsURLConnection connection = null;
          try {
            String nonce = UUID.randomUUID().toString();
            JSONObject body =
                new JSONObject()
                    .put("packageName", BuildConfig.APPLICATION_ID)
                    .put("productId", BuildConfig.AD_FREE_PRODUCT)
                    .put("purchaseToken", token)
                    .put("nonce", nonce);
            connection = (HttpsURLConnection) new URL(BuildConfig.VERIFY_URL).openConnection();
            connection.setRequestMethod("POST");
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (var out = connection.getOutputStream()) {
              out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (connection.getResponseCode() != 200) throw new Exception();
            JSONObject receipt;
            try (var in = connection.getInputStream()) {
              receipt =
                  new JSONObject(
                      new String(PrivateStore.readBounded(in, 65536), StandardCharsets.UTF_8));
            }
            JSONObject payload = proof(receipt, token, nonce);
            adFree = payload.getBoolean("active");
            files.write(
                "commerce.enc",
                new JSONObject().put("token", token).put("receipt", receipt).toString());
            message =
                adFree
                    ? "Ad-free purchase verified."
                    : "Google Play reports this purchase is not active.";
          } catch (Exception e) {
            message =
                "Verification unavailable. Previously verified access is retained; restore online.";
          } finally {
            if (connection != null) connection.disconnect();
            activity.changed();
          }
        });
  }

  void close() {
    if (client != null) client.endConnection();
    io.shutdown();
  }
}
