package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** A row of two or three large buttons, an icon over a short label. */
public class EntryTiles extends LinearLayout implements Theme.Colorable {

    public static final int HEIGHT = 76;

    public static final String PHONE = "M20.5 16.6v2.6a1.8 1.8 0 0 1-2 1.8A17.2 17.2 0 0 1 3 5.5a1.8 1.8 0 0 1 1.8-2h2.6a1.8 1.8 0 0 1 1.8 1.5c.1.9.3 1.7.6 2.5a1.8 1.8 0 0 1-.4 1.9l-1.1 1.1a14 14 0 0 0 5.2 5.2l1.1-1.1a1.8 1.8 0 0 1 1.9-.4c.8.3 1.6.5 2.5.6a1.8 1.8 0 0 1 1.5 1.8z";
    public static final String LINK = "M10 14a4 4 0 0 0 5.7 0l3-3A4 4 0 0 0 13 5.3l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1";
    public static final String GROUP = "M9 11a3.4 3.4 0 1 0 0-6.8A3.4 3.4 0 0 0 9 11zM2.5 19.5c.4-3.2 3.1-5 6.5-5s6.1 1.8 6.5 5zM15.5 4.6a3.4 3.4 0 0 1 0 6M18 14.9c2 .7 3.3 2.3 3.5 4.6";
    public static final String LOCK = "M7 10.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 10.5V8a4 4 0 0 1 8 0v2.5";
    public static final String CHANNEL = "M4 10v4h3l9 4.5v-13L7 10zM8 14l1.5 5.5h2.5M19 9.5a4 4 0 0 1 0 5";
    public static final String SORT = "M4 7h16M4 12h16M4 17h10";
    public static final String SORT_DOWN = "M4 6h16M7 12h10M10 18h4";
    public static final String ADD_PERSON = "M6.4,8a3.6,3.6 0 1,0 7.2,0a3.6,3.6 0 1,0 -7.2,0zM3.5,20v-0.8c0,-2.8 2.2,-5 5,-5h3c2.8,0 5,2.2 5,5v0.8M19,8.5v6M16,11.5h6";
    public static final String TRASH = "M4.5 6.5h15M9.5 6.5V4.8a1.3 1.3 0 0 1 1.3-1.3h2.4a1.3 1.3 0 0 1 1.3 1.3v1.7M6.5 6.5l.8 12a2 2 0 0 0 2 1.9h5.4a2 2 0 0 0 2-1.9l.8-12M10.3 10.5v6M13.7 10.5v6";

    public EntryTiles(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        updateColors();
    }

    public EntryTiles add(String icon, CharSequence text, Runnable onClick) {
        final LinearLayout tile = new LinearLayout(getContext());
        tile.setOrientation(VERTICAL);
        tile.setGravity(Gravity.CENTER);
        final int radius = EntryStyle.pick(18, 26, 20);
        tile.setBackground(new EntryStyle.Fill(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.PRIMARY_CONTAINER : MaktubTokens.SHEET, radius));
        tile.setForeground(EntryStyle.ripple(MaktubTokens.ON_SURFACE, radius));
        tile.setPadding(dp(4), 0, dp(4), 0);
        tile.setContentDescription(text);

        final ImageView image = new ImageView(getContext());
        image.setImageDrawable(MaktubIcons.create(icon, 24, EntryStyle.pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        tile.addView(image, LayoutHelper.createLinear(24, 24));

        final TextView label = new TextView(getContext());
        EntryStyle.text(label, 13, 18, EntryStyle.pick(600, 600, 500), 0);
        label.setText(text);
        label.setSingleLine();
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, EntryStyle.pick(8, 6, 6), 0, 0));

        tile.setOnClickListener(v -> onClick.run());
        addView(tile, LayoutHelper.createLinear(0, LayoutHelper.MATCH_PARENT, 1f, getChildCount() == 0 ? 0 : EntryStyle.pick(10, 8, 8), 0, 0, 0));
        updateColors();
        return this;
    }

    @Override
    public void updateColors() {
        final int color = MaktubTokens.color(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.ON_PRIMARY_CONTAINER : MaktubTokens.ON_SURFACE);
        for (int i = 0; i < getChildCount(); i++) {
            final LinearLayout tile = (LinearLayout) getChildAt(i);
            ((ImageView) tile.getChildAt(0)).setColorFilter(color);
            ((TextView) tile.getChildAt(1)).setTextColor(color);
        }
        invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }
}
