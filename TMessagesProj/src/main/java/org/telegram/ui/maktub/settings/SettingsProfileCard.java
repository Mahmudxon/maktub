package org.telegram.ui.maktub.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.maktub.settings.SettingsHeaderView.pick;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.PhoneFormat.PhoneFormat;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.HashSet;

/** The own account at the top of the settings: opens the profile, the pencil opens the account's details. */
public class SettingsProfileCard extends LinearLayout implements Theme.Colorable {

    public static final int AVATAR_SIZE = 64;

    /** Holds the avatar of the screen, which also uploads a new photo. */
    public final FrameLayout avatarContainer;
    private final TextView nameView;
    private final TextView phoneView;
    private final TextView usernameView;
    private final ImageView editView;
    private final Theme.ResourcesProvider resourcesProvider;

    public SettingsProfileCard(Context context, Theme.ResourcesProvider resourcesProvider, View.OnClickListener onEdit) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        // supportsRtl is off in the manifest: the sides, the order and the gravity are mirrored by hand
        final boolean rtl = LocaleController.isRTL;
        final int start = dp(pick(16, 20, 16)), end = dp(pick(16, 16, 6));
        setPadding(rtl ? end : start, dp(16), rtl ? start : end, dp(16));

        avatarContainer = new FrameLayout(context);
        addView(avatarContainer, new LayoutParams(dp(AVATAR_SIZE), dp(AVATAR_SIZE)));

        final LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        nameView = text(context, 20, pick(600, 700, 500));
        phoneView = text(context, 14, 400);
        usernameView = text(context, 14, 400);
        texts.addView(nameView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 26));
        texts.addView(phoneView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 20));
        texts.addView(usernameView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 20));
        final LayoutParams textParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        textParams.leftMargin = dp(rtl ? 12 : 16);
        textParams.rightMargin = dp(rtl ? 16 : 12);
        addView(texts, rtl ? 0 : -1, textParams);

        editView = new ImageView(context);
        editView.setScaleType(ImageView.ScaleType.CENTER);
        editView.setContentDescription(getString(R.string.MaktubEditProfile));
        editView.setOnClickListener(onEdit);
        addView(editView, rtl ? 0 : -1, new LayoutParams(dp(44), dp(44)));
        updateColors();
    }

    private static TextView text(Context context, int size, int weight) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTypeface(MaktubFonts.weight(weight));
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER_VERTICAL | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT));
        return view;
    }

    public void setUser(TLRPC.User user) {
        nameView.setText(UserObject.getUserName(user));
        setOrHide(phoneView, user == null || TextUtils.isEmpty(user.phone) ? null : PhoneFormat.getInstance().format("+" + user.phone));
        final String username = UserObject.getPublicUsername(user);
        setOrHide(usernameView, TextUtils.isEmpty(username) ? null : "@" + username);
    }

    private static void setOrHide(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? GONE : VISIBLE);
    }

    @Override
    public void updateColors() {
        final boolean dark = resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
        final int ink = MaktubTokens.color(MaktubTokens.ON_SURFACE, dark);
        final int variant = MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark);
        nameView.setTextColor(ink);
        phoneView.setTextColor(variant);
        usernameView.setTextColor(variant);
        final boolean defaultSkin = MaktubSkin.current() == MaktubSkin.DEFAULT;
        final int icon = defaultSkin ? MaktubTokens.color(MaktubTokens.ON_PRIMARY_CONTAINER, dark) : ink;
        editView.setImageDrawable(SettingsIcons.create(SettingsIcons.EDIT, 22, icon));
        final int pressed = Theme.multAlpha(icon, 0.1f);
        if (MaktubSkin.isHyperOs()) {
            editView.setBackground(Theme.createSelectorDrawable(pressed, 1, dp(22)));
        } else {
            final int fill = defaultSkin ? MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER, dark) : Theme.multAlpha(ink, 0.08f);
            editView.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(pick(16, 22, 22)), fill, Theme.blendOver(fill, pressed)));
        }
    }

    @Override
    public void addColorKeys(HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
        colors.add(Theme.key_windowBackgroundWhite);
    }
}
