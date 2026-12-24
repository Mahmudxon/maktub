package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Top row of an inner screen: back button, title, icons at the end. In One UI the buttons float on round plates. */
public class EntryHeader extends FrameLayout implements Theme.Colorable {

    private final ImageView backView;
    private final TextView titleView;
    private final LinearLayout actions;

    public EntryHeader(Context context, CharSequence title, Runnable onBack) {
        super(context);
        final boolean rtl = LocaleController.isRTL;
        final int bar = EntryStyle.barHeight();

        titleView = new TextView(context);
        EntryStyle.text(titleView, EntryStyle.pick(22, 21, 18), EntryStyle.pick(28, 27, 24), EntryStyle.pick(600, 700, 500), EntryStyle.pick(-.2f, -.2f, 0f));
        titleView.setText(title);
        titleView.setSingleLine();
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setGravity((MaktubSkin.isHyperOs() ? Gravity.CENTER_HORIZONTAL : rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        final int start = onBack == null ? 20 : EntryStyle.pick(56, 72, 64), end = MaktubSkin.isHyperOs() ? 64 : 16;
        addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, bar, Gravity.TOP, rtl ? end : start, 0, rtl ? start : end, 0));

        backView = new ImageView(context);
        backView.setVisibility(onBack == null ? GONE : VISIBLE);
        backView.setContentDescription(LocaleController.getString(R.string.AccDescrGoBack));
        addView(backView, LayoutHelper.createFrame(48, 48, (rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP));
        EntryStyle.backButton(backView);
        final LayoutParams lp = (LayoutParams) backView.getLayoutParams();
        if (rtl) {
            lp.rightMargin = lp.leftMargin;
            lp.leftMargin = 0;
            backView.setRotationY(180);
        }
        lp.topMargin = (dp(bar) - lp.height) / 2;
        if (!MaktubSkin.isOneUi()) {
            backView.setBackground(Theme.createSelectorDrawable(EntryStyle.withAlpha(MaktubTokens.ON_SURFACE, .1f), Theme.RIPPLE_MASK_CIRCLE_20DP));
        }
        if (onBack != null) {
            backView.setOnClickListener(v -> onBack.run());
        }

        actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setVisibility(GONE);
        if (MaktubSkin.isOneUi()) {
            actions.setBackground(new EntryStyle.Fill(MaktubTokens.NAV, 22));
            actions.setElevation(dp(2));
        }
        final int margin = EntryStyle.pick(4, 16, 8), height = EntryStyle.pick(48, 44, 44);
        addView(actions, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, height, (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP, margin, (bar - height) / 2f, margin, 0));
        updateColors();
    }

    public ImageView addAction(String icon, CharSequence description, View.OnClickListener listener) {
        final ImageView view = new ImageView(getContext());
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setImageDrawable(MaktubIcons.create(icon, EntryStyle.pick(24, 23, 24), EntryStyle.pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        view.setColorFilter(actionColor());
        view.setBackground(Theme.createSelectorDrawable(EntryStyle.withAlpha(MaktubTokens.ON_SURFACE, .1f), Theme.RIPPLE_MASK_CIRCLE_20DP));
        view.setContentDescription(description);
        view.setOnClickListener(listener);
        actions.addView(view, LayoutHelper.createLinear(EntryStyle.pick(48, 46, 46), LayoutHelper.MATCH_PARENT));
        actions.setVisibility(VISIBLE);
        if (!MaktubSkin.isHyperOs()) {
            final LayoutParams lp = (LayoutParams) titleView.getLayoutParams();
            final int end = dp(24 + EntryStyle.pick(48, 46, 46) * actions.getChildCount());
            if (LocaleController.isRTL) lp.leftMargin = end; else lp.rightMargin = end;
        }
        return view;
    }

    private static int actionColor() {
        return MaktubTokens.color(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.ON_SURFACE_VARIANT : MaktubTokens.ON_SURFACE);
    }

    /** The title of a tab, which has no back button. */
    public void setRootTitle() {
        if (MaktubSkin.current() == MaktubSkin.DEFAULT) {
            EntryStyle.text(titleView, 26, 34, 600, -.3f);
        }
    }

    /** The bar stands for a mode of the screen that is left with a cross. */
    public void setCloseIcon() {
        backView.setImageDrawable(MaktubIcons.create("M6 6l12 12M18 6L6 18", 24, EntryStyle.pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        backView.setContentDescription(LocaleController.getString(R.string.Close));
        updateColors();
    }

    public void setTitle(CharSequence title) {
        titleView.setText(title);
    }

    public TextView getTitleView() {
        return titleView;
    }

    @Override
    public void updateColors() {
        final int color = MaktubTokens.color(MaktubTokens.ON_SURFACE);
        titleView.setTextColor(color);
        backView.setColorFilter(color);
        for (int i = 0; i < actions.getChildCount(); i++) {
            ((ImageView) actions.getChildAt(i)).setColorFilter(actionColor());
        }
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.setPaneTitle(titleView.getText());
        }
    }
}
