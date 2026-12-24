package org.telegram.ui.maktub.group;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.TextView;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** A button of a sheet or of a row in the shape of the skin; it reads its colours when it draws. */
@SuppressLint("ViewConstructor")
public class MaktubPillButton extends TextView {

    /** The main button. */
    public static final int FILL = 0;
    /** The one by it: gray, only words in the default skin. */
    public static final int GRAY = 1;
    /** {@link #GRAY} for a refusal. */
    public static final int RED = 2;
    /** Tonal colours of the skin. */
    public static final int TONAL = 3;

    private final int kind;
    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MaktubPillButton(Context context, int kind, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.kind = kind;
        this.resourcesProvider = resourcesProvider;
        setGravity(Gravity.CENTER);
        setSingleLine();
        setEllipsize(TextUtils.TruncateAt.END);
        setPadding(dp(8), 0, dp(8), 0);
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubSkin.current() == MaktubSkin.DEFAULT ? 15 : 16);
        setTypeface(MaktubFonts.weight(MaktubSkin.isHyperOs() ? 500 : 600));
        updateTextColor();
        ScaleStateListAnimator.apply(this, .02f, 1.2f);
    }

    public static int height() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? 52 : 50;
    }

    private void updateTextColor() {
        final int token;
        if (kind == FILL) {
            token = MaktubTokens.ON_FILL;
        } else if (kind == RED) {
            token = MaktubTokens.ERROR;
        } else if (kind == TONAL) {
            token = MaktubTokens.ON_PRIMARY_CONTAINER;
        } else {
            token = MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.TERTIARY : MaktubTokens.ON_SURFACE;
        }
        final int color = MaktubTokens.color(token, MaktubRows.isDark(resourcesProvider));
        if (getCurrentTextColor() != color) {
            setTextColor(color);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        updateTextColor();
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        if (kind == FILL) {
            paint.setColor(MaktubTokens.color(MaktubTokens.FILL, dark));
        } else if (kind == TONAL) {
            paint.setColor(MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER, dark));
        } else {
            paint.setColor(MaktubSkin.current() == MaktubSkin.DEFAULT ? 0 : Theme.multAlpha(MaktubTokens.color(MaktubTokens.ON_SURFACE, dark), .08f));
        }
        final float radius = MaktubSkin.isHyperOs() ? Math.min(dp(16), getHeight() * .32f) : getHeight() / 2f;
        // a centred line of text is scrolled inside its view
        final int x = getScrollX(), y = getScrollY();
        canvas.drawRoundRect(x, y, x + getWidth(), y + getHeight(), radius, radius, paint);
        super.onDraw(canvas);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
    }
}
