package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.entry.EntryStyle;

import java.util.ArrayList;

/** A warning over the whole window: icon, title, text, a card with details and up to three buttons one under another. */
class GuardScreen extends Dialog {

    static final int RED = 0, BLUE = 1, GREEN = 2;
    /** Looks of a button. */
    static final int DANGER = 0, MAIN = 1, PLAIN = 2, TEXT = 3;

    static final String ICON_WARNING = "M12 3.6c.7 0 1.300 .4 1.600 1l7 12.600c.7 1.200 -.2 2.800 -1.600 2.800H5c-1.400 0 -2.300 -1.600 -1.600 -2.800l7 -12.600c.3 -.6 .9 -1 1.600 -1zM12 9.200v4.600M12 16.700v.01";
    static final String ICON_DEVICE = "M8.500 3h7a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-7a2 2 0 0 1 -2 -2V5a2 2 0 0 1 2 -2zM12 7.500v5M12 16v.01";
    static final String ICON_CHECK = "M5 12.500l4.600 4.600L19.500 7";

    /** What the screen shows; the next page replaces it. */
    static final class Page {
        final int tone;
        final String icon;
        final CharSequence title, text;
        final ArrayList<CharSequence[]> rows = new ArrayList<>();
        final ArrayList<Object[]> buttons = new ArrayList<>();
        CharSequence note;
        /** An answer is on its way to the server: the way out is all that works. */
        boolean busy;

        Page(int tone, String icon, CharSequence title, CharSequence text) {
            this.tone = tone;
            this.icon = icon;
            this.title = title;
            this.text = text;
        }

        Page row(CharSequence name, CharSequence value) {
            if (!TextUtils.isEmpty(value)) {
                rows.add(new CharSequence[]{name, value});
            }
            return this;
        }

        Page button(int look, CharSequence text, Runnable action) {
            buttons.add(new Object[]{look, text, action});
            return this;
        }
    }

    private final Activity activity;
    private final FrameLayout root;
    private Page page;
    private Runnable onBack;
    private int builtWidth, builtHeight;
    private boolean builtDark;

    GuardScreen(Activity activity) {
        super(activity, R.style.TransparentDialogNoAnimation);
        this.activity = activity;
        root = new FrameLayout(activity) {
            @Override
            protected void onSizeChanged(int w, int h, int oldw, int oldh) {
                super.onSizeChanged(w, h, oldw, oldh);
                if (w != builtWidth || h != builtHeight) {
                    post(GuardScreen.this::build);
                }
            }

            @Override
            protected void onConfigurationChanged(Configuration newConfig) {
                super.onConfigurationChanged(newConfig);
                // the theme follows the system a moment later
                postDelayed(() -> {
                    if (builtDark != Theme.isCurrentThemeDark()) {
                        build();
                    }
                }, 300);
            }
        };
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            root.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setCancelable(true);
        setCanceledOnTouchOutside(false);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final Window window = getWindow();
        AndroidUtilities.enableEdgeToEdge(window);
        window.setWindowAnimations(R.style.DialogNoAnimation);
        setContentView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final WindowManager.LayoutParams params = window.getAttributes();
        params.width = ViewGroup.LayoutParams.MATCH_PARENT;
        params.height = ViewGroup.LayoutParams.MATCH_PARENT;
        params.gravity = Gravity.FILL;
        params.dimAmount = 0;
        params.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        params.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR
            | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
        window.setAttributes(params);
    }

    /** Back is an answer of its own: "later" while there is a question. */
    void setPage(Page page, Runnable onBack) {
        this.page = page;
        this.onBack = onBack;
        root.setContentDescription(null);
        ViewCompat.setAccessibilityPaneTitle(root, page.title);
        build();
    }

    Page getPage() {
        return page;
    }

    @Override
    public void onBackPressed() {
        if (onBack != null) {
            onBack.run();
        } else {
            dismiss();
        }
    }

    /** Safe when the activity is on its way out. */
    boolean open() {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return false;
        }
        show();
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(180).start();
        return true;
    }

    void close() {
        try {
            dismiss();
        } catch (Exception ignore) {
            // the window is gone together with its activity
        }
    }

    private static int color(int token) {
        return MaktubTokens.color(token);
    }

    private void build() {
        if (page == null) {
            return;
        }
        builtWidth = root.getWidth();
        builtHeight = root.getHeight();
        builtDark = Theme.isCurrentThemeDark();
        final Context context = getContext();
        root.setBackground(EntryStyle.page());
        AndroidUtilities.setLightStatusBar(this, !builtDark);
        AndroidUtilities.setLightNavigationBar(this, !builtDark);
        root.removeAllViews();

        // a low window (a phone on its side): the text on one half, the buttons on the other
        final boolean low = builtHeight > 0 && builtHeight < dp(480) && builtWidth > dp(520);
        final int side = dp(MaktubSkin.isOneUi() ? 24 : 20);
        final LinearLayout halves = new LinearLayout(context);
        halves.setOrientation(low ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);

        final LinearLayout content = column(context);
        content.setGravity(Gravity.CENTER);
        content.setPadding(side, dp(24), side, dp(16));
        addText(context, content);
        final ScrollView scroll = scroll(context, content);
        halves.addView(scroll, low ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f) : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final LinearLayout buttons = column(context);
        buttons.setPadding(side, dp(8), side, dp(16));
        for (int i = 0; i < page.buttons.size(); i++) {
            final Object[] button = page.buttons.get(i);
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = i == 0 ? 0 : dp(8);
            buttons.addView(button(context, (int) button[0], (CharSequence) button[1], (Runnable) button[2]), lp);
        }
        if (low) {
            buttons.setGravity(Gravity.CENTER);
            halves.addView(scroll(context, buttons), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            halves.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        final int width = low || builtWidth <= dp(520) ? ViewGroup.LayoutParams.MATCH_PARENT : dp(480);
        root.addView(halves, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL));
    }

    private static LinearLayout column(Context context) {
        final LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private static ScrollView scroll(Context context, View child) {
        final ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(child, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void addText(Context context, LinearLayout content) {
        final int tone = color(page.tone == RED ? MaktubTokens.ERROR : page.tone == GREEN ? MaktubTokens.OK : MaktubTokens.PRIMARY);
        final ImageView badge = new ImageView(context);
        final Drawable circle = Theme.createCircleDrawable(dp(80), Theme.multAlpha(tone, builtDark ? .22f : .13f));
        final LayerDrawable picture = new LayerDrawable(new Drawable[]{circle, MaktubIcons.create(page.icon, 40, 1.8f, tone)});
        final int gap = dp(20);
        picture.setLayerInset(1, gap, gap, gap, gap);
        badge.setImageDrawable(picture);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(badge, new LinearLayout.LayoutParams(dp(80), dp(80)));

        final TextView title = text(context, EntryStyle.pick(26, 26, 25), EntryStyle.pick(600, 600, 500), MaktubTokens.ON_SURFACE, Gravity.CENTER);
        title.setText(page.title);
        ViewCompat.setAccessibilityHeading(title, true);
        content.addView(title, below(20));

        final TextView text = text(context, 16, 400, MaktubTokens.ON_SURFACE_VARIANT, Gravity.CENTER);
        text.setText(page.text);
        content.addView(text, below(10));

        if (!page.rows.isEmpty()) {
            final LinearLayout card = column(context);
            card.setBackground(new EntryStyle.Fill(MaktubTokens.SHEET, EntryStyle.pick(24, 26, 18)));
            card.setPadding(dp(18), dp(6), dp(18), dp(6));
            for (CharSequence[] row : page.rows) {
                final LinearLayout cell = column(context);
                cell.setPadding(0, dp(8), 0, dp(8));
                final TextView name = text(context, 13, 400, MaktubTokens.ON_SURFACE_VARIANT, start());
                name.setText(row[0]);
                final TextView value = text(context, 16, 500, MaktubTokens.ON_SURFACE, start());
                value.setText(row[1]);
                cell.addView(name, below(0));
                cell.addView(value, below(2));
                cell.setFocusable(true); // TalkBack reads the name and the value together
                cell.setContentDescription(row[0] + ": " + row[1]);
                card.addView(cell, below(0));
            }
            content.addView(card, below(20));
        }
        if (!TextUtils.isEmpty(page.note)) {
            final TextView note = text(context, 15, 500, MaktubTokens.ON_SURFACE, Gravity.CENTER);
            note.setText(page.note);
            note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            content.addView(note, below(16));
        }
    }

    private static int start() {
        return LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
    }

    private static LinearLayout.LayoutParams below(int margin) {
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(margin);
        return lp;
    }

    /** In sp, unlike most of the app: a warning has to be readable with the large font of the system. */
    private static TextView text(Context context, int size, int weight, int token, int gravity) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        view.setTypeface(MaktubFonts.weight(weight));
        view.setTextColor(color(token));
        view.setGravity(gravity);
        view.setLineSpacing(dp(3), 1f);
        return view;
    }

    private View button(Context context, int look, CharSequence text, Runnable action) {
        final int fill, ink;
        if (look == DANGER) {
            fill = color(MaktubTokens.DANGER);
            ink = color(MaktubTokens.ON_DANGER);
        } else if (look == MAIN) {
            fill = color(MaktubTokens.FILL);
            ink = color(MaktubTokens.ON_FILL);
        } else if (look == PLAIN) {
            fill = Theme.multAlpha(color(MaktubTokens.ON_SURFACE), .09f);
            ink = color(MaktubTokens.ON_SURFACE);
        } else {
            fill = 0;
            ink = color(MaktubTokens.PRIMARY);
        }
        final Button view = new Button(context, null, 0, 0);
        view.setText(text);
        view.setAllCaps(false);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        view.setTypeface(MaktubFonts.weight(EntryStyle.pick(600, 600, 500)));
        view.setTextColor(ink);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(look == TEXT ? 48 : EntryStyle.pick(56, 54, 54)));
        view.setPadding(dp(16), dp(10), dp(16), dp(10));
        final int pressed = fill == 0 ? Theme.multAlpha(ink, .12f) : ColorUtils.compositeColors(Theme.multAlpha(ink, .16f), fill);
        view.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(EntryStyle.pick(28, 27, 18)), fill, pressed));
        final boolean enabled = !page.busy || look == TEXT;
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : .5f);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && builtDark != Theme.isCurrentThemeDark()) {
            build();
        }
    }

    @NonNull
    Activity getActivity() {
        return activity;
    }
}
