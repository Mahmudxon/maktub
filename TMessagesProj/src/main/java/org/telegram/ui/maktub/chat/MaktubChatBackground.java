package org.telegram.ui.maktub.chat;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The chat background of the design: flat in the default skin, a soft gradient in the other two.
 * It stands in for the stock default wallpaper only; a wallpaper or a chat theme picked by the user stays as it is.
 */
public final class MaktubChatBackground {

    private MaktubChatBackground() {}

    private static final Drawable[] cache = new Drawable[2];

    /** No wallpaper of the user's own is set for all chats. */
    public static boolean isUsed() {
        final Theme.ThemeInfo theme = Theme.getActiveTheme();
        return theme != null && theme.overrideWallpaper == null;
    }

    public static Drawable get(boolean dark) {
        final int i = dark ? 1 : 0;
        Drawable drawable = cache[i];
        if (drawable == null) {
            drawable = cache[i] = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                MaktubTokens.color(MaktubTokens.CHAT_TOP, dark),
                MaktubTokens.color(MaktubTokens.CHAT_MIDDLE, dark),
                MaktubTokens.color(MaktubTokens.CHAT_BOTTOM, dark)
            });
        }
        return drawable;
    }

    /** Behind dates, service messages, bot buttons and the side buttons of messages. */
    public static int serviceBackground(boolean dark) {
        final int bubble = MaktubTokens.color(MaktubTokens.BUBBLE_IN, dark);
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? bubble : ColorUtils.setAlphaComponent(bubble, 0x99);
    }

    /** The stock service text is white, for a wallpaper; here it is on a light surface by day. 0: not a service color. */
    public static int serviceForeground(int key, boolean dark) {
        if (key == Theme.key_chat_serviceText || key == Theme.key_chat_serviceIcon) {
            return MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark);
        }
        if (key == Theme.key_chat_serviceLink) {
            return MaktubTokens.color(MaktubTokens.TERTIARY, dark);
        }
        return 0;
    }
}
