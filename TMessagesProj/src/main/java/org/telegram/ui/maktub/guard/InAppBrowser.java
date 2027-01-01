package org.telegram.ui.maktub.guard;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;

/**
 * Whether links open in the browser of the app, where {@link CodeGuard} can warn. Kept on this phone, one for all accounts, on
 * until the user switches it off here. The account's own setting (open_external_browser) is neither read for this nor changed:
 * it belongs to the user's other Telegram apps too. Only its lists of sites are used.
 */
public final class InAppBrowser {

    private static final String KEY = "in_app";

    private InAppBrowser() {
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("maktub_browser", Context.MODE_PRIVATE);
    }

    public static boolean isOn() {
        return preferences().getBoolean(KEY, true);
    }

    /** Only for the switch in the settings. */
    public static void toggle() {
        preferences().edit().putBoolean(KEY, !isOn()).apply();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.webBrowserSettingsUpdate);
            }
        }
    }

    /** A site on the list of the other kind is opened the other way. */
    public static boolean opensInside(boolean on, boolean listedInside, boolean listedOutside) {
        return on ? !listedOutside : listedInside;
    }
}
