package org.telegram.messenger;

import android.content.Context;

import org.telegram.messenger.regular.BuildConfig;

public class ApplicationLoaderImpl extends ApplicationLoader {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        CrashReports.beforeFirebase();
    }

    @Override
    public void onCreate() {
        final boolean crashReports = CrashReports.start();
        super.onCreate();
        if (crashReports) {
            CrashReports.addKeys();
        }
    }

    @Override
    protected String onGetApplicationId() {
        return BuildConfig.APPLICATION_ID;
    }
}
