package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Country row: two-letter code in a circle, name, phone code. */
public class CountryCell extends FrameLayout implements Theme.Colorable {

    private final TextView codeView, nameView, phoneView;

    public CountryCell(Context context) {
        super(context);
        final boolean rtl = LocaleController.isRTL;
        final int start = rtl ? Gravity.RIGHT : Gravity.LEFT, end = rtl ? Gravity.LEFT : Gravity.RIGHT;
        final int circle = EntryStyle.pick(48, 44, 44), textStart = dividerInset(), edge = EntryStyle.pick(16, 20, 16);

        codeView = new TextView(context);
        codeView.setTextSize(1, 16);
        codeView.setTypeface(MaktubFonts.weight(600));
        codeView.setGravity(Gravity.CENTER);
        codeView.setBackground(new EntryStyle.Fill(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.PRIMARY_CONTAINER : MaktubTokens.FIELD, circle / 2f));
        codeView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(codeView, LayoutHelper.createFrame(circle, circle, start | Gravity.CENTER_VERTICAL, 16, 0, 16, 0));

        nameView = new TextView(context);
        EntryStyle.text(nameView, EntryStyle.pick(16, 17, 17), EntryStyle.pick(22, 23, 23), 500, 0);
        nameView.setSingleLine();
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        nameView.setGravity(start);
        addView(nameView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, start | Gravity.CENTER_VERTICAL, rtl ? edge + 64 : textStart, 0, rtl ? textStart : edge + 64, 0));

        phoneView = new TextView(context);
        EntryStyle.text(phoneView, EntryStyle.pick(14, 14, 15), 20, 400, 0);
        phoneView.setTextDirection(TEXT_DIRECTION_LTR);
        addView(phoneView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, end | Gravity.CENTER_VERTICAL, edge, 0, edge, 0));
        updateColors();
    }

    public static int dividerInset() {
        return EntryStyle.pick(78, 76, 76);
    }

    public void set(String shortName, CharSequence name, String phoneCode) {
        codeView.setText(shortName == null ? "" : shortName);
        nameView.setText(name);
        phoneView.setText(phoneCode == null ? "" : phoneCode);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(EntryStyle.pick(68, 64, 64)), MeasureSpec.EXACTLY));
    }

    @Override
    public void updateColors() {
        codeView.setTextColor(MaktubTokens.color(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.ON_PRIMARY_CONTAINER : MaktubTokens.ON_SURFACE));
        nameView.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE));
        phoneView.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT));
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }
}
