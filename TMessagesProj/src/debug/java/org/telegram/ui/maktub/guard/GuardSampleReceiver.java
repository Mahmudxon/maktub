package org.telegram.ui.maktub.guard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

/** Debug builds only: the samples of {@link GuardSampleActivity} without pausing the window, as a real update comes. */
public class GuardSampleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (MaktubPreview.active && LaunchActivity.instance != null) {
            GuardSampleActivity.open(String.valueOf(intent.getStringExtra("screen")), intent.getStringExtra("url"), intent);
        }
    }
}
