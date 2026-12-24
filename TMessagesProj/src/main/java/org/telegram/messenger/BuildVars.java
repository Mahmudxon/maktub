/*
 * This is the source code of Telegram for Android v. 7.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2020.
 */

package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;
import android.util.Base64;

import com.android.billingclient.api.ProductDetails;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Objects;

public class BuildVars {

    public static boolean DEBUG_VERSION = BuildConfig.DEBUG_VERSION;
    public static boolean LOGS_ENABLED = BuildConfig.DEBUG_VERSION;
    public static boolean DEBUG_PRIVATE_VERSION = BuildConfig.DEBUG_PRIVATE_VERSION;
    public static boolean USE_CLOUD_STRINGS = true;
    // Telegram's own update channel serves the official app, never this one
    public static boolean CHECK_UPDATES = false;
    public static boolean NO_SCOPED_STORAGE = Build.VERSION.SDK_INT <= 29;
    public static String BUILD_VERSION_STRING = BuildConfig.BUILD_VERSION_STRING;

    // Set in local.properties (TELEGRAM_API_ID, TELEGRAM_API_HASH), never in git
    public static int APP_ID = BuildConfig.TELEGRAM_API_ID;
    public static String APP_HASH = BuildConfig.TELEGRAM_API_HASH;

    public static final String PACKAGE = "uz.maktub.messenger";
    // The same as android:accountType in res/xml/auth.xml and sync_contacts.xml
    public static final String ACCOUNT_TYPE = PACKAGE;

    // SafetyNet key for Google Identity SDK, set it to empty to disable
    public static String SAFETYNET_KEY = "";
    public static String PLAYSTORE_APP_URL = "https://play.google.com/store/apps/details?id=" + PACKAGE;
    // Our page in AppGallery (https://appgallery.huawei.com/app/C…); empty until the app has one, then no update button is shown
    public static String HUAWEI_STORE_URL = "";
    public static String GOOGLE_AUTH_CLIENT_ID = "";

    public static String HUAWEI_APP_ID = "101184875";

    // You can use this flag to disable Google Play Billing (If you're making fork and want it to be in Google Play)
    public static boolean IS_BILLING_UNAVAILABLE = true;

    // works only on official app ids, disable on your forks
    public static boolean SUPPORTS_PASSKEYS = false;
    public static boolean SUPPORTS_FPNV = false;

    static {
        if (ApplicationLoader.applicationContext != null) {
            SharedPreferences sharedPreferences = ApplicationLoader.applicationContext.getSharedPreferences("systemConfig", Context.MODE_PRIVATE);
            LOGS_ENABLED = DEBUG_VERSION || sharedPreferences.getBoolean("logsEnabled", DEBUG_VERSION);
            if (LOGS_ENABLED) {
                final Thread.UncaughtExceptionHandler pastHandler = Thread.getDefaultUncaughtExceptionHandler();
                Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
                    FileLog.fatal(exception, false);
                    if (pastHandler != null) {
                        pastHandler.uncaughtException(thread, exception);
                    }
                });
            }
        }
    }

    public static boolean useInvoiceBilling() {
        return BillingController.billingClientEmpty || DEBUG_VERSION && false || ApplicationLoader.isStandaloneBuild() || isBetaApp() && false || isHuaweiStoreApp() || hasDirectCurrency();
    }

    private static boolean hasDirectCurrency() {
        if (!BillingController.getInstance().isReady() || BillingController.PREMIUM_PRODUCT_DETAILS == null) {
            return false;
        }
        for (ProductDetails.SubscriptionOfferDetails offerDetails : BillingController.PREMIUM_PRODUCT_DETAILS.getSubscriptionOfferDetails()) {
            for (ProductDetails.PricingPhase phase : offerDetails.getPricingPhases().getPricingPhaseList()) {
                for (String cur : MessagesController.getInstance(UserConfig.selectedAccount).config.directPaymentsCurrency.get()) {
                    if (Objects.equals(phase.getPriceCurrencyCode(), cur)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Boolean betaApp;
    public static boolean isBetaApp() {
        if (betaApp == null) {
            betaApp = ApplicationLoader.applicationContext != null && (PACKAGE + ".beta").equals(ApplicationLoader.applicationContext.getPackageName());
        }
        return betaApp;
    }


    public static boolean isHuaweiStoreApp() {
        return ApplicationLoader.isHuaweiStoreBuild();
    }

    /** This app's page in the store the build is for; empty when there is none. */
    public static String getStoreUrl() {
        return isHuaweiStoreApp() ? HUAWEI_STORE_URL : PLAYSTORE_APP_URL;
    }

    /** False when an "update app" button would have nowhere to lead and must not be shown. */
    public static boolean canOpenUpdate() {
        return ApplicationLoader.isStandaloneBuild() || !TextUtils.isEmpty(getStoreUrl());
    }

    private static String smsHash;
    /** SMS Retriever hash of this package and signing key: the first 11 characters of base64(sha256("package certificate")). */
    public static String getSmsHash() {
        if (smsHash == null) {
            try {
                final Context context = ApplicationLoader.applicationContext;
                final String packageName = context.getPackageName();
                final String certificate = context.getPackageManager()
                    .getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures[0].toCharsString();
                final byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((packageName + " " + certificate).getBytes(StandardCharsets.UTF_8));
                smsHash = Base64.encodeToString(digest, 0, 9, Base64.NO_PADDING | Base64.NO_WRAP).substring(0, 11);
            } catch (Exception e) {
                FileLog.e(e);
                return "";
            }
        }
        return smsHash;
    }
}
