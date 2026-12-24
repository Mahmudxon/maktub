package org.telegram.ui.maktub.group;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.PorterDuff;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.EditTextEmoji;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RLottieImageView;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.profile.MaktubFieldLayout;

/** The photo at the top of the screens that make or edit a group: big, in the middle, "Set photo" under it. */
public final class MaktubPhotoViews {

    public static final int SIZE = 96;

    private MaktubPhotoViews() {
    }

    public static FrameLayout.LayoutParams layoutParams() {
        return LayoutHelper.createFrame(SIZE, SIZE, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 8, 0, 8);
    }

    /** The words under the photo; {@code button} is the view that opens the menu. */
    public static TextView createLabel(Context context, View button, Theme.ResourcesProvider resourcesProvider) {
        final TextView view = new TextView(context);
        view.setTag(RecyclerListView.TAG_NOT_SECTION);
        view.setText(LocaleController.getString(R.string.SetPhoto));
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        view.setTypeface(MaktubFonts.weight(MaktubSkin.isOneUi() ? 600 : 500));
        view.setPadding(dp(16), dp(4), dp(16), dp(4));
        ThemeBind.textColor(view, Theme.key_windowBackgroundWhiteBlueButton, resourcesProvider);
        view.setOnClickListener(v -> button.performClick());
        return view;
    }

    /** No photo yet: a plain circle with a gray camera, tonal in the default skin. */
    public static void setEmptyPhoto(AvatarDrawable circle, RLottieImageView camera, boolean dark) {
        final boolean tonal = MaktubSkin.current() == MaktubSkin.DEFAULT;
        circle.setColor(MaktubTokens.color(tonal ? MaktubTokens.PRIMARY_CONTAINER : MaktubTokens.SHEET, dark));
        camera.setColorFilter(MaktubTokens.color(tonal ? MaktubTokens.ON_PRIMARY_CONTAINER : MaktubTokens.ON_SURFACE_VARIANT, dark), PorterDuff.Mode.SRC_IN);
    }

    /** A name with an emoji button, for {@link MaktubFieldLayout}. */
    public static void setFieldStyle(EditTextEmoji view) {
        final boolean rtl = LocaleController.isRTL;
        view.getEditText().setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        // the box is the field, it needs no line
        view.getEditText().setLineColor(0);
        view.setPadding(dp(rtl ? 4 : MaktubFieldLayout.TEXT_PADDING), 0, dp(rtl ? MaktubFieldLayout.TEXT_PADDING : 4), 0);
        final View emojiButton = view.getEmojiButton();
        if (emojiButton != null) {
            emojiButton.setLayoutParams(LayoutHelper.createFrame(40, 36, Gravity.CENTER_VERTICAL | (rtl ? Gravity.LEFT : Gravity.RIGHT)));
            emojiButton.setTranslationY(-dp(10));
        }
    }
}
