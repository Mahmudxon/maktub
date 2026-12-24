package org.telegram.ui.maktub.profile;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** A text field in a card: a filled box with a small title above the text. HyperOS has no box. */
public class MaktubFieldLayout extends FrameLayout {

    /** Space from the edge of the box to its text, dp. */
    public static final int TEXT_PADDING = 16;
    private static final int TITLE_TOP = 8, TITLE_HEIGHT = 16, BOTTOM = 4;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Theme.ResourcesProvider resourcesProvider;
    private final boolean hasBox;
    private final TextView titleView;

    /**
     * @param content the view with the text; it brings {@link #TEXT_PADDING} at its sides itself
     * @param first   the first field of its card
     * @param last    the last one
     */
    public MaktubFieldLayout(Context context, View content, CharSequence title, boolean first, boolean last, Theme.ResourcesProvider resourcesProvider) {
        this(context, content, title, first, last, !MaktubSkin.isHyperOs(), resourcesProvider);
    }

    /** @param hasBox the fields of a group have their box in HyperOS too */
    public MaktubFieldLayout(Context context, View content, CharSequence title, boolean first, boolean last, boolean hasBox, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.hasBox = hasBox;
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);
        final int side = hasBox ? dp(12) : 0;
        setPadding(side, dp(hasBox ? (first ? 12 : 4) : (first ? 4 : 0)), side, dp(hasBox ? (last ? 12 : 4) : (last ? 4 : 0)));

        titleView = new TextView(context);
        titleView.setText(title);
        titleView.setSingleLine();
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setIncludeFontPadding(false);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        titleView.setTypeface(MaktubFonts.weight(500));
        titleView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        titleView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ThemeBind.textColor(titleView, Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
        addView(titleView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, TITLE_HEIGHT, Gravity.TOP, TEXT_PADDING, TITLE_TOP, TEXT_PADDING, 0));
        addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 0, TITLE_TOP + TITLE_HEIGHT, 0, BOTTOM));
    }

    /** The same box behind a field without a title. */
    public static void setBox(View view, Theme.ResourcesProvider resourcesProvider) {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        view.setBackground(new android.graphics.drawable.Drawable() {
            @Override
            public void draw(Canvas canvas) {
                paint.setColor(MaktubTokens.color(MaktubTokens.FIELD, MaktubRows.isDark(resourcesProvider)));
                final float radius = dpf2(MaktubTokens.radiusField());
                canvas.drawRoundRect(new RectF(getBounds()), radius, radius, paint);
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }
        });
    }

    public void setTitle(CharSequence title) {
        titleView.setText(title);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!hasBox) {
            return;
        }
        final float radius = dpf2(MaktubTokens.radiusField());
        rect.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        paint.setColor(MaktubTokens.color(MaktubTokens.FIELD, MaktubRows.isDark(resourcesProvider)));
        canvas.drawRoundRect(rect, radius, radius, paint);
    }
}
