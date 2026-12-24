package org.telegram.ui.maktub.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The header of the main settings screen, laid over its list: the title with search and the QR code at the end.
 * One UI and HyperOS have a large title that scrolls away with the list and leaves a small one in the bar.
 */
public class SettingsHeaderView extends FrameLayout {

    /** The part of the header under the action bar that scrolls away, dp. */
    public static final int EXPANDED_EXTRA = pick(0, 168, 50);

    public interface Delegate {
        void onBackClick();
        void onSearchClick();
        void onQrClick();
    }

    private final Theme.ResourcesProvider resourcesProvider;
    private final TextView titleView;
    private final TextView largeTitleView;
    private final LinearLayout actionsLayout;
    private final ImageView backView;
    private final ImageView searchView;
    private final ImageView qrView;
    private final boolean hasBack;
    private int topInset;
    private float progress;

    public SettingsHeaderView(Context context, boolean hasBack, Theme.ResourcesProvider resourcesProvider, Delegate delegate) {
        super(context);
        this.hasBack = hasBack;
        this.resourcesProvider = resourcesProvider;
        setClipChildren(false);
        // as every other header, the bar stays left to right; only the large title goes to the side of the text

        titleView = title(context, hasBack ? MaktubTokens.textTitle() : pick(26, 21, 18), pick(600, 600, 500));
        titleView.setGravity(Gravity.CENTER_VERTICAL | (hasBack && MaktubSkin.isHyperOs() ? Gravity.CENTER_HORIZONTAL : Gravity.LEFT));
        final LayoutParams titleParams = new LayoutParams(LayoutParams.MATCH_PARENT, 0, Gravity.TOP);
        final int titleStart = dp(hasBack ? pick(56, 72, 112) : pick(20, 24, 28)), titleEnd = dp(112);
        titleParams.leftMargin = titleStart;
        titleParams.rightMargin = titleEnd;
        addView(titleView, titleParams);

        largeTitleView = title(context, MaktubTokens.textLargeTitle(), pick(600, 700, 500));
        largeTitleView.setGravity(MaktubSkin.isOneUi() ? Gravity.CENTER : Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT));
        largeTitleView.setVisibility(EXPANDED_EXTRA > 0 ? VISIBLE : GONE);
        final LayoutParams largeParams = new LayoutParams(LayoutParams.MATCH_PARENT, 0, Gravity.TOP);
        largeParams.leftMargin = largeParams.rightMargin = dp(pick(20, 24, 28));
        addView(largeTitleView, largeParams);

        backView = button(context, getString(R.string.AccDescrGoBack), delegate::onBackClick);
        backView.setVisibility(hasBack ? VISIBLE : GONE);
        if (MaktubSkin.isOneUi()) {
            backView.setElevation(dp(2));
        }
        // where the shared header has it: a round plate in One UI, a bare icon in the others
        final int backSize = dp(pick(48, 44, 48));
        final LayoutParams backParams = new LayoutParams(backSize, backSize, Gravity.TOP | Gravity.LEFT);
        backParams.leftMargin = backParams.rightMargin = dp(pick(4, 16, 6));
        addView(backView, backParams);

        actionsLayout = new LinearLayout(context);
        actionsLayout.setOrientation(LinearLayout.HORIZONTAL);
        if (MaktubSkin.isOneUi()) {
            actionsLayout.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            actionsLayout.setClipToOutline(true);
            actionsLayout.setElevation(dp(2));
        }
        searchView = button(context, getString(R.string.Search), delegate::onSearchClick);
        qrView = button(context, getString(R.string.QrCode), delegate::onQrClick);
        actionsLayout.addView(searchView, new LinearLayout.LayoutParams(dp(48), dp(44)));
        actionsLayout.addView(qrView, new LinearLayout.LayoutParams(dp(48), dp(44)));
        final LayoutParams actionsParams = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(44), Gravity.TOP | Gravity.RIGHT);
        actionsParams.leftMargin = actionsParams.rightMargin = dp(pick(12, 16, 12));
        addView(actionsLayout, actionsParams);

        updateColors();
        updateLayout();
    }

    private static TextView title(Context context, int size, int weight) {
        final TextView view = new TextView(context);
        view.setText(getString(R.string.Settings));
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTypeface(MaktubFonts.weight(weight));
        view.setLetterSpacing(-0.012f);
        view.setIncludeFontPadding(false);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private static ImageView button(Context context, CharSequence description, Runnable onClick) {
        final ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setContentDescription(description);
        view.setOnClickListener(v -> onClick.run());
        return view;
    }

    /** The whole height of the open header, px. */
    public int getFullHeight() {
        return topInset + ActionBar.getCurrentActionBarHeight() + dp(EXPANDED_EXTRA);
    }

    public void setTopInset(int inset) {
        if (topInset != inset) {
            topInset = inset;
            updateLayout();
        }
    }

    private void updateLayout() {
        final int bar = ActionBar.getCurrentActionBarHeight();
        set(titleView, topInset, bar);
        final int backSize = dp(pick(48, 44, 48));
        set(backView, topInset + (bar - backSize) / 2, backSize);
        set(actionsLayout, topInset + (bar - dp(44)) / 2, dp(44));
        if (MaktubSkin.isOneUi()) {
            set(largeTitleView, topInset, bar + dp(EXPANDED_EXTRA) - dp(52));
        } else {
            set(largeTitleView, topInset + bar - dp(4), dp(48));
        }
        applyProgress();
    }

    private static void set(android.view.View view, int top, int height) {
        final LayoutParams lp = (LayoutParams) view.getLayoutParams();
        lp.topMargin = top;
        lp.height = height;
        view.setLayoutParams(lp);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(getFullHeight(), MeasureSpec.EXACTLY));
    }

    /** 0: the large title is open, 1: only the bar is left. */
    public void setProgress(float value) {
        value = Math.max(0, Math.min(1, value));
        if (progress != value) {
            progress = value;
            applyProgress();
        }
    }

    private void applyProgress() {
        if (EXPANDED_EXTRA == 0) {
            return;
        }
        final float large = Math.max(0, 1f - progress * 1.8f);
        largeTitleView.setAlpha(large);
        largeTitleView.setTranslationY(-dp(EXPANDED_EXTRA) * progress * 0.6f);
        titleView.setAlpha(Math.max(0, (progress - 0.55f) / 0.45f));
        if (MaktubSkin.isOneUi()) {
            // the buttons stand at the bottom of the open header, 8 dp above its end
            final float open = ActionBar.getCurrentActionBarHeight() + dp(EXPANDED_EXTRA - 52);
            final float closed = (ActionBar.getCurrentActionBarHeight() - dp(44)) / 2f;
            actionsLayout.setTranslationY((open - closed) * (1f - progress));
            backView.setTranslationY((open - closed) * (1f - progress));
        }
    }

    public void updateColors() {
        final int ink = color(MaktubTokens.ON_SURFACE);
        final boolean defaultSkin = MaktubSkin.current() == MaktubSkin.DEFAULT;
        final int iconColor = defaultSkin ? color(MaktubTokens.ON_SURFACE_VARIANT) : ink;
        final float size = defaultSkin ? 24 : 23;
        titleView.setTextColor(ink);
        largeTitleView.setTextColor(ink);
        final Drawable back = MaktubIcons.back();
        back.setColorFilter(new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN));
        backView.setImageDrawable(back);
        searchView.setImageDrawable(SettingsIcons.create(MaktubIcons.SEARCH, size, iconColor));
        qrView.setImageDrawable(SettingsIcons.create(SettingsIcons.QR, size, iconColor));
        final int selector = Theme.multAlpha(ink, 0.08f);
        for (ImageView view : new ImageView[]{backView, searchView, qrView}) {
            view.setBackground(Theme.createSelectorDrawable(selector, 1, dp(22)));
        }
        if (MaktubSkin.isOneUi()) {
            final GradientDrawable capsule = new GradientDrawable();
            capsule.setCornerRadius(dp(22));
            capsule.setColor(color(MaktubTokens.NAV));
            actionsLayout.setBackground(capsule);
            backView.setBackground(Theme.createSimpleSelectorCircleDrawable(dp(44), color(MaktubTokens.NAV), selector));
        }
    }

    private int color(int token) {
        return MaktubTokens.color(token, resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark());
    }

    static int pick(int def, int oneui, int hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }

    /** The page color behind the header: rows that scroll under the title do not show through it. */
    public static class PageFade extends android.graphics.drawable.Drawable {
        public static final int FADE = 12;
        private final android.graphics.Paint paint = new android.graphics.Paint();
        private final Theme.ResourcesProvider resourcesProvider;
        private android.graphics.LinearGradient gradient;
        private int gradientColor, gradientBottom, alpha = 0xFF;

        public PageFade(Theme.ResourcesProvider resourcesProvider) {
            this.resourcesProvider = resourcesProvider;
        }

        @Override
        public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
            final android.graphics.Rect b = getBounds();
            final int color = Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider);
            final int solid = b.bottom - org.telegram.messenger.AndroidUtilities.dp(FADE);
            if (gradient == null || gradientColor != color || gradientBottom != b.bottom) {
                gradientColor = color;
                gradientBottom = b.bottom;
                gradient = new android.graphics.LinearGradient(0, solid, 0, b.bottom, color, color & 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP);
            }
            paint.setShader(gradient); // clamped: the solid color above the fade
            paint.setAlpha(alpha);
            canvas.drawRect(b, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
