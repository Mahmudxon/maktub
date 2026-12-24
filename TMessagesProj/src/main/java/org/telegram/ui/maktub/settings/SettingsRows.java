package org.telegram.ui.maktub.settings;

import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.maktub.MaktubSkin;

/** Puts the line icons of the design on Telegram's own {@link TextCell}. */
public final class SettingsRows {

    private SettingsRows() {
    }

    /** A row with its current value. The cell colors the icon. */
    public static void value(TextCell cell, CharSequence title, CharSequence value, String icon, boolean animated, boolean divider) {
        cell.setTextAndValueAndIcon(title, value, animated, 0, divider);
        icon(cell, icon);
    }

    public static void text(TextCell cell, CharSequence title, String icon, boolean divider) {
        cell.setTextAndIcon(title, 0, divider);
        icon(cell, icon);
    }

    /** After the cell has been filled: only the picture changes. */
    public static void icon(TextCell cell, String icon) {
        cell.getImageView().setImageDrawable(SettingsIcons.create(icon, MaktubSkin.current() == MaktubSkin.DEFAULT ? 22 : 24, 0xFFFFFFFF));
    }
}
