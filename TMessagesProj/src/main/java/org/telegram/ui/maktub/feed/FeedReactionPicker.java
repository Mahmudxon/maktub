package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;

import org.telegram.messenger.Emoji;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.List;

/** The quick reactions beside the heart. A finger that holds the heart can slide straight onto one of them. */
final class FeedReactionPicker extends LinearLayout {

    interface Listener {
        void onPicked(String emoji);
    }

    private final Listener listener;
    private int hovered = -1;

    FeedReactionPicker(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(HORIZONTAL);
        setPadding(dp(4), dp(4), dp(4), dp(4));
        setBackground(FeedStyle.glass(FeedStyle.actionRadius() + 4));
        setVisibility(GONE);
        setClipChildren(false);
        setClipToPadding(false);
    }

    void show(List<String> emojis, String mine) {
        removeAllViews();
        hovered = -1;
        for (int i = 0; i < emojis.size(); i++) {
            final String emoji = emojis.get(i);
            final Cell cell = new Cell(getContext(), emoji, FeedStyle.sameEmoji(emoji, mine));
            cell.setOnClickListener(v -> listener.onPicked(emoji));
            cell.setContentDescription(emoji);
            final LayoutParams params = new LayoutParams(dp(48), dp(48));
            if (i > 0) params.leftMargin = dp(2);
            addView(cell, params);
        }
        setVisibility(VISIBLE);
        animate().cancel();
        if (FeedStyle.reducedMotion()) {
            setAlpha(1f);
            setScaleX(1f);
            setScaleY(1f);
            return;
        }
        setAlpha(0f);
        setScaleX(0.8f);
        setScaleY(0.8f);
        final int width = dp(8) + emojis.size() * dp(48) + (emojis.size() - 1) * dp(2);
        setPivotX(width);
        setPivotY(dp(28));
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(new OvershootInterpolator(1.4f)).withEndAction(null).start();
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            child.setScaleX(0f);
            child.setScaleY(0f);
            child.animate().scaleX(1f).scaleY(1f).setStartDelay(30L * (getChildCount() - 1 - i)).setDuration(280).setInterpolator(new OvershootInterpolator(2f)).start();
        }
    }

    void hide() {
        if (getVisibility() != VISIBLE) return;
        animate().cancel();
        if (FeedStyle.reducedMotion()) {
            setVisibility(GONE);
            return;
        }
        animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(120).setInterpolator(null).withEndAction(() -> setVisibility(GONE)).start();
    }

    boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    /** The finger is over this point of the screen. */
    void hover(float rawX, float rawY) {
        final int[] location = new int[2];
        int now = -1;
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            child.getLocationOnScreen(location);
            if (rawX >= location[0] && rawX < location[0] + child.getWidth() && rawY >= location[1] - dp(28) && rawY < location[1] + child.getHeight() + dp(28)) now = i;
        }
        if (now == hovered) return;
        hovered = now;
        for (int i = 0; i < getChildCount(); i++) {
            final float scale = i == now ? 1.32f : 1f;
            getChildAt(i).animate().scaleX(scale).scaleY(scale).translationY(i == now ? -dp(8) : 0).setStartDelay(0).setDuration(140).start();
        }
        if (now >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    /** The finger is lifted; true when it was over a reaction. */
    boolean release() {
        if (hovered < 0 || hovered >= getChildCount()) return false;
        final String emoji = ((Cell) getChildAt(hovered)).emoji;
        hovered = -1;
        listener.onPicked(emoji);
        return true;
    }

    private static final class Cell extends View {
        final String emoji;
        private final String icon;
        private final Drawable drawable;
        private final boolean on;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Cell(Context context, String emoji, boolean on) {
            super(context);
            this.emoji = emoji;
            this.on = on;
            icon = FeedStyle.iconFor(emoji);
            drawable = icon == null ? Emoji.getEmojiDrawable(emoji) : null;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (on) {
                rect.set(0, 0, getWidth(), getHeight());
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(MaktubTokens.color(MaktubTokens.FILL, false));
                canvas.drawRoundRect(rect, dp(FeedStyle.actionRadius()), dp(FeedStyle.actionRadius()), paint);
            }
            final int size = dp(26), left = (getWidth() - size) / 2, top = (getHeight() - size) / 2;
            if (icon != null) {
                FeedStyle.drawIcon(canvas, icon, left, top, size, FeedStyle.TEXT, on && FeedStyle.fillable(icon), 1.8f, paint);
            } else if (drawable != null) {
                drawable.setBounds(left, top, left + size, top + size);
                drawable.draw(canvas);
            }
        }
    }
}
