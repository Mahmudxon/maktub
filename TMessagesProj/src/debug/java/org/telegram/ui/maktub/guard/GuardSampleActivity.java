package org.telegram.ui.maktub.guard;

import android.app.Activity;
import android.os.Bundle;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.PasscodeView;
import org.telegram.ui.Components.PasscodeViewDialog;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

import java.util.ArrayList;

/**
 * Debug builds only: made-up updates of the server for the two account protections, see .maktub/GUARD.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.guard.GuardSampleActivity --es screen NAME
 * login, bot, two, accounts: new logins; answered: the last one was confirmed on another device; locked: a login while the passcode lock is
 * up, for eight seconds; clear: forgets all logins; ended, confirmed: the result page;
 * app: a login with a foreign app; official, maktub: the same with an app that is not suspicious; late: the list of devices comes only
 * after the usual question; gone: the last login is not in the list any more; fresh: the refusal of a phone that has just signed in;
 * lock, unlock: Telegram's own lock screen, without a passcode to type;
 * code, notice: a message of Telegram's service account; page [--es url ADDRESS]: the in-app browser; chat: the service account's chat;
 * system, day, night: the theme of the app (the log says which one was there).
 * The app has to run with maktub_preview.
 */
public class GuardSampleActivity extends Activity {

    private static long lastHash = System.currentTimeMillis();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = String.valueOf(getIntent().getStringExtra("screen"));
        final String url = getIntent().getStringExtra("url");
        finish();
        overridePendingTransition(0, 0);
        if (!MaktubPreview.active || LaunchActivity.instance == null) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> open(screen, url), 500);
    }

    private static void open(String screen, String url) {
        final int account = UserConfig.selectedAccount;
        switch (screen) {
            case "login":
                login(account, "Telegram Web, Chrome 143", "Frankfurt, Germany", true, ++lastHash);
                break;
            case "two":
                login(account, "Telegram Web, Chrome 143", "Frankfurt, Germany", true, ++lastHash);
                login(account, "Telegram Desktop 6.4, Windows 11", "Moscow, Russia", true, ++lastHash);
                break;
            case "accounts": {
                final TLRPC.TL_user user = new TLRPC.TL_user();
                user.id = 7000099;
                user.self = true;
                user.first_name = "Do'kon";
                UserConfig.getInstance(1).setCurrentUser(user);
                login(1, "Telegram Web, Chrome 143", "Frankfurt, Germany", true, ++lastHash);
                break;
            }
            case "locked":
                SharedConfig.isWaitingForPasscodeEnter = true;
                login(account, "Telegram Web, Chrome 143", "Frankfurt, Germany", true, ++lastHash);
                AndroidUtilities.runOnUIThread(() -> SharedConfig.isWaitingForPasscodeEnter = false, 8000);
                break;
            case "app":
            case "official":
            case "maktub":
            case "late":
                login(account, "Votes Bot, Python 3.12", "Frankfurt, Germany", true, ++lastHash);
                AndroidUtilities.runOnUIThread(() -> devices(account, "official".equals(screen), "maktub".equals(screen) ? BuildVars.APP_ID : 1000001, true), "late".equals(screen) ? 8000 : 500);
                break;
            case "gone":
                devices(account, false, 0, false);
                break;
            case "fresh":
                if (LoginAlarm.shown != null) {
                    LoginAlarm.shown.tooFresh();
                }
                break;
            case "lock":
                if (SharedConfig.passcodeHash.length() > 0) {
                    break; // a real passcode is not touched
                }
                SharedConfig.passcodeHash = "sample"; // goes to the settings with the next pause: always finish with "unlock"
                LaunchActivity.instance.showPasscodeActivity(false, false, -1, -1, null, null);
                break;
            case "unlock":
                if (!"sample".equals(SharedConfig.passcodeHash)) {
                    break;
                }
                try {
                    final java.lang.reflect.Field dialog = LaunchActivity.class.getDeclaredField("passcodeDialog");
                    dialog.setAccessible(true);
                    final PasscodeView view = ((PasscodeViewDialog) dialog.get(LaunchActivity.instance)).passcodeView;
                    final java.lang.reflect.Method done = PasscodeView.class.getDeclaredMethod("processDone", boolean.class);
                    done.setAccessible(true);
                    SharedConfig.passcodeHash = "";
                    done.invoke(view, true); // as after a fingerprint
                } catch (Exception e) {
                    android.util.Log.e("GuardSample", "unlock", e);
                }
                break;
            case "clear":
                MessagesController.getInstance(account).getUnconfirmedAuthController().cleanup();
                break;
            case "answered":
                login(account, "", "", false, lastHash);
                break;
            case "bot": {
                final TL_update.TL_updateNewBotConnection update = new TL_update.TL_updateNewBotConnection();
                update.bot_id = 7000003;
                update.date = now(account) - 40;
                update.device = "Telegram Web, Chrome 143";
                update.location = "Frankfurt, Germany";
                send(account, update);
                break;
            }
            case "ended":
            case "confirmed":
                if (LoginAlarm.shown != null) {
                    LoginAlarm.shown.done("confirmed".equals(screen));
                    MessagesController.getInstance(account).getUnconfirmedAuthController().cleanup();
                }
                break;
            case "code":
                message(account, "Kirish kodi: 12345. Bu kodni hech kimga bermang, hatto o‘zini Telegram xodimi desa ham!\n\n❗️Bu kod bilan Telegram hisobingizga kirish mumkin. Biz uni boshqa hech narsa uchun so‘ramaymiz.");
                break;
            case "notice":
                message(account, "New login. Dear Mahliyo, we detected a login into your account from a new device on 31/12/2026 at 12:34:56 UTC.\n\nDevice: Telegram Web (63245)\nLocation: Frankfurt, Germany (IP = 192.0.2.1)");
                break;
            case "page":
                Browser.openInTelegramBrowser(LaunchActivity.instance, url == null ? "https://ovoz-ber.example/" : url, null);
                break;
            case "system":
            case "day":
            case "night":
                android.util.Log.i("GuardSample", "theme mode was " + Theme.getThemeMode());
                Theme.setThemeMode("day".equals(screen) ? Theme.THEME_MODE_DAY : "night".equals(screen) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_SYSTEM, null);
                break;
            case "chat": {
                final Bundle args = new Bundle();
                args.putLong("user_id", CodeGuard.SERVICE_ID);
                LaunchActivity.instance.presentFragment(new ChatActivity(args));
                break;
            }
        }
    }

    private static int now(int account) {
        return ConnectionsManager.getInstance(account).getCurrentTime();
    }

    private static void login(int account, String device, String location, boolean unconfirmed, long hash) {
        final TL_update.TL_updateNewAuthorization update = new TL_update.TL_updateNewAuthorization();
        update.unconfirmed = unconfirmed;
        update.hash = hash;
        update.date = now(account) - 40;
        update.device = device;
        update.location = location;
        send(account, update);
    }

    /** The answer of the server to "which devices are signed in", with the last made-up login in it or not. */
    private static void devices(int account, boolean official, int apiId, boolean listed) {
        final ArrayList<TLRPC.TL_authorization> devices = new ArrayList<>();
        if (listed) {
            final TLRPC.TL_authorization device = new TLRPC.TL_authorization();
            device.hash = lastHash;
            device.unconfirmed = true;
            device.official_app = official;
            device.api_id = apiId;
            device.app_name = "Votes Bot";
            device.app_version = "1.0";
            devices.add(device);
        }
        LoginAlarm.onDevices(account, devices);
    }

    private static void message(int account, String text) {
        final TL_update.TL_updateServiceNotification update = new TL_update.TL_updateServiceNotification();
        update.flags = 2;
        update.inbox_date = now(account);
        update.type = "sample";
        update.message = text;
        update.media = new TLRPC.TL_messageMediaEmpty();
        final TLRPC.TL_user service = new TLRPC.TL_user();
        service.id = CodeGuard.SERVICE_ID;
        service.first_name = "Telegram";
        service.phone = "42777";
        service.verified = true;
        service.access_hash = 1;
        final ArrayList<TLRPC.User> users = new ArrayList<>();
        users.add(service);
        MessagesController.getInstance(account).putUsers(users, false);
        send(account, update);
    }

    private static void send(int account, TLRPC.Update update) {
        final ArrayList<TLRPC.Update> updates = new ArrayList<>();
        updates.add(update);
        org.telegram.messenger.Utilities.stageQueue.postRunnable(() ->
            MessagesController.getInstance(account).processUpdateArray(updates, null, null, false, 0));
    }
}
