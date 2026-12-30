package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;

/**
 * The header of the chat list, laid over the action bar: search and the account's avatar at the end,
 * and in the One UI and HyperOS skins a large title under the action bar that scrolls away with the list.
 * The small title stays in the action bar itself.
 */
public class MaktubHeaderView extends FrameLayout {

    /** The part of the header under the action bar that scrolls away, dp. */
    public static final int EXPANDED_EXTRA = pick(0, 128, 75);
    /** The width taken by the buttons at the end of the action bar, dp. */
    public static final int ACTIONS_WIDTH = 100;

    public interface Delegate {
        void onSearchClick();
        void onAvatarClick();
        boolean onAvatarLongClick(View avatar);
    }

    private final int currentAccount;
    private final Theme.ResourcesProvider resourcesProvider;
    private final MaktubHolidayView holidayView;
    private final LinearLayout largeTitleLayout;
    private final TextView largeTitleView;
    private final TextView subtitleView;
    private final LinearLayout actionsLayout;
    private final ImageView searchView;
    private final FrameLayout avatarContainer;
    private final BackupImageView avatarView;
    private final AvatarDrawable avatarDrawable = new AvatarDrawable();
    private int topInset;
    private CharSequence status;
    private float progress = -1;

    public MaktubHeaderView(Context context, int account, Theme.ResourcesProvider resourcesProvider, Delegate delegate) {
        super(context);
        this.currentAccount = account;
        this.resourcesProvider = resourcesProvider;
        setClipChildren(false);

        holidayView = new MaktubHolidayView(context, resourcesProvider, false);
        addView(holidayView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        final boolean oneUi = MaktubSkin.isOneUi();
        largeTitleLayout = new LinearLayout(context);
        largeTitleLayout.setOrientation(LinearLayout.VERTICAL);
        largeTitleLayout.setGravity(oneUi ? Gravity.CENTER : Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT));

        largeTitleView = new TextView(context);
        largeTitleView.setText(getString(R.string.AppNameShort));
        largeTitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textLargeTitle());
        largeTitleView.setTypeface(MaktubFonts.weight(oneUi ? 700 : 500));
        largeTitleView.setLetterSpacing(oneUi ? -0.0156f : -0.0125f);
        largeTitleView.setGravity(Gravity.CENTER_VERTICAL);
        largeTitleView.setIncludeFontPadding(false);
        largeTitleView.setSingleLine();
        largeTitleLayout.addView(largeTitleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 40));

        subtitleView = new TextView(context);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, oneUi ? 15 : 14);
        subtitleView.setTypeface(MaktubFonts.weight(oneUi ? 600 : 400));
        subtitleView.setSingleLine();
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setIncludeFontPadding(false);
        subtitleView.setGravity(Gravity.CENTER_VERTICAL);
        largeTitleLayout.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 20, 0, oneUi ? 4 : 2, 0, 0));

        if (EXPANDED_EXTRA > 0) {
            final LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
            lp.leftMargin = lp.rightMargin = dp(oneUi ? 24 : 16);
            addView(largeTitleLayout, lp);
        }

        actionsLayout = new LinearLayout(context);
        actionsLayout.setOrientation(LinearLayout.HORIZONTAL);
        actionsLayout.setGravity(Gravity.CENTER_VERTICAL);
        if (oneUi) {
            actionsLayout.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            actionsLayout.setClipToOutline(true);
            actionsLayout.setElevation(dp(2));
        }

        searchView = new ImageView(context);
        searchView.setScaleType(ImageView.ScaleType.CENTER);
        searchView.setContentDescription(getString(R.string.Search));
        searchView.setOnClickListener(v -> delegate.onSearchClick());
        actionsLayout.addView(searchView, LayoutHelper.createLinear(48, 44));

        final int avatarSize = pick(36, 30, 30);
        avatarContainer = new FrameLayout(context);
        avatarContainer.setContentDescription(getString(R.string.Settings));
        avatarContainer.setOnClickListener(v -> delegate.onAvatarClick());
        avatarContainer.setOnLongClickListener(delegate::onAvatarLongClick);
        avatarView = new BackupImageView(context);
        avatarView.setRoundRadius(dp(avatarSize / 2f));
        avatarContainer.addView(avatarView, LayoutHelper.createFrame(avatarSize, avatarSize, Gravity.CENTER));
        actionsLayout.addView(avatarContainer, LayoutHelper.createLinear(48, 44));

        // on the right in right-to-left languages too: the action bar under it keeps its title on the left there
        final LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(44), Gravity.TOP | Gravity.RIGHT);
        lp.leftMargin = lp.rightMargin = dp(pick(8, 4, 4));
        addView(actionsLayout, lp);

        updateColors();
        update();
        progress = 0;
        updateLayout();
    }

    /** The whole height of the open header, px. */
    public int getFullHeight() {
        return topInset + ActionBar.getCurrentActionBarHeight() + getLargeTitleHeight();
    }

    /** The status bar's height is not known yet when the header is made. */
    public void setTopInset(int inset) {
        if (topInset == inset) {
            return;
        }
        topInset = inset;
        holidayView.setTopInset(inset);
        updateLayout();
    }

    private int layoutActionBar;

    private void updateLayout() {
        final int actionBar = layoutActionBar = ActionBar.getCurrentActionBarHeight();
        if (EXPANDED_EXTRA > 0) {
            // One UI: centered between the top of the screen and the buttons; HyperOS: under the row of icons
            final boolean oneUi = MaktubSkin.isOneUi();
            final LayoutParams lp = (LayoutParams) largeTitleLayout.getLayoutParams();
            lp.height = oneUi ? getFullHeight() - dp(52) : dp(62);
            lp.topMargin = oneUi ? 0 : topInset + actionBar;
            largeTitleLayout.setLayoutParams(lp);
        }
        final LayoutParams lp = (LayoutParams) actionsLayout.getLayoutParams();
        lp.topMargin = topInset + (actionBar - dp(44)) / 2;
        actionsLayout.setLayoutParams(lp);
        if (searchField != null) {
            final LayoutParams fieldParams = (LayoutParams) searchField.getLayoutParams();
            fieldParams.topMargin = topInset + (actionBar - dp(52)) / 2;
            searchField.setLayoutParams(fieldParams);
        }
        final float value = progress;
        progress = -1;
        setProgress(value);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (layoutActionBar != ActionBar.getCurrentActionBarHeight()) { // the device was turned or unfolded
            updateLayout();
        }
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(getFullHeight(), MeasureSpec.EXACTLY));
    }

    /** 0: the large title is open, 1: only the action bar is left. */
    public void setProgress(float value) {
        value = Math.max(0, Math.min(1, value));
        if (progress == value) {
            return;
        }
        progress = value;
        holidayView.setProgress(value, compact);
        final float large = Math.max(0, 1f - value * 1.8f);
        largeTitleLayout.setAlpha(large);
        largeTitleLayout.setTranslationY(-dp(EXPANDED_EXTRA) * value * 0.6f);
        largeTitleLayout.setVisibility(large > 0 && !compact ? VISIBLE : INVISIBLE);
        if (MaktubSkin.isOneUi() && !compact) {
            final int expandedTop = ActionBar.getCurrentActionBarHeight() + dp(EXPANDED_EXTRA - 8 - 44);
            final int collapsedTop = (ActionBar.getCurrentActionBarHeight() - dp(44)) / 2;
            actionsLayout.setTranslationY((expandedTop - collapsedTop) * (1f - value));
        } else {
            actionsLayout.setTranslationY(0);
        }
    }

    /** How much of the small title in the action bar is shown. */
    public float getSmallTitleAlpha() {
        return searchField != null ? 0f : EXPANDED_EXTRA == 0 || compact ? 1f : Math.max(0, Math.min(1, (progress - 0.55f) / 0.45f));
    }

    public void setHeaderAlpha(float alpha) {
        setAlpha(alpha);
        setVisibility(alpha > 0 ? VISIBLE : GONE);
    }

    private TextView searchField;
    private boolean compact;

    /** Beside a chat there is no large title. */
    public void setCompact(boolean value) {
        if (compact != value) {
            compact = value;
            largeTitleLayout.setVisibility(value ? GONE : VISIBLE);
            updateLayout();
            requestLayout();
        }
    }

    /** What the large title adds to the action bar, px. */
    public int getLargeTitleHeight() {
        return compact ? 0 : dp(EXPANDED_EXTRA);
    }

    /** The rail of a tablet has the title and the account; the default skin has a search field in their place. */
    public void setRailMode(boolean rail) {
        avatarContainer.setVisibility(rail ? GONE : VISIBLE);
        if (MaktubSkin.current() != MaktubSkin.DEFAULT || rail == (searchField != null)) {
            return;
        }
        actionsLayout.setVisibility(rail ? GONE : VISIBLE);
        holidayView.setHidden(rail);
        if (rail) {
            searchField = new TextView(getContext());
            searchField.setText(getString(R.string.Search));
            searchField.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            searchField.setTypeface(MaktubFonts.weight(400));
            searchField.setGravity(Gravity.CENTER_VERTICAL);
            searchField.setPadding(dp(18), 0, dp(18), 0);
            searchField.setCompoundDrawablePadding(dp(12));
            searchField.setOnClickListener(v -> searchView.callOnClick());
            final LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(52), Gravity.TOP);
            lp.leftMargin = lp.rightMargin = dp(12);
            addView(searchField, lp);
        } else {
            removeView(searchField);
            searchField = null;
        }
        updateColors();
        updateLayout();
    }

    public View getAvatarView() {
        return avatarContainer;
    }

    /** The connection state ("Connecting...") takes the place of the unread count. */
    public void setStatus(@Nullable CharSequence status) {
        this.status = status;
        update();
    }

    public void update() {
        holidayView.update();
        final TLRPC.User user = UserConfig.getInstance(currentAccount).getCurrentUser();
        if (user != null) {
            avatarDrawable.setInfo(currentAccount, user);
            avatarView.setForUserOrChat(user, avatarDrawable);
        } else {
            avatarView.setImageDrawable(null);
        }
        final CharSequence text;
        if (!TextUtils.isEmpty(status)) {
            text = status;
        } else {
            final int unread = MessagesStorage.getInstance(currentAccount).getMainUnreadCount();
            text = unread > 0 ? LocaleController.formatPluralString("MaktubUnread", unread) : getString(R.string.MaktubNoUnread);
        }
        if (!TextUtils.equals(text, subtitleView.getText())) {
            subtitleView.setText(text);
        }
    }

    public void updateColors() {
        holidayView.invalidate();
        final int ink = color(MaktubTokens.ON_SURFACE);
        final int inkVariant = color(MaktubTokens.ON_SURFACE_VARIANT);
        largeTitleView.setTextColor(ink);
        subtitleView.setTextColor(inkVariant);
        final boolean defaultSkin = MaktubSkin.current() == MaktubSkin.DEFAULT;
        searchView.setImageDrawable(MaktubIcons.create(MaktubIcons.SEARCH, defaultSkin ? 24 : 23, defaultSkin ? 2f : 1.8f, defaultSkin ? inkVariant : ink));
        final int selector = Theme.multAlpha(ink, 0.08f);
        if (searchField != null) {
            searchField.setTextColor(inkVariant);
            searchField.setCompoundDrawablesWithIntrinsicBounds(MaktubIcons.create(MaktubIcons.SEARCH, 24, 2f, inkVariant), null, null, null);
            searchField.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(26), color(MaktubTokens.FIELD), selector));
        }
        searchView.setBackground(Theme.createSelectorDrawable(selector, 1, dp(22)));
        avatarContainer.setBackground(Theme.createSelectorDrawable(selector, 1, dp(22)));
        if (MaktubSkin.isOneUi()) {
            final GradientDrawable capsule = new GradientDrawable();
            capsule.setCornerRadius(dp(22));
            capsule.setColor(color(MaktubTokens.NAV));
            actionsLayout.setBackground(capsule);
        }
    }

    private int color(int token) {
        return MaktubTokens.color(token, resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark());
    }

    private static int pick(int def, int oneui, int hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }

    /** The word "Maktub" as a white drawable, tinted with a MULTIPLY color filter where Telegram had its logo. */
    public static Drawable createWordmark() {
        return new Wordmark();
    }

    private static final class Wordmark extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String text = getString(R.string.AppNameShort);
        private final int width;
        private final int height;

        Wordmark() {
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(pick(26, 21, 20)));
            paint.setTypeface(MaktubFonts.weight(MaktubSkin.isHyperOs() ? 500 : 600));
            paint.setLetterSpacing(-0.0115f);
            width = (int) Math.ceil(paint.measureText(text));
            height = (int) Math.ceil(paint.descent() - paint.ascent());
        }

        @Override
        public void draw(@NonNull android.graphics.Canvas canvas) {
            canvas.drawText(text, getBounds().left, getBounds().exactCenterY() - (paint.ascent() + paint.descent()) / 2f, paint);
        }

        @Override
        public int getIntrinsicWidth() {
            return width;
        }

        @Override
        public int getIntrinsicHeight() {
            return height;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable android.graphics.ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }
}
