package org.telegram.ui.maktub;

import android.annotation.SuppressLint;
import android.os.Build;
import android.text.TextUtils;

import org.telegram.messenger.BuildConfig;

import java.util.Locale;

/**
 * Visual skin of the app. Picked once per process from the device maker.
 * Debug builds can override it: {@code adb shell setprop debug.maktub.skin oneui|hyperos|default},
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
                skin = detect(Build.MANUFACTURER, Build.BRAND);
            }
            current = skin;
        }
        return skin;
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
