package org.telegram.ui.maktub.search;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * What stands beside the search field of the main screen: the back button and the title of One UI, whose field is at
 * the bottom of the screen, or the cancel button of HyperOS. The default skin has its back button in the field.
 */
public class MaktubSearchBar extends FrameLayout {

    private final Theme.ResourcesProvider resourcesProvider;
    private ImageView backView;
    private TextView titleView;
    private TextView cancelView;

    public MaktubSearchBar(Context context, Theme.ResourcesProvider resourcesProvider, Runnable onClose) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        if (MaktubSkin.isOneUi()) {
            backView = new ImageView(context);
            backView.setScaleType(ImageView.ScaleType.CENTER);
            backView.setImageDrawable(MaktubIcons.back());
            backView.setContentDescription(getString(R.string.AccDescrGoBack));
            backView.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            backView.setElevation(dp(2));
            backView.setOnClickListener(v -> onClose.run());
            addView(backView, LayoutHelper.createFrame(44, 44, start() | Gravity.CENTER_VERTICAL, 16, 0, 16, 0));

            titleView = new TextView(context);
            titleView.setText(getString(R.string.Search));
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textTitle());
            titleView.setTypeface(MaktubFonts.weight(700));
            titleView.setSingleLine();
            addView(titleView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, start() | Gravity.CENTER_VERTICAL, 72, 0, 72, 0));
        } else if (MaktubSkin.isHyperOs()) {
            cancelView = new TextView(context);
            cancelView.setText(getString(R.string.Cancel));
            cancelView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            cancelView.setTypeface(MaktubFonts.weight(500));
            cancelView.setGravity(Gravity.CENTER);
            cancelView.setSingleLine();
            cancelView.setPadding(dp(12), 0, dp(12), 0);
            cancelView.setOnClickListener(v -> onClose.run());
            addView(cancelView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 46, end() | Gravity.CENTER_VERTICAL, 4, 0, 4, 0));
        }
        updateColors();
    }

    private static int start() {
        return LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
    }

    private static int end() {
        return LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(ActionBar.getCurrentActionBarHeight(), MeasureSpec.EXACTLY));
    }

    /** The width the buttons take from the field, px. */
    public int getEndWidth() {
        if (cancelView == null) {
            return 0;
        }
        if (cancelView.getMeasuredWidth() == 0) {
            cancelView.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
        }
        return cancelView.getMeasuredWidth() - dp(4);
    }

    public void setVisibleProgress(float value) {
        setAlpha(value);
        setVisibility(value > 0 ? View.VISIBLE : View.GONE);
    }

    public void updateColors() {
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        final int ink = MaktubTokens.color(MaktubTokens.ON_SURFACE, dark);
        if (backView != null) {
            backView.setColorFilter(new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN));
            backView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(22), MaktubTokens.color(MaktubTokens.NAV, dark), Theme.multAlpha(ink, 0.1f)));
        }
        if (titleView != null) {
            titleView.setTextColor(ink);
        }
        if (cancelView != null) {
            cancelView.setTextColor(MaktubTokens.color(MaktubTokens.PRIMARY, dark));
            cancelView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(16), 0, Theme.multAlpha(ink, 0.08f)));
        }
    }
}
