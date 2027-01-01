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
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tgnet.tl.TL_update;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.PasscodeView;
import org.telegram.ui.Components.PasscodeViewDialog;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.bots.BotWebViewAttachedSheet;
import org.telegram.ui.bots.WebViewRequestProps;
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
 * For GuardSampleReceiver, which does not pause the window as an activity does: inapp: links open in the browser of the app; tab, browser: in a Chrome tab or in the browser itself; mute: the service account's chat; server, serverupdate, listed, clearlist,
 * switch, closebutton, browserstate, browsersettings, chatsettings, copystate, copydirect, copytime, copylooks, proxy: see .maktub/GUARD.md; openurl: the way
 * of a tapped link; iv: an instant view; mini: the sheet of a mini app; minimize, restore: the page as a tab and back; second: another account;
 * say: a message with a link in the chat of "chat";
 * code takes --es lang en|uz|ru, --ei ago SECONDS and --ei account NUMBER. GuardSampleReceiver: adb shell am broadcast -n PACKAGE/...guard.GuardSampleReceiver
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
        AndroidUtilities.runOnUIThread(() -> open(screen, url, getIntent()), 500);
    }

    private static final String CODE_UZ = "Kirish kodi: 12345. Bu kodni hech kimga bermang, hatto o‘zini Telegram xodimi desa ham!\n\n❗️Bu kod bilan Telegram hisobingizga kirish mumkin. Biz uni boshqa hech narsa uchun so‘ramaymiz.";
    private static final String CODE_EN = "Login code: 12345. Do not give this code to anyone, even if they say they are from Telegram!\n\n❗️This code can be used to log in to your Telegram account. We never ask it for anything else.\n\nIf you didn't request this code by trying to log in on another device, simply ignore this message.";
    private static final String CODE_RU = "Код для входа в Telegram: 12345. Не давайте код никому, даже если его требуют от имени Telegram!\n\n❗️Этот код используется для входа в Ваш аккаунт в Telegram. Он никогда не нужен для чего-либо еще.\n\nЕсли Вы не запрашивали код для входа, проигнорируйте это сообщение.";

    static void open(String screen, String url, android.content.Intent extras) {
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
                SharedConfig.passcodeHash = "";
                unlock();
                break;
            case "passcode": // stays switched on, unlike "lock"; only on a device whose data is wiped afterwards
                SharedConfig.passcodeHash = "sample";
                SharedConfig.autoLockIn = extras.getIntExtra("autolock", 60);
                SharedConfig.saveConfig();
                break;
            case "enter":
                unlock();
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
                final String lang = String.valueOf(extras.getStringExtra("lang"));
                message(extras.getIntExtra("account", account), "en".equals(lang) ? CODE_EN : "ru".equals(lang) ? CODE_RU : CODE_UZ, extras.getIntExtra("ago", 0));
                break;
            case "notice":
                message(account, "New login. Dear Mahliyo, we detected a login into your account from a new device on 31/12/2026 at 12:34:56 UTC.\n\nDevice: Telegram Web (63245)\nLocation: Frankfurt, Germany (IP = 192.0.2.1)", 0);
                break;
            case "say":
                message(account, "Ovoz bering: " + url, 0);
                break;
            case "second": {
                final TLRPC.TL_user user = new TLRPC.TL_user();
                user.id = 7000099;
                user.self = true;
                user.first_name = "Do'kon";
                UserConfig.getInstance(1).setCurrentUser(user);
                break;
            }
            case "inapp": // links open in the browser of the app
            case "tab": // in a Chrome tab: the browser of the app is switched off
            case "browser": // in the browser itself
                server(account, !"inapp".equals(screen), "tab".equals(screen));
                if (MessagesController.getInstance(account).isWebBrowserInAppEnabled() != "inapp".equals(screen)) {
                    InAppBrowser.set(!InAppBrowser.isOn());
                }
                break;
            case "server": // the account's setting alone, kept in the database as after an answer: --es url off|on
                server(account, !"on".equals(url), true);
                break;
            case "serverupdate": { // it was changed in another app: --es url off|on
                final TL_update.TL_updateWebBrowserSettings update = new TL_update.TL_updateWebBrowserSettings();
                update.open_external_browser = !"on".equals(url);
                update.display_close_button = true;
                send(account, update);
                break;
            }
            case "listed": { // a site on a list: --es url HOST --ez outside true|false
                final TL_update.TL_updateWebBrowserException update = new TL_update.TL_updateWebBrowserException();
                update.open_external_browser = extras.getBooleanExtra("outside", true);
                update.exception = new TL_account.WebDomainException();
                update.exception.domain = update.exception.url = url;
                update.exception.title = "";
                send(account, update);
                break;
            }
            case "clearlist":
                MessagesController.getInstance(account).clearAllWebBrowserExceptions();
                break;
            case "switch": // the switch in the settings
                InAppBrowser.set(!InAppBrowser.isOn());
                break;
            case "closebutton": // the other switch, which sends the account's setting along
                MessagesController.getInstance(account).toggleWebBrowserUseCustomTabs(!MessagesController.getInstance(account).isWebBrowserUseCustomTabs());
                break;
            case "browserstate":
                browserState(account);
                break;
            case "copystate":
                android.util.Log.i("GuardSample", "copy: " + CopyGuard.describe());
                break;
            case "proxy": // the web view alone has the internet, through the computer: see .maktub/test/guard/pages.py
                androidx.webkit.ProxyController.getInstance().setProxyOverride(new androidx.webkit.ProxyConfig.Builder().addProxyRule("http://127.0.0.1:8097").addBypassRule("*.localhost").build(),
                    Runnable::run, () -> android.util.Log.i("GuardSample", "proxy set"));
                break;
            case "copytime": { // how long one look at the page takes, in milliseconds
                final String look = CopyGuard.script("").trim();
                for (android.webkit.WebView view : CodeGuard.pages()) {
                    view.evaluateJavascript("(function () { var t = performance.now(), r; for (var i = 0; i < 20; i++) r = " + look.substring(look.indexOf("(function"), look.length() - 1)
                        + "; return 'answer ' + r + ', ' + ((performance.now() - t) / 20).toFixed(2) + ' ms, elements ' + document.getElementsByTagName('*').length; })()", r -> android.util.Log.i("GuardSample", "copytime " + r));
                }
                break;
            }
            case "copylooks": { // the time of each look at the page one after another, as the app asks for them
                final String look = CopyGuard.script("maktubLooks").trim();
                for (android.webkit.WebView view : CodeGuard.pages()) {
                    view.evaluateJavascript("(function () { var port = { postMessage: function () { } }; window.maktubLooks = port; " + look.substring(look.indexOf("(function"))
                        + "; var i = 0, all = []; (function next() { var t = performance.now(); port.onmessage(); all.push((performance.now() - t).toFixed(1)); if (++i < 40) setTimeout(next, 100); else window.maktubTimes = all.join(' '); })(); })()", null);
                    AndroidUtilities.runOnUIThread(() -> view.evaluateJavascript("window.maktubTimes", r -> android.util.Log.i("GuardSample", "copylooks " + r)), 9000);
                }
                break;
            }
            case "copydirect": // as on an old web view
                CopyGuard.direct = true;
                break;
            case "browsersettings":
                LaunchActivity.instance.presentFragment(new org.telegram.ui.web.WebBrowserSettings(null));
                break;
            case "chatsettings":
                LaunchActivity.instance.presentFragment(new org.telegram.ui.ThemeActivity(org.telegram.ui.ThemeActivity.THEME_TYPE_BASIC));
                break;
            case "mute":
                MessagesController.getNotificationsSettings(account).edit().putInt("notify2_777000", 2).commit();
                android.util.Log.i("GuardSample", "muted " + MessagesController.getInstance(account).isDialogMuted(777000, 0));
                break;
            case "openurl":
                Browser.openUrl(LaunchActivity.instance, url);
                break;
            case "iv": {
                final TL_iv.textPlain text = new TL_iv.textPlain();
                text.text = "Instant view sample";
                final TL_iv.pageBlockParagraph block = new TL_iv.pageBlockParagraph();
                block.text = text;
                final TLRPC.TL_webPage page = new TLRPC.TL_webPage();
                page.id = 5;
                page.url = page.display_url = "https://news.example/a";
                page.cached_page = new TL_iv.TL_page();
                page.cached_page.url = page.url;
                page.cached_page.blocks.add(block);
                LaunchActivity.getSafeLastFragment().createArticleViewer(false).open(page, page.url);
                break;
            }
            case "mini": {
                final TLRPC.TL_user bot = new TLRPC.TL_user();
                bot.id = 7000050;
                bot.bot = true;
                bot.first_name = "Ovoz bot";
                MessagesController.getInstance(account).putUser(bot, false);
                final org.telegram.ui.ActionBar.BaseFragment fragment = LaunchActivity.getSafeLastFragment();
                final BotWebViewAttachedSheet sheet = new BotWebViewAttachedSheet(fragment);
                sheet.setParentActivity(LaunchActivity.instance);
                sheet.requestWebView(fragment, WebViewRequestProps.of(account, bot.id, bot.id, "Ovoz", url, BotWebViewAttachedSheet.TYPE_WEB_VIEW_BUTTON, 0, 0, false, null, false, null, bot, 0, false, false));
                fragment.addSheet(sheet);
                sheet.show();
                try { // the server would answer with this address
                    final java.lang.reflect.Field field = BotWebViewAttachedSheet.class.getDeclaredField("webViewContainer");
                    field.setAccessible(true);
                    ((org.telegram.ui.web.BotWebViewContainer) field.get(sheet)).loadUrl(account, url);
                } catch (Exception e) {
                    android.util.Log.e("GuardSample", "mini", e);
                }
                break;
            }
            case "minimize":
                ((org.telegram.ui.ActionBar.ActionBarLayout) LaunchActivity.getSafeLastFragment().getParentLayout()).getSheetFragment().getLastSheet().dismiss(true);
                break;
            case "restore": {
                final org.telegram.ui.ActionBar.BottomSheetTabs tabs = LaunchActivity.instance.getBottomSheetTabs();
                tabs.openTab(tabs.getTabs().get(0));
                break;
            }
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

    /** As after a fingerprint. */
    private static void unlock() {
        try {
            final java.lang.reflect.Field dialog = LaunchActivity.class.getDeclaredField("passcodeDialog");
            dialog.setAccessible(true);
            final PasscodeView view = ((PasscodeViewDialog) dialog.get(LaunchActivity.instance)).passcodeView;
            final java.lang.reflect.Method done = PasscodeView.class.getDeclaredMethod("processDone", boolean.class);
            done.setAccessible(true);
            done.invoke(view, true);
        } catch (Exception e) {
            android.util.Log.e("GuardSample", "unlock", e);
        }
    }

    /** The answer of the server to "how do links open". */
    private static void server(int account, boolean outside, boolean closeButton) {
        try {
            final TL_account.TL_webBrowserSettings settings = new TL_account.TL_webBrowserSettings();
            settings.open_external_browser = outside;
            settings.display_close_button = closeButton;
            final java.lang.reflect.Method set = MessagesController.class.getDeclaredMethod("setWebBrowserSettings", TL_account.TL_webBrowserSettings.class);
            set.setAccessible(true);
            set.invoke(MessagesController.getInstance(account), settings);
        } catch (Exception e) {
            android.util.Log.e("GuardSample", "server", e);
        }
    }

    private static void browserState(int account) {
        try {
            final java.lang.reflect.Field field = MessagesController.class.getDeclaredField("webBrowserSettings");
            field.setAccessible(true);
            final TL_account.TL_webBrowserSettings settings = (TL_account.TL_webBrowserSettings) field.get(MessagesController.getInstance(account));
            android.util.Log.i("GuardSample", "browser: inapp=" + MessagesController.getInstance(account).isWebBrowserInAppEnabled() + " server=" + (settings == null ? "not loaded"
                : (settings.open_external_browser ? "off" : "on") + " close=" + settings.display_close_button + " lists=" + settings.inapp_exceptions.size() + "/" + settings.external_exceptions.size()));
        } catch (Exception e) {
            android.util.Log.e("GuardSample", "browserstate", e);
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

    private static void message(int account, String text, int ago) {
        final TL_update.TL_updateServiceNotification update = new TL_update.TL_updateServiceNotification();
        update.flags = 2;
        update.inbox_date = now(account) - ago;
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
