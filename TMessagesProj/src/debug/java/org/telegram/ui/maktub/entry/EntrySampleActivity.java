package org.telegram.ui.maktub.entry;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.CountrySelectActivity;
import org.telegram.ui.IntroActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.LoginActivity;

/**
 * Debug builds only: opens a sign-in page with made-up state over the running app, nothing is requested from the server
 * (keep the device in airplane mode all the same). See .maktub/ENTRY.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.entry.EntrySampleActivity --es screen NAME [--es theme day|night]
 */
public class EntrySampleActivity extends Activity {

    private static final String PHONE = "+998 90 123 45 67";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = getIntent().getStringExtra("screen");
        final String theme = getIntent().getStringExtra("theme");
        finish();
        overridePendingTransition(0, 0);
        if (LaunchActivity.instance == null || screen == null) {
            FileLog.e("maktub sample: the app is not running");
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            if (!TextUtils.isEmpty(theme)) {
                Theme.setThemeMode("night".equals(theme) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_DAY, null);
            }
            AndroidUtilities.runOnUIThread(() -> open(screen), 200);
        }, 300);
    }

    private static void open(String screen) {
        final INavigationLayout layout = LaunchActivity.instance.getActionBarLayout();
        while (layout.getFragmentStack().size() > 1) {
            layout.removeFragmentFromStack(layout.getFragmentStack().size() - 1);
        }
        final BaseFragment fragment;
        switch (screen) {
            case "intro": fragment = new IntroActivity(); break;
            case "country": fragment = new CountrySelectActivity(true); break;
            default: fragment = new LoginActivity(); break;
        }
        layout.presentFragment(new INavigationLayout.NavigationParams(fragment).setNoAnimation(true));
        if (fragment instanceof LoginActivity) {
            final int page = page(screen);
            if (page > 0) {
                AndroidUtilities.runOnUIThread(() -> ((LoginActivity) fragment).setPage(page, false, params(screen), false), 200);
            }
        }
    }

    private static int page(String screen) {
        switch (screen) {
            case "codeapp": return 1;
            case "code": return 2;
            case "flashcall": return 3;
            case "callcode": return 4;
            case "register": return 5;
            case "password": return 6;
            case "recovery": return 7;
            case "resetwait": return 8;
            case "newpassword": return 9;
            case "newhint": return 10;
            case "missedcall": return 11;
            case "addemail": return 12;
            case "emailsetup": return 13;
            case "emailcode": return 14;
            case "fragmentcode": return 15;
            case "word": return 16;
            case "phrase": return 17;
            case "pay": return 18;
            default: return 0;
        }
    }

    private static Bundle params(String screen) {
        final Bundle params = new Bundle();
        params.putString("phone", PHONE);
        params.putString("ephone", PHONE);
        params.putString("phoneFormated", "998901234567");
        params.putString("phoneHash", "sample");
        params.putString("code", "00000");
        params.putInt("timeout", 47000);
        params.putInt("nextType", 2);
        params.putInt("length", "missedcall".equals(screen) ? 5 : 6);
        params.putString("prefix", "99890123");
        params.putString("pattern", "*");
        params.putString("url", "https://example.com");
        params.putString("beginning", "sample");
        params.putString("emailPattern", "d***a@mail.uz");
        params.putString("email_unconfirmed_pattern", "d***a@mail.uz");
        params.putString("email", "sample@mail.uz");
        params.putInt("startTime", (int) (System.currentTimeMillis() / 1000));
        params.putInt("waitTime", 6 * 24 * 3600);
        params.putString("country", "UZ");
        params.putInt("premium_days", 7);
        final TL_account.TL_password password = new TL_account.TL_password();
        password.current_algo = new org.telegram.tgnet.TLRPC.TL_passwordKdfAlgoUnknown();
        password.srp_B = new byte[0];
        password.has_password = true;
        password.has_recovery = true;
        password.hint = "";
        password.new_algo = new org.telegram.tgnet.TLRPC.TL_passwordKdfAlgoUnknown();
        password.new_secure_algo = new org.telegram.tgnet.TLRPC.TL_securePasswordKdfAlgoUnknown();
        password.secure_random = new byte[0];
        final SerializedData data = new SerializedData(password.getObjectSize());
        password.serializeToStream(data);
        params.putString("password", Utilities.bytesToHex(data.toByteArray()));
        return params;
    }
}
