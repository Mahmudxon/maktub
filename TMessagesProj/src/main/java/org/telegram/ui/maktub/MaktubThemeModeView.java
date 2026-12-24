package org.telegram.ui.maktub;

import android.graphics.Path;
import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

import java.util.HashSet;

/**
 * "Rang mavzusi" of the Chat settings: system, day or night. The default skin has a switch of three, its thumb follows a tap
 * or a finger; One UI and HyperOS have three small pictures of a chat.
 */
@SuppressLint("ViewConstructor")
public class MaktubThemeModeView extends ViewGroup implements Theme.Colorable {

    private static final int MARGIN_X = 14;
    private static final int MARGIN_Y = 12;
    private static final int HEIGHT = 52;
    private static final int PADDING = 4;

    private static final int PICTURE_WIDTH = 84;
    private static final int PICTURE_HEIGHT = 118;

    private final boolean pictures = MaktubSkin.current() != MaktubSkin.DEFAULT;

    /** In the order of {@link Theme#THEME_MODE_SYSTEM}, DAY, NIGHT. */
    private final Option[] options;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int touchSlop;

    private int mode;
    private float position;
    private ValueAnimator animator;
    private float downX;
    private float downY;
    private float downPosition;
    private boolean dragging;

    public MaktubThemeModeView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClipChildren(false); // the mark of the chosen picture sticks out
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        final int[] titles = {R.string.MaktubThemeSystem, R.string.MaktubThemeDay, R.string.MaktubThemeNight};
        options = new Option[titles.length];
        for (int i = 0; i < titles.length; i++) {
            final int index = i;
            options[i] = pictures ? new Picture(context, getString(titles[i]), i) : new Option(context, getString(titles[i]));
            options[i].setOnClickListener(v -> pick(index));
            addView(options[i]);
        }
        update();
    }

    /** Shows the mode that is on now. */
    public void update() {
        final int current = Theme.getThemeMode();
        if (current != mode || animator == null && !dragging && position != current) {
            select(current, false);
        }
    }

    private void pick(int index) {
        if (index == Theme.getThemeMode()) {
            select(index, true);
            return;
        }
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        // the reveal takes a picture of the old theme first: the thumb stands in its new place on both sides of the edge
        select(index, false);
        Theme.setThemeMode(index, options[index]);
        updateColors();
    }

    private void select(int index, boolean animated) {
        mode = index;
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (animated && position != index) {
            animator = ValueAnimator.ofFloat(position, index);
            animator.setDuration(220);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(a -> setPosition((float) a.getAnimatedValue()));
            animator.start();
        } else {
            setPosition(index);
        }
        for (int i = 0; i < options.length; i++) {
            options[i].setSelected(i == index);
        }
    }

    private void setPosition(float value) {
        position = value;
        invalidate();
        for (Option option : options) {
            option.invalidate();
        }
    }

    private float optionWidth() {
        return (getWidth() - dp(2 * (MARGIN_X + PADDING))) / (float) options.length;
    }

    /** From the left edge of the segment: options go from right to left in RTL. */
    private float thumbLeft() {
        final float at = isRtl() ? options.length - 1 - position : position;
        return dp(MARGIN_X + PADDING) + at * optionWidth();
    }

    private static boolean isRtl() {
        return org.telegram.messenger.LocaleController.isRTL;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        if (pictures) {
            final int option = dp(PICTURE_HEIGHT + (MaktubSkin.isOneUi() ? 10 + 20 + 10 + 22 : 8 + 10 + 20));
            setMeasuredDimension(width, option + dp(MaktubSkin.isOneUi() ? 20 + 18 : 16 + 16));
            final int w = (width - dp(12 + 12 + 8 + 8)) / options.length;
            for (Option o : options) {
                o.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(option, MeasureSpec.EXACTLY));
            }
            return;
        }
        setMeasuredDimension(width, dp(HEIGHT + 2 * MARGIN_Y));
        final int w = (width - dp(2 * (MARGIN_X + PADDING))) / options.length;
        for (Option option : options) {
            option.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(HEIGHT), MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        if (pictures) {
            for (int i = 0; i < options.length; i++) {
                final int w = options[i].getMeasuredWidth(), x = dp(12) + (isRtl() ? options.length - 1 - i : i) * (w + dp(8)), y = dp(MaktubSkin.isOneUi() ? 20 : 16);
                options[i].layout(x, y, x + w, y + options[i].getMeasuredHeight());
            }
            return;
        }
        for (int i = 0; i < options.length; i++) {
            final int x = dp(MARGIN_X + PADDING) + (isRtl() ? options.length - 1 - i : i) * options[i].getMeasuredWidth();
            options[i].layout(x, dp(MARGIN_Y), x + options[i].getMeasuredWidth(), dp(MARGIN_Y + HEIGHT));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pictures) {
            return;
        }
        rect.set(dp(MARGIN_X), dp(MARGIN_Y), getWidth() - dp(MARGIN_X), dp(MARGIN_Y + HEIGHT));
        paint.setColor(MaktubTokens.color(MaktubTokens.FIELD));
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint);

        final float left = thumbLeft();
        rect.set(left, dp(MARGIN_Y + PADDING), left + optionWidth(), dp(MARGIN_Y + HEIGHT - PADDING));
        paint.setColor(MaktubTokens.color(MaktubTokens.FILL));
        paint.setShadowLayer(dpf2(2), 0, dpf2(1), 0x4D000C1E);
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint);
        paint.clearShadowLayer();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            downPosition = position;
            dragging = false;
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            return startDrag(e);
        }
        return false;
    }

    private boolean startDrag(MotionEvent e) {
        if (pictures) {
            return false;
        }
        final float dx = Math.abs(e.getX() - downX);
        if (!dragging && dx > touchSlop && dx > Math.abs(e.getY() - downY)) {
            dragging = true;
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return dragging;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return !pictures;
            case MotionEvent.ACTION_MOVE:
                if (startDrag(e)) {
                    final float shift = (e.getX() - downX) / optionWidth();
                    setPosition(Math.max(0, Math.min(options.length - 1, downPosition + (isRtl() ? -shift : shift))));
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    pick(Math.round(position));
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    select(mode, true);
                }
                return true;
        }
        return false;
    }

    @Override
    public void updateColors() {
        update();
        invalidate();
        for (Option option : options) {
            option.invalidate();
        }
    }

    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhite);
    }

    /** A label drawn twice: in the color of the thumb where the thumb covers it. */
    private class Option extends View {

        protected final String text;
        protected final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

        Option(Context context, String text) {
            super(context);
            this.text = text;
            textPaint.setTypeface(MaktubFonts.weight(600));
            textPaint.setTextSize(dp(14));
            setContentDescription(text);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final CharSequence label = TextUtils.ellipsize(text, textPaint, getWidth() - dp(8), TextUtils.TruncateAt.END);
            final float x = (getWidth() - textPaint.measureText(label, 0, label.length())) / 2f;
            final float y = getHeight() / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
            final float from = thumbLeft() - getLeft();
            final float to = from + optionWidth();
            draw(canvas, label, x, y, 0, from, MaktubTokens.ON_SURFACE_VARIANT);
            draw(canvas, label, x, y, from, to, MaktubTokens.ON_FILL);
            draw(canvas, label, x, y, to, getWidth(), MaktubTokens.ON_SURFACE_VARIANT);
        }

        private void draw(Canvas canvas, CharSequence label, float x, float y, float from, float to, int token) {
            from = Math.max(0, from);
            to = Math.min(getWidth(), to);
            if (to <= from) {
                return;
            }
            canvas.save();
            canvas.clipRect(from, 0, to, getHeight());
            textPaint.setColor(MaktubTokens.color(token));
            canvas.drawText(label, 0, label.length(), x, y, textPaint);
            canvas.restore();
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.RadioButton");
            info.setCheckable(true);
            info.setChecked(isSelected());
        }
    }

    /** A small chat in the colors of the mode, its name under it and the mark of the chosen one. */
    private class Picture extends Option {

        private final int index;
        private final Path clip = new Path();
        private final Path check = new Path();

        Picture(Context context, String text, int index) {
            super(context, text);
            this.index = index;
            textPaint.setTypeface(MaktubFonts.weight(500));
            textPaint.setTextSize(dp(MaktubSkin.isOneUi() ? 15 : 14));
        }

        private void bar(Canvas canvas, float x, float y, float w, float h, int color) {
            paint.setColor(color);
            rect.set(dpf2(x), dpf2(y), dpf2(x + w), dpf2(y + h));
            canvas.drawRoundRect(rect, dpf2(h / 2f), dpf2(h / 2f), paint);
        }

        private void drawChat(Canvas canvas, boolean dark) {
            paint.setColor(dark ? 0xFF0D121B : 0xFFDCE4F1);
            canvas.drawRect(0, 0, dpf2(PICTURE_WIDTH), dpf2(PICTURE_HEIGHT), paint);
            final int incoming = dark ? 0xFF2E3037 : 0xFFFFFFFF, outgoing = 0xFF0A62EE;
            bar(canvas, 10, 14, 34, 7, dark ? 0xFFA9A9B0 : 0xFF6C7480);
            bar(canvas, 8, 34, 46, 18, incoming);
            bar(canvas, 30, 58, 46, 18, outgoing);
            bar(canvas, 8, 96, 50, 14, incoming);
            bar(canvas, 62, 96, 14, 14, outgoing);
        }

        /** The ring and the mark of the chosen picture in HyperOS. */
        private void drawFrame(Canvas canvas, float cx, float top, float w, float h) {
            paint.setStrokeWidth(dpf2(2));
            paint.setColor(MaktubTokens.color(MaktubTokens.FILL));
            rect.set(cx - w / 2f - dpf2(3), top - dpf2(3), cx + w / 2f + dpf2(3), top + h + dpf2(3));
            canvas.drawRoundRect(rect, dpf2(17), dpf2(17), paint);
            paint.setStyle(Paint.Style.FILL);
            final float mx = cx + w / 2f - dpf2(4), my = top + dpf2(4);
            canvas.drawCircle(mx, my, dpf2(11), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpf2(1.5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(MaktubTokens.color(MaktubTokens.ON_FILL));
            check.rewind();
            check.moveTo(mx - dpf2(4.1f), my + dpf2(0.3f));
            check.lineTo(mx - dpf2(1.5f), my + dpf2(2.9f));
            check.lineTo(mx + dpf2(4.1f), my - dpf2(2.6f));
            canvas.drawPath(check, paint);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final boolean oneUi = MaktubSkin.isOneUi(), chosen = isSelected();
            final float cx = getWidth() / 2f, top = dpf2(oneUi ? 0 : 4), radius = dpf2(oneUi ? 18 : 14);
            final float w = dpf2(PICTURE_WIDTH), h = dpf2(PICTURE_HEIGHT);

            paint.setStyle(Paint.Style.FILL);
            canvas.save();
            // a narrow screen with large sizes: the picture gets smaller, not the room between the three
            final float scale = Math.min(1f, getWidth() / (float) dp(PICTURE_WIDTH + 8));
            canvas.scale(scale, scale, cx, top + h / 2f);
            canvas.save();
            canvas.translate(cx - w / 2f, top);
            clip.rewind();
            rect.set(0, 0, w, h);
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            drawChat(canvas, index == Theme.THEME_MODE_NIGHT);
            if (index == Theme.THEME_MODE_SYSTEM) {
                // night under the diagonal
                clip.rewind();
                clip.moveTo(w, 0);
                clip.lineTo(w, h);
                clip.lineTo(0, h);
                clip.close();
                canvas.clipPath(clip);
                drawChat(canvas, true);
            }
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpf2(1));
            paint.setColor(MaktubTokens.color(MaktubTokens.OUTLINE_VARIANT));
            rect.set(0, 0, w, h);
            rect.inset(-dpf2(0.5f), -dpf2(0.5f));
            canvas.drawRoundRect(rect, radius, radius, paint);
            canvas.restore();
            if (chosen && !oneUi) {
                drawFrame(canvas, cx, top, w, h);
            }
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE);

            final CharSequence label = TextUtils.ellipsize(text, textPaint, getWidth(), TextUtils.TruncateAt.END);
            final float textCenter = top + h + dpf2(oneUi ? 10 + 10 : 4 + 10 + 10);
            textPaint.setColor(MaktubTokens.color(chosen && !oneUi ? MaktubTokens.TERTIARY : MaktubTokens.ON_SURFACE));
            canvas.drawText(label, 0, label.length(), cx - textPaint.measureText(label, 0, label.length()) / 2f, textCenter - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint);

            if (oneUi) {
                final float cy = textCenter + dpf2(10 + 10 + 11);
                paint.setStrokeWidth(dpf2(2));
                paint.setColor(MaktubTokens.color(chosen ? MaktubTokens.FILL : MaktubTokens.ON_SURFACE_VARIANT));
                canvas.drawCircle(cx, cy, dpf2(10), paint);
                paint.setStyle(Paint.Style.FILL);
                if (chosen) {
                    canvas.drawCircle(cx, cy, dpf2(6), paint);
                }
            }
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        public void setSelected(boolean selected) {
            super.setSelected(selected);
            invalidate();
        }
    }
}
