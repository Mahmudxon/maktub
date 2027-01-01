package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.LaunchActivity;

/**
 * Pages in Chrome or another browser cannot be seen or covered. What is known is that a link was opened there a short while
 * ago: a login code that comes then brings a notification over the browser, and a warning on the return to the app.
 * Only the time of the last link is kept, never its address.
 */
public final class OutsideGuard {

    private static final String CHANNEL = "maktub_guard";
    private static final int NOTIFICATION = 777001;
    /** After the notification of the message itself, which would otherwise cover this one. */
    private static final long AFTER_MESSAGE = 1500;
    /** tgnet falls asleep ten seconds after the app has left the screen. */
    private static final long AWAKE_STEP = 8000;

    private static String notified, answered;
    private static GuardScreen screen;
    private static final Runnable notify = OutsideGuard::notifyNow, awake = OutsideGuard::keepAwake;

    private OutsideGuard() {
    }

    /** A link goes to a browser outside the app. */
    public static void onOpened(String url) {
        if (!TelegramHosts.isStrangerLink(url)) {
            return;
        }
        preferences().edit().putLong("outside", System.currentTimeMillis()).apply();
        AndroidUtilities.runOnUIThread(() -> {
            notifySoon(); // the code may be there already
            AndroidUtilities.cancelRunOnUIThread(awake);
            AndroidUtilities.runOnUIThread(awake, AWAKE_STEP);
        });
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("maktub_guard", Context.MODE_PRIVATE);
    }

    private static long openedAgo() {
        final long time = preferences().getLong("outside", 0);
        return time == 0 ? -1 : (System.currentTimeMillis() - time) / 1000;
    }

    /** The server sends no push for a muted chat, so its messages come only while the connection is awake. */
    private static void keepAwake() {
        final long ago = openedAgo();
        if (ago < 0 || ago > OutsideTime.BEFORE_CODE || AccountGuard.isOnScreen()) {
            return;
        }
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()
                && (TextUtils.isEmpty(SharedConfig.pushString) || MessagesController.getInstance(account).isDialogMuted(CodeGuard.SERVICE_ID, 0))) {
                ConnectionsManager.getInstance(account).resumeNetworkMaybe();
            }
        }
        AndroidUtilities.runOnUIThread(awake, AWAKE_STEP);
    }

    /** The code that the user may be about to type on a page outside, null when there is none. */
    private static CodeGuard.Arrival code() {
        final long openedAgo = openedAgo();
        if (openedAgo < 0) {
            return null;
        }
        final CodeGuard.Arrival code = CodeGuard.freshCode();
        return code != null && OutsideTime.isNear(openedAgo, code.ago(), CodeGuard.FRESH_SECONDS) ? code : null;
    }

    static void notifySoon() {
        AndroidUtilities.cancelRunOnUIThread(notify);
        AndroidUtilities.runOnUIThread(notify, AFTER_MESSAGE);
    }

    private static void notifyNow() {
        if (AccountGuard.isOnScreen()) {
            return; // the full warning is shown there
        }
        final CodeGuard.Arrival code = code();
        if (code == null || code.key().equals(notified)) {
            return;
        }
        final Context context = ApplicationLoader.applicationContext;
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            final NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.MaktubGuardChannel), NotificationManager.IMPORTANCE_HIGH));
            }
            final Intent open = new Intent(context, LaunchActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            final String text = getString(R.string.MaktubGuardOutsideNotice);
            // no code, no account and no address in it: it may be read on a locked screen
            manager.notify(NOTIFICATION, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.notification)
                .setContentTitle(getString(R.string.MaktubGuardOutsideNoticeTitle))
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setColor(0xffd92d20)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_ERROR)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setTimeoutAfter(CodeGuard.FRESH_SECONDS * 1000L)
                .setContentIntent(PendingIntent.getActivity(context, NOTIFICATION, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .build());
            notified = code.key();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    static boolean isWaiting() {
        if (screen != null && screen.isShowing()) {
            return false;
        }
        final CodeGuard.Arrival code = code();
        return code != null && !code.key().equals(answered);
    }

    static void show(Activity activity) {
        final CodeGuard.Arrival code = code();
        if (code == null) {
            return;
        }
        final GuardScreen next = new GuardScreen(activity);
        final Runnable close = () -> {
            answered = code.key();
            hide();
            AccountGuard.checkSoon(400);
        };
        next.setPage(new GuardScreen.Page(GuardScreen.RED, GuardScreen.ICON_WARNING, getString(R.string.MaktubGuardOutsideTitle), AndroidUtilities.replaceTags(getString(R.string.MaktubGuardOutsideInfo)))
            .row(getString(R.string.MaktubGuardAccount), LoginAlarm.accountName(code.account))
            .button(GuardScreen.MAIN, getString(R.string.MaktubGuardOk), close), close);
        if (next.open()) {
            screen = next;
            NotificationManagerCompat.from(activity).cancel(NOTIFICATION);
        }
    }

    /** The warning over a page of the app says the same. */
    static void onTold(CodeGuard.Arrival code) {
        answered = code.key();
    }

    private static void hide() {
        final GuardScreen old = screen;
        screen = null;
        if (old != null) {
            old.close();
        }
    }

    static void onDestroyed(Activity activity) {
        if (screen != null && screen.getActivity() == activity) {
            hide();
        }
    }
}
