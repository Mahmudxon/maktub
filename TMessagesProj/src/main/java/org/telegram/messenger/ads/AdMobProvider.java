package org.telegram.messenger.ads;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.MuteThisAdReason;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdOptions;
import com.google.android.gms.ads.nativead.NativeAdView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.Utilities;

import java.util.ArrayList;
import java.util.List;

/** Google AdMob. In release builds Meta ads also arrive here, through AdMob bidding. */
final class AdMobProvider implements FeedAdProvider {

    static final String ID = "admob";

    /** Debug screen only: another published test unit, and a request without our options. */
    static String debugUnit;
    static boolean debugPlain;

    private static final int NOT_STARTED = 0, STARTING = 1, STARTED = 2;
    private static int state = NOT_STARTED;
    private static final List<Runnable> waiting = new ArrayList<>();

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isConfigured() {
        return FeedAdsConfig.hasAdMobAppId() && !BuildConfig.ADS_ADMOB_NATIVE_ID.isEmpty();
    }

    @Override
    public boolean isAllowed(FeedAdsConsent consent) {
        return consent.canRequestAds();
    }

    @Override
    public void load(Activity activity, FeedAdsConsent consent, Callback callback) {
        start(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                callback.onFailed("activity is gone");
                return;
            }
            final String unit = BuildConfig.DEBUG && debugUnit != null ? debugUnit : BuildConfig.ADS_ADMOB_NATIVE_ID;
            // Mediated networks (Meta) want an Activity here.
            new AdLoader.Builder(activity, unit)
                .forNativeAd(ad -> callback.onLoaded(new AdMobAd(ad)))
                .withNativeAdOptions(BuildConfig.DEBUG && debugPlain ? new NativeAdOptions.Builder().build() : new NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .setRequestCustomMuteThisAd(true)
                    .build())
                .withAdListener(new AdListener() {
                    @Override
                    public void onAdFailedToLoad(LoadAdError error) {
                        callback.onFailed(error.getCode() + " " + error.getMessage() + (BuildConfig.DEBUG ? " " + error.getResponseInfo() : ""));
                    }
                })
                .build()
                .loadAd(new AdRequest.Builder().build());
        });
    }

    /** Starts the SDK once, off the UI thread; mediation needs the adapters ready before the first request. */
    private static void start(Runnable then) {
        if (state == STARTED) {
            then.run();
            return;
        }
        waiting.add(then);
        if (state == STARTING) {
            return;
        }
        state = STARTING;
        Utilities.globalQueue.postRunnable(() -> {
            if (!BuildConfig.DEBUG || !debugPlain) MobileAds.setRequestConfiguration(new RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T)
                .build());
            MobileAds.initialize(ApplicationLoader.applicationContext, status -> AndroidUtilities.runOnUIThread(() -> {
                state = STARTED;
                final List<Runnable> ready = new ArrayList<>(waiting);
                waiting.clear();
                for (Runnable runnable : ready) {
                    runnable.run();
                }
            }));
        });
    }

    private static final class AdMobAd extends FeedAd {
        private final NativeAd ad;
        private NativeAdView container;
        private boolean destroyed;

        AdMobAd(NativeAd ad) {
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
            return "Google AdMob";
        }

        @Override
        ViewGroup createContainer(Context context) {
            return new NativeAdView(context);
        }

        @Override
        View createMediaView(Context context) {
            final MediaView view = new MediaView(context);
            view.setImageScaleType(ImageView.ScaleType.FIT_CENTER);
            return view;
        }

        @Override
        float mediaAspectRatio() {
            return ad.getMediaContent() == null ? 0 : ad.getMediaContent().getAspectRatio();
        }

        @Override
        void bind(ViewGroup root, FeedAdViews views) {
            container = (NativeAdView) root;
            views.headline.setText(ad.getHeadline());
            container.setHeadlineView(views.headline);
            FeedAdViews.setText(views.body, ad.getBody());
            container.setBodyView(views.body);
            FeedAdViews.setText(views.callToAction, ad.getCallToAction());
            container.setCallToActionView(views.callToAction);

            final boolean hasAdvertiser = !TextUtils.isEmpty(ad.getAdvertiser());
            FeedAdViews.setText(views.advertiser, hasAdvertiser ? ad.getAdvertiser() : ad.getStore());
            if (hasAdvertiser) {
                container.setAdvertiserView(views.advertiser);
            } else {
                container.setStoreView(views.advertiser);
            }

            final Drawable icon = ad.getIcon() == null ? null : ad.getIcon().getDrawable();
            views.icon.setImageDrawable(icon);
            views.icon.setVisibility(icon == null ? View.GONE : View.VISIBLE);
            container.setIconView(views.icon);

            final MediaView media = (MediaView) views.media;
            container.setMediaView(media);
            if (ad.getMediaContent() != null) {
                media.setMediaContent(ad.getMediaContent());
            }
            container.setNativeAd(ad);
        }

        @Override
        void unbind() {
            if (container != null) {
                container.destroy();
                container = null;
            }
        }

        @Override
        Drawable toneSource() {
            if (ad.getMediaContent() != null && ad.getMediaContent().getMainImage() != null) {
                return ad.getMediaContent().getMainImage();
            }
            return ad.getIcon() == null ? null : ad.getIcon().getDrawable();
        }

        @Override
        List<String> reportReasons() {
            final List<String> result = new ArrayList<>();
            if (!destroyed && ad.isCustomMuteThisAdEnabled()) {
                for (MuteThisAdReason reason : ad.getMuteThisAdReasons()) {
                    result.add(reason.getDescription());
                }
            }
            return result;
        }

        @Override
        void report(int reason) {
            if (!destroyed) {
                ad.muteThisAd(ad.getMuteThisAdReasons().get(reason));
            }
        }
    }
}
