package org.telegram.ui.maktub;

import android.content.Context;
import android.provider.Settings;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Scammers spread Android apps through chats. Installation files can be opened, saved or passed to another app
 * only on a phone with USB debugging on, that is, a developer's; everyone else gets a warning instead.
 */
public final class ApkGuard {

    private static final String APK_MIME = "application/vnd.android.package-archive";
    private static final String[] EXTENSIONS = {".apk", ".apks", ".apkm", ".xapk", ".aab"};

    private static AlertDialog shown;

    private ApkGuard() {}

    public static boolean isApk(String name, String mime) {
        if (mime != null && mime.trim().toLowerCase(Locale.ROOT).startsWith(APK_MIME)) {
            return true;
        }
        if (name == null) {
            return false;
        }
        final String lower = name.trim().toLowerCase(Locale.ROOT);
        for (String extension : EXTENSIONS) {
            if (lower.endsWith(extension)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isApk(TLRPC.Document document) {
        return document != null && (isApk(FileLoader.getDocumentFileName(document), document.mime_type) || isApk(document.file_name, null));
    }

    /**
     * Needs no permission. Newer Android versions (seen on 17) always answer 0 to apps, so there nobody passes.
     * Debug builds can play an ordinary phone, as they are tested over adb: {@code adb shell setprop debug.maktub.usb off}.
     */
    private static boolean isDeveloper() {
        try {
            if (BuildConfig.DEBUG && "off".equals(AndroidUtilities.getSystemProperty("debug.maktub.usb"))) {
                return false;
            }
            return Settings.Global.getInt(ApplicationLoader.applicationContext.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    /** True when the file must not be touched; the warning is then already on its way. */
    public static boolean blocks(Context context, String name, String mime) {
        if (!isApk(name, mime) || isDeveloper()) {
            return false;
        }
        warn(context);
        return true;
    }

    public static boolean blocks(Context context, TLRPC.Document document) {
        if (!isApk(document) || isDeveloper()) {
            return false;
        }
        warn(context);
        return true;
    }

    /** The messages that may be saved; warns when some may not. */
    public static ArrayList<MessageObject> withoutBlocked(Context context, ArrayList<MessageObject> messages) {
        final ArrayList<MessageObject> allowed = new ArrayList<>();
        boolean blocked = false;
        for (MessageObject message : messages) {
            if (message != null && isApk(message.getDocument()) && !isDeveloper()) {
                blocked = true;
            } else {
                allowed.add(message);
            }
        }
        if (blocked) {
            warn(context);
        }
        return allowed;
    }

    private static void warn(Context context) {
        AndroidUtilities.runOnUIThread(() -> {
            final Context target = AndroidUtilities.findActivity(context) != null ? context : LaunchActivity.instance;
            if (target == null || shown != null && shown.isShowing()) {
                return;
            }
            try {
                shown = new AlertDialog.Builder(target)
                    .setTitle(LocaleController.getString(R.string.MaktubApkTitle))
                    .setMessage(AndroidUtilities.replaceTags(LocaleController.getString(R.string.MaktubApkInfo)))
                    .setPositiveButton(LocaleController.getString(R.string.OK), null)
                    .create();
                shown.setOnDismissListener(dialog -> shown = null);
                shown.show();
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }
}
