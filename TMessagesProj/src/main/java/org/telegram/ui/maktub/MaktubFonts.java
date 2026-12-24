package org.telegram.ui.maktub;

import android.graphics.Typeface;
import android.os.Build;

import org.telegram.messenger.AndroidUtilities;

/** The system font (One UI Sans, MiSans, Google Sans / Roboto) in the weights the design uses. */
public final class MaktubFonts {

    private static final Typeface[] CACHE = new Typeface[10];

    private MaktubFonts() {
    }

    /** {@code weight} is 400, 500, 600 or 700. */
    public static synchronized Typeface weight(int weight) {
        final int index = Math.max(1, Math.min(9, weight / 100));
        if (CACHE[index] == null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                CACHE[index] = Typeface.create(Typeface.DEFAULT, index * 100, false);
            } else {
                CACHE[index] = index >= 7 ? Typeface.DEFAULT_BOLD : index >= 5 ? AndroidUtilities.bold() : Typeface.DEFAULT;
            }
        }
        return CACHE[index];
    }
}
