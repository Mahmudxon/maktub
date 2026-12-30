package org.telegram.ui.maktub;

import android.content.SharedPreferences;
import android.icu.util.IslamicCalendar;
import android.text.TextUtils;

import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.Calendar;

/**
 * The holiday whose art is shown in the header of the chat list ({@link MaktubHolidayView}). Picked by the date;
 * the debug menu can show any of them on any day.
 */
public enum MaktubHoliday {
    NONE("Off"),
    NEW_YEAR("New Year: snow"),
    NAVROZ("Navro'z: blossom and bee"),
    RAMADAN("Ramazon hayit: lantern and crescent"),
    QURBAN("Qurbon hayit: sheep");

    /** The name in the debug menu. */
    public final String title;

    MaktubHoliday(String title) {
        this.title = title;
    }

    private static final long CHECK_PERIOD = 60_000;
    private static final ArrayList<Runnable> listeners = new ArrayList<>();
    private static MaktubHoliday cached;
    private static long cachedAt;

    /** On the main thread only. */
    public static MaktubHoliday current() {
        final long now = System.currentTimeMillis();
        if (cached == null || Math.abs(now - cachedAt) > CHECK_PERIOD) {
            final MaktubHoliday saved = getSaved();
            cached = saved != null ? saved : today();
            cachedAt = now;
        }
        return cached;
    }

    /** The holiday chosen in the debug menu, null: by the date. */
    public static MaktubHoliday getSaved() {
        final SharedPreferences preferences = MaktubSkin.debugPreferences();
        final String name = preferences == null ? null : preferences.getString("holiday", null);
        if (!TextUtils.isEmpty(name)) {
            for (MaktubHoliday holiday : values()) {
                if (holiday.name().equals(name)) {
                    return holiday;
                }
            }
        }
        return null;
    }

    public static void setSaved(MaktubHoliday holiday) {
        final SharedPreferences preferences = MaktubSkin.debugPreferences();
        if (preferences != null) {
            preferences.edit().putString("holiday", holiday == null ? null : holiday.name()).apply();
        }
        cached = null;
        for (Runnable listener : new ArrayList<>(listeners)) {
            listener.run();
        }
    }

    static void addListener(Runnable listener) {
        listeners.add(listener);
    }

    static void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private static MaktubHoliday today() {
        final Calendar calendar = Calendar.getInstance();
        int hijriMonth = 0, hijriDay = 0;
        try {
            final IslamicCalendar hijri = new IslamicCalendar();
            hijri.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            hijri.setTimeInMillis(calendar.getTimeInMillis());
            hijriMonth = hijri.get(IslamicCalendar.MONTH) + 1;
            hijriDay = hijri.get(IslamicCalendar.DAY_OF_MONTH);
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return forDate(calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH), hijriMonth, hijriDay);
    }

    /**
     * Months and days from 1. The day before each hayit is included: the local date can differ by one from the
     * calculated calendar, and the holiday is greeted the evening before.
     */
    static MaktubHoliday forDate(int month, int day, int hijriMonth, int hijriDay) {
        if (hijriMonth == 9 && hijriDay >= 29 || hijriMonth == 10 && hijriDay <= 3) {
            return RAMADAN;
        }
        if (hijriMonth == 12 && hijriDay >= 9 && hijriDay <= 13) {
            return QURBAN;
        }
        if (month == 12 && day >= 25 || month == 1 && day <= 7) {
            return NEW_YEAR;
        }
        if (month == 3 && day >= 19 && day <= 25) {
            return NAVROZ;
        }
        return NONE;
    }
}
