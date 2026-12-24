package org.telegram.messenger.ads;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import com.facebook.ads.Ad;
import com.facebook.ads.AdError;
import com.facebook.ads.AdOptionsView;
import com.facebook.ads.AdSettings;
import com.facebook.ads.AudienceNetworkAds;
import com.facebook.ads.MediaView;
import com.facebook.ads.NativeAd;
import com.facebook.ads.NativeAdLayout;
import com.facebook.ads.NativeAdListener;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.ui.Components.LayoutHelper;

import java.util.Arrays;

/**
 * Meta Audience Network asked directly, which works for test ads only: Meta fills real requests through
 * bidding alone, so in release builds its ads come from {@link AdMobProvider} and the AdMob adapter.
 * This class is off outside debug builds.
 */
final class MetaProvider implements FeedAdProvider {

    static final String ID = "meta";

    /** Meta's documented form is TEST_AD_TYPE#PLACEMENT; the placement is ignored for test ads. */
    private static final String TEST_PLACEMENT = "IMG_16_9_APP_INSTALL#YOUR_PLACEMENT_ID";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isConfigured() {
        return BuildConfig.DEBUG;
    }

    @Override
    public boolean isAllowed(FeedAdsConsent consent) {
        return consent.canRequestAds() && consent.canPersonalize();
    }

    @Override
    public void load(Activity activity, FeedAdsConsent consent, Callback callback) {
        final Context context = ApplicationLoader.applicationContext;
        if (AudienceNetworkAds.isInitialized(context)) {
            request(callback);
            return;
        }
        AdSettings.setTestMode(true);
        AudienceNetworkAds.buildInitSettings(context).withInitListener(result -> {
            if (result.isSuccess()) {
                AndroidUtilities.runOnUIThread(() -> request(callback));
            } else {
                AndroidUtilities.runOnUIThread(() -> callback.onFailed(result.getMessage()));
            }
        }).initialize();
    }

    private static void request(Callback callback) {
        final NativeAd ad = new NativeAd(ApplicationLoader.applicationContext, TEST_PLACEMENT);
        ad.loadAd(ad.buildLoadAdConfig().withAdListener(new NativeAdListener() {
            @Override
            public void onMediaDownloaded(Ad loaded) {
            }

            @Override
            public void onError(Ad failed, AdError error) {
                ad.destroy();
                callback.onFailed(error.getErrorCode() + " " + error.getErrorMessage());
            }

            @Override
            public void onAdLoaded(Ad loaded) {
                callback.onLoaded(new MetaAd(ad));
            }

            @Override
            public void onAdClicked(Ad clicked) {
            }

            @Override
            public void onLoggingImpression(Ad shown) {
            }
        }).build());
    }

    private static final class MetaAd extends FeedAd {
        private final NativeAd ad;
        private MediaView media;
        private boolean destroyed;

        MetaAd(NativeAd ad) {
            this.ad = ad;
        }

        @Override
        public void destroy() {
            if (!destroyed) {
                destroyed = true;
                ad.destroy();
            }
        }

        @Override
        String networkName() {
            return "Meta Audience Network";
        }

        @Override
        ViewGroup createContainer(Context context) {
            return new NativeAdLayout(context);
        }

        @Override
        View createMediaView(Context context) {
            return new MediaView(context);
        }

        @Override
        float mediaAspectRatio() {
            return ad.getAspectRatio();
        }

        @Override
        void bind(ViewGroup container, FeedAdViews views) {
            FeedAdViews.setText(views.advertiser, ad.getAdvertiserName());
            views.headline.setText(ad.getAdHeadline());
            FeedAdViews.setText(views.body, ad.getAdBodyText());
            FeedAdViews.setText(views.callToAction, ad.hasCallToAction() ? ad.getAdCallToAction() : null);
            views.options.addView(new AdOptionsView(container.getContext(), ad, (NativeAdLayout) container),
                LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            media = (MediaView) views.media;
            // Only real assets are clickable: Meta forbids clickable empty space.
            ad.registerViewForInteraction(container, media, views.icon,
                Arrays.asList(views.callToAction, views.headline, media, views.icon));
        }

        @Override
        void unbind() {
            if (!destroyed) {
                ad.unregisterView();
            }
            if (media != null) {
                media.destroy();
                media = null;
            }
        }

        @Override
        Drawable toneSource() {
            return ad.getPreloadedIconViewDrawable();
        }
    }
}
