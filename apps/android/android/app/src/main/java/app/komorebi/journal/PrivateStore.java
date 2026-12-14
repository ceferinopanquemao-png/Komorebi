package app.komorebi.journal;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/**
 * App-private, atomic, Android-Keystore-wrapped storage. Journal contents are already password
 * encrypted.
 */
final class PrivateStore {
  private static final String ALIAS = "komorebi-device-wrap-v1";
  private static final int LIMIT = 55_000_000;
  private final Context context;

  PrivateStore(Context context) {
    this.context = context.getApplicationContext();
  }

  private javax.crypto.SecretKey key() throws Exception {
    synchronized (PrivateStore.class) {
      KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
      ks.load(null);
      if (!ks.containsAlias(ALIAS)) {
        KeyGenerator generator =
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(
            new KeyGenParameterSpec.Builder(
                    ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        generator.generateKey();
      }
      return (javax.crypto.SecretKey) ks.getKey(ALIAS, null);
    }
  }

  synchronized String read(String name) throws Exception {
    AtomicFile file = new AtomicFile(new File(context.getFilesDir(), name));
    if (!file.getBaseFile().exists() && !new File(file.getBaseFile() + ".bak").exists())
      return null;
    byte[] raw;
    try (InputStream in = file.openRead()) {
      raw = readBounded(in, LIMIT);
    }
    if (raw.length < 29) throw new IOException("Damaged local encrypted storage.");
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(
        Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Arrays.copyOfRange(raw, 0, 12)));
    cipher.updateAAD(name.getBytes(StandardCharsets.UTF_8));
    return new String(cipher.doFinal(raw, 12, raw.length - 12), StandardCharsets.UTF_8);
  }

  synchronized void write(String name, String value) throws Exception {
    byte[] data = value.getBytes(StandardCharsets.UTF_8);
    if (data.length > LIMIT - 32)
      throw new IOException("Local journal exceeds the supported size.");
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, key());
    cipher.updateAAD(name.getBytes(StandardCharsets.UTF_8));
    byte[] encrypted = cipher.doFinal(data);
    AtomicFile file = new AtomicFile(new File(context.getFilesDir(), name));
    FileOutputStream stream = null;
    try {
      stream = file.startWrite();
      stream.write(cipher.getIV());
      stream.write(encrypted);
      file.finishWrite(stream);
    } catch (Exception e) {
      if (stream != null) file.failWrite(stream);
      throw e;
    } finally {
      Arrays.fill(data, (byte) 0);
    }
  }

  static byte[] readBounded(InputStream in, int max) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buffer = new byte[16384];
    int total = 0, n;
    while ((n = in.read(buffer)) != -1) {
      total += n;
      if (total > max) throw new IOException("Response exceeds the 50 MB limit.");
      out.write(buffer, 0, n);
    }
    return out.toByteArray();
  }
}
