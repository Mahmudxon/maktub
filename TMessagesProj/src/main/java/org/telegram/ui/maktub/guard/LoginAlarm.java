package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.os.SystemClock;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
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

import java.util.HashMap;
import java.util.HashSet;

/**
 * "Is this you?" over the whole window for every login that {@link UnconfirmedAuthController} waits to be confirmed. One
 * login at a time. Leaving without an answer changes nothing: the login stays in the controller, so the row in the chat
 * list stays too, and the question comes back an hour later or after a restart.
 */
final class LoginAlarm {

    private static final long ASK_AGAIN = 60 * 60 * 1000L;
    /** The server may stay silent without a network; the answer can still come after that. */
    private static final long SERVER_WAIT = 15_000L;
    private static final long OWN_LOGIN_SECONDS = 300, OWN_CHECK_GAP = 10_000L;

    private static final HashMap<String, Long> later = new HashMap<>();
    /** Logins near the sign-in on this phone: known as somebody else's, or as this very phone. */
    private static final HashSet<String> foreign = new HashSet<>(), own = new HashSet<>();
    private static final HashMap<String, Long> ownChecks = new HashMap<>();

    static LoginAlarm shown;

    private final GuardScreen screen;
    private final int account;
    private final UnconfirmedAuthController.UnconfirmedAuth auth;
    private final String key;
    /** A question on the screen, not a result. */
    private boolean asking = true;
    private boolean finished;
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
                if (time != null && SystemClock.elapsedRealtime() - time < ASK_AGAIN || isOwn(a, auth)) {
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
     * True while a login may be the sign-in on this very phone. The update does not tell that, so a login within minutes
     * of the sign-in is looked up in the list of devices: this phone is there without its hash, all others have one.
     */
    private static boolean isOwn(int account, UnconfirmedAuthController.UnconfirmedAuth auth) {
        final String key = key(account, auth);
        if (auth.bot || foreign.contains(key)) {
            return false;
        }
        if (own.contains(key)) {
            return true;
        }
        final long clockShift = ConnectionsManager.getInstance(account).getCurrentTime() - System.currentTimeMillis() / 1000;
        if (Math.abs(auth.date - (UserConfig.getInstance(account).loginTime + clockShift)) > OWN_LOGIN_SECONDS) {
            return false;
        }
        final Long asked = ownChecks.get(key);
        if (asked == null || SystemClock.elapsedRealtime() - asked > OWN_CHECK_GAP) {
            ownChecks.put(key, SystemClock.elapsedRealtime());
            ConnectionsManager.getInstance(account).sendRequest(new TL_account.getAuthorizations(), (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (!(response instanceof TL_account.authorizations)) {
                    AccountGuard.checkSoon(OWN_CHECK_GAP);
                    return;
                }
                boolean other = false;
                for (TLRPC.TL_authorization authorization : ((TL_account.authorizations) response).authorizations) {
                    other |= (authorization.flags & 1) == 0 && authorization.hash == auth.hash;
                }
                (other ? foreign : own).add(key);
                AccountGuard.checkSoon(0);
            }));
        }
        return true;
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
        final CharSequence text = auth.bot
            ? LocaleController.formatString(R.string.MaktubGuardBotInfo, botName())
            : getString(R.string.MaktubGuardLoginInfo);
        final GuardScreen.Page page = new GuardScreen.Page(GuardScreen.RED, GuardScreen.ICON_DEVICE,
            getString(auth.bot ? R.string.MaktubGuardBotTitle : R.string.MaktubGuardLoginTitle), AndroidUtilities.replaceTags(text.toString()))
            .row(getString(R.string.MaktubGuardAccount), accountName(account))
            .row(getString(R.string.MaktubGuardDevice), auth.device)
            .row(getString(R.string.MaktubGuardPlace), auth.location)
            .row(getString(R.string.MaktubGuardTime), auth.date > 0 ? LocaleController.formatDateTime(auth.date, true) : null);
        page.note = note;
        page.busy = busy;
        return page;
    }

    private void ask() {
        asking = true;
        screen.setPage(question(null, false)
            .button(GuardScreen.DANGER, getString(auth.bot ? R.string.MaktubGuardBotNo : R.string.MaktubGuardLoginNo), () -> answer(false))
            .button(GuardScreen.PLAIN, getString(R.string.MaktubGuardLoginYes), () -> answer(true))
            .button(GuardScreen.TEXT, getString(R.string.MaktubGuardLater), this::later), this::later);
    }

    private void later() {
        later.put(key, SystemClock.elapsedRealtime());
        close();
    }

    private void answer(boolean confirm) {
        asking = false;
        final int current = ++attempt;
        screen.setPage(question(getString(R.string.MaktubGuardWait), true)
            .button(GuardScreen.DANGER, getString(auth.bot ? R.string.MaktubGuardBotNo : R.string.MaktubGuardLoginNo), () -> { })
            .button(GuardScreen.PLAIN, getString(R.string.MaktubGuardLoginYes), () -> { })
            .button(GuardScreen.TEXT, getString(R.string.MaktubGuardClose), this::later), this::later);
        final org.telegram.messenger.Utilities.Callback<Boolean> done = success -> AndroidUtilities.runOnUIThread(() -> {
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
                failed(confirm);
            }
        });
        if (confirm) {
            auth.confirm(done);
        } else {
            auth.deny(done);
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
