package org.telegram.ui.maktub.feed;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.text.DecimalFormat;
import java.util.Calendar;

/** Short numbers and times as the design writes them: "1,2 ming", "2 soat oldin". */
final class FeedFormat {

    static String count(int value) {
        if (value < 1000) return Integer.toString(value);
        final DecimalFormat format = new DecimalFormat("#.#");
        format.setRoundingMode(java.math.RoundingMode.DOWN);
        if (value < 1000000) return LocaleController.formatString(R.string.MaktubFeedThousands, format.format(value / 1000d));
        return LocaleController.formatString(R.string.MaktubFeedMillions, format.format(value / 1000000d));
    }

    /** Empty for nothing: a button without a number shows only its icon. */
    static String countOrEmpty(int value) {
        return value <= 0 ? "" : count(value);
    }

    static String ago(int date) {
        final long now = System.currentTimeMillis(), then = date * 1000L;
        final long minutes = Math.max(0, (now - then) / 60000);
        if (minutes < 1) return LocaleController.getString(R.string.MaktubFeedJustNow);
        if (minutes < 60) return LocaleController.formatString(R.string.MaktubFeedMinutesAgo, (int) minutes);
        final Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        if (then >= today.getTimeInMillis()) return LocaleController.formatString(R.string.MaktubFeedHoursAgo, (int) (minutes / 60));
        today.add(Calendar.DAY_OF_YEAR, -1);
        if (then >= today.getTimeInMillis()) return LocaleController.getString(R.string.MaktubFeedYesterday);
        return LocaleController.formatDateChat(date, true);
    }

    private FeedFormat() {}
}
