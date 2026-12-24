package org.telegram.ui.maktub.settings;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.*;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubPreview;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Debug builds only: opens a settings screen of the made-up account over the running app, see .maktub/SETTINGS.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.settings.SettingsSampleActivity --es screen NAME [--es theme day|night] [--ei scroll DP] [--ez password true]
 * The app has to run with maktub_preview; without the made-up account nothing happens.
 */
public class SettingsSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = getIntent().getStringExtra("screen");
        final String theme = getIntent().getStringExtra("theme");
        final int scroll = getIntent().getIntExtra("scroll", 0);
        SettingsSampleData.password = getIntent().getBooleanExtra("password", false);
        finish();
        overridePendingTransition(0, 0);
        final int account = UserConfig.selectedAccount;
        if (!MaktubPreview.active || UserConfig.getInstance(account).getClientUserId() != SettingsSampleData.SELF || LaunchActivity.instance == null) {
            FileLog.e("maktub sample: the made-up account is not running");
            return;
        }
        AndroidUtilities.runOnUIThread(() -> open(account, screen, theme, scroll), 300);
    }

    private static void open(int account, String screen, String theme, int scroll) {
        try {
            SettingsSampleConnections.install(account);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        final ArrayList<TLRPC.User> users = new ArrayList<>();
        for (int i = 0; i < SettingsSampleData.NAMES.length; i++) {
            users.add(SettingsSampleData.user(i));
        }
        MessagesController.getInstance(account).putUsers(users, false);
        MessagesController.getInstance(account).getBlockedPeers(true);
        ContactsController.getInstance(account).loadPrivacySettings();
        SettingsSampleData.fillStickers(org.telegram.messenger.MediaDataController.getInstance(account));
        final INavigationLayout layout = LaunchActivity.instance.getActionBarLayout();
        while (layout.getFragmentStack().size() > 1) {
            layout.removeFragmentFromStack(layout.getFragmentStack().size() - 1);
        }
        if (!TextUtils.isEmpty(theme)) {
            Theme.setThemeMode("night".equals(theme) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_DAY, null);
        }
        AndroidUtilities.runOnUIThread(() -> {
            final BaseFragment fragment = create(screen);
            if (fragment == null) {
                return;
            }
            layout.presentFragment(new INavigationLayout.NavigationParams(fragment).setNoAnimation(true));
            if (scroll > 0) {
                AndroidUtilities.runOnUIThread(() -> scroll(fragment.getFragmentView(), AndroidUtilities.dp(scroll)), 700);
            }
        }, 300);
    }

    private static boolean scroll(android.view.View view, int by) {
        if (view instanceof androidx.recyclerview.widget.RecyclerView && view.canScrollVertically(1)) {
            view.scrollBy(0, by);
            return true;
        }
        if (view instanceof android.view.ViewGroup) {
            for (int i = 0; i < ((android.view.ViewGroup) view).getChildCount(); i++) {
                if (scroll(((android.view.ViewGroup) view).getChildAt(i), by)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static NotificationsSettingsActivity.NotificationException exception(int index, boolean muted) {
        final NotificationsSettingsActivity.NotificationException exception = new NotificationsSettingsActivity.NotificationException();
        exception.did = SettingsSampleData.FIRST + index;
        exception.hasCustom = !muted;
        exception.notify = muted ? 2 : 0;
        return exception;
    }

    private static BaseFragment create(String screen) {
        final ArrayList<NotificationsSettingsActivity.NotificationException> exceptions = new ArrayList<>(Arrays.asList(exception(0, true), exception(1, false)));
        switch (screen == null ? "" : screen) {
            case "settings": return new SettingsActivity();
            case "chat": return new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC);
            case "wallpapers": return new WallpapersListActivity(WallpapersListActivity.TYPE_ALL);
            case "wallpaper": return new ThemePreviewActivity(new WallpapersListActivity.ColorWallpaper(Theme.COLOR_BACKGROUND_SLUG, 0xFFB5C9DE, 0, 45), null, true, false);
            case "namecolor": return new PeerColorActivity(0);
            case "privacy": return new PrivacySettingsActivity();
            case "calls": return new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_CALLS);
            case "lastseen": return new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN);
            case "forwards": return new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_FORWARDS);
            case "photo": return new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_PHOTO);
            case "messages": return new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_MESSAGES);
            case "always": return new PrivacyUsersActivity(PrivacyUsersActivity.TYPE_PRIVACY, new ArrayList<>(Arrays.asList(SettingsSampleData.FIRST, SettingsSampleData.FIRST + 1)), false, true);
            case "exceptions": {
                final Bundle args = new Bundle();
                args.putBoolean("isAlwaysShare", true);
                args.putInt("chatAddType", 1);
                return new GroupCreateActivity(args);
            }
            case "blocked": return new PrivacyUsersActivity();
            case "blockuser": return new DialogOrContactPickerActivity();
            case "password": return new TwoStepVerificationActivity();
            case "passcode": return PasscodeActivity.determineOpenFragment();
            case "passcodeset": return new PasscodeActivity(PasscodeActivity.TYPE_MANAGE_CODE_SETTINGS);
            case "passcodenew": return new PasscodeActivity(PasscodeActivity.TYPE_SETUP_CODE);
            case "sessions": return new SessionsActivity(SessionsActivity.TYPE_DEVICES);
            case "websessions": return new SessionsActivity(SessionsActivity.TYPE_WEB_SESSIONS);
            case "autodelete": return new AutoDeleteMessagesActivity();
            case "notifications": return new NotificationsSettingsActivity();
            case "notifyprivate": return new NotificationsCustomSettingsActivity(NotificationsController.TYPE_PRIVATE, exceptions, null);
            case "notifygroup": return new NotificationsCustomSettingsActivity(NotificationsController.TYPE_GROUP, exceptions, null);
            case "notifyreactions": return new NotificationsCustomSettingsActivity(NotificationsController.TYPE_REACTIONS_MESSAGES, null, null);
            case "notifyexceptions": return new NotificationsCustomSettingsActivity(-1, exceptions, null);
            case "notifychat": {
                final Bundle args = new Bundle();
                args.putLong("dialog_id", SettingsSampleData.FIRST);
                return new ProfileNotificationsActivity(args);
            }
            case "sound": {
                final Bundle args = new Bundle();
                args.putInt("type", NotificationsController.TYPE_PRIVATE);
                return new NotificationsSoundActivity(args);
            }
            case "data": return new DataSettingsActivity();
            case "storage": return new CacheControlActivity();
            case "autodownload": return new DataAutoDownloadActivity(0);
            case "usage": return new DataUsage2Activity();
            case "proxy": return new ProxyListActivity();
            case "gallery": {
                final Bundle args = new Bundle();
                args.putInt("type", org.telegram.messenger.SharedConfig.SAVE_TO_GALLERY_FLAG_PEER);
                return new SaveToGallerySettingsActivity(args);
            }
            case "stickers": return new StickersActivity(MediaDataController.TYPE_IMAGE, null);
            case "stickersarchive": return new ArchivedStickersActivity(MediaDataController.TYPE_IMAGE);
            case "reaction": return new ReactionsDoubleTapManageActivity();
            case "language": return new LanguageSelectActivity();
            case "power": return new LiteModeSettingsActivity();
            case "folders": return new FiltersSetupActivity();
            case "logout": return new LogoutActivity();
            default:
                FileLog.e("maktub sample: no screen " + screen);
                return null;
        }
    }
}
