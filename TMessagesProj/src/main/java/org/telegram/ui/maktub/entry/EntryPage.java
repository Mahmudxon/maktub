package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * Re-arranges the views a sign-in page has already built: badge, title and text in the middle, everything to fill in on a sheet
 * at the bottom. The page keeps its fields and listeners, only the parents of the views change.
 */
public final class EntryPage {

    public final EntryHeroView hero;
    public final LinearLayout sheet;

    private EntryPage(LinearLayout page, View badge, TextView title, TextView subtitle, boolean welcome) {
        detach(badge);
        detach(title);
        detach(subtitle);
        page.removeAllViews();
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.TOP);
        page.setPadding(0, 0, 0, 0);

        hero = new EntryHeroView(page.getContext(), badge, title, subtitle, welcome);
        page.addView(hero, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f));

        sheet = new Sheet(page.getContext());
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setClipToPadding(false);
        sheet.setClipChildren(false);
        final boolean card = MaktubSkin.isOneUi() || MaktubSkin.isHyperOs();
        final int radius = MaktubTokens.radiusSheet();
        sheet.setBackground(card ? new EntryStyle.Fill(MaktubTokens.SHEET, radius) : new EntryStyle.Fill(MaktubTokens.SHEET, radius, radius, 0, 0, 1f));
        sheet.setPadding(dp(16), dp(24), dp(16), dp(welcome ? EntryStyle.pick(24, 20, 20) : 16));
        page.addView(sheet, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, card ? 12 : 0, 0, card ? 12 : 0, card ? 16 : 0));
    }

    public static EntryPage welcome(LinearLayout page, TextView title, TextView subtitle) {
        return new EntryPage(page, EntryHeroView.badge(page.getContext(), EntryStyle.logo()), title, subtitle, true);
    }

    public static EntryPage of(LinearLayout page, String icon, TextView title, TextView subtitle) {
        return new EntryPage(page, EntryHeroView.badge(page.getContext(), EntryStyle.badge(icon)), title, subtitle, false);
    }

    public static EntryPage of(LinearLayout page, View badge, TextView title, TextView subtitle) {
        return new EntryPage(page, badge, title, subtitle, false);
    }

    public EntryPage label(CharSequence text) {
        sheet.addView(label(sheet, text), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 8, 0, 8, 8));
        return this;
    }

    private static TextView label(View parent, CharSequence text) {
        final Label view = new Label(parent.getContext());
        view.setText(text);
        view.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        EntryStyle.text(view, 14, 20, 600, 0);
        view.updateColors();
        return view;
    }

    public EntryPage add(View view, int width, int height, float topMargin) {
        detach(view);
        sheet.addView(view, LayoutHelper.createLinear(width, height, Gravity.CENTER_HORIZONTAL, 0, topMargin, 0, 0));
        return this;
    }

    public EntryPage add(View view, float topMargin) {
        return add(view, LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, topMargin);
    }

    /** A text button of the page. */
    public EntryPage textButton(TextView view, float topMargin) {
        EntryStyle.textButton(view);
        return add(view, topMargin);
    }

    public EntryButton button(CharSequence text, Runnable onClick) {
        final EntryButton button = new EntryButton(sheet.getContext(), text);
        button.setOnClickListener(v -> onClick.run());
        add(button, LayoutHelper.MATCH_PARENT, EntryStyle.buttonHeight(), sheet.getChildCount() == 0 ? 0 : 16);
        return button;
    }

    public static void detach(View view) {
        if (view != null && view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
    }

    /** Marks the sheet for {@link EntryScrollView}. */
    static final class Sheet extends LinearLayout {
        Sheet(android.content.Context context) {
            super(context);
        }
    }

    static final class Label extends TextView implements org.telegram.ui.ActionBar.Theme.Colorable {
        Label(android.content.Context context) {
            super(context);
        }

        @Override
        public void updateColors() {
            setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT));
        }

        @Override
        public void addColorKeys(java.util.HashSet<Integer> colors) {
            colors.add(org.telegram.ui.ActionBar.Theme.key_windowBackgroundWhiteGrayText6);
        }
    }
}
