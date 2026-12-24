package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.TextPaint;
import android.view.View;

import org.telegram.messenger.ImageReceiver;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.Locale;

/** A round avatar: the peer's picture, or initials in one of the design's tones. */
final class FeedAvatarView extends View {

    private final ImageReceiver image = new ImageReceiver(this);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private boolean plain, story;
    private String initials = "";

    FeedAvatarView(Context context) {
        super(context);
        text.setTypeface(FeedStyle.semibold());
        text.setTextAlign(Paint.Align.CENTER);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(dp(2));
    }

    /** {@code themed}: over a picture, where its tones follow day and night; text pages use the day's. */
    void set(TLObject peer, String name, int tone, boolean story, boolean themed) {
        this.story = story;
        plain = peer == null;
        final boolean dark = themed && Theme.isCurrentThemeDark();
        paint.setColor(MaktubTokens.avatarBackground(tone, dark));
        text.setColor(MaktubTokens.avatarText(tone, dark));
        initials = initials(name);
        if (plain) {
            image.clearImage();
        } else {
            final AvatarDrawable placeholder = new AvatarDrawable();
            placeholder.setInfo(peer);
            image.setForUserOrChat(peer, placeholder);
        }
        invalidate();
    }

    private static String initials(String name) {
        if (name == null) return "";
        final StringBuilder result = new StringBuilder();
        for (String word : name.trim().split("\\s+")) {
            if (word.isEmpty() || result.length() >= 2) continue;
            final int first = word.codePointAt(0);
            if (Character.isLetterOrDigit(first)) result.appendCodePoint(first);
        }
        return result.toString().toUpperCase(Locale.ROOT);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        image.onAttachedToWindow();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        image.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth(), h = getHeight(), inset = story ? dp(3.5f) : 0;
        if (plain) {
            canvas.drawCircle(w / 2, h / 2, w / 2 - inset, paint);
            text.setTextSize(h * (initials.length() > 1 ? 0.34f : 0.38f));
            canvas.drawText(initials, w / 2, h / 2 - (text.ascent() + text.descent()) / 2, text);
        } else {
            image.setRoundRadius((int) (w / 2 - inset));
            image.setImageCoords(inset, inset, w - inset * 2, h - inset * 2);
            image.draw(canvas);
        }
        if (story) {
            if (ring.getShader() == null) ring.setShader(new LinearGradient(0, 0, w, h, 0xFF7DB0FF, 0xFF2EE6C5, Shader.TileMode.CLAMP));
            canvas.drawCircle(w / 2, h / 2, w / 2 - dp(1), ring);
        }
    }
}
