package org.telegram.ui.maktub.guard;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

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
    private final Runnable check = this::check;

    private AccountGuard() {
    }

    /** From Application.onCreate; does nothing until the main window is there. */
    public static void start(Application application) {
        if (instance == null) {
            instance = new AccountGuard();
            application.registerActivityLifecycleCallbacks(instance);
        }
    }

    static void checkSoon(long delay) {
        if (instance != null) {
            AndroidUtilities.cancelRunOnUIThread(instance.check);
            AndroidUtilities.runOnUIThread(instance.check, delay);
        }
    }

    private void check() {
        final LaunchActivity activity = resumed;
        if (activity == null) {
            return; // the next onResume comes back here
        }
        final boolean alarm = LoginAlarm.isWaiting(), code = CodeGuard.isWaiting();
        if (!alarm && !code) {
            return;
        }
        if (isBusy()) {
            checkSoon(1000);
            return;
        }
        if (alarm) {
            LoginAlarm.show(activity);
        } else {
            CodeGuard.show(activity);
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
            checkSoon(1000); // the lock fades out first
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
            checkSoon(700); // the passcode lock comes up first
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
    }

    @Override public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) { }
    @Override public void onActivityStarted(@NonNull Activity activity) { }
    @Override public void onActivityStopped(@NonNull Activity activity) { }
    @Override public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) { }
}
