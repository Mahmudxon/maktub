package org.telegram.ui.maktub.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.verify.domain.DomainVerificationManager;
import android.content.pm.verify.domain.DomainVerificationUserState;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.FileLog;

import java.util.Map;

/**
 * t.me links in the app. The domains are Telegram's and name only its own apps, so since Android 12 the system opens
 * such links here only after the user has allowed it on the app's "Open by default" page. Older versions ask by themselves.
 */
public final class OpenLinks {

    private static final String MAIN_HOST = "t.me";

    private OpenLinks() {
    }

    public static boolean isNeeded() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
    }

    /** True when a t.me link opens in this app without asking. */
    public static boolean isEnabled(Context context) {
        if (context == null || !isNeeded()) {
            return false;
        }
        try {
            return isEnabledApi31(context);
        } catch (Throwable e) {
            FileLog.e(e);
            return false;
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private static boolean isEnabledApi31(Context context) throws Exception {
        final DomainVerificationManager manager = context.getSystemService(DomainVerificationManager.class);
        final DomainVerificationUserState state = manager == null ? null : manager.getDomainVerificationUserState(context.getPackageName());
        if (state == null || !state.isLinkHandlingAllowed()) {
            return false;
        }
        final Map<String, Integer> hosts = state.getHostToStateMap();
        final Integer host = hosts.get(MAIN_HOST);
        return host != null && host != DomainVerificationUserState.DOMAIN_STATE_NONE;
    }

    /** Opens the system page where the links are allowed; some phones lack it, their app page leads there. */
    public static void openSettings(Activity activity) {
        if (activity == null || !isNeeded()) {
            return;
        }
        final Uri uri = Uri.parse("package:" + activity.getPackageName());
        try {
            activity.startActivity(new Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, uri));
        } catch (Exception e) {
            FileLog.e(e);
            try {
                activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri));
            } catch (Exception e2) {
                FileLog.e(e2);
            }
        }
    }
}
