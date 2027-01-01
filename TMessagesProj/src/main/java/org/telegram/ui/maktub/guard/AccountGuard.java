package org.telegram.ui.maktub.guard;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.GroupCallActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.VoIPFragment;

import java.util.ArrayList;

/**
 * Protects the account from being taken over: {@link LoginAlarm} shows a new login over any screen, {@link CodeGuard} keeps
 * the login code from strangers' pages and hands. This class knows when a warning may be shown. Nothing here is written
 * to the disk, to the log or sent anywhere. See .maktub/GUARD.md.
 */
public final class AccountGuard implements Application.ActivityLifecycleCallbacks, NotificationCenter.NotificationCenterDelegate {

    private static AccountGuard instance;

    private boolean observing;
    private LaunchActivity resumed;
    private long quietUntil;
    private final Runnable check = this::check, again = this::check;

    private AccountGuard() {
    }

    /** From Application.onCreate. A push may start the app without a window: a code is listened for from the beginning. */
    public static void start(Application application) {
        if (instance == null) {
            instance = new AccountGuard();
            application.registerActivityLifecycleCallbacks(instance);
            new Handler(Looper.getMainLooper()).post(instance::observe);
        }
    }

    static boolean isOnScreen() {
        return instance != null && instance.resumed != null;
    }

    /** Never takes back a check that is already due: a page that changes its address all the time would put it off for ever. */
    static void checkSoon(long delay) {
        if (instance != null) {
            AndroidUtilities.runOnUIThread(instance.check, delay);
        }
    }

    /** Nothing opens during this time: the lock fades in or out, a page is closing. */
    static void quiet(long time) {
        if (instance != null) {
            instance.quietUntil = Math.max(instance.quietUntil, SystemClock.elapsedRealtime() + time);
            checkSoon(time);
        }
    }

    private void checkAgain(long delay) {
        AndroidUtilities.cancelRunOnUIThread(again);
        AndroidUtilities.runOnUIThread(again, delay);
    }

    private void check() {
        final LaunchActivity activity = resumed;
        if (activity == null) {
            return; // the next onResume comes back here
        }
        final long quiet = quietUntil - SystemClock.elapsedRealtime();
        if (quiet > 0) {
            checkAgain(quiet);
            return;
        }
        final boolean alarm = LoginAlarm.isWaiting(), code = CodeGuard.isWaiting(), copy = CopyGuard.isWaiting();
        if (!alarm && !code && !copy && !OutsideGuard.isWaiting()) {
            if (CodeGuard.isWatching()) {
                checkAgain(1000); // a page may come into view or change without a word
            }
            return;
        }
        if (isBusy()) {
            checkAgain(1000);
            return;
        }
        if (alarm) {
            LoginAlarm.show(activity);
        } else if (code) {
            CodeGuard.show(activity);
        } else if (copy) {
            CopyGuard.show(activity);
        } else {
            OutsideGuard.show(activity);
        }
    }

    /** The passcode lock or a call is on the screen: a warning waits for its end. A call behind its bubble does not matter. */
    private static boolean isBusy() {
        if (SharedConfig.isWaitingForPasscodeEnter || SharedConfig.passcodeHash.length() > 0 && SharedConfig.appLocked || AndroidUtilities.needShowPasscode()) {
            return true;
        }
        return VoIPFragment.getInstance() != null || GroupCallActivity.groupCallUiVisible
            || GroupCallActivity.groupCallInstance != null && GroupCallActivity.groupCallInstance.isShowing();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.unconfirmedAuthUpdate) {
            LoginAlarm.onChanged(account);
            checkSoon(300);
        } else if (id == NotificationCenter.didReceiveNewMessages) {
            if ((Long) args[0] == CodeGuard.SERVICE_ID && !(Boolean) args[2]) {
                CodeGuard.onMessages(account, (ArrayList<MessageObject>) args[1]);
            }
        } else if (id == NotificationCenter.passcodeDismissed) {
            quiet(1000); // the lock fades out first
        }
    }

    private void observe() {
        if (observing) {
            return;
        }
        observing = true;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            NotificationCenter.getInstance(account).addObserver(this, NotificationCenter.unconfirmedAuthUpdate);
            NotificationCenter.getInstance(account).addObserver(this, NotificationCenter.didReceiveNewMessages);
        }
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.passcodeDismissed);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (activity instanceof LaunchActivity) {
            resumed = (LaunchActivity) activity;
            observe();
            quiet(700); // the passcode lock comes up first
            CopyGuard.askSoon(0);
        }
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (activity == resumed) {
            resumed = null;
        }
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        LoginAlarm.onDestroyed(activity);
        CodeGuard.onDestroyed(activity);
        CopyGuard.onDestroyed(activity);
        OutsideGuard.onDestroyed(activity);
    }

    @Override public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) { }
    @Override public void onActivityStarted(@NonNull Activity activity) { }
    @Override public void onActivityStopped(@NonNull Activity activity) { }
    @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) { }
}
