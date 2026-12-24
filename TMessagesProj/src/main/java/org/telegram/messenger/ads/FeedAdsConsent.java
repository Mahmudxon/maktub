package org.telegram.messenger.ads;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.google.android.ump.ConsentDebugSettings;
import com.google.android.ump.ConsentForm;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

/**
 * Consent through Google's User Messaging Platform, a certified CMP. It writes the IAB TCF strings to the
 * default SharedPreferences, where the ad SDKs read them. No ad SDK is started before {@link #gather} answers.
 */
final class FeedAdsConsent {

    private static final String KEY_PRIVACY_OPTIONS = "privacy_options_required";

    /** Debug builds on an emulator only: pretend to be in another region. */
    static int debugGeography = ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_DISABLED;

    private final ConsentInformation info = UserMessagingPlatform.getConsentInformation(ApplicationLoader.applicationContext);
    /** The server told us this run whether the user is in a region that needs consent. */
    private boolean regionKnown;
    private boolean formDone;
    /** Loaded while the Feed was hidden, waits for its next visit. */
    private ConsentForm form;

    /**
     * Asks for consent if it is required, then answers once on the UI thread. The form is opened only if canShow
     * says so at the moment it is ready; otherwise it is kept, and the next call shows it.
     */
    void gather(Activity activity, Utilities.Callback0Return<Boolean> canShow, Runnable done) {
        if (regionKnown && formDone || !FeedAdsConfig.hasAdMobAppId()) {
            done.run();
            return;
        }
        update(activity, () -> {
            if (info.canRequestAds()) {
                formDone = true;
                done.run();
            } else if (form != null) {
                showForm(activity, canShow, done);
            } else {
                UserMessagingPlatform.loadConsentForm(activity, loaded -> {
                    form = loaded;
                    showForm(activity, canShow, done);
                }, error -> {
                    FileLog.d("feed ads: consent form: " + error.getMessage());
                    done.run();
                });
            }
        }, done);
    }

    private void showForm(Activity activity, Utilities.Callback0Return<Boolean> canShow, Runnable done) {
        if (!canShow.run()) {
            FileLog.d("feed ads: consent form waits for the next visit");
            done.run();
            return;
        }
        final ConsentForm current = form;
        form = null;
        current.show(activity, error -> {
            formDone = error == null;
            if (error != null) {
                FileLog.d("feed ads: consent form: " + error.getMessage());
            }
            rememberPrivacyOptions();
            done.run();
        });
    }

    /** Asks the server, once per run, what this region requires. Shows nothing. */
    void update(Activity activity, Runnable done, Runnable failed) {
        if (regionKnown) {
            done.run();
            return;
        }
        final ConsentRequestParameters.Builder parameters = new ConsentRequestParameters.Builder();
        if (BuildConfig.DEBUG && debugGeography != ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_DISABLED) {
            parameters.setConsentDebugSettings(new ConsentDebugSettings.Builder(activity).setDebugGeography(debugGeography).build());
        }
        info.requestConsentInfoUpdate(activity, parameters.build(), () -> {
            regionKnown = true;
            rememberPrivacyOptions();
            done.run();
        }, error -> {
            FileLog.d("feed ads: consent update: " + error.getMessage());
            failed.run();
        });
    }

    /** Whether any ad may be requested. Without an AdMob app id there is no CMP to ask with, so never. */
    boolean canRequestAds() {
        return FeedAdsConfig.hasAdMobAppId() && info.canRequestAds();
    }

    /**
     * Whether a network outside Google's own consent handling may personalize ads. False unless we know that
     * neither consent nor an opt-out applies here, or the user agreed to storage (1), a personalized profile (3) and its use (4).
     */
    boolean canPersonalize() {
        if (!FeedAdsConfig.hasAdMobAppId() || !regionKnown) {
            return false;
        }
        if (info.getConsentStatus() == ConsentInformation.ConsentStatus.NOT_REQUIRED) {
            // US states ask for no consent, but the user can opt out there, which only Google's SDK is told about.
            return !isPrivacyOptionsRequired();
        }
        final SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(ApplicationLoader.applicationContext);
        final String purposes = preferences.getString("IABTCF_PurposeConsents", "");
        return isGranted(purposes, 1) && isGranted(purposes, 3) && isGranted(purposes, 4);
    }

    private static boolean isGranted(String purposes, int purpose) {
        return purposes.length() >= purpose && purposes.charAt(purpose - 1) == '1';
    }

    /** UMP forgets this when the process ends, so until the server answers again the last known value counts. */
    boolean isPrivacyOptionsRequired() {
        if (!FeedAdsConfig.hasAdMobAppId()) {
            return false;
        }
        final ConsentInformation.PrivacyOptionsRequirementStatus status = info.getPrivacyOptionsRequirementStatus();
        if (status == ConsentInformation.PrivacyOptionsRequirementStatus.UNKNOWN) {
            return preferences().getBoolean(KEY_PRIVACY_OPTIONS, false);
        }
        return status == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    private void rememberPrivacyOptions() {
        if (info.getPrivacyOptionsRequirementStatus() != ConsentInformation.PrivacyOptionsRequirementStatus.UNKNOWN) {
            preferences().edit().putBoolean(KEY_PRIVACY_OPTIONS, isPrivacyOptionsRequired()).apply();
        }
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("feed_ads", Context.MODE_PRIVATE);
    }

    /** Answers whether the form was opened and closed without an error. */
    void showPrivacyOptions(Activity activity, Utilities.Callback<Boolean> done) {
        update(activity, () -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                done.run(false);
                return;
            }
            UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
                if (error != null) {
                    FileLog.d("feed ads: privacy options: " + error.getMessage());
                }
                rememberPrivacyOptions();
                done.run(error == null);
            });
        }, () -> done.run(false));
    }
}
