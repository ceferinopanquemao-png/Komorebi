package app.komorebi.journal;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
  AdsManager ads;
  CommerceManager commerce;
  private View cover;

  @Override
  public void onCreate(Bundle state) {
    registerPlugin(KomorebiNativePlugin.class);
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    FrameLayout root = findViewById(android.R.id.content);
    View content = root.getChildAt(0);
    root.removeView(content);
    LinearLayout column = new LinearLayout(this);
    column.setOrientation(LinearLayout.VERTICAL);
    column.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
    FrameLayout slot = new FrameLayout(this);
    column.addView(slot, new LinearLayout.LayoutParams(-1, -2));
    root.addView(column);
    cover = new View(this);
    cover.setBackgroundColor(0xfff6f3eb);
    cover.setVisibility(View.GONE);
    root.addView(cover, new FrameLayout.LayoutParams(-1, -1));
    ads = new AdsManager(this, slot);
    commerce = new CommerceManager(this);
    commerce.start();
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
        column,
        (v, insets) -> {
          var bars =
              insets.getInsets(
                  androidx.core.view.WindowInsetsCompat.Type.systemBars()
                      | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
          column.setPadding(bars.left, bars.top, bars.right, bars.bottom);
          slot.setVisibility(
              insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
                  ? View.GONE
                  : View.VISIBLE);
          return insets;
        });
  }

  void changed() {
    if (isFinishing() || isDestroyed()) return;
    runOnUiThread(
        () -> {
          ads.setAdFree(commerce.adFree);
          var h = getBridge().getPlugin("KomorebiNative");
          if (h != null) ((KomorebiNativePlugin) h.getInstance()).commerceChanged();
        });
  }

  void hidePrivacyCover() {
    if (cover != null) cover.setVisibility(View.GONE);
  }

  @Override
  public void onStop() {
    if (cover != null) cover.setVisibility(View.VISIBLE);
    if (ads != null) ads.pause();
    super.onStop();
  }

  @Override
  public void onResume() {
    super.onResume();
    if (ads != null) ads.resume();
    if (commerce != null) commerce.refresh();
  }

  @Override
  public void onDestroy() {
    if (ads != null) ads.destroy();
    if (commerce != null) commerce.close();
    super.onDestroy();
  }
}
