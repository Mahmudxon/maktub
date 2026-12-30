package org.telegram.ui.maktub;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;

import java.util.Locale;

/**
 * Visual skin of the app. Picked once per process from the device maker.
 * The debug menu (a press on the version in settings) can save another one, see {@link #setSaved}.
 * Debug builds can also override it: {@code adb shell setprop debug.maktub.skin oneui|hyperos|default},
 * then restart the app.
 */
public enum MaktubSkin {
    DEFAULT, ONEUI, HYPEROS;

    public static final String OVERRIDE_PROPERTY = "debug.maktub.skin";

    private static volatile MaktubSkin current;

    public static MaktubSkin current() {
        MaktubSkin skin = current;
        if (skin == null) {
            skin = BuildConfig.DEBUG ? parse(readOverride()) : null;
            if (skin == null) {
                skin = getSaved();
            }
            if (skin == null) {
                skin = detect(Build.MANUFACTURER, Build.BRAND);
            }
            current = skin;
        }
        return skin;
    }

    /** The skin chosen in the debug menu, null: the one of the device. */
    public static MaktubSkin getSaved() {
        final SharedPreferences preferences = debugPreferences();
        return preferences == null ? null : parse(preferences.getString("skin", null));
    }

    /** Works after a restart: the sizes of the skin are read once. Written at once, the process is about to be killed. */
    @SuppressLint("ApplySharedPref")
    public static void setSaved(MaktubSkin skin) {
        final SharedPreferences preferences = debugPreferences();
        if (preferences != null) {
            preferences.edit().putString("skin", skin == null ? null : skin.name()).commit();
        }
    }

    /** Choices of the debug menu. */
    static SharedPreferences debugPreferences() {
        final Context context = ApplicationLoader.applicationContext;
        return context == null ? null : context.getSharedPreferences("maktub_debug", Context.MODE_PRIVATE);
    }

    public static boolean isOneUi() {
        return current() == ONEUI;
    }

    public static boolean isHyperOs() {
        return current() == HYPEROS;
    }

    static MaktubSkin detect(String manufacturer, String brand) {
        final String device = (manufacturer + " " + brand).toLowerCase(Locale.ROOT);
        if (device.contains("samsung")) {
            return ONEUI;
        }
        if (device.contains("xiaomi") || device.contains("redmi") || device.contains("poco") || device.contains("huawei")) {
            return HYPEROS;
        }
        return DEFAULT;
    }

    private static MaktubSkin parse(String value) {
        if (TextUtils.isEmpty(value)) {
            return null;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @SuppressLint("PrivateApi")
    private static String readOverride() {
        try {
            return (String) Class.forName("android.os.SystemProperties")
                .getMethod("get", String.class)
                .invoke(null, OVERRIDE_PROPERTY);
        } catch (Throwable e) {
            return null;
        }
    }
}
