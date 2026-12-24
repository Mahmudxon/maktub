package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.UserCell;
import org.telegram.ui.Components.AvatarsImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.entry.EntryStyle;
import org.telegram.ui.maktub.entry.EntryTiles;

import java.util.ArrayList;

/** A call in the list: who, an arrow with the direction and the time, a button that calls again. */
public class CallRowCell extends FrameLayout implements Theme.Colorable {

    public static final String VIDEO = "M4.5 6.5h8A2.5 2.5 0 0 1 15 9v6a2.5 2.5 0 0 1-2.5 2.5h-8A2.5 2.5 0 0 1 2 15V9a2.5 2.5 0 0 1 2.5-2.5zM15 11l6-3.2v8.4L15 13";
    private static final String ARROW_IN = "M18 6L7 17M7 8.5V17h8.5", ARROW_OUT = "M6 18L17 7M8.5 7H17v8.5";

    private final Person person;
    private final AvatarsImageView avatarsView;
    private final ImageView callView;
    private boolean missed, red;

    public CallRowCell(Context context) {
        super(context);
        person = new Person(context);
        final boolean rtl = LocaleController.isRTL;
        addView(person, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, rtl ? 40 : 0, 0, rtl ? 0 : 40, 0));

        avatarsView = new AvatarsImageView(context, false);
        avatarsView.setAvatarsTextSize(dp(18));
        avatarsView.setStepFactor(0.4f);
        avatarsView.setSize(dp(EntryStyle.pick(32, 28, 28)));
        avatarsView.setCentered(true);
        avatarsView.setVisibility(GONE);
        addView(avatarsView, LayoutHelper.createFrame(EntryStyle.pick(84, 76, 76), LayoutHelper.MATCH_PARENT, rtl ? Gravity.RIGHT : Gravity.LEFT));

        callView = new ImageView(context);
        callView.setScaleType(ImageView.ScaleType.CENTER);
        final int end = EntryStyle.pick(8, 10, 10);
        addView(callView, LayoutHelper.createFrame(48, 48, (rtl ? Gravity.LEFT : Gravity.RIGHT) | Gravity.CENTER_VERTICAL, end, 0, end, 0));
    }

    public static int dividerInset() {
        return 76;
    }

    /**
     * @param name null for the user's own name
     * @param group everyone in a conference call, null for a call with one person
     */
    public void set(@Nullable TLRPC.User user, @Nullable CharSequence name, @Nullable ArrayList<TLRPC.User> group, int account,
                    boolean outgoing, boolean missed, boolean video, CharSequence info, OnClickListener onCall) {
        this.missed = missed && !outgoing;
        this.red = missed;
        final SpannableStringBuilder status = new SpannableStringBuilder("a");
        status.setSpan(new ArrowSpan(MaktubIcons.create(outgoing ? ARROW_OUT : ARROW_IN, 15, 2.4f, 0xFFFFFFFF)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        status.append(getString(outgoing ? missed ? R.string.MaktubCallCancelled : R.string.MaktubCallOutgoing : missed ? R.string.MaktubCallMissed : R.string.MaktubCallIncoming));
        status.append(" · ").append(info);
        person.setCall(user, name, status, group != null);
        avatarsView.setVisibility(group != null ? VISIBLE : GONE);
        if (group != null) {
            for (int i = 0; i < 3; i++) {
                avatarsView.setObject(i, account, i < group.size() ? group.get(i) : null);
            }
            avatarsView.commitTransition(false);
        }
        callView.setImageDrawable(MaktubIcons.create(video ? VIDEO : EntryTiles.PHONE, 24, EntryStyle.pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        callView.setContentDescription(getString(video ? R.string.VideoCall : R.string.Call));
        callView.setOnClickListener(onCall);
        updateColors();
    }

    public void setChecked(boolean checked, boolean animated) {
        person.setChecked(checked, animated);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(72), MeasureSpec.EXACTLY));
    }

    @Override
    public void updateColors() {
        callView.setColorFilter(MaktubTokens.color(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.PRIMARY : MaktubTokens.ON_SURFACE));
        callView.setBackground(Theme.createSelectorDrawable(EntryStyle.withAlpha(MaktubTokens.ON_SURFACE, .1f), Theme.RIPPLE_MASK_CIRCLE_20DP));
        person.updateNameColor();
        person.invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }

    @SuppressLint("ViewConstructor")
    private class Person extends UserCell {
        Person(Context context) {
            super(context, 9, 1, false);
            setAvatarPadding(9, 3);
            final int extra = EntryStyle.pick(4, 6, 6);
            setPadding(0, dp(extra), 0, 0);
            if (MaktubSkin.current() == MaktubSkin.DEFAULT) {
                setAvatarPadding(9, 9);
                final LayoutParams lp = (LayoutParams) avatarImageView.getLayoutParams();
                lp.width = lp.height = dp(52);
                lp.topMargin = dp(10 - extra);
            }
        }

        void setCall(TLRPC.User user, CharSequence name, CharSequence status, boolean group) {
            setData(user == null ? new TLRPC.TL_userEmpty() : user, name, status, 0);
            if (group) {
                nameTextView.setRightDrawable(null);
                nameTextView.setLeftDrawable(null);
            }
            avatarImageView.setVisibility(group ? INVISIBLE : VISIBLE);
            avatarImageView.setRoundRadius(dp(26));
            // the color of a missed call is set by the row
            ThemeBind.clear(nameTextView);
        }

        void updateNameColor() {
            nameTextView.setTextColor(MaktubTokens.color(missed ? MaktubTokens.ERROR : MaktubTokens.ON_SURFACE));
            statusTextView.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT));
            statusTextView.invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            setMeasuredDimension(getMeasuredWidth(), dp(72));
        }
    }

    private class ArrowSpan extends ReplacementSpan {
        private final Drawable drawable;

        ArrowSpan(Drawable drawable) {
            this.drawable = drawable;
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt fm) {
            return dp(20);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, @NonNull Paint paint) {
            final int size = dp(15), cy = (int) (y + (paint.ascent() + paint.descent()) / 2f);
            final int color = MaktubTokens.color(red ? MaktubTokens.ERROR : MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.TERTIARY : MaktubTokens.ON_SURFACE_VARIANT);
            drawable.setColorFilter(new android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN));
            drawable.setBounds((int) x, cy - size / 2, (int) x + size, cy - size / 2 + size);
            drawable.draw(canvas);
        }
    }
}
