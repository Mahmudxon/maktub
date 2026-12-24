package org.telegram.messenger.ads;

import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Which networks are on and in what order. Values come from local.properties, see .maktub/ADS.md. */
final class FeedAdsConfig {

    private FeedAdsConfig() {
    }

    static List<FeedAdProvider> createProviders() {
        final List<FeedAdProvider> result = new ArrayList<>();
        if (!hasAdMobAppId()) {
            // No consent platform without it, so no network may be asked for ads, Yandex included.
            FileLog.d("feed ads: off, ADS_ADMOB_APP_ID is not set");
            return result;
        }
        for (String id : BuildConfig.ADS_PROVIDERS.split(",")) {
            final FeedAdProvider provider = create(id.trim().toLowerCase(Locale.ROOT));
            if (provider != null && provider.isConfigured()) {
                result.add(provider);
            }
        }
        return result;
    }

    static FeedAdProvider create(String id) {
        switch (id) {
            case AdMobProvider.ID:
                return new AdMobProvider();
            case YandexProvider.ID:
                return new YandexProvider();
            case MetaProvider.ID:
                return new MetaProvider();
            default:
                FileLog.e("feed ads: unknown provider in ADS_PROVIDERS: " + id);
                return null;
        }
    }

    /** AdMob and UMP, which asks consent for every network, both need a well-formed AdMob app id. */
    static boolean hasAdMobAppId() {
        return BuildConfig.ADS_ADMOB_APP_ID.matches("ca-app-pub-\\d{16}~\\d{10}");
    }
}
