package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Search box that is always on screen: under the title, in One UI floating over the end of the list. */
public class EntrySearchField extends FrameLayout implements Theme.Colorable {

    private static final String CLEAR = "M6.5 6.5l11 11M17.5 6.5l-11 11";

    public final EditTextBoldCursor editText;
    private final ImageView iconView, clearView;

    public EntrySearchField(Context context, Utilities.Callback<String> onText) {
        super(context);
        final boolean rtl = LocaleController.isRTL;
        setBackground(new EntryStyle.Fill(EntryStyle.pick(MaktubTokens.SHEET, MaktubTokens.NAV, MaktubTokens.SEG), heightDp() / 2f));
        if (MaktubSkin.isOneUi()) {
            setElevation(dp(3));
        }
        iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.CENTER);
        iconView.setImageDrawable(MaktubIcons.create(MaktubIcons.SEARCH, EntryStyle.pick(22, 21, 20), EntryStyle.pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        final int side = EntryStyle.pick(18, 20, 16) - 10;
        addView(iconView, LayoutHelper.createFrame(42, LayoutHelper.MATCH_PARENT, rtl ? Gravity.RIGHT : Gravity.LEFT, side, 0, side, 0));

        editText = new EditTextBoldCursor(context);
        editText.setBackground(null);
        editText.setSingleLine();
        editText.setPadding(0, 0, 0, 0);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, EntryStyle.pick(16, 17, 16));
        editText.setHint(LocaleController.getString(R.string.Search));
        editText.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editText.setGravity((rtl ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        editText.setCursorSize(dp(20));
        editText.setCursorWidth(1.5f);
        final int start = side + 44, end = 48;
        addView(editText, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, rtl ? end : start, 0, rtl ? start : end, 0));

        clearView = new ImageView(context);
        clearView.setScaleType(ImageView.ScaleType.CENTER);
        clearView.setImageDrawable(MaktubIcons.create(CLEAR, 20, 1.9f, 0xFFFFFFFF));
        clearView.setContentDescription(LocaleController.getString(R.string.ClearButton));
        clearView.setOnClickListener(v -> editText.setText(""));
        clearView.setVisibility(GONE);
        addView(clearView, LayoutHelper.createFrame(44, LayoutHelper.MATCH_PARENT, rtl ? Gravity.LEFT : Gravity.RIGHT, 2, 0, 2, 0));

        editText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                clearView.setVisibility(TextUtils.isEmpty(s) ? GONE : VISIBLE);
                onText.run(s.toString());
            }
        });
        editText.setOnEditorActionListener((v, action, event) -> {
            AndroidUtilities.hideKeyboard(editText);
            return true;
        });
        updateColors();
    }

    public static int heightDp() {
        return EntryStyle.pick(56, 52, 46);
    }

    @Override
    public void updateColors() {
        final int hint = MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT), text = MaktubTokens.color(MaktubTokens.ON_SURFACE);
        iconView.setColorFilter(hint);
        clearView.setColorFilter(hint);
        editText.setHintTextColor(hint);
        editText.setTextColor(text);
        editText.setCursorColor(MaktubTokens.color(MaktubTokens.PRIMARY));
        invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }
}
