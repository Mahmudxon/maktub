package org.telegram.ui.maktub.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.util.TypedValue;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Telegram's seek bar with the track and the thumb of the skin. Touches, steps and accessibility stay the parent's. */
public class SettingsSlider extends SeekBarView {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AnimatedFloat position = new AnimatedFloat(this, 0, 60, CubicBezierInterpolator.EASE_OUT);
    private final Theme.ResourcesProvider resourcesProvider;
    private int steps;

    public SettingsSlider(Context context) {
        this(context, null);
    }

    public SettingsSlider(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, resourcesProvider);
        this.resourcesProvider = resourcesProvider;
    }

    @Override
    public void setSeparatorsCount(int separatorsCount) {
        super.setSeparatorsCount(separatorsCount);
        steps = separatorsCount - 1;
    }

    private int color(int token) {
        return MaktubTokens.color(token, resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // the parent keeps 16 dp free at both ends for its thumb and counts the touches from there
        final float inset = dp(16);
        final float cy = getMeasuredHeight() / 2f;
        float progress = Math.max(0, Math.min(1, getProgress()));
        if (steps > 0) {
            progress = Math.round(progress * steps) / (float) steps;
        }
        final float x = inset + (getMeasuredWidth() - inset * 2) * position.set(progress);
        final boolean hyper = MaktubSkin.isHyperOs(), oneui = MaktubSkin.isOneUi();
        final float half = dpf2(hyper ? 13 : oneui ? 4 : 7);
        final float end = dpf2(hyper ? 13 : 12);
        final float left = inset - end, right = getMeasuredWidth() - inset + end;

        paint.clearShadowLayer();
        paint.setColor(hyper ? Theme.multAlpha(color(MaktubTokens.ON_SURFACE), 0.16f) : color(oneui ? MaktubTokens.OUTLINE_VARIANT : MaktubTokens.FIELD));
        canvas.drawRoundRect(left, cy - half, right, cy + half, half, half, paint);
        paint.setColor(color(MaktubTokens.FILL));
        canvas.drawRoundRect(left, cy - half, hyper ? x + half : x, cy + half, half, half, paint);

        if (hyper || oneui) {
            paint.setColor(0xFFFFFFFF);
            paint.setShadowLayer(dpf2(3), 0, dpf2(1), 0x47000C1E);
            canvas.drawCircle(x, cy, dpf2(hyper ? 10 : 12), paint);
        } else {
            paint.setColor(color(MaktubTokens.SHEET));
            paint.setShadowLayer(dpf2(2), 0, dpf2(1), 0x66000C1E);
            canvas.drawCircle(x, cy, dpf2(12), paint);
            paint.clearShadowLayer();
            paint.setColor(color(MaktubTokens.FILL));
            canvas.drawCircle(x, cy, dpf2(8), paint);
        }
    }

    /** The slider in a row of a card: a title over it when the skin has one there, the chosen number at its end. */
    public static class Row extends FrameLayout {

        public final SettingsSlider slider;
        private final TextView titleView;
        private final TextView valueView;

        public Row(Context context, CharSequence title) {
            super(context);
            final boolean titled = titleInside();
            final int side = MaktubSkin.isOneUi() ? 20 : MaktubSkin.isHyperOs() ? 16 : 18;
            final int top = titled ? 12 + 23 : 8;
            titleView = new TextView(context);
            if (titled) {
                titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textRowTitle());
                titleView.setTypeface(MaktubFonts.weight(500));
                titleView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
                titleView.setText(title);
                addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 23, Gravity.TOP, side, 12, side, 0));
            }
            slider = new SettingsSlider(context);
            slider.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            // the slider's own free ends are 4 dp wider than its track
            addView(slider, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44, Gravity.TOP, side - 4, top, side + 34, 4));
            valueView = new TextView(context);
            valueView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, titled ? 15 : 16);
            valueView.setTypeface(MaktubFonts.weight(600));
            valueView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            addView(valueView, LayoutHelper.createFrame(30, 44, Gravity.TOP | Gravity.RIGHT, 0, top, side, 4));
            updateColors();
        }

        /** The default skin names the slider in the header over the card. */
        public static boolean titleInside() {
            return MaktubSkin.isOneUi() || MaktubSkin.isHyperOs();
        }

        public void setValue(int value) {
            valueView.setText(String.valueOf(value));
        }

        public void updateColors() {
            titleView.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE));
            valueView.setTextColor(MaktubTokens.color(MaktubTokens.TERTIARY));
            slider.invalidate();
        }
    }
}
