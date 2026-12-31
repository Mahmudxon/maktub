package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.AndroidUtilities.lerp;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProviderBuilder;

/**
 * The bottom bar: four tabs and an indicator that slides between them. The indicator follows a tap, the pager under the
 * bar, and a finger that drags it from the selected tab to another one. The pill itself is the view's background.
 */
@SuppressLint("ViewConstructor")
public class MaktubTabsView extends ViewGroup implements ItemOptions.ScrimOccluder {

    /** Height of the pill, dp. */
    public static final int HEIGHT = pick(56, 60, 62);
    /** Width of the pill where the screen allows it, dp. */
    public static final int WIDTH = pick(328, 364, 364);

    private static final int PADDING = 4;
    private static final int[] TAB_WIDTHS = MaktubSkin.current() == MaktubSkin.DEFAULT ? new int[]{76, 88, 68, 88} : new int[]{84, 96, 80, 96};
    private static final int SETTLE_DURATION = 220;

    private static int pick(int def, int oneUi, int hyperOs) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneUi;
            case HYPEROS: return hyperOs;
            default: return def;
        }
    }

    public interface Delegate {
        void onTabClick(int index);

        /** Whether the indicator may be dragged from the tab it stands on. */
        default boolean canDrag() {
            return true;
        }
        boolean onTabLongClick(int index, View tab);
    }

    private final Delegate delegate;
    private final Tab[] tabs;
    private final Paint indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint indicatorRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int selected;
    private float position;
    private ValueAnimator settleAnimator;

    private final int touchSlop;
    private boolean grabbed;
    private boolean dragging;
    /** The finger has moved, but the indicator may not. */
    private boolean refused;
    private float grabX;
    private float grabCenter;

    /** {@code titles} and the icons go in the design's order: chats, contacts, feed, settings. */
    public MaktubTabsView(Context context, CharSequence[] titles, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);
        setClipChildren(false);
        indicatorRimPaint.setStyle(Paint.Style.STROKE);
        indicatorRimPaint.setStrokeWidth(dpf2(1));

        final String[] outline = {MaktubIcons.CHATS, MaktubIcons.CONTACTS, MaktubIcons.FEED, MaktubIcons.SETTINGS};
        final String[] full = {MaktubIcons.CHATS, MaktubIcons.CONTACTS_FULL, MaktubIcons.FEED_FULL, MaktubIcons.SETTINGS};
        tabs = new Tab[TAB_WIDTHS.length];
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i] = new Tab(context, titles[i], outline[i], full[i]);
            tabs[i].setOnClickListener(v -> delegate.onTabClick(index));
            tabs[i].setOnLongClickListener(v -> delegate.onTabLongClick(index, v));
            addView(tabs[i]);
        }
        tabs[0].setSelected(true);
        setPosition(0);
        updateColors();
    }

    public View getTab(int index) {
        return tabs[index];
    }

    public void setCounter(int index, String text, boolean error) {
        tabs[index].setCounter(text, error);
    }

    /** Selects a tab; the indicator slides to it unless a finger or the pager holds it. */
    public void select(int index, boolean animated) {
        if (selected != index) {
            selected = index;
            for (int i = 0; i < tabs.length; i++) {
                tabs[i].setSelected(i == index);
            }
        }
        if (dragging) {
            return;
        }
        settle(index, animated);
    }

    /** The pager under the bar is dragged: the indicator goes with it. */
    public void follow(float pagerPosition) {
        cancelSettle();
        setPosition(pagerPosition);
    }

    private void settle(int index, boolean animated) {
        if (settleAnimator != null && animated && settleTarget == index) {
            return;
        }
        cancelSettle();
        if (!animated || position == index) {
            setPosition(index);
            return;
        }
        settleTarget = index;
        settleAnimator = ValueAnimator.ofFloat(position, index);
        settleAnimator.setDuration(SETTLE_DURATION);
        settleAnimator.setInterpolator(new DecelerateInterpolator());
        settleAnimator.addUpdateListener(a -> setPosition((float) a.getAnimatedValue()));
        settleAnimator.start();
    }

    private int settleTarget;

    private void cancelSettle() {
        if (settleAnimator != null) {
            settleAnimator.cancel();
            settleAnimator = null;
        }
    }

    private void setPosition(float value) {
        value = Math.max(0, Math.min(tabs.length - 1, value));
        if (position != value) {
            position = value;
            final int near = Math.round(value);
            for (int i = 0; i < tabs.length; i++) {
                tabs[i].setHighlighted(i == near);
            }
            invalidate();
        } else {
            for (int i = 0; i < tabs.length; i++) {
                tabs[i].setHighlighted(i == Math.round(position));
            }
        }
    }

    public void updateColors() {
        final boolean dark = Theme.isCurrentThemeDark();
        final int onSurface = MaktubTokens.color(MaktubTokens.ON_SURFACE, dark);
        final int active, inactive;
        switch (MaktubSkin.current()) {
            case ONEUI:
                active = onSurface;
                inactive = MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark);
                indicatorPaint.setColor(Theme.multAlpha(onSurface, 0.13f));
                break;
            case HYPEROS:
                active = onSurface;
                inactive = Theme.multAlpha(onSurface, 0.78f);
                indicatorPaint.setColor(Theme.multAlpha(onSurface, 0.09f));
                break;
            default:
                final int primary = MaktubTokens.color(MaktubTokens.PRIMARY, dark);
                active = ColorUtils.blendARGB(primary, dark ? 0xFFFFFFFF : 0xFF000000, dark ? 0.05f : 0.14f);
                inactive = onSurface;
                indicatorPaint.setColor(Theme.multAlpha(primary, 0.09f));
                break;
        }
        indicatorRimPaint.setColor(MaktubSkin.isHyperOs() ? Theme.multAlpha(MaktubTokens.color(MaktubTokens.RIM, dark), 0.45f) : 0);
        for (Tab tab : tabs) {
            tab.setColors(active, inactive, dark);
        }
        invalidate();
    }

    /** The glass of the pill, for {@code BlurredBackgroundDrawableViewFactory#create}. */
    public static BlurredBackgroundProvider background(Theme.ResourcesProvider resourcesProvider) {
        final BlurredBackgroundProviderBuilder builder = new BlurredBackgroundProviderBuilder(resourcesProvider);
        switch (MaktubSkin.current()) {
            case ONEUI:
                return builder
                    .setBackgroundColor((r, dark) -> Theme.multAlpha(MaktubTokens.color(MaktubTokens.NAV, dark), 0.86f))
                    .setShadowColor(0x1F001428, 0x40000000)
                    .setShadowLayer(dpf2(6), 0, dpf2(2))
                    .setStrokeWidth(0, 0)
                    .build();
            case HYPEROS:
                return builder
                    .setBackgroundColor((r, dark) -> MaktubTokens.color(MaktubTokens.NAV, dark))
                    .setStrokeColorTop((r, dark) -> MaktubTokens.color(MaktubTokens.RIM, dark))
                    .setStrokeColorBottom((r, dark) -> MaktubTokens.color(MaktubTokens.RIM, dark))
                    .setShadowColor(0x21001428, 0x40000000)
                    .setShadowLayer(dpf2(7), 0, dpf2(2.5f))
                    .setStrokeWidth(dpf2(1), dpf2(1))
                    .build();
            default:
                return builder
                    .setBackgroundColor((r, dark) -> {
                        final int sheet = MaktubTokens.color(MaktubTokens.SHEET, dark);
                        return dark ?
                            Theme.multAlpha(ColorUtils.blendARGB(sheet, MaktubTokens.color(MaktubTokens.ON_SURFACE, true), 0.06f), 0.76f) :
                            Theme.multAlpha(sheet, 0.8f);
                    })
                    .setStrokeColorTop((r, dark) -> Theme.multAlpha(MaktubTokens.color(MaktubTokens.ON_SURFACE, dark), 0.12f))
                    .setStrokeColorBottom((r, dark) -> Theme.multAlpha(MaktubTokens.color(MaktubTokens.ON_SURFACE, dark), 0.12f))
                    .setShadowColor(0x21000000, 0x21000000)
                    .setShadowLayer(dpf2(2), 0, dpf2(1))
                    .setStrokeWidth(dpf2(0.5f), dpf2(0.5f))
                    .build();
        }
    }

    @Override
    public void getScrimOcclusions(Utilities.Callback<Path> shapes) {
        if (getBackground() instanceof BlurredBackgroundDrawable) {
            shapes.run(((BlurredBackgroundDrawable) getBackground()).getPath());
        }
    }

    /* Layout: this view's padding is the room for the pill's shadow. */

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = Math.min(MeasureSpec.getSize(widthMeasureSpec), dp(WIDTH) + getPaddingLeft() + getPaddingRight());
        final int height = dp(HEIGHT) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, height);
        final int room = width - getPaddingLeft() - getPaddingRight() - dp(PADDING) * 2;
        int total = 0;
        for (int w : TAB_WIDTHS) {
            total += w;
        }
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].measure(
                MeasureSpec.makeMeasureSpec(room * TAB_WIDTHS[i] / total, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(HEIGHT - PADDING * 2), MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = getPaddingLeft() + dp(PADDING);
        final int y = getPaddingTop() + dp(PADDING);
        final boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < tabs.length; i++) {
            final Tab tab = tabs[rtl ? tabs.length - 1 - i : i];
            tab.layout(x, y, x + tab.getMeasuredWidth(), y + tab.getMeasuredHeight());
            x += tab.getMeasuredWidth();
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        final int from = Math.min(tabs.length - 2, (int) position);
        final float fraction = position - from;
        rect.set(
            lerp((float) tabs[from].getLeft(), tabs[from + 1].getLeft(), fraction), tabs[from].getTop(),
            lerp((float) tabs[from].getRight(), tabs[from + 1].getRight(), fraction), tabs[from].getBottom());
        final float radius = rect.height() / 2f;
        canvas.drawRoundRect(rect, radius, radius, indicatorPaint);
        if (MaktubSkin.isHyperOs()) {
            rect.inset(dpf2(0.5f), dpf2(0.5f));
            canvas.drawRoundRect(rect, radius, radius, indicatorRimPaint);
        }
    }

    /* Drag of the indicator */

    private float center(int index) {
        return (tabs[index].getLeft() + tabs[index].getRight()) / 2f;
    }

    private float positionAt(float x) {
        float best = position;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < tabs.length - 1; i++) {
            final float a = center(i), b = center(i + 1);
            final float fraction = Math.max(0, Math.min(1, (x - a) / (b - a)));
            final float distance = Math.abs(lerp(a, b, fraction) - x);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i + fraction;
            }
        }
        return best;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return trackDrag(ev) || super.onInterceptTouchEvent(ev);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        trackDrag(ev);
        return true; // the bar never lets a touch through to the list under it
    }

    private boolean trackDrag(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = false;
                refused = false;
                grabX = ev.getX();
                grabbed = grabX >= tabs[selected].getLeft() && grabX <= tabs[selected].getRight();
                grabCenter = center(selected);
                break;
            case MotionEvent.ACTION_MOVE:
                if (grabbed && !dragging && !refused && Math.abs(ev.getX() - grabX) > touchSlop && !delegate.canDrag()) {
                    refused = true; // and no tap on the tab either: the finger has moved
                }
                if (grabbed && !dragging && !refused && Math.abs(ev.getX() - grabX) > touchSlop) {
                    dragging = true;
                    cancelSettle();
                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                if (dragging) {
                    setPosition(positionAt(grabCenter + ev.getX() - grabX));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    final int target = ev.getActionMasked() == MotionEvent.ACTION_UP ? Math.round(position) : selected;
                    settle(target, true);
                    if (target != selected) {
                        delegate.onTabClick(target);
                        if (target != selected) { // refused, the pager is busy
                            settle(selected, true);
                        }
                    }
                    grabbed = false;
                    return true;
                }
                grabbed = false;
                break;
        }
        return dragging || refused;
    }

    @SuppressLint("ViewConstructor")
    private static class Tab extends View {
        private static final float TEXT_SIZE = MaktubSkin.isHyperOs() ? 11.5f : 12;
        private static final int ICON_TOP = pick(4, 6, 7);
        private static final int BADGE_OFFSET = pick(3, 4, 4);

        private final String title;
        private final Path outline;
        private final Path full;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint badgeTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF badgeRect = new RectF();

        private boolean highlighted;
        private int activeColor, inactiveColor, badgeColor, badgeRingColor;
        private boolean dark;
        private String counter;
        private boolean counterError;

        Tab(Context context, CharSequence title, String outline, String full) {
            super(context);
            this.title = title.toString();
            this.outline = MaktubIcons.path(outline);
            this.full = MaktubIcons.path(full);
            iconPaint.setStrokeCap(Paint.Cap.ROUND);
            iconPaint.setStrokeJoin(Paint.Join.ROUND);
            iconPaint.setStrokeWidth(1.75f);
            badgeTextPaint.setTextSize(dpf2(11));
            badgeTextPaint.setTypeface(MaktubFonts.weight(700));
            badgeTextPaint.setTextAlign(Paint.Align.CENTER);
            setContentDescription(title);
        }

        void setHighlighted(boolean value) {
            if (highlighted != value) {
                highlighted = value;
                invalidate();
            }
        }

        void setCounter(String text, boolean error) {
            if (!TextUtils.equals(counter, text) || counterError != error) {
                counter = TextUtils.isEmpty(text) ? null : text;
                counterError = error;
                setContentDescription(counter == null || error ? title : title + ", " + counter);
                applyBadgeColors();
                invalidate();
            }
        }

        void setColors(int active, int inactive, boolean dark) {
            activeColor = active;
            inactiveColor = inactive;
            this.dark = dark;
            applyBadgeColors();
            invalidate();
        }

        private void applyBadgeColors() {
            badgeColor = MaktubTokens.color(counterError ? MaktubTokens.DANGER : MaktubTokens.FILL, dark);
            badgeRingColor = MaktubTokens.color(MaktubTokens.SHEET, dark);
            badgeTextPaint.setColor(MaktubTokens.color(counterError ? MaktubTokens.ON_DANGER : MaktubTokens.ON_FILL, dark));
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setSelected(isSelected());
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            final int color = highlighted ? activeColor : inactiveColor;
            final float cx = getWidth() / 2f;
            final float iconTop = dpf2(ICON_TOP);

            final boolean filled = highlighted || MaktubSkin.isHyperOs();
            iconPaint.setColor(color);
            iconPaint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            canvas.save();
            canvas.translate(cx - dpf2(12), iconTop);
            canvas.scale(dpf2(1), dpf2(1));
            canvas.drawPath(filled ? full : outline, iconPaint);
            canvas.restore();

            textPaint.setColor(color);
            textPaint.setTypeface(MaktubFonts.weight(highlighted ? (MaktubSkin.isHyperOs() ? 600 : 700) : 500));
            textPaint.setTextSize(dpf2(TEXT_SIZE));
            final float room = getWidth() - dpf2(6);
            float width = textPaint.measureText(title);
            if (width > room) { // a long word of another language: down to 9 dp, then cut
                textPaint.setTextSize(Math.max(dpf2(9), textPaint.getTextSize() * room / width));
                width = textPaint.measureText(title);
            }
            final CharSequence text = width > room ? TextUtils.ellipsize(title, textPaint, room, TextUtils.TruncateAt.END) : title;
            width = textPaint.measureText(text, 0, text.length());
            // a line of 16 dp under the icon and a gap of 1
            final float lineCenter = iconTop + dpf2(24 + 1 + 8);
            canvas.drawText(text, 0, text.length(), cx - width / 2f, lineCenter - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint);

            if (counter != null) {
                final float badgeWidth = Math.max(dpf2(16), badgeTextPaint.measureText(counter) + dpf2(8));
                final float left = cx + dpf2(BADGE_OFFSET);
                badgeRect.set(left, dpf2(2), left + badgeWidth, dpf2(18));
                final float ring = dpf2(1.5f);
                badgeRect.inset(-ring, -ring);
                badgePaint.setColor(badgeRingColor);
                canvas.drawRoundRect(badgeRect, badgeRect.height() / 2f, badgeRect.height() / 2f, badgePaint);
                badgeRect.inset(ring, ring);
                badgePaint.setColor(badgeColor);
                canvas.drawRoundRect(badgeRect, badgeRect.height() / 2f, badgeRect.height() / 2f, badgePaint);
                canvas.drawText(counter, badgeRect.centerX(), badgeRect.centerY() - (badgeTextPaint.ascent() + badgeTextPaint.descent()) / 2f, badgeTextPaint);
            }
        }
    }
}
