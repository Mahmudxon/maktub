package org.telegram.ui.maktub.group;

import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;

import org.telegram.ui.ActionBar.MessageDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.chat.MaktubBubble;
import org.telegram.ui.maktub.chat.MaktubChatBackground;

import java.util.HashMap;

/** The messages of the admin log look like those of a chat: its background, bubbles, dates and service texts. */
public class MaktubLogResources implements Theme.ResourcesProvider {

    private final HashMap<String, Drawable> bubbles = new HashMap<>();
    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint button = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public Drawable getBackground() {
        return MaktubChatBackground.isUsed() ? MaktubChatBackground.get(isDark()) : Theme.getCachedWallpaper();
    }

    public boolean isBackgroundMotion() {
        return !MaktubChatBackground.isUsed() && Theme.isWallpaperMotion();
    }

    @Override
    public int getColor(int key) {
        if (MaktubChatBackground.isUsed()) {
            final int color = MaktubChatBackground.serviceForeground(key, isDark());
            if (color != 0) {
                return color;
            }
        }
        return Theme.getColor(key);
    }

    @Override
    public boolean hasGradientService() {
        return !MaktubChatBackground.isUsed() && Theme.hasGradientService();
    }

    @Override
    public Paint getPaint(String key) {
        final Paint shared = Theme.getThemePaint(key);
        if (!MaktubChatBackground.isUsed() || shared == null) {
            return shared;
        }
        if (Theme.key_paint_chatActionBackground.equals(key) || Theme.key_paint_chatActionBackgroundSelected.equals(key)) {
            background.setColor(MaktubChatBackground.serviceBackground(isDark()));
            return background;
        } else if (Theme.key_paint_chatActionText.equals(key)) {
            return service(text, shared, Theme.key_chat_serviceText);
        } else if (Theme.key_paint_chatBotButton.equals(key)) {
            return service(button, shared, Theme.key_chat_serviceLink);
        }
        return shared;
    }

    private Paint service(TextPaint paint, Paint shared, int colorKey) {
        paint.setTextSize(shared.getTextSize());
        paint.setTypeface(shared.getTypeface());
        paint.setColor(getColor(colorKey));
        paint.linkColor = getColor(Theme.key_chat_serviceLink);
        return paint;
    }

    @Override
    public Drawable getDrawable(String key) {
        if (key == null || !key.startsWith("drawableMsg")) {
            return null;
        }
        Drawable bubble = bubbles.get(key);
        if (bubble == null) {
            final boolean selected = Theme.key_drawable_msgInSelected.equals(key) || Theme.key_drawable_msgInMediaSelected.equals(key);
            final boolean media = Theme.key_drawable_msgInMedia.equals(key) || Theme.key_drawable_msgInMediaSelected.equals(key);
            if (!selected && !media && !Theme.key_drawable_msgIn.equals(key)) {
                return null; // the log has no messages on the right
            }
            bubbles.put(key, bubble = new MaktubBubble(media ? MessageDrawable.TYPE_MEDIA : MessageDrawable.TYPE_TEXT, false, selected, this));
        }
        return bubble;
    }
}
