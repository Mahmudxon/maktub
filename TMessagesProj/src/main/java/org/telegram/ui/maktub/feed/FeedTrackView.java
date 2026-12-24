package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.Components.LayoutHelper;

/** What a disc plays: title, performer, a line to seek on, elapsed and total time. */
@SuppressLint("ViewConstructor")
final class FeedTrackView extends LinearLayout {

    private final TextView title, performer, elapsed, total;
    private final Line line;
    private FeedAudio audio;

    FeedTrackView(Context context, int account) {
        super(context);
        setOrientation(VERTICAL);
        title = text(context, 21, FeedStyle.TEXT);
        title.setTypeface(FeedStyle.title());
        addView(title);
        performer = text(context, 15, FeedStyle.TEXT_META);
        addView(performer, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 2, 0, 0));
        line = new Line(context);
        addView(line, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, -8, 4, -8, 0));
        final FrameLayout times = new FrameLayout(context);
        elapsed = text(context, 12, FeedStyle.TEXT_META);
        times.addView(elapsed, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, android.view.Gravity.LEFT));
        total = text(context, 12, FeedStyle.TEXT_META);
        times.addView(total, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, android.view.Gravity.RIGHT));
        // The line's touch area is higher than the line.
        addView(times, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, -8, 0, 0));
        FeedAudio.listen(this, account, this::refresh);
    }

    private static TextView text(Context context, int size, int color) {
        final TextView view = new TextView(context);
        view.setTypeface(FeedStyle.regular());
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setFontFeatureSettings("tnum");
        return view;
    }

    /** {@code keepLine}: another file of the post has a performer, so the line stays and nothing moves between the two. */
    void bind(FeedAudio audio, boolean keepLine) {
        if (this.audio == audio) return;
        this.audio = audio;
        if (audio == null) return;
        title.setText(audio.title);
        performer.setText(audio.performer);
        performer.setVisibility(audio.performer.isEmpty() ? keepLine ? INVISIBLE : GONE : VISIBLE);
        total.setText(AndroidUtilities.formatShortDuration(audio.duration));
        line.dragging = false;
        refresh();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
    }

    private void refresh() {
        if (audio == null) return;
        if (!line.dragging) line.progress = audio.progress();
        final String time = AndroidUtilities.formatShortDuration((int) (line.progress * audio.duration));
        if (!time.contentEquals(elapsed.getText())) {
            elapsed.setText(time);
            line.setContentDescription(getString(R.string.MaktubFeedPosition) + ": " + time + " / " + total.getText());
        }
        line.invalidate();
    }

    /** Drag along it to seek. A finger that goes up or down instead gives the page its scroll back. */
    private final class Line extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int slop;
        private float progress, thumb, downX, downY;
        private boolean touched, dragging;

        Line(Context context) {
            super(context);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float side = dp(8), y = getHeight() / 2f, half = dp(2), width = getWidth() - side * 2, x = side + width * progress;
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(0x47);
            canvas.drawRoundRect(side, y - half, getWidth() - side, y + half, half, half, paint);
            paint.setAlpha(0xFF);
            final boolean live = audio != null && audio.isCurrent();
            if (live) canvas.drawRoundRect(side, y - half, Math.max(x, side + half * 2), y + half, half, half, paint);
            final float wanted = !live ? 0f : dragging ? dp(8) : dp(5);
            thumb = FeedStyle.reducedMotion() || Math.abs(wanted - thumb) < 0.5f ? wanted : thumb + (wanted - thumb) * 0.35f;
            if (thumb > 0) canvas.drawCircle(x, y, thumb, paint);
            if (thumb != wanted) postInvalidateOnAnimation();
        }

        private void follow(float x) {
            progress = Math.max(0f, Math.min(1f, (x - dp(8)) / Math.max(1f, getWidth() - dp(16))));
            refresh();
        }

        @Override
        @SuppressLint("ClickableViewAccessibility")
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // Nothing to seek in until the file plays.
                    if (audio == null || !audio.isCurrent() || audio.isLoading()) return false;
                    touched = true;
                    downX = event.getX();
                    downY = event.getY();
                    // The tabs, the pages and the way back all listen for the same movement.
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    if (!touched) return false;
                    final float dx = Math.abs(event.getX() - downX), dy = Math.abs(event.getY() - downY);
                    if (!dragging && dy > slop && dy > dx) {
                        touched = false;
                        getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    }
                    if (!dragging && dx > slop / 2f) {
                        dragging = true;
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    }
                    if (dragging) follow(event.getX());
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (touched) {
                        follow(event.getX());
                        audio.seek(progress);
                    }
                case MotionEvent.ACTION_CANCEL:
                    touched = dragging = false;
                    refresh();
                    return true;
            }
            return true;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.SeekBar");
            if (audio == null || !audio.isCurrent()) return;
            info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_PERCENT, 0, 100, progress * 100));
            info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        }

        @Override
        public boolean performAccessibilityAction(int action, Bundle arguments) {
            final boolean forward = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
            if (!forward && action != AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD || audio == null || !audio.isCurrent()) return super.performAccessibilityAction(action, arguments);
            audio.seek(Math.max(0f, Math.min(1f, audio.progress() + (forward ? 0.05f : -0.05f))));
            refresh();
            return true;
        }
    }
}
