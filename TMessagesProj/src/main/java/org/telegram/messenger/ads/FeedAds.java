package org.telegram.messenger.ads;

import android.app.Activity;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.LaunchActivity;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Source of native ads for the Feed page, and only for it. UI thread only.
 * Nothing happens until the first {@link #preload}: no SDK is started at app launch.
 * Requests go out only from preload and poll, never from a timer, so an unseen Feed loads nothing.
 */
public final class FeedAds {

    private static final int MAX_READY = 2;
    /** Networks declare a loaded ad stale after an hour; leave time to show it. */
    private static final long AD_TTL = 50 * 60 * 1000L;
    private static final long LOAD_TIMEOUT = 20 * 1000L;
    private static final long BACKOFF_FIRST = 30 * 1000L;
    private static final long BACKOFF_MAX = 30 * 60 * 1000L;

    private static final FeedAds INSTANCE = new FeedAds(FeedAdsConfig.createProviders());

    public static FeedAds getInstance() {
        return INSTANCE;
    }

    private static final class Ready {
        final FeedAd ad;
        final long loadedAt = SystemClock.elapsedRealtime();

        Ready(FeedAd ad) {
            this.ad = ad;
        }

        boolean isExpired() {
            return SystemClock.elapsedRealtime() - loadedAt > AD_TTL;
        }
    }

    private static final class Health {
        int failures;
        long retryAt;
    }

    private final List<FeedAdProvider> providers;
    private final Map<FeedAdProvider, Health> health = new HashMap<>();
    private final ArrayDeque<Ready> ready = new ArrayDeque<>();
    private final FeedAdsConsent consent = new FeedAdsConsent();
    private WeakReference<Activity> activityRef = new WeakReference<>(null);
    private boolean filling;
    private boolean fillPosted;
    private boolean consentPending;
    private boolean feedVisible;
    private boolean privacyRefreshing;
    private int consentRound;

    FeedAds(List<FeedAdProvider> providers) {
        this.providers = providers;
        for (FeedAdProvider provider : providers) {
            health.put(provider, new Health());
        }
    }

    /** Call when the Feed page becomes visible. Cheap and safe to call repeatedly. */
    public void preload(Activity activity) {
        if (activity == null || providers.isEmpty()) {
            return;
        }
        feedVisible = true;
        if (activityRef.get() != activity) {
            activityRef = new WeakReference<>(activity);
            dropAll();
            if (consentPending) {
                // The form died with the old activity and may never answer.
                consentPending = false;
                filling = false;
                consentRound++;
            }
        }
        postFill();
    }

    /** Call when the Feed page is hidden or covered. Stops new requests and the consent form; loaded ads stay. */
    public void pause() {
        feedVisible = false;
    }

    /** Returns a ready ad and transfers its ownership to the caller, or null when none is ready. */
    @Nullable
    public FeedAd poll() {
        dropExpired();
        final Ready next = ready.poll();
        postFill();
        return next == null ? null : next.ad;
    }

    /** True when the user must be able to reopen the consent form (put the entry in settings). */
    public boolean isPrivacyOptionsRequired() {
        return consent.isPrivacyOptionsRequired();
    }

    /** Checks with the server, without any form, whether that entry is needed. Calls changed only if the answer is new. */
    public void refreshPrivacyOptions(Activity activity, Runnable changed) {
        if (activity == null || providers.isEmpty() || privacyRefreshing) {
            return;
        }
        final boolean before = isPrivacyOptionsRequired();
        privacyRefreshing = true;
        consent.update(activity, () -> {
            privacyRefreshing = false;
            if (isPrivacyOptionsRequired() != before) {
                changed.run();
            }
        }, () -> privacyRefreshing = false);
    }

    /** Reopens the consent form. Ads loaded under the previous choice are dropped; the next Feed visit loads new ones. */
    public void showPrivacyOptions(Activity activity) {
        if (activity == null) {
            return;
        }
        consent.showPrivacyOptions(activity, shown -> {
            dropAll();
            if (!shown && !activity.isFinishing() && !activity.isDestroyed()) {
                Toast.makeText(activity, LocaleController.getString(R.string.ErrorOccurred), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void dropAll() {
        while (!ready.isEmpty()) {
            ready.poll().ad.destroy();
        }
    }

    private void dropExpired() {
        for (Iterator<Ready> it = ready.iterator(); it.hasNext(); ) {
            final Ready item = it.next();
            if (item.isExpired()) {
                it.remove();
                item.ad.destroy();
            }
        }
    }

    /** Waits for an idle UI thread, so that opening or scrolling the Feed never pays for a request. */
    private void postFill() {
        if (fillPosted || filling || providers.isEmpty()) {
            return;
        }
        fillPosted = true;
        Looper.myQueue().addIdleHandler(() -> {
            fillPosted = false;
            fill();
            return false;
        });
    }

    private void fill() {
        dropExpired();
        final Activity activity = liveActivity();
        if (filling || !feedVisible || activity == null || ready.size() >= MAX_READY || !hasUsableProvider()) {
            return;
        }
        filling = true;
        consentPending = true;
        final int round = ++consentRound;
        consent.gather(activity, () -> round == consentRound && canShowForm(activity), () -> {
            if (round == consentRound && consentPending) {
                consentPending = false;
                loadFrom(0);
            }
        });
    }

    /** The passcode screen and other dialogs are windows of their own, so the Feed's window has lost the focus then. */
    private boolean canShowForm(Activity activity) {
        return feedVisible && liveActivity() == activity && activity.hasWindowFocus() && !SharedConfig.isWaitingForPasscodeEnter
            && !hasTabletCard(activity);
    }

    /** On tablets a post or a chat may open as a card over the Feed, which is not paused then. */
    private static boolean hasTabletCard(Activity activity) {
        if (!AndroidUtilities.isTablet() || !(activity instanceof LaunchActivity)) {
            return false;
        }
        final INavigationLayout layers = ((LaunchActivity) activity).getLayersActionBarLayout();
        return layers != null && !layers.getFragmentStack().isEmpty();
    }

    private boolean hasUsableProvider() {
        final long now = SystemClock.elapsedRealtime();
        for (FeedAdProvider provider : providers) {
            if (health.get(provider).retryAt <= now) {
                return true;
            }
        }
        return false;
    }

    private void loadFrom(int index) {
        final Activity activity = liveActivity();
        final long now = SystemClock.elapsedRealtime();
        while (index < providers.size()) {
            final FeedAdProvider provider = providers.get(index);
            if (health.get(provider).retryAt <= now && provider.isAllowed(consent)) {
                break;
            }
            index++;
        }
        if (activity == null || !feedVisible || index >= providers.size()) {
            filling = false;
            return;
        }
        request(activity, providers.get(index), index);
    }

    private void request(Activity activity, FeedAdProvider provider, int index) {
        final boolean[] answered = new boolean[1];
        final Runnable timeout = () -> {
            if (!answered[0]) {
                answered[0] = true;
                onFailed(provider, index, "timeout");
            }
        };
        AndroidUtilities.runOnUIThread(timeout, LOAD_TIMEOUT);
        final FeedAdProvider.Callback callback = new FeedAdProvider.Callback() {
            @Override
            public void onLoaded(FeedAd ad) {
                if (answered[0]) {
                    ad.destroy();
                    return;
                }
                answered[0] = true;
                AndroidUtilities.cancelRunOnUIThread(timeout);
                final Health state = health.get(provider);
                state.failures = 0;
                state.retryAt = 0;
                ready.add(new Ready(ad));
                filling = false;
                FileLog.d("feed ads: loaded from " + provider.id());
                postFill();
            }

            @Override
            public void onFailed(String reason) {
                if (answered[0]) {
                    return;
                }
                answered[0] = true;
                AndroidUtilities.cancelRunOnUIThread(timeout);
                FeedAds.this.onFailed(provider, index, reason);
            }
        };
        try {
            provider.load(activity, consent, callback);
        } catch (Throwable e) {
            FileLog.e(e);
            callback.onFailed(e.toString());
        }
    }

    private void onFailed(FeedAdProvider provider, int index, String reason) {
        final Health state = health.get(provider);
        final long delay = Math.min(BACKOFF_MAX, BACKOFF_FIRST << Math.min(state.failures, 6));
        state.failures++;
        state.retryAt = SystemClock.elapsedRealtime() + delay;
        FileLog.d("feed ads: " + provider.id() + " failed, retry in " + delay / 1000 + " s: " + reason);
        loadFrom(index + 1);
    }

    @Nullable
    private Activity liveActivity() {
        final Activity activity = activityRef.get();
        return activity == null || activity.isFinishing() || activity.isDestroyed() ? null : activity;
    }
}
