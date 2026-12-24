/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.MaktubRows;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;

public class ManageChatTextCell extends FrameLayout {

    private SimpleTextView textView;
    private SimpleTextView valueTextView;
    private ImageView imageView;
    private boolean divider;
    private int dividerColor = 0;
    private int textLeft = MaktubRows.textLeftWithIcon();

    private final Theme.ResourcesProvider resourcesProvider;

    public ManageChatTextCell(Context context) {
        this(context, null);
    }

    public ManageChatTextCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;

        textView = new SimpleTextView(context);
        ThemeBind.textColor(textView, Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        MaktubRows.title(textView);
        textView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        addView(textView);

        valueTextView = new SimpleTextView(context);
        ThemeBind.textColor(valueTextView, Theme.key_windowBackgroundWhiteValueText, resourcesProvider);
        valueTextView.setTextSize(MaktubRows.valueSize());
        valueTextView.setGravity(LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT);
        addView(valueTextView);

        imageView = new ImageView(context);
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        ThemeBind.colorFilter(imageView, Theme.key_windowBackgroundWhiteGrayIcon, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        addView(imageView);
    }

    public SimpleTextView getTextView() {
        return textView;
    }

    public SimpleTextView getValueTextView() {
        return valueTextView;
    }

    public void setTextLeft(int left) {
        textLeft = left;
        requestLayout();
    }

    public void setDividerColor(int key) {
        dividerColor = key;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = AndroidUtilities.dp(48);

        valueTextView.measure(MeasureSpec.makeMeasureSpec(width - AndroidUtilities.dp(MaktubTokens.cardPadding()), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(20), MeasureSpec.EXACTLY));
        textView.measure(MeasureSpec.makeMeasureSpec(width - AndroidUtilities.dp(textLeft + MaktubTokens.cardPadding()), MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(20), MeasureSpec.EXACTLY));
        imageView.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));

        setMeasuredDimension(width, getFullHeight() + (divider ? 1 : 0));
    }

    protected int getFullHeight() {
        return AndroidUtilities.dp(MaktubTokens.rowHeight());
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int height = bottom - top;
        int width = right - left;

        int viewTop = (height - valueTextView.getTextHeight()) / 2;
        int viewLeft = LocaleController.isRTL ? AndroidUtilities.dp(MaktubTokens.cardPadding()) : width - AndroidUtilities.dp(MaktubTokens.cardPadding()) - valueTextView.getMeasuredWidth();
        valueTextView.layout(viewLeft, viewTop, viewLeft + valueTextView.getMeasuredWidth(), viewTop + valueTextView.getMeasuredHeight());

        viewTop = (height - textView.getTextHeight()) / 2;
        viewLeft = !LocaleController.isRTL ? AndroidUtilities.dp(textLeft) : AndroidUtilities.dp(MaktubTokens.cardPadding());
        textView.layout(viewLeft, viewTop, viewLeft + textView.getMeasuredWidth(), viewTop + textView.getMeasuredHeight());

        viewTop = (height - imageView.getMeasuredHeight()) / 2;
        final int slot = AndroidUtilities.dp(MaktubRows.iconLeft()) + (AndroidUtilities.dp(MaktubRows.iconSlot()) - imageView.getMeasuredWidth()) / 2;
        viewLeft = !LocaleController.isRTL ? slot : width - imageView.getMeasuredWidth() - slot;
        imageView.layout(viewLeft, viewTop, viewLeft + imageView.getMeasuredWidth(), viewTop + imageView.getMeasuredHeight());
    }

    public void setTextColor(int color) {
        textView.setTextColor(color);
    }

    public void setColors(int iconColorKey, int text) {
        ThemeBind.textColor(textView, text, resourcesProvider);
        textView.setTag(text);
        ThemeBind.colorFilter(imageView, iconColorKey, resourcesProvider, PorterDuff.Mode.MULTIPLY);
        imageView.setTag(iconColorKey);
    }

    public void setText(String text, String value, int resId, boolean needDivider) {
        setText(text, value, resId, 5, needDivider);
    }

    public void setText(String text, String value, int resId, int paddingTop, boolean needDivider) {
        textView.setText(text);
        if (value != null) {
            valueTextView.setText(value);
            valueTextView.setVisibility(VISIBLE);
        } else {
            valueTextView.setVisibility(INVISIBLE);
        }
        imageView.setImageResource(resId);
        divider = needDivider;
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        MaktubRows.drawIconTile(canvas, this, getMeasuredHeight(), imageView.getTag() instanceof Integer && MaktubRows.isDangerKey((int) imageView.getTag()), 1f, resourcesProvider);
        if (divider) {
            if (dividerColor != 0) {
                Theme.dividerExtraPaint.setColor(Theme.getColor(dividerColor, resourcesProvider));
            }
            MaktubRows.drawDivider(canvas, this, textLeft, dividerColor != 0 ? Theme.dividerExtraPaint : Theme.getThemePaint(Theme.key_paint_divider, resourcesProvider));
        }
    }
}
