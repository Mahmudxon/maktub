package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UnconfirmedAuthController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.SessionsActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

/**
 * "Is this you?" over the whole window for every login that {@link UnconfirmedAuthController} waits to be confirmed. One
 * login at a time. Leaving without an answer changes nothing: the login stays in the controller, so the row in the chat
 * list stays too, and the question comes back an hour later or after a restart.
 * The list of devices is read first: a login with an app that is neither Telegram's nor Maktub gets its own wording and is
 * asked about once. When the list does not come in time, the usual question is shown.
 */
final class LoginAlarm {

    private static final long ASK_AGAIN = 60 * 60 * 1000L;
    /** The server may stay silent without a network; the answer can still come after that. */
    private static final long SERVER_WAIT = 15_000L;
    private static final long OWN_LOGIN_SECONDS = 300;
    /** How long the question waits for the list of devices, how long a list is good, and the gap between two requests. */
    private static final long LIST_WAIT = 5_000L, LIST_FRESH = 30_000L, LIST_GAP = 10_000L;

    private static final HashMap<String, Long> later = new HashMap<>();
    private static final HashMap<String, Known> known = new HashMap<>();

    /** What the list of devices said about a login. */
    private static final class Known {
        int kind = LoginKind.ORDINARY;
        long asked, answered;
        boolean listed;
        String app;
    }

    static LoginAlarm shown;

    private final GuardScreen screen;
    private final int account;
    private final UnconfirmedAuthController.UnconfirmedAuth auth;
    private final String key;
    /** A question on the screen, not a result. */
    private boolean asking = true;
    private boolean finished;
    private boolean suspicious;
    /** The last answer was to end the session. */
    private boolean ending;
    private int attempt;

    private LoginAlarm(GuardScreen screen, int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        this.screen = screen;
        this.account = account;
        this.auth = auth;
        this.key = key(account, auth);
    }

    private static String key(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        return UserConfig.getInstance(account).getClientUserId() + (auth.bot ? "_bot" + auth.bot_id : "_" + auth.hash);
    }

    private static UnconfirmedAuthController controller(int account) {
        return MessagesController.getInstance(account).getUnconfirmedAuthController();
    }

    private static boolean isOpen() {
        return shown != null && shown.screen.isShowing();
    }

    static boolean isWaiting() {
        return !isOpen() && next(null) != null;
    }

    static void show(Activity activity) {
        final int[] account = new int[1];
        final UnconfirmedAuthController.UnconfirmedAuth auth = isOpen() ? null : next(account);
        if (auth == null) {
            return;
        }
        final LoginAlarm alarm = new LoginAlarm(new GuardScreen(activity), account[0], auth);
        alarm.ask();
        if (alarm.screen.open()) {
            shown = alarm;
        }
    }

    /** The oldest login without an answer, over all accounts. */
    private static UnconfirmedAuthController.UnconfirmedAuth next(int[] account) {
        UnconfirmedAuthController.UnconfirmedAuth found = null;
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (!UserConfig.getInstance(a).isClientActivated()) {
                continue;
            }
            for (UnconfirmedAuthController.UnconfirmedAuth auth : controller(a).auths) {
                if (auth == null || found != null && found.date <= auth.date || isOver(a, auth)) {
                    continue;
                }
                final Long time = later.get(key(a, auth));
                if (time != null && SystemClock.elapsedRealtime() - time < ASK_AGAIN || isSeen(a, auth) || isHeld(a, auth)) {
                    continue;
                }
                found = auth;
                if (account != null) {
                    account[0] = a;
                }
            }
        }
        return found;
    }

    /** After this time the server confirms a login itself; UnconfirmedAuth.expired() never gets there, its sign is wrong. */
    private static boolean isOver(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        final long period = MessagesController.getInstance(account).config.authorizationAutoconfirmPeriod.getSeconds();
        return auth.date > 0 && period > 0 && ConnectionsManager.getInstance(account).getCurrentTime() - auth.date > period;
    }

    /**
     * True while the question has to wait for the list of devices, or is not to be asked at all: this very phone (it is in the
     * list without its hash, all others have one) or a session that is not there any more.
     */
    private static boolean isHeld(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        if (auth.bot) {
            return false;
        }
        final String key = key(account, auth);
        Known about = known.get(key);
        if (about == null) {
            known.put(key, about = new Known());
        }
        if (about.kind == LoginKind.OWN || about.kind == LoginKind.GONE) {
            return true;
        }
        final long now = SystemClock.elapsedRealtime();
        if (about.answered != 0 && now - about.answered < LIST_FRESH) {
            return false;
        }
        if (about.asked == 0 || now - about.asked > LIST_GAP) {
            about.asked = now;
            ConnectionsManager.getInstance(account).sendRequest(new TL_account.getAuthorizations(), (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (response instanceof TL_account.authorizations) {
                    onDevices(account, ((TL_account.authorizations) response).authorizations);
                } else {
                    AccountGuard.checkSoon(LIST_GAP);
                }
            }));
            AndroidUtilities.runOnUIThread(() -> AccountGuard.checkSoon(0), LIST_WAIT + 100);
        }
        // a login that may be this phone's own stays silent until the list has come
        return about.answered == 0 && isNearSignIn(account, auth) || now - about.asked < LIST_WAIT;
    }

    private static boolean isNearSignIn(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        final long clockShift = ConnectionsManager.getInstance(account).getCurrentTime() - System.currentTimeMillis() / 1000;
        return Math.abs(auth.date - (UserConfig.getInstance(account).loginTime + clockShift)) <= OWN_LOGIN_SECONDS;
    }

    static void onDevices(int account, ArrayList<TLRPC.TL_authorization> devices) {
        if (!UserConfig.getInstance(account).isClientActivated()) {
            return;
        }
        for (UnconfirmedAuthController.UnconfirmedAuth auth : controller(account).auths) {
            if (auth == null || auth.bot) {
                continue;
            }
            TLRPC.TL_authorization found = null;
            for (TLRPC.TL_authorization device : devices) {
                if (!device.current && device.hash == auth.hash) {
                    found = device;
                }
            }
            final String key = key(account, auth);
            Known about = known.get(key);
            if (about == null) {
                known.put(key, about = new Known());
            }
            about.kind = LoginKind.of(found != null, about.listed, isNearSignIn(account, auth), found != null && found.unconfirmed,
                found != null && found.official_app, found == null ? 0 : found.api_id, BuildVars.APP_ID);
            about.answered = SystemClock.elapsedRealtime();
            if (found != null) {
                about.listed = true;
                about.app = LoginKind.appName(found.app_name, found.app_version);
            }
            if (isOpen() && shown.asking && !shown.suspicious && key.equals(shown.key) && about.kind == LoginKind.SUSPICIOUS) {
                shown.ask(); // the list came late: the same buttons, a clearer text
            }
        }
        AccountGuard.checkSoon(0);
    }

    // A login with a foreign app is asked about once. Only the numbers of such sessions are kept, while they wait in the controller.

    private static SharedPreferences seen() {
        return ApplicationLoader.applicationContext.getSharedPreferences("maktub_guard", Context.MODE_PRIVATE);
    }

    private static boolean isSeen(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        return seen().getStringSet("seen", java.util.Collections.emptySet()).contains(key(account, auth));
    }

    private static void setSeen(String key) {
        final Set<String> old = seen().getStringSet("seen", java.util.Collections.emptySet());
        final HashSet<String> keys = new HashSet<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                for (UnconfirmedAuthController.UnconfirmedAuth auth : controller(a).auths) {
                    if (auth != null && old.contains(key(a, auth))) {
                        keys.add(key(a, auth));
                    }
                }
            }
        }
        keys.add(key);
        seen().edit().putStringSet("seen", keys).apply();
    }

    /** The list of the controller has changed: the login on the screen may have been answered on another device. */
    static void onChanged(int account) {
        final LoginAlarm alarm = shown;
        if (alarm == null || alarm.account != account || !isOpen()) {
            return;
        }
        if (!UserConfig.getInstance(account).isClientActivated()) {
            alarm.close();
        } else if (alarm.asking && !alarm.isListed()) {
            alarm.result(GuardScreen.BLUE, R.string.MaktubGuardAnswered, R.string.MaktubGuardAnsweredInfo, true);
        }
    }

    static void onDestroyed(Activity activity) {
        if (shown != null && shown.screen.getActivity() == activity) {
            shown.screen.close();
            shown = null; // no answer was given: a new window asks again
        }
    }

    private boolean isListed() {
        for (UnconfirmedAuthController.UnconfirmedAuth listed : controller(account).auths) {
            if (listed != null && key.equals(key(account, listed))) {
                return true;
            }
        }
        return false;
    }

    // Pages

    private GuardScreen.Page question(CharSequence note, boolean busy) {
        final Known about = known.get(key);
        final CharSequence text = suspicious ? getString(R.string.MaktubGuardAppInfo) : auth.bot
            ? LocaleController.formatString(R.string.MaktubGuardBotInfo, botName())
            : getString(R.string.MaktubGuardLoginInfo);
        final GuardScreen.Page page = new GuardScreen.Page(GuardScreen.RED, suspicious ? GuardScreen.ICON_WARNING : GuardScreen.ICON_DEVICE,
            getString(suspicious ? R.string.MaktubGuardAppTitle : auth.bot ? R.string.MaktubGuardBotTitle : R.string.MaktubGuardLoginTitle), AndroidUtilities.replaceTags(text.toString()))
            .row(getString(R.string.MaktubGuardAccount), accountName(account))
            .row(getString(R.string.MaktubGuardApp), suspicious && about != null ? about.app : null)
            .row(getString(R.string.MaktubGuardDevice), auth.device)
            .row(getString(R.string.MaktubGuardPlace), auth.location)
            .row(getString(R.string.MaktubGuardTime), auth.date > 0 ? LocaleController.formatDateTime(auth.date, true) : null);
        page.note = note;
        page.busy = busy;
        return page;
    }

    private String no() {
        return getString(suspicious ? R.string.MaktubGuardAppEnd : auth.bot ? R.string.MaktubGuardBotNo : R.string.MaktubGuardLoginNo);
    }

    private String yes() {
        return getString(suspicious ? R.string.MaktubGuardAppKeep : R.string.MaktubGuardLoginYes);
    }

    private void ask() {
        asking = true;
        final Known about = known.get(key);
        suspicious = !auth.bot && about != null && about.kind == LoginKind.SUSPICIOUS;
        final GuardScreen.Page page = question(null, false)
            .button(GuardScreen.DANGER, no(), () -> answer(false))
            .button(GuardScreen.PLAIN, yes(), () -> answer(true));
        if (!suspicious) {
            page.button(GuardScreen.TEXT, getString(R.string.MaktubGuardLater), this::later);
        }
        screen.setPage(page, this::later);
    }

    private void later() {
        later.put(key, SystemClock.elapsedRealtime());
        if (suspicious && !ending) {
            setSeen(key);
        }
        close();
    }

    private void answer(boolean confirm) {
        asking = false;
        ending = !confirm;
        final int current = ++attempt;
        screen.setPage(question(getString(R.string.MaktubGuardWait), true)
            .button(GuardScreen.DANGER, no(), () -> { })
            .button(GuardScreen.PLAIN, yes(), () -> { })
            .button(GuardScreen.TEXT, getString(R.string.MaktubGuardClose), this::later), this::later);
        final org.telegram.messenger.Utilities.Callback2<Boolean, String> done = (success, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (Boolean.TRUE.equals(success)) {
                // the controller's own confirm() forgets the login before the server has answered
                forget();
            }
            if (shown != this || finished) {
                return;
            }
            if (Boolean.TRUE.equals(success)) {
                done(confirm); // an earlier attempt counts as well
            } else if (current == attempt) {
                attempt++;
                if (!confirm && LoginKind.isTooFresh(error)) {
                    tooFresh();
                } else {
                    failed(confirm);
                }
            }
        });
        if (confirm) {
            auth.confirm(success -> done.run(success, null));
        } else if (auth.bot) {
            auth.deny(success -> done.run(success, null));
        } else {
            // what deny() does, which keeps the reason of a refusal to itself
            final TL_account.resetAuthorization request = new TL_account.resetAuthorization();
            request.hash = auth.hash;
            ConnectionsManager.getInstance(account).sendRequest(request, (response, error) ->
                done.run(response instanceof TLRPC.TL_boolTrue && error == null, error == null ? null : error.text));
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (current == attempt && shown == this && !finished) {
                failed(confirm); // and a late answer still replaces this page
            }
        }, SERVER_WAIT);
    }

    private void forget() {
        final UnconfirmedAuthController controller = controller(account);
        for (int i = controller.auths.size() - 1; i >= 0; i--) {
            if (key.equals(key(account, controller.auths.get(i)))) {
                controller.auths.remove(i);
            }
        }
        controller.saveCache();
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.unconfirmedAuthUpdate);
    }

    void done(boolean confirmed) {
        if (confirmed) {
            result(GuardScreen.GREEN, R.string.MaktubGuardConfirmed, R.string.MaktubGuardConfirmedInfo, true);
        } else {
            result(GuardScreen.GREEN, auth.bot ? R.string.MaktubGuardBotEnded : R.string.MaktubGuardEnded, auth.bot ? R.string.MaktubGuardBotEndedInfo : R.string.MaktubGuardEndedInfo, !auth.bot);
        }
    }

    private void failed(boolean confirm) {
        final GuardScreen.Page page = new GuardScreen.Page(GuardScreen.RED, GuardScreen.ICON_WARNING,
            getString(confirm ? R.string.MaktubGuardNotConfirmed : auth.bot ? R.string.MaktubGuardBotNotEnded : R.string.MaktubGuardNotEnded),
            AndroidUtilities.replaceTags(getString(auth.bot ? R.string.MaktubGuardBotFailedInfo : R.string.MaktubGuardFailedInfo)))
            .row(getString(R.string.MaktubGuardAccount), accountName(account))
            .row(getString(R.string.MaktubGuardDevice), auth.device)
            .button(GuardScreen.MAIN, getString(R.string.MaktubGuardRetry), () -> answer(confirm));
        if (!auth.bot) {
            page.button(GuardScreen.PLAIN, getString(R.string.MaktubGuardDevices), this::openDevices);
        }
        screen.setPage(page.button(GuardScreen.TEXT, getString(R.string.MaktubGuardLater), this::later), this::later);
    }

    /** Trying again would not help: this phone may end other sessions only a day after its own sign-in. */
    void tooFresh() {
        screen.setPage(new GuardScreen.Page(GuardScreen.RED, GuardScreen.ICON_WARNING, getString(R.string.MaktubGuardNotEnded), AndroidUtilities.replaceTags(getString(R.string.MaktubGuardFreshInfo)))
            .row(getString(R.string.MaktubGuardAccount), accountName(account))
            .row(getString(R.string.MaktubGuardDevice), auth.device)
            .button(GuardScreen.MAIN, getString(R.string.MaktubGuardOk), this::later), this::later);
    }

    private void result(int tone, int title, int text, boolean devices) {
        asking = false;
        finished = true;
        final GuardScreen.Page page = new GuardScreen.Page(tone, tone == GuardScreen.GREEN ? GuardScreen.ICON_CHECK : GuardScreen.ICON_DEVICE,
            getString(title), AndroidUtilities.replaceTags(getString(text)))
            .row(getString(R.string.MaktubGuardAccount), accountName(account))
            .row(getString(R.string.MaktubGuardDevice), auth.device)
            .button(GuardScreen.MAIN, getString(R.string.MaktubGuardOk), this::close);
        if (devices) {
            page.button(GuardScreen.PLAIN, getString(R.string.MaktubGuardDevices), this::openDevices);
        }
        screen.setPage(page, this::close);
    }

    /** The question of this login stays open if it was not answered, but not over the list of devices. */
    private void openDevices() {
        if (isListed()) {
            later.put(key, SystemClock.elapsedRealtime());
        }
        close();
        final LaunchActivity activity = LaunchActivity.instance;
        if (activity == null) {
            return;
        }
        LaunchActivity.dismissAllWeb();
        if (UserConfig.selectedAccount != account) {
            activity.switchToAccount(account, true);
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (LaunchActivity.instance == activity && UserConfig.selectedAccount == account) {
                activity.presentFragment(new SessionsActivity(0));
            }
        }, 200);
    }

    private void close() {
        screen.close();
        if (shown == this) {
            shown = null;
        }
        AccountGuard.checkSoon(400); // the next login, or a page that waits
    }

    private String botName() {
        final TLRPC.User user = MessagesController.getInstance(account).getUser(auth.bot_id);
        final String name = user == null ? null : ContactsController.formatName(user);
        return TextUtils.isEmpty(name) ? getString(R.string.MaktubGuardBot) : name;
    }

    /** Only when there is more than one account to choose from. */
    static String accountName(int account) {
        if (UserConfig.getActivatedAccountsCount() < 2) {
            return null;
        }
        final TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();
        return user == null ? null : ContactsController.formatName(user);
    }
}
