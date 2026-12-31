package org.telegram.ui.maktub.chat;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

/**
 * Debug builds only: a chat screen with made-up messages in the made-up account of {@link MaktubPreview}, no login needed.
 * Use it on a test emulator in airplane mode; `pm clear` removes the messages.
 * <pre>
 * adb shell am start -S -n uz.maktub.messenger.beta/org.telegram.ui.maktub.chat.ChatSampleActivity \
 *     --es screen chat|media|group|channel|thread|scheduled|secret|secretstart|key|share|forward|contacts|bot|sendas|mychannel --ez night true
 * </pre>
 */
public class ChatSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ApplicationLoader.postInitApplication();
        final int account = UserConfig.selectedAccount;
        final Intent intent = getIntent();
        final String screen = intent.getStringExtra("screen") == null ? "chat" : intent.getStringExtra("screen");
        Theme.setThemeMode(intent.getBooleanExtra("night", false) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_DAY, null);
        startActivity(new Intent(this, LaunchActivity.class).putExtra("maktub_preview", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
        AndroidUtilities.runOnUIThread(() -> {
            // a real account refuses the preview: then nothing is written
            if (!MaktubPreview.active) return;
            final ChatSamples samples = new ChatSamples(account);
            samples.write();
            AndroidUtilities.runOnUIThread(() -> {
                final BaseFragment last = LaunchActivity.getSafeLastFragment();
                if (last != null) samples.open(last, screen);
            }, 1200);
        }, 1800);
    }
}
