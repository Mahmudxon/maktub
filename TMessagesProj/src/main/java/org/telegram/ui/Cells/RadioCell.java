/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.MaktubRows;
import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadioButton;

import java.util.ArrayList;

public class RadioCell extends FrameLayout {

    private Theme.ResourcesProvider resourcesProvider;
    private TextView textView;
    private RadioButton radioButton;
    private boolean needDivider;

    public RadioCell(Context context) {
        this(context, false, 21);
    }

    public RadioCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        this(context, false, 21, resourcesProvider);
    }

    public RadioCell(Context context, boolean dialog, int padding) {
        this(context, dialog, padding, null);
    }

    public RadioCell(Context context, boolean dialog, int padding, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        padding = MaktubRows.padding(padding);
        rowPadding = padding;
        this.resourcesProvider = resourcesProvider;
        textKey = dialog ? Theme.key_dialogTextBlack : Theme.key_windowBackgroundWhiteBlackText;
        final boolean atStart = MaktubSkin.isOneUi();
        final int ring = MaktubSkin.isOneUi() ? 22 : 24;
        final int textStart = atStart ? padding + ring + 16 : padding;
        final int textEnd = atStart ? padding : padding + ring + 12;
        this.resourcesProvider = resourcesProvider;

        textView = new TextView(context);
        if (dialog) {
            ThemeBind.textColor(textView, Theme.key_dialogTextBlack, resourcesProvider);
        } else {
            ThemeBind.textColor(textView, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        }
        MaktubRows.title(textView);
        textView.setLines(1);
        textView.setMaxLines(1);
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, LocaleController.isRTL ? textEnd : textStart, 0, LocaleController.isRTL ? textStart : textEnd, 0));

        radioButton = new RadioButton(context);
        radioButton.setSize(AndroidUtilities.dp(ring));
        if (dialog) {
            ThemeBind.radioColors(radioButton, Theme.key_dialogRadioBackground, Theme.key_dialogRadioBackgroundChecked, resourcesProvider);
        } else {
            ThemeBind.radioColors(radioButton, Theme.key_radioBackground, Theme.key_radioBackgroundChecked, resourcesProvider);
        }
        addView(radioButton, LayoutHelper.createFrame(ring, ring, (LocaleController.isRTL == atStart ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL, padding, 0, padding, 0));
    }

    public void setRadioIcon(Drawable icon) {
        radioButton.setIcon(icon);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(MaktubTokens.rowHeight()) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
    }

    private int rowPadding;
    private int textKey;
    private boolean customTextColor;

    /** HyperOS marks the chosen row by its title as well. */
    private void updateTitleColor() {
        if (MaktubSkin.isHyperOs() && !customTextColor) {
            ThemeBind.textColor(textView, radioButton.isChecked() ? Theme.key_windowBackgroundWhiteBlueText : textKey, resourcesProvider);
        }
    }

    public void setTextColor(int color) {
        customTextColor = true;
        textView.setTextColor(color);
    }

    public void setText(CharSequence text, boolean checked, boolean divider) {
        textView.setText(text);
        radioButton.setChecked(checked, false);
        updateTitleColor();
        needDivider = divider;
        setWillNotDraw(!divider);
    }

    public boolean isChecked() {
        return radioButton.isChecked();
    }

    public void setChecked(boolean checked, boolean animated) {
        radioButton.setChecked(checked, animated);
        updateTitleColor();
    }

    public void setEnabled(boolean value, ArrayList<Animator> animators) {
        super.setEnabled(value);
        if (animators != null) {
            animators.add(ObjectAnimator.ofFloat(textView, View.ALPHA, value ? 1.0f : 0.5f));
            animators.add(ObjectAnimator.ofFloat(radioButton, View.ALPHA, value ? 1.0f : 0.5f));
        } else {
            textView.setAlpha(value ? 1.0f : 0.5f);
            radioButton.setAlpha(value ? 1.0f : 0.5f);
        }
    }

    public void hideRadioButton() {
        radioButton.setVisibility(View.GONE);
    }
    @Override
    protected void onDraw(Canvas canvas) {
        if (needDivider) {
            MaktubRows.drawDivider(canvas, this, MaktubSkin.isOneUi() ? rowPadding + 22 + 16 : rowPadding, Theme.dividerPaint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.RadioButton");
        info.setCheckable(true);
        info.setChecked(isChecked());
    }
}
