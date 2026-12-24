package org.telegram.messenger.ads;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.TextView;

import com.yandex.mobile.ads.common.AdRequest;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.common.AdBindingResult;
import com.yandex.mobile.ads.nativeads.MediaView;
import com.yandex.mobile.ads.nativeads.NativeAd;
import com.yandex.mobile.ads.nativeads.NativeAdLoadListener;
import com.yandex.mobile.ads.nativeads.NativeAdLoader;
import com.yandex.mobile.ads.nativeads.NativeAdView;
import com.yandex.mobile.ads.nativeads.NativeAdViewBinder;
import com.yandex.mobile.ads.nativeads.NativeAdWarning;
import com.yandex.mobile.ads.nativeads.Rating;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.ui.Components.LayoutHelper;

/** Yandex Advertising Network, direct. */
final class YandexProvider implements FeedAdProvider {

    static final String ID = "yandex";

    private static boolean started;

    /** Kept while a request is running: the SDK does not hold it. */
    private NativeAdLoader loader;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isConfigured() {
        return !BuildConfig.ADS_YANDEX_NATIVE_ID.isEmpty();
    }

    @Override
    public boolean isAllowed(FeedAdsConsent consent) {
        return consent.canRequestAds();
    }

    @Override
    public void load(Activity activity, FeedAdsConsent consent, Callback callback) {
        YandexAds.setUserConsent(consent.canPersonalize());
        YandexAds.setLocationTracking(false);
        YandexAds.setAppAdAnalyticsReporting(false);
        if (started) {
            request(callback);
            return;
        }
        YandexAds.initialize(ApplicationLoader.applicationContext, () -> {
            started = true;
            request(callback);
        });
    }

    private void request(Callback callback) {
        loader = new NativeAdLoader(ApplicationLoader.applicationContext);
        loader.loadAd(new AdRequest.Builder(BuildConfig.ADS_YANDEX_NATIVE_ID).build(), new NativeAdLoadListener() {
            @Override
            public void onAdLoaded(NativeAd ad) {
                loader = null;
                callback.onLoaded(new YandexAd(ad));
            }

            @Override
            public void onAdFailedToLoad(AdRequestError error) {
                loader = null;
                callback.onFailed(error.getCode() + " " + error.getDescription());
            }
        });
    }

    /** The SDK needs a view that is both a View and its Rating. */
    static final class RatingView extends RatingBar implements Rating {
        RatingView(Context context) {
            super(context, null, android.R.attr.ratingBarStyleSmall);
            setNumStars(5);
            setStepSize(0.5f);
            setIsIndicator(true);
        }
    }

    private static final class YandexAd extends FeedAd {
        private final NativeAd ad;

        YandexAd(NativeAd ad) {
            this.ad = ad;
        }

        /** The SDK has no destroy call; dropping the reference is enough. */
        @Override
        public void destroy() {
        }

        @Override
        String networkName() {
            return "Yandex Ads";
        }

        @Override
        ViewGroup createContainer(Context context) {
            return new NativeAdView(context);
        }

        @Override
        View createMediaView(Context context) {
            return new MediaView(context);
        }

        @Override
        float mediaAspectRatio() {
            return ad.getAdAssets().getMedia() != null ? ad.getAdAssets().getMedia().getAspectRatio() : 0;
        }

        /**
         * The SDK writes the texts and hides what an ad lacks. It refuses to bind when an ad has an asset
         * without a view, so every asset gets one here, even those the test ads never use.
         */
        @Override
        void bind(ViewGroup container, FeedAdViews views) {
            final Context context = container.getContext();

            final TextView sponsored = text(context, 13, 0xFFE3E7EE);
            sponsored.setSingleLine();
            views.labelRow.addView(sponsored, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 6, 0, 0, 0));
            final TextView age = text(context, 13, 0xFFE3E7EE);
            views.labelRow.addView(age, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 6, 0, 0, 0));

            final ImageView feedback = new ImageView(context);
            feedback.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            feedback.setImageTintList(ColorStateList.valueOf(0xFFFFFFFF));
            views.options.addView(feedback, LayoutHelper.createFrame(32, 32));

            final LinearLayout facts = new LinearLayout(context);
            facts.setGravity(android.view.Gravity.CENTER_VERTICAL);
            final ImageView favicon = new ImageView(context);
            facts.addView(favicon, LayoutHelper.createLinear(16, 16, 0, 0, 6, 0));
            final RatingView rating = new RatingView(context);
            facts.addView(rating, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 6, 0));
            final TextView reviews = text(context, 13, 0xFFE3E7EE);
            facts.addView(reviews, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 6, 0));
            final TextView price = text(context, 13, 0xFFE3E7EE);
            facts.addView(price, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            views.extras.addView(facts, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            final TextView warning = text(context, 13, 0xFFF1F3F7);
            views.extras.addView(warning, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
            reserveWarningArea(container, warning);

            final AdBindingResult result = ad.bindNativeAd(new NativeAdViewBinder.Builder((NativeAdView) container)
                .setTitleView(views.headline)
                .setDomainView(views.advertiser)
                .setBodyView(views.body)
                .setCallToActionView(views.callToAction)
                .setIconView(views.icon)
                .setMediaView((MediaView) views.media)
                .setSponsoredView(sponsored)
                .setAgeView(age)
                .setFeedbackView(feedback)
                .setFaviconView(favicon)
                .setRatingView(rating)
                .setReviewCountView(reviews)
                .setPriceView(price)
                .setWarningView(warning)
                .build());
            if (result instanceof AdBindingResult.Failure) {
                FileLog.e("feed ads: yandex did not bind, missing " + ((AdBindingResult.Failure) result).getMissingAssetName());
                container.setVisibility(View.GONE);
            }
        }

        /** Some ads (medicine, loans) must give their warning a share of the ad's area by law. */
        private void reserveWarningArea(ViewGroup container, TextView warning) {
            final NativeAdWarning asset = ad.getAdAssets().getWarning();
            if (asset == null || asset.getMinimumRequiredArea() <= 0) {
                return;
            }
            final float value = asset.getMinimumRequiredArea();
            final float share = Math.min(0.2f, value >= 1 ? value / 100f : value);
            container.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (warning.getWidth() > 0) {
                    final int height = (int) Math.ceil(share * (r - l) * (b - t) / warning.getWidth());
                    if (warning.getMinHeight() != height) {
                        warning.post(() -> warning.setMinHeight(height));
                    }
                }
            });
        }

        private static TextView text(Context context, int size, int color) {
            final TextView view = new TextView(context);
            view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
            view.setTextColor(color);
            return view;
        }

        @Override
        void unbind() {
        }

        @Override
        Drawable toneSource() {
            if (ad.getAdAssets().getImage() != null && ad.getAdAssets().getImage().getDrawable() != null) {
                return ad.getAdAssets().getImage().getDrawable();
            }
            return ad.getAdAssets().getIcon() == null ? null : ad.getAdAssets().getIcon().getDrawable();
        }
    }
}
