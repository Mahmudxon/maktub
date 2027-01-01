package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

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

    /** A tap on the switch in the settings. Off only after a question, and the switch stays as it is until then. */
    public static void onSwitch(BaseFragment fragment, Runnable changed) {
        if (!isOn()) {
            set(true);
            changed.run();
            return;
        }
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
            .setTitle(getString(R.string.MaktubInAppOffTitle))
            .setMessage(AndroidUtilities.replaceTags(getString(R.string.MaktubInAppOffInfo)))
            .setPositiveButton(getString(R.string.MaktubInAppKeep), null)
            .setNegativeButton(getString(R.string.MaktubInAppOff), (dialog, which) -> {
                set(false);
                changed.run();
            })
            .create());
    }

    /** Not for the app itself: {@link #onSwitch} is the only way there. */
    static void set(boolean on) {
        preferences().edit().putBoolean(KEY, on).apply();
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
