package org.telegram.messenger;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import com.google.firebase.crashlytics.FirebaseCrashlytics;

/**
 * Tests crash reports, debug builds only. Debug builds send nothing until "on", which is remembered; "off" goes back.
 * {@code adb shell am broadcast -n uz.maktub.messenger.beta/org.telegram.messenger.CrashTestReceiver --es do on|crash|anr|off}
 * Restart the app after "on": the report of a crash goes up at the next start.
 */
public class CrashTestReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = String.valueOf(intent.getStringExtra("do"));
        Log.i("CrashTest", action);
        switch (action) {
            case "on":
                FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true);
                break;
            case "off":
                FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(null);
                break;
            case "crash":
                new Handler(Looper.getMainLooper()).post(() -> {
                    throw new RuntimeException("CrashTest secret-message", new IndexOutOfBoundsException("Index 5 out of bounds for length 3"));
                });
                break;
            case "anr":
                new Handler(Looper.getMainLooper()).post(() -> SystemClock.sleep(60_000));
                break;
        }
    }
}
