/*
 * This is the source code of Telegram for Android v. 5.x.x
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Cells;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.CombinedDrawable;
import org.telegram.ui.Components.DotDividerSpan;
import org.telegram.ui.Components.FlickerLoadingView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.TypefaceSpan;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.settings.SettingsIcons;

public class SessionCell extends FrameLayout {

    private int currentType;
    private TextView nameTextView;
    private TextView detailTextView;
    private TextView detailExTextView;
    private BackupImageView placeholderImageView;
    private BackupImageView imageView;
    private AvatarDrawable avatarDrawable;
    private boolean needDivider;
    private boolean showStub;
    private AnimatedFloat showStubValue = new AnimatedFloat(this);
    FlickerLoadingView globalGradient;
    LinearLayout linearLayout;

    private int currentAccount = UserConfig.selectedAccount;

    public SessionCell(Context context, int type) {
        super(context);

        currentType = type;
        final boolean chip = MaktubRows.hasIconTile();
        final int slot = MaktubRows.iconSlot();
        final int side = chip ? 14 : MaktubTokens.cardPadding();
        final boolean rtl = LocaleController.isRTL;
        final int gravity = rtl ? Gravity.RIGHT : Gravity.LEFT;
        final int textLeft = MaktubRows.textLeftWithIcon();

        avatarDrawable = new AvatarDrawable();
        if (type == 0) {
            placeholderImageView = new BackupImageView(context);
            addView(placeholderImageView, LayoutHelper.createFrame(slot, slot, gravity | Gravity.CENTER_VERTICAL, rtl ? 0 : MaktubRows.iconLeft(), 0, rtl ? MaktubRows.iconLeft() : 0, 0));
        }
        imageView = new BackupImageView(context);
        addView(imageView, LayoutHelper.createFrame(slot, slot, gravity | Gravity.CENTER_VERTICAL, rtl ? 0 : MaktubRows.iconLeft(), 0, rtl ? MaktubRows.iconLeft() : 0, 0));

        linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        addView(linearLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, rtl ? side : textLeft, 10, rtl ? textLeft : side, 10));

        nameTextView = line(context, gravity);
        ThemeBind.textColor(nameTextView, Theme.key_windowBackgroundWhiteBlackText);
        MaktubRows.title(nameTextView);
        detailTextView = line(context, gravity);
        ThemeBind.textColor(detailTextView, Theme.key_windowBackgroundWhiteGrayText);
        MaktubRows.subtitle(detailTextView);
        detailExTextView = line(context, gravity);
        ThemeBind.textColor(detailExTextView, Theme.key_windowBackgroundWhiteGrayText);
        MaktubRows.subtitle(detailExTextView);
    }

    private TextView line(Context context, int gravity) {
        final TextView view = new TextView(context);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setGravity(gravity);
        linearLayout.addView(view, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return view;
    }

    /** The device as a line icon, on the circle of the default skin; red for a login that is not finished. */
    private void setIcon(String path, boolean danger) {
        final int ink = MaktubTokens.color(danger ? MaktubTokens.ERROR : MaktubRows.hasIconTile() ? MaktubTokens.ON_PRIMARY_CONTAINER : MaktubTokens.ON_SURFACE);
        final int size = MaktubRows.hasIconTile() ? 22 : 24;
        final Drawable icon = SettingsIcons.create(path, size, ink);
        if (MaktubRows.hasIconTile()) {
            final CombinedDrawable drawable = new CombinedDrawable(Theme.createCircleDrawable(dp(40), MaktubTokens.color(danger ? MaktubTokens.FIELD : MaktubTokens.PRIMARY_CONTAINER)), icon);
            drawable.setIconSize(dp(size), dp(size));
            drawable.setCustomSize(dp(40), dp(40));
            imageView.setImageDrawable(drawable);
        } else {
            imageView.setImageDrawable(icon);
        }
    }

    private static String iconPath(TLRPC.TL_authorization session) {
        final String platform = (session.platform + " " + session.system_version + " " + session.device_model).toLowerCase();
        return platform.contains("android") || platform.contains("ios") || platform.contains("iphone") || platform.contains("ipad") ? SettingsIcons.PHONE_DEVICE : SettingsIcons.DESKTOP_DEVICE;
    }

    private void setContentAlpha(float alpha) {
        if (detailExTextView != null) {
            detailExTextView.setAlpha(alpha);
        }
        if (detailTextView != null) {
            detailTextView.setAlpha(alpha);
        }
        if (nameTextView != null) {
            nameTextView.setAlpha(alpha);
        }
        if (imageView != null) {
            imageView.setAlpha(alpha);
        }
        if (placeholderImageView != null) {
            placeholderImageView.setAlpha(1f - alpha);
        }
        if (linearLayout != null) {
            linearLayout.setAlpha(alpha);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
    }

    public void setSession(TLObject object, boolean divider) {
        needDivider = divider;
        setWillNotDraw(false); // a cell without a background skips onDraw(), and with it the line

        imageView.setRoundRadius(0);

        if (object instanceof TL_account.TL_connectedBot) {
            final TL_account.TL_connectedBot bot = (TL_account.TL_connectedBot) object;
            final TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(bot.bot_id);

            avatarDrawable.setInfo(user);
            imageView.setRoundRadius(dp(21));
            imageView.setForUserOrChat(user, avatarDrawable);

            nameTextView.setText(UserObject.getUserName(user));
            detailTextView.setText(getString(R.string.SessionBot));
            if (TLObject.hasFlag(bot.flags, TLObject.FLAG_1)) {
                detailExTextView.setText(formatString(R.string.SessionBotConnectedOn, LocaleController.formatDateTime(bot.date, false)));
            }
        } else if (object instanceof TLRPC.TL_authorization) {
            final TLRPC.TL_authorization session = (TLRPC.TL_authorization) object;
            setIcon(iconPath(session), session.password_pending || session.unconfirmed);

            StringBuilder stringBuilder = new StringBuilder();
            if (session.device_model.length() != 0) {
                stringBuilder.append(session.device_model);
            }
            if (stringBuilder.length() == 0) {
                if (session.platform.length() != 0) {
                    stringBuilder.append(session.platform);
                }
                if (session.system_version.length() != 0) {
                    if (session.platform.length() != 0) {
                        stringBuilder.append(" ");
                    }
                    stringBuilder.append(session.system_version);
                }
            }
            nameTextView.setText(stringBuilder);

            String timeText;
            if ((session.flags & 1) != 0) {
                setTag(Theme.key_windowBackgroundWhiteValueText);
                timeText = getString(R.string.Online);
            } else {
                setTag(Theme.key_windowBackgroundWhiteGrayText3);
                timeText = LocaleController.stringForMessageListDate(session.date_active);
            }

            SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder();
            if (session.country.length() != 0) {
                spannableStringBuilder.append(session.country);
            }
            if (spannableStringBuilder.length() != 0) {
                DotDividerSpan dotDividerSpan = new DotDividerSpan();
                dotDividerSpan.setTopPadding(dp(1.5f));
                dotDividerSpan.setSize(7);
                dotDividerSpan.setDotSize(2);
                spannableStringBuilder.append(" . ").setSpan(dotDividerSpan, spannableStringBuilder.length() - 2, spannableStringBuilder.length() - 1, 0);
            }
            final int timeStart = spannableStringBuilder.length();
            spannableStringBuilder.append(timeText);
            if ((session.flags & 1) != 0) {
                spannableStringBuilder.setSpan(new ForegroundColorSpan(MaktubTokens.color(MaktubTokens.TERTIARY)), timeStart, spannableStringBuilder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                spannableStringBuilder.setSpan(new TypefaceSpan(MaktubFonts.weight(600)), timeStart, spannableStringBuilder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (session.password_pending || session.unconfirmed) {
                spannableStringBuilder.setSpan(new ForegroundColorSpan(MaktubTokens.color(MaktubTokens.ERROR)), 0, spannableStringBuilder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            detailExTextView.setText(spannableStringBuilder);

            stringBuilder = new StringBuilder();
            stringBuilder.append(session.app_name);
            stringBuilder.append(" ").append(session.app_version);

            detailTextView.setText(stringBuilder);
        } else if (object instanceof TLRPC.TL_webAuthorization) {
            TLRPC.TL_webAuthorization session = (TLRPC.TL_webAuthorization) object;
            TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(session.bot_id);
            nameTextView.setText(session.domain);
            String name;
            if (user != null) {
                name = UserObject.getFirstName(user);
            } else {
                name = "";
            }

            setIcon(SettingsIcons.LANGUAGE, false);

            StringBuilder stringBuilder = new StringBuilder();
            if (session.ip.length() != 0) {
                stringBuilder.append(session.ip);
            }
            if (session.region.length() != 0) {
                if (stringBuilder.length() != 0) {
                    stringBuilder.append(" · ");
                }
                stringBuilder.append(session.region);
            }
            stringBuilder.append(" · ").append(LocaleController.stringForMessageListDate(session.date_active));
            detailExTextView.setText(stringBuilder);

            stringBuilder = new StringBuilder();
            if (!TextUtils.isEmpty(name)) {
                stringBuilder.append(name);
            }
            if (session.browser.length() != 0 ) {
                if (stringBuilder.length() != 0) {
                    stringBuilder.append(" · ");
                }
                stringBuilder.append(session.browser);
            }
            if (session.platform.length() != 0) {
                if (stringBuilder.length() != 0) {
                    stringBuilder.append(" · ");
                }
                stringBuilder.append(session.platform);
            }

            detailTextView.setText(stringBuilder);
        }

        if (showStub) {
            showStub = false;
            invalidate();
        }
    }

    public static CombinedDrawable createDrawable(int sz, String platform) {
        TLRPC.TL_authorization auth = new TLRPC.TL_authorization();
        auth.device_model = platform;
        auth.platform = platform;
        auth.app_name = platform;
        return createDrawable(sz, auth);
    }

    public static CombinedDrawable createDrawable(int sz, TLRPC.TL_authorization session) {
        String platform = session.platform.toLowerCase();
        if (platform.isEmpty()) {
            platform = session.system_version.toLowerCase();
        }
        String deviceModel = session.device_model.toLowerCase();
        int iconId;
        int colorKey, colorKey2;
        if (deviceModel.contains("safari")) {
            iconId = R.drawable.device_web_safari;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (deviceModel.contains("edge")) {
            iconId = R.drawable.device_web_edge;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (deviceModel.contains("chrome")) {
            iconId = R.drawable.device_web_chrome;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (deviceModel.contains("opera")) {
            iconId = R.drawable.device_web_opera;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (deviceModel.contains("firefox")) {
            iconId = R.drawable.device_web_firefox;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (deviceModel.contains("vivaldi")) {
            iconId = R.drawable.device_web_other;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (platform.contains("ios")) {
            iconId = deviceModel.contains("ipad") ? R.drawable.device_tablet_ios : R.drawable.device_phone_ios;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("windows")) {
            iconId = R.drawable.device_desktop_win;
            colorKey = Theme.key_avatar_backgroundCyan;
            colorKey2 = Theme.key_avatar_background2Cyan;
        } else if (platform.contains("macos")) {
            iconId = R.drawable.device_desktop_osx;
            colorKey = Theme.key_avatar_backgroundCyan;
            colorKey2 = Theme.key_avatar_background2Cyan;
        } else if (platform.contains("android")) {
            iconId = deviceModel.contains("tab") ? R.drawable.device_tablet_android : R.drawable.device_phone_android;
            colorKey = Theme.key_avatar_backgroundGreen;
            colorKey2 = Theme.key_avatar_background2Green;
        } else if (platform.contains("fragment")) {
            iconId = R.drawable.fragment;
            colorKey = -1;
            colorKey2 = -1;
        } else if (platform.equalsIgnoreCase("search")) {
            iconId = R.drawable.msg_search;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("anonymous")) {
            iconId = R.drawable.large_hidden;
            colorKey = Theme.key_avatar_backgroundBlue;
            colorKey2 = Theme.key_avatar_background2Blue;
        } else if (platform.contains("premiumbot")) {
            iconId = R.drawable.filled_star_plus;
            colorKey = Theme.key_color_yellow;
            colorKey2 = Theme.key_color_orange;
        } else if (platform.contains("ads")) {
            iconId = R.drawable.msg_channel;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        } else if (platform.contains("api")) {
            iconId = R.drawable.filled_paid_broadcast;
            colorKey = Theme.key_avatar_backgroundGreen;
            colorKey2 = Theme.key_avatar_background2Green;
        } else if (platform.equals("?")) {
            iconId = R.drawable.msg_emoji_question;
            colorKey = -1;
            colorKey2 = -1;
        } else if (session.app_name.toLowerCase().contains("desktop")) {
            iconId = R.drawable.device_desktop_other;
            colorKey = Theme.key_avatar_backgroundCyan;
            colorKey2 = Theme.key_avatar_background2Cyan;
        } else {
            iconId = R.drawable.device_web_other;
            colorKey = Theme.key_avatar_backgroundPink;
            colorKey2 = Theme.key_avatar_background2Pink;
        }
        Drawable iconDrawable = ContextCompat.getDrawable(ApplicationLoader.applicationContext, iconId).mutate();
        iconDrawable.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_avatar_text), PorterDuff.Mode.SRC_IN));
        Drawable bgDrawable = new CircleGradientDrawable(dp(sz), colorKey == -1 ? 0xFF000000 : Theme.getColor(colorKey), colorKey2 == -1 ? 0xFF000000 : Theme.getColor(colorKey2));
        CombinedDrawable drawable = new CombinedDrawable(bgDrawable, iconDrawable);
        if (platform != null && platform.contains("fragment")) {
            drawable.setIconSize((int) (iconDrawable.getIntrinsicWidth() / 44.0f * sz), (int) (iconDrawable.getIntrinsicHeight() / 44.0f * sz));
        }
        return drawable;
    }

    public static class CircleGradientDrawable extends Drawable {

        private Paint paint;
        private int size, colorTop, colorBottom;
        public CircleGradientDrawable(int size, int colorTop, int colorBottom) {
            this.size = size;
            this.colorTop = colorTop;
            this.colorBottom = colorBottom;
            paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setShader(new LinearGradient(0, 0, 0, size, new int[] {colorTop, colorBottom}, new float[] {0, 1}, Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            canvas.drawCircle(getBounds().centerX(), getBounds().centerY(), Math.min(getBounds().width(), getBounds().height()) / 2f, paint);
        }

        @Override
        public void setAlpha(int i) {
            paint.setAlpha(i);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSPARENT;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float stubAlpha = showStubValue.set(showStub ? 1 : 0);
        setContentAlpha(1f - stubAlpha);
        if (stubAlpha > 0 && globalGradient != null) {
            if (stubAlpha < 1f) {
                AndroidUtilities.rectTmp.set(0, 0, getWidth(), getHeight());
                canvas.saveLayerAlpha(AndroidUtilities.rectTmp, (int) (255 * stubAlpha), Canvas.ALL_SAVE_FLAG);
            }
            globalGradient.updateColors();
            globalGradient.updateGradient();
            if (getParent() != null) {
                View parent = (View) getParent();
                globalGradient.setParentSize(parent.getMeasuredWidth(), parent.getMeasuredHeight(), -getX());
            }
            float y = linearLayout.getTop() + nameTextView.getTop() + dp(11);
            float x = linearLayout.getX();

            AndroidUtilities.rectTmp.set(x, y - dp(4), x + getMeasuredWidth() * 0.2f, y + dp(4));
            canvas.drawRoundRect(AndroidUtilities.rectTmp, dp(4), dp(4), globalGradient.getPaint());

            y = linearLayout.getTop() + detailTextView.getTop() + dp(9);
            x = linearLayout.getX();

            AndroidUtilities.rectTmp.set(x, y - dp(4), x + getMeasuredWidth() * 0.4f, y + dp(4));
            canvas.drawRoundRect(AndroidUtilities.rectTmp, dp(4), dp(4), globalGradient.getPaint());

            y = linearLayout.getTop() + detailExTextView.getTop() + dp(9);
            x = linearLayout.getX();

            AndroidUtilities.rectTmp.set(x, y - dp(4), x + getMeasuredWidth() * 0.3f, y + dp(4));
            canvas.drawRoundRect(AndroidUtilities.rectTmp, dp(4), dp(4), globalGradient.getPaint());
            invalidate();

            if (stubAlpha < 1f) {
                canvas.restore();
            }
        }
        if (needDivider) {
            MaktubRows.drawDivider(canvas, this, MaktubRows.textLeftWithIcon(), Theme.dividerPaint);
        }
    }

    public void showStub(FlickerLoadingView globalGradient) {
        this.globalGradient = globalGradient;
        showStub = true;

        setIcon(SettingsIcons.PHONE_DEVICE, false);
        invalidate();
    }

    public boolean isStub() {
        return showStub;
    }
}
