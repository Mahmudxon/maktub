package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Two or three filters of a list, standing on the page: a track with a thumb under the chosen one. */
@SuppressLint("ViewConstructor")
public class EntrySegments extends LinearLayout implements Theme.Colorable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AnimatedFloat position = new AnimatedFloat(this, 0, 220, CubicBezierInterpolator.EASE_OUT_QUINT);
    private int selected;

    public EntrySegments(Context context, Utilities.Callback<Integer> onSelect, CharSequence... options) {
        super(context);
        setOrientation(HORIZONTAL);
        setWillNotDraw(false);
        setPadding(dp(4), 0, dp(4), 0);
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            final TextView text = new TextView(context) {
                @Override
                public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(info);
                    info.setSelected(selected == index);
                }
            };
            EntryStyle.text(text, EntryStyle.pick(14, 15, 15), 20, EntryStyle.pick(600, 600, 500), 0);
            text.setText(options[i]);
            text.setSingleLine();
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setGravity(Gravity.CENTER);
            text.setPadding(dp(4), 0, dp(4), 0);
            text.setOnClickListener(v -> {
                if (selected == index) {
                    return;
                }
                selected = index;
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                invalidate();
                onSelect.run(index);
            });
            addView(text, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f));
        }
    }

    public static int heightDp() {
        return EntryStyle.pick(52, 48, 48);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int count = getChildCount();
        final boolean filled = MaktubSkin.current() == MaktubSkin.DEFAULT;
        final float trackRadius = dpf2(EntryStyle.pick(26, 24, 15)), thumbRadius = dpf2(EntryStyle.pick(22, 20, 11));
        rect.set(0, 0, getWidth(), getHeight());
        paint.setColor(MaktubTokens.color(filled ? MaktubTokens.SHEET : MaktubTokens.SEG));
        canvas.drawRoundRect(rect, trackRadius, trackRadius, paint);
        final float at = position.set(LocaleController.isRTL ? count - 1 - selected : selected);
        final float step = (getWidth() - dp(8)) / (float) count;
        rect.set(dp(4) + step * at, dp(4), dp(4) + step * (at + 1), getHeight() - dp(4));
        paint.setColor(MaktubTokens.color(filled ? MaktubTokens.FILL : MaktubTokens.THUMB));
        paint.setShadowLayer(dpf2(1.5f), 0, dpf2(1), filled ? 0x4D000C1E : 0x24000C1E);
        canvas.drawRoundRect(rect, thumbRadius, thumbRadius, paint);
        paint.clearShadowLayer();
        for (int i = 0; i < count; i++) {
            final int place = LocaleController.isRTL ? count - 1 - i : i;
            final int color = ColorUtils.blendARGB(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT),
                MaktubTokens.color(filled ? MaktubTokens.ON_FILL : MaktubTokens.ON_SURFACE), Math.max(0, 1 - Math.abs(place - at)));
            final TextView text = (TextView) getChildAt(i);
            if (text.getCurrentTextColor() != color) {
                text.setTextColor(color);
            }
        }
    }

    @Override
    public void updateColors() {
        invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }
}
