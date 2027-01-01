package org.telegram.ui.maktub.guard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

/** Debug builds only: the samples of {@link GuardSampleActivity} without pausing the window, as a real update comes. */
public class GuardSampleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        final String screen = String.valueOf(intent.getStringExtra("screen"));
        if (LaunchActivity.instance == null && "code".equals(screen)) { // a push has started the app without a window
            ApplicationLoader.postInitApplication();
            final int account = UserConfig.selectedAccount;
            if (UserConfig.getInstance(account).isClientActivated() || MaktubPreview.seed(new Intent().putExtra("maktub_preview", true), account)) {
                GuardSampleActivity.open(screen, null, intent);
            }
        } else if (MaktubPreview.active && LaunchActivity.instance != null) {
            GuardSampleActivity.open(screen, intent.getStringExtra("url"), intent);
        }
    }
}
