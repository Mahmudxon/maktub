package org.telegram.messenger;

import com.google.firebase.crashlytics.FirebaseCrashlytics;

import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.crash.CrashScreen;
import org.telegram.ui.maktub.crash.RedactedCrash;

import java.util.Locale;

/**
 * Firebase Crashlytics: crashes and ANRs of release builds. Sends no messages of exceptions that could hold personal
 * data (see {@link RedactedCrash}), no user id, no log lines; the only keys are the skin and the open screen.
 * Whether reports are sent is decided by "crashReports" in build.gradle: on in release builds, off in debug builds.
 * <p>
 * The handlers of uncaught exceptions, first to last: FileLog's (BuildVars, only with logs on), {@link #start}'s,
 * which hides the messages, Crashlytics' own, {@link #beforeFirebase}'s, which brings the real exception back, and
 * the system's. So Crashlytics alone gets the redacted crash.
 */
final class CrashReports {

    private static Thread.UncaughtExceptionHandler system;

    private CrashReports() {}

    /** Before Firebase's content provider starts Crashlytics, that is, from attachBaseContext. */
    static void beforeFirebase() {
        system = Thread.getDefaultUncaughtExceptionHandler();
        if (system == null) {
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, crash) ->
            system.uncaughtException(thread, crash instanceof RedactedCrash ? ((RedactedCrash) crash).original : crash));
    }

    /** Before anything else in onCreate. False: this build, or this process, sends no reports. */
    static boolean start() {
        try {
            // Throws without a google-services.json and in the processes where Firebase does not start
            if (!FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled()) {
                return false;
            }
        } catch (Throwable e) {
            return false;
        }
        final Thread.UncaughtExceptionHandler crashlytics = Thread.getDefaultUncaughtExceptionHandler();
        if (crashlytics == null || system == null) {
            return false;
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, crash) -> {
            final RedactedCrash redacted;
            try {
                redacted = RedactedCrash.of(crash);
            } catch (Throwable e) {
                // Out of memory, for example: not reported, but the process must still end the usual way
                system.uncaughtException(thread, crash);
                return;
            }
            crashlytics.uncaughtException(thread, redacted);
        });
        return true;
    }

    /** After the application has started, the skin needs its context. */
    static void addKeys() {
        try {
            final FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
            crashlytics.setCustomKey("skin", MaktubSkin.current().name().toLowerCase(Locale.ROOT));
            CrashScreen.setListener(name -> crashlytics.setCustomKey("screen", name));
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }
}
