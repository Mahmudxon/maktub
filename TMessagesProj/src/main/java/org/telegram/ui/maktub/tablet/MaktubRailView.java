package org.telegram.ui.maktub.tablet;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTabsView;
import org.telegram.ui.maktub.MaktubTokens;

/** The main tabs at the side of a tablet or an unfolded phone, with the new chat button and the account. */
public class MaktubRailView extends FrameLayout {

    public interface Delegate extends MaktubTabsView.Delegate {
        void onNewChatClick();
        void onAccountClick();
        boolean onAccountLongClick(View view);
    }

    private final int currentAccount;
    private final Theme.ResourcesProvider resourcesProvider;
    private final LinearLayout top;
    private final LinearLayout bottom;
    private final Item titleItem;
    private final Item newChatItem;
    private final Item[] tabs = new Item[4];
    private final Item accountItem;
    private final BackupImageView avatarView;
    private final AvatarDrawable avatarDrawable = new AvatarDrawable();
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int insetTop, insetBottom;
    private boolean wide;

    public MaktubRailView(Context context, int account, Theme.ResourcesProvider resourcesProvider, CharSequence[] titles, Delegate delegate) {
        super(context);
        this.currentAccount = account;
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);
        setOnClickListener(v -> {});

        top = new LinearLayout(context);
        top.setOrientation(LinearLayout.VERTICAL);
        addView(top, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
        bottom = new LinearLayout(context);
        bottom.setOrientation(LinearLayout.VERTICAL);
        addView(bottom, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        titleItem = new Item(context, Item.TITLE, getString(R.string.AppNameShort), null, null);
        top.addView(titleItem);

        newChatItem = new Item(context, Item.BUTTON, getString(R.string.MaktubNewChat), MaktubSkin.current() == MaktubSkin.DEFAULT ? "M12 5v14M5 12h14" : MaktubIcons.NEW_CHAT, null);
        newChatItem.setOnClickListener(v -> delegate.onNewChatClick());
        (MaktubSkin.isOneUi() ? bottom : top).addView(newChatItem);

        final String[] outline = {MaktubIcons.CHATS, MaktubIcons.CONTACTS, MaktubIcons.FEED, MaktubIcons.SETTINGS};
        final String[] full = {MaktubIcons.CHATS, MaktubIcons.CONTACTS_FULL, MaktubIcons.FEED_FULL, MaktubIcons.SETTINGS};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i] = new Item(context, Item.TAB, titles[i].toString(), outline[i], full[i]);
            tabs[i].setOnClickListener(v -> delegate.onTabClick(index));
            tabs[i].setOnLongClickListener(v -> delegate.onTabLongClick(index, v));
            top.addView(tabs[i]);
        }

        accountItem = new Item(context, Item.ACCOUNT, "", null, null);
        accountItem.setOnClickListener(v -> delegate.onAccountClick());
        accountItem.setOnLongClickListener(delegate::onAccountLongClick);
        avatarView = new BackupImageView(context);
        final FrameLayout accountLayout = new FrameLayout(context);
        accountLayout.addView(accountItem, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        accountLayout.addView(avatarView, LayoutHelper.createFrame(40, 40));
        bottom.addView(accountLayout);

        updateAccount();
        applyLayout();
        updateColors();
        select(0);
    }

    public void setInsets(int top, int bottom) {
        if (insetTop != top || insetBottom != bottom) {
            insetTop = top;
            insetBottom = bottom;
            applyLayout();
        }
    }

    public void setWide(boolean value) {
        if (wide != value) {
            wide = value;
            applyLayout();
        }
    }

    public View getTab(int index) {
        return tabs[index];
    }

    public void select(int index) {
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setSelected(i == index);
            tabs[i].invalidate();
        }
    }

    public void setCounter(int index, String text, boolean error) {
        tabs[index].setCounter(text, error);
    }

    public void updateAccount() {
        final TLRPC.User user = UserConfig.getInstance(currentAccount).getCurrentUser();
        if (user == null) {
            return;
        }
        avatarDrawable.setInfo(currentAccount, user);
        avatarView.setForUserOrChat(user, avatarDrawable);
        final String username = UserObject.getPublicUsername(user);
        accountItem.title = MaktubSkin.isHyperOs() ? UserObject.getFirstName(user) : UserObject.getUserName(user);
        accountItem.subtitle = TextUtils.isEmpty(username) ? null : "@" + username;
        accountItem.setContentDescription(accountItem.title);
        accountItem.invalidate();
    }

    public void updateColors() {
        pillPaint.setColor(color(MaktubTokens.NAV));
        pillPaint.setShadowLayer(dp(6), 0, dp(2), 0x1C001428);
        top.invalidate();
        for (View item : new View[] { titleItem, newChatItem, accountItem, tabs[0], tabs[1], tabs[2], tabs[3] }) {
            item.invalidate();
        }
        invalidate();
    }

    /** Text beside the icons, not under them. */
    private boolean isRow() {
        return wide && !MaktubSkin.isHyperOs();
    }

    private void applyLayout() {
        final boolean row = isRow(), oneUi = MaktubSkin.isOneUi(), hyperOs = MaktubSkin.isHyperOs();
        final int side = hyperOs ? 18 : row ? (oneUi ? 12 : 16) : 0;
        titleItem.setVisibility(row || hyperOs && wide ? VISIBLE : GONE);
        newChatItem.setVisibility(hyperOs ? GONE : VISIBLE);
        titleItem.setLayoutParams(LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, row ? 60 : 48, side, 0, side, row ? 8 : 0));
        newChatItem.setLayoutParams(LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, row ? (oneUi ? 52 : 56) : 60, side, row ? 0 : 8, side, row ? (oneUi ? 12 : 20) : 16));
        for (Item tab : tabs) {
            tab.setLayoutParams(LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, row ? (oneUi ? 52 : 56) : hyperOs && !wide ? 52 : 60, side, 0, side, row || hyperOs ? (hyperOs ? 6 : 4) : 8));
        }
        final View account = (View) accountItem.getParent();
        account.setLayoutParams(LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, hyperOs && wide ? 72 : 56, hyperOs ? 12 : 0, 0, hyperOs ? 12 : 0, 0));
        avatarView.setRoundRadius(dp(20));
        avatarView.setClickable(false);
        avatarView.setLayoutParams(LayoutHelper.createFrame(40, 40, row ? Gravity.LEFT | Gravity.CENTER_VERTICAL : hyperOs && wide ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.CENTER, row ? 24 : 0, hyperOs && wide ? 4 : 0, 0, 0));
        final int extra = hyperOs ? dp(16) : dp(4);
        top.setPadding(0, insetTop + extra, 0, 0);
        bottom.setPadding(0, 0, 0, Math.max(insetBottom, dp(12)) + (hyperOs ? dp(12) : 0));
        requestLayout();
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (MaktubSkin.isHyperOs()) {
            final float right = getWidth() - dp(12);
            canvas.drawRoundRect(dp(12), Math.max(dp(12), insetTop), right, getHeight() - Math.max(dp(12), insetBottom), dp(28), dp(28), pillPaint);
        }
    }

    private int color(int token) {
        return MaktubTokens.color(token, MaktubRows.isDark(resourcesProvider));
    }

    private final class Item extends View {
        static final int TITLE = 0, BUTTON = 1, TAB = 2, ACCOUNT = 3;

        private final int kind;
        private String title;
        private String subtitle;
        private final Path outline;
        private final Path full;
        private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private String counter;
        private boolean counterError;

        Item(Context context, int kind, String title, String outline, String full) {
            super(context);
            this.kind = kind;
            this.title = title;
            this.outline = outline == null ? null : MaktubIcons.path(outline);
            this.full = full == null ? null : MaktubIcons.path(full);
            iconPaint.setStrokeCap(Paint.Cap.ROUND);
            iconPaint.setStrokeJoin(Paint.Join.ROUND);
            iconPaint.setStrokeWidth(kind == BUTTON ? 2f : 1.75f);
            setContentDescription(title);
        }

        void setCounter(String text, boolean error) {
            counter = TextUtils.isEmpty(text) ? null : text;
            counterError = error;
            setContentDescription(counter == null || error ? title : title + ", " + counter);
            invalidate();
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setSelected(isSelected());
        }

        private void text(Canvas canvas, String text, float x, float cy, float room, float size, int weight, int color, boolean center) {
            textPaint.setTextSize(dpf2(size));
            textPaint.setTypeface(MaktubFonts.weight(weight));
            textPaint.setColor(color);
            CharSequence line = TextUtils.ellipsize(text, textPaint, room, TextUtils.TruncateAt.END);
            final float width = textPaint.measureText(line, 0, line.length());
            canvas.drawText(line, 0, line.length(), center ? x - width / 2f : x, cy - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint);
        }

        private void icon(Canvas canvas, Path path, boolean fill, float cx, float cy, int color) {
            iconPaint.setColor(color);
            iconPaint.setStyle(fill ? Paint.Style.FILL : Paint.Style.STROKE);
            canvas.save();
            canvas.translate(cx - dpf2(12), cy - dpf2(12));
            canvas.scale(dpf2(1), dpf2(1));
            canvas.drawPath(path, iconPaint);
            canvas.restore();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            final float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            final boolean row = isRow(), oneUi = MaktubSkin.isOneUi(), hyperOs = MaktubSkin.isHyperOs();
            final int ink = color(MaktubTokens.ON_SURFACE), variant = color(MaktubTokens.ON_SURFACE_VARIANT);
            switch (kind) {
                case TITLE:
                    text(canvas, title, row ? dp(12) : cx, cy, w - dp(row ? 12 : 0), row ? 24 : 15, oneUi ? 700 : hyperOs ? 500 : 600, ink, !row);
                    break;
                case BUTTON: {
                    paint.setColor(color(oneUi ? MaktubTokens.NAV : MaktubTokens.FILL));
                    paint.setShadowLayer(dpf2(4), 0, dpf2(1.5f), 0x1C001428);
                    final int tint = color(oneUi ? MaktubTokens.PRIMARY : MaktubTokens.ON_FILL);
                    if (row) {
                        rect.set(0, dp(2), w, h - dp(2));
                        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint);
                        icon(canvas, outline, false, dp(28), cy, tint);
                        text(canvas, title, dp(52), cy, w - dp(64), 15, 600, tint, false);
                    } else {
                        canvas.drawCircle(cx, cy, dp(24), paint);
                        icon(canvas, outline, false, cx, cy, tint);
                    }
                    break;
                }
                case TAB:
                    drawTab(canvas, w, h, row, oneUi, hyperOs, ink, variant);
                    break;
                case ACCOUNT:
                    if (row) {
                        text(canvas, title, dp(76), subtitle == null ? cy : cy - dp(9), w - dp(84), 15, 600, ink, false);
                        if (subtitle != null) {
                            text(canvas, subtitle, dp(76), cy + dp(10), w - dp(84), 13, 400, variant, false);
                        }
                    } else if (hyperOs && wide) {
                        text(canvas, title, cx, dp(56), w - dp(16), 12, 500, ink, true);
                    }
                    break;
            }
        }

        private void drawTab(Canvas canvas, float w, float h, boolean row, boolean oneUi, boolean hyperOs, int ink, int variant) {
            final boolean selected = isSelected();
            final boolean def = !oneUi && !hyperOs;
            final float cx = w / 2f;
            final int tint = selected ? (def ? color(MaktubTokens.PRIMARY) : ink) : def ? ink : oneUi ? variant : Theme.multAlpha(ink, 0.78f);
            paint.clearShadowLayer();
            paint.setColor(def ? color(MaktubTokens.PRIMARY_CONTAINER) : Theme.multAlpha(ink, hyperOs ? 0.09f : 0.12f));
            final float iconX, iconY;
            if (row) {
                rect.set(0, 0, w, h);
                iconX = dp(28);
                iconY = h / 2f;
            } else if (hyperOs) {
                final float half = wide ? w / 2f : dp(26);
                rect.set(cx - half, 0, cx + half, h);
                iconX = cx;
                iconY = wide ? dp(22) : h / 2f;
            } else {
                rect.set(cx - dp(28), 0, cx + dp(28), dp(32));
                iconX = cx;
                iconY = dp(16);
            }
            if (selected) {
                final float radius = hyperOs && wide ? dp(20) : rect.height() / 2f;
                canvas.drawRoundRect(rect, radius, radius, paint);
            }
            icon(canvas, selected || hyperOs ? full : outline, selected || hyperOs, iconX, iconY, tint);
            if (row) {
                text(canvas, title, dp(52), h / 2f, w - dp(100), 15, selected ? 700 : 500, tint, false);
            } else if (def) {
                text(canvas, title, cx, dp(44), w - dp(4), 12, selected ? 700 : 500, tint, true);
            } else if (wide) {
                text(canvas, title, cx, dp(45), w - dp(6), 11.5f, selected ? 600 : 500, tint, true);
            }
            if (counter != null) {
                textPaint.setTextSize(dpf2(row ? 12 : 11));
                textPaint.setTypeface(MaktubFonts.weight(700));
                final float height = dpf2(row ? 22 : 16);
                final float width = Math.max(height, textPaint.measureText(counter) + dpf2(row ? 12 : 8));
                final float left = row ? w - dp(16) - width : iconX + dp(3);
                final float cy = row ? h / 2f : iconY - dp(6);
                rect.set(left, cy - height / 2f, left + width, cy + height / 2f);
                paint.setColor(color(counterError ? MaktubTokens.DANGER : MaktubTokens.FILL));
                canvas.drawRoundRect(rect, height / 2f, height / 2f, paint);
                text(canvas, counter, rect.centerX(), cy, width, row ? 12 : 11, 700, color(counterError ? MaktubTokens.ON_DANGER : MaktubTokens.ON_FILL), true);
            }
        }
    }
}
