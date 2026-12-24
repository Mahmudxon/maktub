package org.telegram.ui.Components;

import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

public class ArchiveHelp extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

    private int currentAccount;
    private LinkSpanDrawable.LinksTextView subtitleTextView;
    private Runnable linkCallback;

    public ArchiveHelp(Context context, int currentAccount, Theme.ResourcesProvider resourcesProvider, @NonNull Runnable linkCallback, Runnable buttonCallback) {
        super(context);

        this.currentAccount = currentAccount;
        this.linkCallback = linkCallback;
        ContactsController.getInstance(currentAccount).loadGlobalPrivacySetting();

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        addView(layout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));

        final int textGravity = MaktubSkin.isHyperOs() ? Gravity.CENTER_HORIZONTAL : LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
        final int side = MaktubTokens.cardPadding() + 12;


        TextView titleTextView = new TextView(context);
        titleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textDialogTitle());
        ThemeBind.textColor(titleTextView, Theme.key_dialogTextBlack, resourcesProvider);
        titleTextView.setTypeface(MaktubFonts.weight(MaktubSkin.isOneUi() ? 700 : MaktubSkin.isHyperOs() ? 500 : 600));
        titleTextView.setGravity(textGravity);
        titleTextView.setText(LocaleController.getString(R.string.ArchiveHintHeader1));
        layout.addView(titleTextView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, side, buttonCallback != null ? 26 : 0, side, 6));

        subtitleTextView = new LinkSpanDrawable.LinksTextView(context);
        subtitleTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        ThemeBind.textColor(subtitleTextView, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
        subtitleTextView.setGravity(textGravity);
        updateText();
        layout.addView(subtitleTextView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, side, 0, side, 14));

        layout.addView(
            makeHint(R.drawable.msg_archive_archive, LocaleController.getString("ArchiveHintSection1"), LocaleController.getString("ArchiveHintSection1Info"), resourcesProvider),
            LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL, 0, 0, 0, 0)
        );
        layout.addView(
            makeHint(R.drawable.msg_archive_hide, LocaleController.getString("ArchiveHintSection2"), LocaleController.getString("ArchiveHintSection2Info"), resourcesProvider),
            LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL, 0, 0, 0, 0)
        );
        layout.addView(
            makeHint(R.drawable.msg_archive_stories, LocaleController.getString("ArchiveHintSection3"), LocaleController.getString("ArchiveHintSection3Info"), resourcesProvider),
            LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.FILL_HORIZONTAL, 0, 0, 0, 0)
        );

        if (buttonCallback != null) {
            ButtonWithCounterView button = new ButtonWithCounterView(context, resourcesProvider).setRound();
            button.setText(LocaleController.getString("GotIt"), false);
            button.setOnClickListener(e -> buttonCallback.run());
            layout.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, MaktubSkin.current() == MaktubSkin.DEFAULT ? 52 : 50, 14, 14, 14, 10));
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(Math.min(AndroidUtilities.dp(400), MeasureSpec.getSize(widthMeasureSpec)), MeasureSpec.EXACTLY), heightMeasureSpec);
    }

    private void updateText() {
        boolean keep = true;
        TLRPC.GlobalPrivacySettings settings = ContactsController.getInstance(currentAccount).getGlobalPrivacySettings();
        if (settings != null) {
            keep = settings.keep_archived_unmuted;
        }
        String subtitle = LocaleController.getString(keep ? "ArchiveHintSubtitle" : "ArchiveHintSubtitleUnmutedMove");
        SpannableStringBuilder linkedSubtitle = AndroidUtilities.replaceSingleTag(subtitle, Theme.key_chat_messageLinkIn, 0, linkCallback);
        SpannableString arrow = new SpannableString(">");
        Drawable imageDrawable = getContext().getResources().getDrawable(R.drawable.msg_arrowright).mutate();
        imageDrawable.setColorFilter(new PorterDuffColorFilter(Theme.key_chat_messageLinkIn, PorterDuff.Mode.SRC_IN));
        ColoredImageSpan span = new ColoredImageSpan(imageDrawable);
        span.setColorKey(Theme.key_chat_messageLinkIn);
        span.setSize(dp(18));
        span.setWidth(dp(11));
        span.setTranslateX(-dp(5));
        arrow.setSpan(span, 0, arrow.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        subtitleTextView.setText(AndroidUtilities.replaceCharSequence(">", linkedSubtitle, arrow));
    }

    private FrameLayout makeHint(int resId, CharSequence title, CharSequence subtitle, Theme.ResourcesProvider resourcesProvider) {
        final int left = MaktubTokens.cardPadding();
        final int textLeft = MaktubRows.textLeftWithIcon();
        FrameLayout hint = new FrameLayout(getContext());
        hint.setPadding(0, dp(9), 0, dp(9));

        ImageView imageView = new ImageView(getContext());
        imageView.setScaleType(ImageView.ScaleType.CENTER);
        imageView.setImageResource(resId);
        if (MaktubRows.hasIconTile()) {
            ThemeBind.colorFilter(imageView, Theme.key_windowBackgroundWhiteGrayIcon, resourcesProvider, PorterDuff.Mode.SRC_IN);
            imageView.setBackground(Theme.createCircleDrawable(dp(40), MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER, MaktubRows.isDark(resourcesProvider))));
            hint.addView(imageView, LayoutHelper.createFrame(40, 40, Gravity.LEFT | Gravity.CENTER_VERTICAL, left + 8, 0, 0, 0));
        } else {
            ThemeBind.colorFilter(imageView, Theme.key_dialogTextBlack, resourcesProvider, PorterDuff.Mode.SRC_IN);
            hint.addView(imageView, LayoutHelper.createFrame(24, 24, Gravity.LEFT | Gravity.CENTER_VERTICAL, left + 8, 0, 0, 0));
        }

        LinearLayout textLayout = new LinearLayout(getContext());
        textLayout.setOrientation(LinearLayout.VERTICAL);
        TextView textView1 = new TextView(getContext());
        ThemeBind.textColor(textView1, Theme.key_dialogTextBlack, resourcesProvider);
        textView1.setTypeface(MaktubRows.titleTypeface());
        textView1.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textRowTitle());
        textView1.setText(title);
        textLayout.addView(textView1, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        TextView textView2 = new TextView(getContext());
        ThemeBind.textColor(textView2, Theme.key_windowBackgroundWhiteGrayText2, resourcesProvider);
        textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubRows.subtitleSize());
        textView2.setText(subtitle);
        textLayout.addView(textView2, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 1, 0, 0));
        hint.addView(textLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL, textLeft + 10, 0, 24, 0));

        return hint;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getInstance(currentAccount).addWeakObserver(this, NotificationCenter.privacyRulesUpdated);
        updateText();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.privacyRulesUpdated);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.privacyRulesUpdated) {
            updateText();
        }
    }
}
