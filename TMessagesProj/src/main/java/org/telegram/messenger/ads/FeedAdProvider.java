package org.telegram.messenger.ads;

import android.app.Activity;

/** One ad network. All calls and callbacks are on the UI thread. */
interface FeedAdProvider {

    interface Callback {
        /** The ad becomes owned by the receiver. */
        void onLoaded(FeedAd ad);

        void onFailed(String reason);
    }

    /** Short id used in configuration: admob, yandex, meta. */
    String id();

    /** False when this build has no ad unit for the network, so the provider is off. */
    boolean isConfigured();

    /** False when the user's consent state forbids any request to this network. */
    boolean isAllowed(FeedAdsConsent consent);

    /**
     * Loads one ad, starting the SDK first if needed. Answers the callback exactly once,
     * unless the SDK never answers: the caller keeps its own timeout.
     */
    void load(Activity activity, FeedAdsConsent consent, Callback callback);
}
