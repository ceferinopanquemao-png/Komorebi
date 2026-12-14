package app.komorebi.journal;

import android.os.Bundle;
import android.widget.FrameLayout;
import com.getcapacitor.PluginCall;
import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.gms.ads.*;
import com.google.android.ump.*;

final class AdsManager {
  private final MainActivity activity;
  private final FrameLayout slot;
  private final ConsentInformation consent;
  private AdView banner;
  private boolean paid = true, initializing = false, initialized = false, requested = false;

  AdsManager(MainActivity a, FrameLayout s) {
    activity = a;
    slot = s;
    consent = UserMessagingPlatform.getConsentInformation(a);
  }

  void setAdFree(boolean value) {
    paid = value;
    if (paid) {
      destroy();
      return;
    }
    if (!requested) {
      requested = true;
      consent.requestConsentInfoUpdate(
          activity,
          new ConsentRequestParameters.Builder().build(),
          () ->
              UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, error -> request()),
          error -> request());
    } else request();
  }

  private void request() {
    if (paid || !consent.canRequestAds() || banner != null) return;
    if (!initialized) {
      if (initializing) return;
      initializing = true;
      MobileAds.initialize(
          activity,
          status ->
              activity.runOnUiThread(
                  () -> {
                    initialized = true;
                    initializing = false;
                    request();
                  }));
      return;
    }
    banner = new AdView(activity);
    banner.setAdSize(AdSize.BANNER);
    banner.setAdUnitId(BuildConfig.BANNER_AD_UNIT);
    slot.addView(banner, new FrameLayout.LayoutParams(-2, -2, android.view.Gravity.CENTER));
    Bundle extras = new Bundle();
    extras.putString("npa", "1");
    banner.loadAd(
        new AdRequest.Builder().addNetworkExtrasBundle(AdMobAdapter.class, extras).build());
  }

  void privacyOptions(PluginCall call) {
    if (consent.getPrivacyOptionsRequirementStatus()
        != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
      call.resolve();
      return;
    }
    UserMessagingPlatform.showPrivacyOptionsForm(
        activity,
        error -> {
          destroy();
          if (error == null) {
            request();
            call.resolve();
          } else call.reject("Privacy choices unavailable. Try again online.");
        });
  }

  void pause() {
    if (banner != null) banner.pause();
  }

  void resume() {
    if (banner != null) banner.resume();
  }

  void destroy() {
    if (banner != null) {
      slot.removeView(banner);
      banner.destroy();
      banner = null;
    }
  }
}
