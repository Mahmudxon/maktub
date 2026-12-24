package org.telegram.ui.Cells;

import android.content.Context;
import android.graphics.Canvas;
import android.util.LongSparseArray;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.group.MaktubPillButton;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;

public class MemberRequestCell extends FrameLayout {

    private final AvatarDrawable avatarDrawable = new AvatarDrawable();
    private final BackupImageView avatarImageView = new BackupImageView(getContext());
    private final SimpleTextView nameTextView = new SimpleTextView(getContext());
    private final SimpleTextView statusTextView = new SimpleTextView(getContext());

    private TLRPC.TL_chatInviteImporter importer;
    private boolean isNeedDivider;
    private static final int BUTTONS_TOP = 64;
    private final int textStart;

    public MemberRequestCell(@NonNull Context context, OnClickListener clickListener, boolean isChannel) {
        super(context);

        final boolean rtl = LocaleController.isRTL;
        final boolean pills = MaktubSkin.current() != MaktubSkin.DEFAULT;
        final int side = MaktubSkin.isOneUi() ? 16 : MaktubSkin.isHyperOs() ? 16 : 12;
        final int end = MaktubSkin.isOneUi() ? 20 : 16;
        final int avatar = pills ? 44 : 48;
        textStart = side + avatar + (MaktubSkin.isOneUi() ? 16 : pills ? 14 : 12);

        avatarImageView.setRoundRadius(AndroidUtilities.dp(avatar / 2f));
        addView(avatarImageView, LayoutHelper.createFrame(avatar, avatar, rtl ? Gravity.RIGHT : Gravity.LEFT, side, 10, side, 0));

        nameTextView.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        nameTextView.setMaxLines(1);
        ThemeBind.textColor(nameTextView, Theme.key_windowBackgroundWhiteBlackText);
        nameTextView.setTextSize(MaktubTokens.textRowTitle());
        nameTextView.setTypeface(MaktubRows.titleTypeface());
        addView(nameTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 24, Gravity.TOP, rtl ? end : textStart, 11, rtl ? textStart : end, 0));

        statusTextView.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
        statusTextView.setMaxLines(1);
        ThemeBind.textColor(statusTextView, Theme.key_windowBackgroundWhiteGrayText);
        statusTextView.setTextSize(pills ? 14 : 13);
        addView(statusTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 20, Gravity.TOP, rtl ? end : textStart, 35, rtl ? textStart : end, 0));

        final MaktubPillButton addButton = new MaktubPillButton(context, MaktubSkin.isOneUi() ? MaktubPillButton.GRAY : pills ? MaktubPillButton.TONAL : MaktubPillButton.FILL, null);
        addButton.setText(LocaleController.getString(R.string.MaktubRequestAccept));
        addButton.setContentDescription(LocaleController.getString(isChannel ? R.string.AddToChannel : R.string.AddToGroup));
        addButton.setOnClickListener(v -> {
            if (clickListener != null && importer != null) {
                clickListener.onAddClicked(importer);
            }
        });
        final MaktubPillButton dismissButton = new MaktubPillButton(context, MaktubPillButton.RED, null);
        dismissButton.setText(LocaleController.getString(R.string.MaktubRequestDecline));
        dismissButton.setOnClickListener(v -> {
            if (clickListener != null && importer != null) {
                clickListener.onDismissClicked(importer);
            }
        });

        final LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        if (pills) {
            addButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubSkin.isOneUi() ? 16 : 15);
            dismissButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubSkin.isOneUi() ? 16 : 15);
            buttons.addView(dismissButton, LayoutHelper.createLinear(0, 44, 1f, 0, 0, 4, 0));
            buttons.addView(addButton, LayoutHelper.createLinear(0, 44, 1f, 4, 0, 0, 0));
        } else {
            addButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            addButton.setPadding(AndroidUtilities.dp(18), 0, AndroidUtilities.dp(18), 0);
            dismissButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            dismissButton.setPadding(AndroidUtilities.dp(12), 0, AndroidUtilities.dp(12), 0);
            buttons.addView(addButton, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 44, 0, 0, 12, 0));
            buttons.addView(dismissButton, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 44));
        }
        addView(buttons, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 44, Gravity.TOP, rtl ? end : textStart, BUTTONS_TOP, rtl ? textStart : end, 0));
    }

    public void setData(LongSparseArray<TLRPC.User> users, TLRPC.TL_chatInviteImporter importer, boolean isNeedDivider) {
        this.importer = importer;
        this.isNeedDivider = isNeedDivider;
        setWillNotDraw(!isNeedDivider);

        TLRPC.User user = users.get(importer.user_id);
        avatarDrawable.setInfo(user);
        avatarImageView.setForUserOrChat(user, avatarDrawable);
        nameTextView.setText(UserObject.getUserName(user));
        String dateText = LocaleController.formatDateAudio(importer.date, false);
        if (importer.via_chatlist) {
            statusTextView.setText(LocaleController.getString(R.string.JoinedViaFolder));
        } else if (importer.approved_by == 0) {
            statusTextView.setText(LocaleController.formatString("RequestedToJoinAt", R.string.RequestedToJoinAt, dateText));
        } else {
            TLRPC.User approvedByUser = users.get(importer.approved_by);
            if (approvedByUser != null) {
                statusTextView.setText(LocaleController.formatString("AddedBy", R.string.AddedBy, UserObject.getFirstName(approvedByUser), dateText));
            } else {
                statusTextView.setText("");
            }
        }
    }

    public TLRPC.TL_chatInviteImporter getImporter() {
        return importer;
    }

    public BackupImageView getAvatarImageView() {
        return avatarImageView;
    }

    public String getStatus() {
        return statusTextView.getText().toString();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(BUTTONS_TOP + 44 + (MaktubSkin.current() == MaktubSkin.DEFAULT ? 12 : 14)), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (isNeedDivider) {
            MaktubRows.drawDivider(canvas, this, textStart, Theme.dividerPaint);
        }
    }


    public interface OnClickListener {

        void onAddClicked(TLRPC.TL_chatInviteImporter importer);

        void onDismissClicked(TLRPC.TL_chatInviteImporter importer);
    }
}
