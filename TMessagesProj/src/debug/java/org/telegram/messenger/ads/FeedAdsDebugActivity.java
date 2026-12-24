package org.telegram.messenger.ads;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.android.ump.ConsentDebugSettings;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.ui.Components.LayoutHelper;

/**
 * Shows one test ad of one network, or whatever FeedAds would give the Feed.
 * With "--es region other" the consent form is skipped, as in a country that does not need it (emulator only).
 * For AdMob, "--es unit ID" asks another unit and "--ez plain true" drops our request options.
 * "--ei hide MS" acts as a Feed that is left 200 ms after opening and visited again MS later.
 * "--ez privacy true" only refreshes the status behind the "Ad privacy" row, as Settings does; no form may open.
 * adb shell am start -n PACKAGE/org.telegram.messenger.ads.FeedAdsDebugActivity --es provider admob|yandex|meta|feed
 */
public class FeedAdsDebugActivity extends Activity {

    private final FeedAdsConsent consent = new FeedAdsConsent();
    private FeedAdCardView card;
    private TextView status;
    private FeedAd ad;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AndroidUtilities.checkDisplaySize(this, getResources().getConfiguration());
        AndroidUtilities.fillStatusBarHeight(this, false);
        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF111417);
        status = new TextView(this);
        status.setTextColor(0xFFFFFFFF);
        status.setGravity(Gravity.CENTER);
        root.addView(status, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        card = new FeedAdCardView(this);
        root.addView(card, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        setContentView(root);

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            card.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom() + AndroidUtilities.dp(72));
            return insets;
        });
        if ("other".equals(getIntent().getStringExtra("region"))) {
            FeedAdsConsent.debugGeography = ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_OTHER;
        }

        AdMobProvider.debugUnit = getIntent().getStringExtra("unit");
        AdMobProvider.debugPlain = getIntent().getBooleanExtra("plain", false);

        if (getIntent().getBooleanExtra("privacy", false)) {
            final FeedAds ads = FeedAds.getInstance();
            show("privacy row before: " + ads.isPrivacyOptionsRequired());
            ads.refreshPrivacyOptions(this, () -> show("privacy row changed: " + ads.isPrivacyOptionsRequired()));
            return;
        }

        final String name = getIntent().getStringExtra("provider");
        final String id = name == null ? "feed" : name;
        status.setText("Loading: " + id);
        if ("feed".equals(id)) {
            FeedAds.getInstance().preload(this);
            final int hide = getIntent().getIntExtra("hide", 0);
            if (hide > 0) {
                status.postDelayed(() -> {
                    FeedAds.getInstance().pause();
                    show("Feed hidden");
                }, 200);
                status.postDelayed(() -> {
                    show("Feed visible again");
                    FeedAds.getInstance().preload(this);
                }, 200 + hide);
            }
            pollFeed();
            return;
        }
        final FeedAdProvider provider = FeedAdsConfig.create(id);
        if (provider == null || !provider.isConfigured()) {
            show("Not configured: " + id);
            return;
        }
        consent.gather(this, () -> true, () -> {
            if (!provider.isAllowed(consent)) {
                show(id + ": not allowed by consent");
                return;
            }
            provider.load(this, consent, new FeedAdProvider.Callback() {
                @Override
                public void onLoaded(FeedAd loaded) {
                    show(loaded);
                }

                @Override
                public void onFailed(String reason) {
                    show(id + " failed: " + reason);
                }
            });
        });
    }

    private void pollFeed() {
        final FeedAd next = FeedAds.getInstance().poll();
        if (next != null) {
            show(next);
        } else if (!isDestroyed()) {
            status.postDelayed(this::pollFeed, 500);
        }
    }

    private void show(FeedAd loaded) {
        if (isDestroyed()) {
            loaded.destroy();
            return;
        }
        ad = loaded;
        FileLog.d("feed ads debug: showing " + loaded.networkName());
        android.util.Log.i("FeedAdsDebug", "showing " + loaded.networkName());
        status.setText(null);
        card.bind(loaded);
    }

    private void show(String message) {
        android.util.Log.i("FeedAdsDebug", message);
        status.setText(message);
    }

    @Override
    protected void onDestroy() {
        card.unbind();
        if (ad != null) {
            ad.destroy();
        }
        super.onDestroy();
    }
}
