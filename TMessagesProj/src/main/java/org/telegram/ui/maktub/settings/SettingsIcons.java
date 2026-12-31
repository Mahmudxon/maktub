package org.telegram.ui.maktub.settings;

import android.graphics.drawable.Drawable;

import org.telegram.messenger.R;
import org.telegram.ui.maktub.MaktubIcons;

/** The line icons of the settings screens: paths of the design on a 24 x 24 grid. */
public final class SettingsIcons {

    private static final float STROKE = 1.9f;

    public static final String PRIVACY = "M12 3l7.5 2.8v5.4c0 4.7-3.1 8.2-7.5 9.8-4.4-1.6-7.5-5.1-7.5-9.8V5.8zM9 12l2.2 2.2 4.1-4.2";
    public static final String NOTIFICATIONS = "M6 16.5V11a6 6 0 0 1 12 0v5.5M4.5 16.5h15M10 20a2.2 2.2 0 0 0 4 0";
    public static final String NOTIFICATIONS_OFF = "M6 16v-5a6 6 0 0 1 9.5-4.9M18 11v5M4.5 16.5h15M10 20a2.2 2.2 0 0 0 4 0M4 4l16 16";
    public static final String DATA = "M4 5.5h16V11H4zM4 13.5h16V19H4zM7.5 8.2v.1M7.5 16.2v.1";
    public static final String CHAT = "M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H9.2l-4 3.4c-.5.4-1.2.1-1.2-.5z";
    public static final String FOLDERS = "M3.5 7A1.5 1.5 0 0 1 5 5.5h4.5l2 2.5H19a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 19 19H5a1.5 1.5 0 0 1-1.5-1.5z";
    public static final String DEVICES = "M18 8V6a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v10M2.5 16.5H11M15 11h5.5a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1H15a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1z";
    public static final String LANGUAGE = "M12 20.5a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17zM3.5 12h17M12 3.5c4.5 5 4.5 12 0 17-4.5-5-4.5-12 0-17z";
    public static final String QR = "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2.5v2.5H14zM20 14v6M14 20h2.5";
    public static final String BACK = "M20 12H4.5M11 5l-7 7 7 7";
    public static final String EDIT = "M4 20l1-4.2L16.3 4.5a2 2 0 0 1 2.8 0l.4.4a2 2 0 0 1 0 2.8L8.2 19zM14.5 6.5l3 3";
    public static final String CALLS = "M20.5 16.6v2.6a1.8 1.8 0 0 1-2 1.8A17.2 17.2 0 0 1 3 5.5a1.8 1.8 0 0 1 1.8-2h2.6a1.8 1.8 0 0 1 1.8 1.5c.1.9.3 1.7.6 2.5a1.8 1.8 0 0 1-.4 1.9l-1.1 1.1a14 14 0 0 0 5.2 5.2l1.1-1.1a1.8 1.8 0 0 1 1.9-.4c.8.3 1.6.5 2.5.6a1.8 1.8 0 0 1 1.5 1.8z";
    public static final String LOG_OUT = "M14 4.5h4.5A1.5 1.5 0 0 1 20 6v12a1.5 1.5 0 0 1-1.5 1.5H14M9.5 16.5 5 12l4.5-4.5M5 12h11";
    public static final String INFO = "M12 20.5a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17zM12 11v5.5M12 7.7v.1";
    public static final String KEY = "M14.5 14a5 5 0 1 0-4.7-3.3L3.5 17v3h3v-2h2v-2h2l1.5-1.5A5 5 0 0 0 14.5 14zM16 8.5v.1";
    public static final String LOCK = "M7 10.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 10.5V8a4 4 0 0 1 8 0v2.5";
    public static final String TIMER = "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 9v4l2.5 2M9.5 2.5h5";
    public static final String BLOCKED = "M12 20.5a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17zM6 6l12 12";
    public static final String PHONE_NUMBER = "M9.5 4l-2 16M16.5 4l-2 16M4.5 9h16M3.5 15h16";
    public static final String LAST_SEEN = "M12 20.5a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17zM12 7.5V12l3 2";
    public static final String CAMERA = "M4 8h3l1.5-2.5h7L17 8h3a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 20 19H4a1.5 1.5 0 0 1-1.5-1.5v-8A1.5 1.5 0 0 1 4 8zM12 16.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z";
    public static final String BIRTHDAY = "M5 6.5h14A1.5 1.5 0 0 1 20.5 8v11A1.5 1.5 0 0 1 19 20.5H5A1.5 1.5 0 0 1 3.5 19V8A1.5 1.5 0 0 1 5 6.5zM3.5 11h17M8 4v4M16 4v4";
    public static final String FORWARD = "M14 5l7 7-7 7M21 12H9.5A6 6 0 0 0 3.5 18v1";
    public static final String MICROPHONE = "M12 14a3 3 0 0 0 3-3V6a3 3 0 0 0-6 0v5a3 3 0 0 0 3 3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3";
    public static final String INVITES = "M9.5 11.5a3.7 3.7 0 1 0 0-7.4 3.7 3.7 0 0 0 0 7.4zM2.5 20c.4-3.5 3.4-5.5 7-5.5s6.6 2 7 5.5zM19 8v6M16 11h6";
    public static final String GROUPS = "M9 11a3.4 3.4 0 1 0 0-6.8A3.4 3.4 0 0 0 9 11zM2.5 19.5c.4-3.2 3.1-5 6.5-5s6.1 1.8 6.5 5zM15.5 4.6a3.4 3.4 0 0 1 0 6M18 14.9c2 .7 3.3 2.3 3.5 4.6";
    public static final String PERSON = "M12 11.5a3.9 3.9 0 1 0 0-7.8 3.9 3.9 0 0 0 0 7.8zM4.5 20.2c.5-3.5 3.6-5.7 7.5-5.7s7 2.2 7.5 5.7z";
    public static final String BLOCK_USER = "M10 11.5a3.9 3.9 0 1 0 0-7.8 3.9 3.9 0 0 0 0 7.8zM2.5 20.2c.5-3.5 3.6-5.7 7.5-5.7 1.3 0 2.5.3 3.5.7M16 16l5 5M21 16l-5 5";
    public static final String CHANNELS = "M4 10v4h3l9 4.5v-13L7 10zM8 14l1.5 5.5h2.5M19 9.5a4 4 0 0 1 0 5";
    public static final String DELETE = "M5 7h14M9.5 7V4.5h5V7M7 7l.8 12.5h8.4L17 7";
    public static final String INACTIVITY = "M7 3.5h10M7 20.5h10M8 3.5v3.5l4 4 4-4V3.5M8 20.5V17l4-4 4 4v3.5";
    public static final String EMAIL = "M4 6.5h16v11H4zM4 7l8 6 8-6";
    public static final String SCAN_QR = "M4 8.5V5.5A1.5 1.5 0 0 1 5.5 4h3M15.5 4h3A1.5 1.5 0 0 1 20 5.5v3M20 15.5v3A1.5 1.5 0 0 1 18.5 20h-3M8.5 20h-3A1.5 1.5 0 0 1 4 18.5v-3M8 8h3v3H8zM13 8h3v3h-3zM8 13h3v3H8zM13 13h1.5v1.5H13zM16 13v3M13 16h1.5";
    public static final String PHONE_DEVICE = "M8 3.5h8A1.5 1.5 0 0 1 17.5 5v14A1.5 1.5 0 0 1 16 20.5H8A1.5 1.5 0 0 1 6.5 19V5A1.5 1.5 0 0 1 8 3.5zM10.5 17.5h3";
    public static final String DESKTOP_DEVICE = "M5 5.5h14A1.5 1.5 0 0 1 20.5 7v8.5h-17V7A1.5 1.5 0 0 1 5 5.5zM2 18.5h20M10 18.5v.1";
    public static final String LOCATION = "M12 21s7-6.2 7-11.2A7 7 0 0 0 5 9.8C5 14.8 12 21 12 21zM12 12.3a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z";
    public static final String SOUND = "M9 18V6l10-2v12M6.5 20.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5zM16.5 18.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z";
    public static final String RESET = "M20 12a8 8 0 0 1-14.5 4.7M4 12A8 8 0 0 1 18.5 7.3M18.5 3.5v4h-4M5.5 20.5v-4h4";
    public static final String MOBILE_DATA = "M5 18.5v-3M9.5 18.5v-7M14 18.5v-10M18.5 18.5v-14";
    public static final String WIFI = "M2.5 9a14 14 0 0 1 19 0M5.5 12.5a9.5 9.5 0 0 1 13 0M8.5 16a5 5 0 0 1 7 0M12 19.5v.1";
    public static final String PHOTO = "M5.5 4h13A1.5 1.5 0 0 1 20 5.5v13a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5v-13A1.5 1.5 0 0 1 5.5 4zM4 16l4.5-4.5 4 4 2.5-2.5 5 5M15 9.2v.1";
    public static final String VIDEO = "M4.5 6.5h8A2.5 2.5 0 0 1 15 9v6a2.5 2.5 0 0 1-2.5 2.5h-8A2.5 2.5 0 0 1 2 15V9a2.5 2.5 0 0 1 2.5-2.5zM15 11l6-3.2v8.4L15 13";
    public static final String FILE = "M13.5 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8.5zM13.5 3v5.5H19M9 13h6M9 16.5h4";
    public static final String STICKERS = "M12 20.5H8A4.5 4.5 0 0 1 3.5 16V8A4.5 4.5 0 0 1 8 3.5h8A4.5 4.5 0 0 1 20.5 8v4zM20.5 12H17a5 5 0 0 0-5 5v3.5M8.5 9.5v.1M14.5 9.5v.1";
    public static final String REACTION = "M12 20.5a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17zM8.5 14.2c.8 1.2 2 1.9 3.5 1.9s2.7-.7 3.5-1.9M9 9.7v.2M15 9.7v.2";
    public static final String DOWNLOAD = "M12 4v11M7 10.5l5 5 5-5M4.5 19.5h15";
    public static final String ARCHIVE = "M4 5h16v4H4zM5 9v10h14V9M10 13h4";
    public static final String SHARE = "M8.5 13.5l7-4M8.5 10.5l7 4M18 8a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5zM6 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5zM18 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z";
    /** Not in the design: a present, for a row that only Telegram has. */
    public static final String GIFT = "M4 8.5h16v4H4zM5.5 12.5v7.5h13v-7.5M12 8.5V20M12 8.5c-1.5-4.5-6-4.5-5.5-1.7.3 1.7 3 1.7 5.5 1.7zM12 8.5c1.5-4.5 6-4.5 5.500-1.7-.3 1.700-3 1.700-5.500 1.700z";
    /** Not in the design: two links of a chain. */
    public static final String LINK = "M10 14a4 4 0 0 0 5.7 0l3.6-3.6a4 4 0 0 0-5.7-5.7L12 6.3M14 10a4 4 0 0 0-5.7 0l-3.6 3.6a4 4 0 0 0 5.7 5.7L12 17.7";
    public static final String CHEVRON = "M9 5.5l6.5 6.5L9 18.5";

    private SettingsIcons() {
    }

    public static Drawable create(String path, float sizeDp, int color) {
        return MaktubIcons.create(path, sizeDp, STROKE, color);
    }

    /** The design's icon in place of one of Telegram's, or null when the design has none for it. */
    public static String pathFor(int resId) {
        if (resId == R.drawable.settings_privacy) return PRIVACY;
        if (resId == R.drawable.settings_sounds) return NOTIFICATIONS;
        if (resId == R.drawable.settings_data) return DATA;
        if (resId == R.drawable.settings_chat) return CHAT;
        if (resId == R.drawable.settings_folders) return FOLDERS;
        if (resId == R.drawable.settings_devices) return DEVICES;
        if (resId == R.drawable.settings_language) return LANGUAGE;
        if (resId == R.drawable.settings_calls) return CALLS;
        if (resId == R.drawable.settings_policy) return PRIVACY;
        if (resId == R.drawable.settings_faq) return INFO;
        if (resId == R.drawable.settings_ask) return CHAT;
        if (resId == R.drawable.settings_account) return PERSON;
        if (resId == R.drawable.filled_birthday) return BIRTHDAY;
        if (resId == R.drawable.filled_location) return LOCATION;
        if (resId == R.drawable.msg_link2) return LINK;
        if (resId == R.drawable.msg_leave) return LOG_OUT;
        return null;
    }
}
