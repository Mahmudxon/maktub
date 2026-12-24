package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Badge, title and explanation centred over the sheet. When a small screen or a keyboard leaves little room the badge shrinks and
 * then disappears, after that the text gets smaller and moves together. The rest is up to {@link EntryScrollView}.
 */
public class EntryHeroView extends ViewGroup {

    private final View badge;
    private final TextView title;
    private final TextView subtitle;
    private final boolean welcome;
    private final int subtitlePadding;
    private boolean compact;
    private boolean measuring;

    public EntryHeroView(Context context, View badge, TextView title, TextView subtitle, boolean welcome) {
        super(context);
        this.badge = badge;
        this.title = title;
        this.subtitle = subtitle;
        this.welcome = welcome;
        applyText();
        subtitlePadding = subtitle.getPaddingLeft();
        title.setPadding(0, 0, 0, 0);
        title.setGravity(Gravity.CENTER);
        subtitle.setGravity(Gravity.CENTER);
        addView(badge);
        addView(title);
        addView(subtitle);
    }

    public static View badge(Context context, android.graphics.drawable.Drawable drawable) {
        final ImageView view = new ImageView(context);
        view.setImageDrawable(drawable);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private void applyText() {
        if (welcome) {
            EntryStyle.text(title, compact ? 26 : EntryStyle.pick(36, 34, 30), compact ? 32 : EntryStyle.pick(42, 42, 38), EntryStyle.pick(600, 700, 500), EntryStyle.pick(-.8f, -.6f, -.4f));
            EntryStyle.text(subtitle, compact ? 15 : EntryStyle.pick(16, 16, 15), compact ? 21 : EntryStyle.pick(24, 23, 22), 400, 0);
        } else {
            EntryStyle.text(title, compact ? 22 : EntryStyle.pick(26, 30, 28), compact ? 28 : EntryStyle.pick(32, 38, 36), EntryStyle.pick(600, 700, 500), EntryStyle.pick(-.4f, -.5f, -.3f));
            EntryStyle.text(subtitle, compact ? 14 : EntryStyle.pick(15, 16, 15), compact ? 20 : EntryStyle.pick(22, 23, 22), 400, 0);
        }
    }

    private int badgeSize() {
        if (badge instanceof ImageView && ((ImageView) badge).getDrawable() != null) {
            return ((ImageView) badge).getDrawable().getIntrinsicWidth();
        }
        return dp(96);
    }

    private int badgeGap() {
        return dp(welcome ? 28 : 24);
    }

    private int titleGap() {
        return subtitle.getVisibility() == GONE ? 0 : compact ? dp(6) : dp(welcome ? EntryStyle.pick(12, 10, 10) : EntryStyle.pick(8, 10, 10));
    }

    private int top() {
        return welcome ? dp(8) : dp(EntryStyle.barHeight() + (compact ? 0 : 8));
    }

    private int bottom() {
        return dp(welcome || compact ? 16 : 24);
    }

    private int textHeight() {
        return title.getMeasuredHeight() + titleGap() + (subtitle.getVisibility() == GONE ? 0 : subtitle.getMeasuredHeight());
    }

    /** Measures the texts and returns the least height they need. */
    private int measureText(int inner, boolean compact) {
        if (this.compact != compact) {
            this.compact = compact;
            applyText();
        }
        final int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        title.measure(MeasureSpec.makeMeasureSpec(Math.min(inner, dp(480)), MeasureSpec.AT_MOST), unspecified);
        if (subtitle.getVisibility() != GONE) {
            final int width = Math.min(inner, dp(welcome ? 316 : 340));
            // the margins the text brought from its old place are only affordable on a wide screen
            final int padding = compact || inner < dp(300) ? 0 : subtitlePadding;
            if (subtitle.getPaddingLeft() != padding) {
                subtitle.setPadding(padding, subtitle.getPaddingTop(), padding, subtitle.getPaddingBottom());
            }
            subtitle.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), unspecified);
        }
        return top() + textHeight() + bottom();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int inner = Math.max(0, width - dp(48));
        final int size = badgeSize();
        badge.measure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
        int height;
        measuring = true;
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) {
            height = MeasureSpec.getSize(heightMeasureSpec);
            if (measureText(inner, false) > height) {
                measureText(inner, true);
            }
        } else {
            height = measureText(inner, true);
        }
        measuring = false;
        setMeasuredDimension(width, height);
    }

    @Override
    public void requestLayout() {
        // changing the text size while measuring must not start another pass
        if (!measuring) {
            super.requestLayout();
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        final int width = r - l, height = b - t;
        final int size = badgeSize();
        final int room = height - top() - bottom() - textHeight() - badgeGap();
        final float scale = Math.min(1f, room / (float) size);
        final boolean visible = scale >= .45f;
        badge.setVisibility(visible ? VISIBLE : INVISIBLE);
        final int content = textHeight() + (visible ? Math.round(size * scale) + badgeGap() : 0);
        int y = top() + Math.max(0, (height - top() - bottom() - content) / 2);
        if (visible) {
            final int x = (width - size) / 2;
            badge.setPivotX(size / 2f);
            badge.setPivotY(0);
            badge.setScaleX(scale);
            badge.setScaleY(scale);
            badge.layout(x, y, x + size, y + size);
            y += Math.round(size * scale) + badgeGap();
        } else {
            badge.layout(0, 0, 0, 0);
        }
        title.layout((width - title.getMeasuredWidth()) / 2, y, (width + title.getMeasuredWidth()) / 2, y + title.getMeasuredHeight());
        y += title.getMeasuredHeight() + titleGap();
        if (subtitle.getVisibility() != GONE) {
            subtitle.layout((width - subtitle.getMeasuredWidth()) / 2, y, (width + subtitle.getMeasuredWidth()) / 2, y + subtitle.getMeasuredHeight());
        }
    }
}
