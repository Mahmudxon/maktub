package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Heading over a group of rows: a letter, a day. */
public class EntryLetterCell extends TextView implements Theme.Colorable {

    public EntryLetterCell(Context context) {
        super(context);
        EntryStyle.text(this, EntryStyle.pick(14, 14, 13), EntryStyle.pick(20, 20, 18), EntryStyle.pick(700, 600, 600), 0);
        setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        final int side = dp(EntryStyle.pick(20, 20, 16));
        setPadding(side, dp(EntryStyle.pick(10, 14, 14)), side, dp(EntryStyle.pick(4, 8, 8)));
        updateColors();
    }

    private boolean day;

    /** A day of the call list is quieter than a letter of the contacts. */
    public EntryLetterCell asDay() {
        day = true;
        if (MaktubSkin.current() == MaktubSkin.DEFAULT) {
            EntryStyle.text(this, 14, 20, 600, 0);
            setPadding(getPaddingLeft(), dp(12), getPaddingRight(), dp(4));
        }
        updateColors();
        return this;
    }

    @Override
    public void updateColors() {
        setTextColor(MaktubTokens.color(!day && MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.TERTIARY : MaktubTokens.ON_SURFACE_VARIANT));
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlueHeader);
    }
}
