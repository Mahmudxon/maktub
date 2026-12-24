package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.NotificationCenter;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;

/** The post this one answers, small, above its words. Its height is set once and does not follow what arrives later. */
@SuppressLint("ViewConstructor")
final class FeedReplyCard extends LinearLayout {

    private static final int PAD = 10, NAME = 18, GAP = 3, LINE = 19, THUMB = 44, MAX_TEXT = 300;
    private static final String PICTURE = "M4.500 5.500h15v13h-15zM4.500 15.500l4-4 4 4 2.500-2.500 4.500 4.500M15 9.200v0.200";
    private static final String NOTE = "M9 17.500V6l10-2v11.500M9 17.500a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0zM19 15.500a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0z";
    private static final String MIC = "M12 3.500a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0v-5a3 3 0 0 0-3-3zM5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3";

    private final TextView name;
    private final AnimatedEmojiSpan.TextViewEmojis text;
    private final Thumb thumb;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private FeedReply reply;

    FeedReplyCard(Context context) {
        super(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(16), 0, dp(PAD), 0);
        setBackground(FeedStyle.pressable(FeedStyle.glass(FeedStyle.buttonRadius()), 0x33FFFFFF, FeedStyle.buttonRadius()));
        setWillNotDraw(false);
        ScaleStateListAnimator.apply(this, 0.03f, 1.2f);
        final LinearLayout words = new LinearLayout(context);
        words.setOrientation(VERTICAL);
        name = new TextView(context);
        name.setTypeface(FeedStyle.semibold());
        name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        name.setTextColor(FeedStyle.TEXT);
        name.setIncludeFontPadding(false);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.setSingleLine();
        name.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, NAME));
        text = new AnimatedEmojiSpan.TextViewEmojis(context);
        text.setTypeface(FeedStyle.regular());
        text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        text.setTextColor(FeedStyle.TEXT_META);
        text.setIncludeFontPadding(false);
        text.setEllipsize(TextUtils.TruncateAt.END);
        final Paint.FontMetrics metrics = text.getPaint().getFontMetrics();
        text.setLineSpacing(Math.max(0, dp(LINE) - (metrics.descent - metrics.ascent)), 1f);
        NotificationCenter.listenEmojiLoading(text);
        words.addView(text, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, GAP, 0, 0));
        addView(words, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        thumb = new Thumb(context);
        addView(thumb, LayoutHelper.createLinear(THUMB, THUMB, 0f, Gravity.CENTER_VERTICAL, 10, 0, 0, 0));
    }

    /** Fills the card and returns the height it needs with at most this many lines of text. */
    int fit(FeedReply reply, int width, int lines) {
        bind(reply, lines);
        if (reply.state == FeedReply.WAITING) return dp(2 * PAD + NAME + GAP) + lines * dp(LINE);
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        final int shown = text.getVisibility() == GONE ? 0 : Math.max(1, Math.min(lines, text.getLineCount()));
        return Math.max(dp(2 * PAD + NAME) + (shown == 0 ? 0 : dp(GAP) + shown * dp(LINE)), thumb.getVisibility() == GONE ? 0 : dp(2 * PAD + THUMB));
    }

    void bind(FeedReply reply, int lines) {
        this.reply = reply;
        // Nothing came: the place stays empty until the page is out of sight.
        final boolean gone = reply.state == FeedReply.GONE;
        setAlpha(gone ? 0f : 1f);
        setClickable(!gone);
        setImportantForAccessibility(gone ? IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : IMPORTANT_FOR_ACCESSIBILITY_YES);
        if (gone) return;
        name.setText(reply.name);
        name.setVisibility(reply.name.isEmpty() ? GONE : VISIBLE);
        final int end = reply.text.length() <= MAX_TEXT ? reply.text.length() : Character.isLowSurrogate(reply.text.charAt(MAX_TEXT)) ? MAX_TEXT - 1 : MAX_TEXT;
        // As in a headline: no colours or bold in so small a text, and what is under a spoiler stays there.
        CharSequence words = FeedText.flat(FeedText.style(reply.text, reply.entities, 0, end, text.getPaint(), true));
        if (reply.quote && words.length() > 0) words = TextUtils.concat("“", words, "”");
        text.setMaxLines(lines);
        text.setText(words);
        text.setVisibility(words.length() == 0 && reply.state == FeedReply.READY ? GONE : VISIBLE);
        thumb.set(reply);
        setContentDescription(reply.name + ". " + words);
        invalidate();
    }

    void unbind() {
        reply = null;
        thumb.image.clearImage();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setColor(FeedStyle.TEXT);
        canvas.drawRoundRect(dp(7), dp(PAD), dp(10), getHeight() - dp(PAD), dp(1.5f), dp(1.5f), paint);
        if (reply == null || reply.state != FeedReply.WAITING || !reply.text.isEmpty()) return;
        // Two quiet bars where the text will be.
        paint.setColor(0x2EFFFFFF);
        final float left = dp(16), top = dp(PAD + NAME + GAP + 4), width = getWidth() - left - dp(PAD);
        for (int i = 0; i < 2; i++) {
            final float y = top + i * dp(LINE);
            if (y + dp(10) > getHeight() - dp(PAD) + dp(4)) break;
            canvas.drawRoundRect(left, y, left + width * (i == 0 ? 0.9f : 0.55f), y + dp(10), dp(5), dp(5), paint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }

    /** The original's picture or cover; an icon when there is none to show. */
    private static final class Thumb extends View {

        private final ImageReceiver image = new ImageReceiver(this);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int kind;
        private boolean picture;

        Thumb(Context context) {
            super(context);
            image.setRoundRadius(dp(8));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(FeedReply reply) {
            kind = reply.kind;
            picture = reply.thumb != null;
            setVisibility(kind == FeedReply.TEXT ? GONE : VISIBLE);
            if (picture) image.setImage(reply.thumb, "44_44", null, null, null, 0, "jpg", reply.parent, 0);
            else image.clearImage();
            invalidate();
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
            final int w = getWidth(), h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x29FFFFFF);
            canvas.drawRoundRect(0, 0, w, h, dp(8), dp(8), paint);
            if (picture) {
                image.setImageCoords(0, 0, w, h);
                image.draw(canvas);
            }
            if (picture && kind != FeedReply.VIDEO) return;
            if (picture) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x80000000);
                canvas.drawCircle(w / 2f, h / 2f, dp(12), paint);
            }
            final String icon = kind == FeedReply.PHOTO ? PICTURE : kind == FeedReply.VIDEO ? FeedStyle.PLAY : kind == FeedReply.MUSIC ? NOTE : MIC;
            final float size = dp(picture ? 16 : 22);
            FeedStyle.drawIcon(canvas, icon, (w - size) / 2f, (h - size) / 2f, size, FeedStyle.TEXT, kind == FeedReply.VIDEO, 1.8f, paint);
        }
    }
}
