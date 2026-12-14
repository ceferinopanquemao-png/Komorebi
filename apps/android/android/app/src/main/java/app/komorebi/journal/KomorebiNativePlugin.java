package app.komorebi.journal;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import androidx.activity.result.ActivityResult;
import androidx.appcompat.app.AlertDialog;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

@CapacitorPlugin(name = "KomorebiNative")
public class KomorebiNativePlugin extends Plugin {
  private final ExecutorService io = Executors.newSingleThreadExecutor();
  private PrivateStore files;

  @Override
  public void load() {
    files = new PrivateStore(getContext());
  }

  private MainActivity activity() {
    return (MainActivity) getActivity();
  }

  private interface Work {
    JSObject run() throws Exception;
  }

  private void task(PluginCall call, Work work) {
    io.execute(
        () -> {
          try {
            call.resolve(work.run());
          } catch (Exception e) {
            call.reject(
                "Operation failed. Check storage access, credentials, network or device security."
                    + " Your local journal has not been exported in plaintext.");
          }
        });
  }

  @PluginMethod
  public void readVault(PluginCall call) {
    task(
        call,
        () -> {
          JSObject r = new JSObject();
          String value = files.read("journal.enc");
          if (value != null) r.put("document", value);
          return r;
        });
  }

  @PluginMethod
  public void writeVault(PluginCall call) {
    String value = call.getString("document");
    if (value == null) {
      call.reject("Missing encrypted journal.");
      return;
    }
    task(
        call,
        () -> {
          JSONObject document = new JSONObject(value);
          if (!document.has("vault")) throw new IOException("Invalid journal");
          files.write("journal.enc", value);
          return new JSObject();
        });
  }

  private static String origin(String value) throws Exception {
    URL url = new URL(value);
    if (!url.getProtocol().equals("https") || url.getUserInfo() != null || url.getRef() != null)
      throw new IOException("HTTPS required");
    return "https://"
        + url.getHost().toLowerCase(Locale.ROOT)
        + ":"
        + (url.getPort() < 0 ? 443 : url.getPort());
  }

  @PluginMethod
  public void allowRemoteHost(PluginCall call) {
    final String value = call.getString("url");
    try {
      final String host = origin(value);
      String raw = files.read("hosts.enc");
      JSONObject hosts = raw == null ? new JSONObject() : new JSONObject(raw);
      if (hosts.optBoolean(host)) {
        call.resolve();
        return;
      }
      getActivity()
          .runOnUiThread(
              () ->
                  new AlertDialog.Builder(getActivity())
                      .setTitle("Allow encrypted journal sync?")
                      .setMessage(
                          "Komorebi will authenticate with and transfer encrypted journal data"
                              + " to:\n\n"
                              + host
                              + "\n\nOnly allow a storage service you trust.")
                      .setNegativeButton(
                          "Cancel", (d, w) -> call.reject("Storage permission was not granted."))
                      .setPositiveButton(
                          "Allow",
                          (d, w) ->
                              task(
                                  call,
                                  () -> {
                                    String latest = files.read("hosts.enc");
                                    JSONObject next =
                                        latest == null ? new JSONObject() : new JSONObject(latest);
                                    next.put(host, true);
                                    files.write("hosts.enc", next.toString());
                                    return new JSObject();
                                  }))
                      .show());
    } catch (Exception e) {
      call.reject("Enter a valid HTTPS storage endpoint.");
    }
  }

  @PluginMethod
  public void resetRemoteHosts(PluginCall call) {
    task(
        call,
        () -> {
          files.write("hosts.enc", "{}");
          return new JSObject();
        });
  }

  @PluginMethod
  public void requestRemote(PluginCall call) {
    task(
        call,
        () -> {
          String value = call.getString("url"),
              method = call.getString("method", "GET"),
              body = call.getString("body", "");
          if (!method.equals("GET") && !method.equals("PUT"))
            throw new IOException("Unsupported method");
          String grants = files.read("hosts.enc");
          if (grants == null || !new JSONObject(grants).optBoolean(origin(value)))
            throw new IOException("Storage permission revoked");
          HttpsURLConnection connection = (HttpsURLConnection) new URL(value).openConnection();
          try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setUseCaches(false);
            connection.setRequestMethod(method);
            JSObject headers = call.getObject("headers", new JSObject());
            Iterator<String> names = headers.keys();
            while (names.hasNext()) {
              String name = names.next();
              if (!name.equalsIgnoreCase("host") && !name.equalsIgnoreCase("content-length"))
                connection.setRequestProperty(name, headers.getString(name));
            }
            if (method.equals("PUT")) {
              byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
              if (bytes.length > 50_000_000) throw new IOException("Journal too large");
              connection.setDoOutput(true);
              connection.setFixedLengthStreamingMode(bytes.length);
              try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
              }
            }
            int status = connection.getResponseCode();
            if (status >= 300 && status < 400) throw new IOException("Redirect blocked");
            JSObject responseHeaders = new JSObject();
            for (Map.Entry<String, List<String>> h : connection.getHeaderFields().entrySet())
              if (h.getKey() != null)
                responseHeaders.put(h.getKey(), String.join(", ", h.getValue()));
            String data = "";
            if (status >= 200 && status < 300) {
              try (InputStream in = connection.getInputStream()) {
                data = new String(PrivateStore.readBounded(in, 50_000_000), StandardCharsets.UTF_8);
              }
            }
            JSObject result = new JSObject();
            result.put("status", status);
            result.put("headers", responseHeaders);
            result.put("body", data);
            return result;
          } finally {
            connection.disconnect();
          }
        });
  }

  @PluginMethod
  public void exportVault(PluginCall call) {
    String data = call.getString("data"), name = call.getString("filename", "komorebi.vault");
    if (data == null || data.length() > 50_000_000) {
      call.reject("Invalid encrypted backup.");
      return;
    }
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("application/octet-stream");
    intent.putExtra(Intent.EXTRA_TITLE, name.replaceAll("[^A-Za-z0-9._-]", "_"));
    startActivityForResult(call, intent, "backupCreated");
  }

  @ActivityCallback
  private void backupCreated(PluginCall call, ActivityResult result) {
    if (call == null) return;
    if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
      JSObject r = new JSObject();
      r.put("cancelled", true);
      call.resolve(r);
      return;
    }
    Uri uri = result.getData().getData();
    task(
        call,
        () -> {
          try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("No file selected");
            out.write(call.getString("data").getBytes(StandardCharsets.UTF_8));
          }
          return new JSObject();
        });
  }

  @PluginMethod
  public void foregroundReady(PluginCall call) {
    getActivity().runOnUiThread(() -> activity().hidePrivacyCover());
    call.resolve();
  }

  @PluginMethod
  public void getMonetizationStatus(PluginCall call) {
    getActivity().runOnUiThread(() -> call.resolve(activity().commerce.status()));
  }

  @PluginMethod
  public void purchaseAdFree(PluginCall call) {
    getActivity().runOnUiThread(() -> activity().commerce.purchase(call));
  }

  @PluginMethod
  public void restorePurchases(PluginCall call) {
    getActivity().runOnUiThread(() -> activity().commerce.restore(call));
  }

  @PluginMethod
  public void showPrivacyOptions(PluginCall call) {
    getActivity().runOnUiThread(() -> activity().ads.privacyOptions(call));
  }

  void commerceChanged() {
    notifyListeners("monetizationChanged", activity().commerce.status());
  }

  @Override
  protected void handleOnDestroy() {
    io.shutdown();
  }
}
