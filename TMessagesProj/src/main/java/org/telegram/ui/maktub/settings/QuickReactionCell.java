package org.telegram.ui.maktub.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;

import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.SettingsActivity;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** "Quick reaction" with the chosen reaction at the end of the row, in a pill in the default skin. */
public class QuickReactionCell extends FrameLayout {

    private final int account;
    private final SettingsActivity.SettingCell cell;
    private final FrameLayout pill;
    private final BackupImageView imageView;

    public QuickReactionCell(Context context, int account) {
        super(context);
        this.account = account;
        cell = new SettingsActivity.SettingCell(context, null);
        addView(cell, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        final boolean chip = MaktubSkin.current() == MaktubSkin.DEFAULT;
        pill = new FrameLayout(context);
        imageView = new BackupImageView(context);
        pill.addView(imageView, LayoutHelper.createFrame(chip ? 18 : 24, chip ? 18 : 24, Gravity.CENTER));
        final int end = chip ? 14 : MaktubSkin.isOneUi() ? 20 : 40;
        final boolean rtl = LocaleController.isRTL;
        addView(pill, LayoutHelper.createFrame(chip ? 38 : 24, chip ? 30 : 24, (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, rtl ? end : 0, 0, rtl ? 0 : end, 0));
    }

    public void update() {
        cell.set(SettingsActivity.SettingCell.TINTED, SettingsActivity.SettingCell.TINTED, R.drawable.msg2_reactions2, getString(R.string.DoubleTapSetting), null, null);
        pill.setBackground(MaktubSkin.current() == MaktubSkin.DEFAULT ? Theme.createRoundRectDrawable(dp(15), MaktubTokens.color(MaktubTokens.TERTIARY_CONTAINER)) : null);
        final MediaDataController media = MediaDataController.getInstance(account);
        final String reaction = media.getDoubleTapReaction();
        boolean shown = false;
        if (reaction != null && reaction.startsWith("animated_")) {
            try {
                final AnimatedEmojiDrawable drawable = AnimatedEmojiDrawable.make(account, AnimatedEmojiDrawable.CACHE_TYPE_KEYBOARD, Long.parseLong(reaction.substring(9)));
                drawable.addView(imageView);
                imageView.setImageDrawable(drawable);
                shown = true;
            } catch (NumberFormatException ignore) {}
        } else if (reaction != null) {
            final TLRPC.TL_availableReaction available = media.getReactionsMap().get(reaction);
            if (available != null) {
                imageView.getImageReceiver().setImage(ImageLocation.getForDocument(available.center_icon), "100_100_lastreactframe", DocumentObject.getSvgThumb(available.static_icon.thumbs, Theme.key_windowBackgroundGray, 1.0f), "webp", available, 1);
                shown = true;
            }
        }
        pill.setVisibility(shown ? VISIBLE : GONE);
    }
}
