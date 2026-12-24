package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubBranding;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Sizes, backgrounds and icons shared by the sign-in, password, QR and passcode screens. Colours are read while drawing. */
public final class EntryStyle {

    public static final String ICON_MORE = "M12 5.4v.01M12 12v.01M12 18.6v.01M11.6 5.4a.4 .4 0 1 0 .8 0a.4 .4 0 1 0 -.8 0M11.6 12a.4 .4 0 1 0 .8 0a.4 .4 0 1 0 -.8 0M11.6 18.6a.4 .4 0 1 0 .8 0a.4 .4 0 1 0 -.8 0";
    public static final String ICON_CHAT = "M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1 -2.5 2.5H9.2l-4 3.4c-.5.4 -1.2.1 -1.2 -.5z";
    public static final String ICON_MAIL = "M4 6.5h16v11H4zM4 7l8 6 8 -6";
    public static final String ICON_LOCK = "M7 10.5h10a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2H7a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2zM8 10.5V8a4 4 0 0 1 8 0v2.5";
    public static final String ICON_CALL = "M7.2 4.2l2.3 4.1 -1.7 1.9c1 2.4 3.1 4.6 5.6 5.8l2 -1.8 4.3 2.2c-.2 2.2 -1.7 3.6 -3.7 3.6C9.9 20 4 14 4 8.100c0 -2.1 1.2 -3.7 3.2 -3.9z";
    public static final String ICON_TIMER = "M7 4h10M7 20h10M8 4v3.5c0 2 4 3 4 4.500s-4 2.500 -4 4.500V20M16 4v3.5c0 2 -4 3 -4 4.500s4 2.500 4 4.500V20";
    public static final String CHEVRON_DOWN = "M5.5 9l6.5 6.5L18.5 9";
    public static final String CHEVRON_LEFT = "M15 4.5L7.5 12l7.5 7.5";
    public static final String ARROW_LEFT = "M20 12H4.5M11 5l-7 7 7 7";

    private EntryStyle() {
    }

    public static int pick(int def, int oneui, int hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }

    public static float pick(float def, float oneui, float hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }

    /** Height of the row that holds the back button, dp. */
    public static int barHeight() { return pick(56, 60, 52); }
    public static int cellHeight() { return pick(64, 64, 58); }
    public static int cellRadius() { return pick(18, 18, 16); }
    public static int fieldHeight() { return pick(64, 60, 56); }
    public static int fieldRadius() { return pick(32, 30, 16); }
    public static int buttonHeight() { return pick(64, 56, 54); }
    public static int buttonRadius() { return pick(32, 28, 18); }

    public static void text(TextView view, float size, float lineHeight, int weight, float letterSpacingPx) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTypeface(MaktubFonts.weight(weight));
        view.setLetterSpacing(letterSpacingPx / size);
        view.setIncludeFontPadding(false);
        final Paint.FontMetrics metrics = view.getPaint().getFontMetrics();
        view.setLineSpacing(dpf2(lineHeight) - (metrics.descent - metrics.ascent + metrics.leading), 1f);
    }

    /** Text button under the fields ("Didn't get the code?"). */
    public static void textButton(TextView view) {
        text(view, pick(15, 16, 16), 22, pick(600, 600, 500), 0);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(16), dp(14), dp(16), dp(14));
    }

    public static void backButton(ImageView view) {
        final int size = pick(48, 44, 44);
        final String icon = pick(0, 1, 1) == 0 ? ARROW_LEFT : CHEVRON_LEFT;
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setPadding(0, 0, 0, 0);
        view.setImageDrawable(MaktubIcons.create(icon, pick(24, 23, 24), pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF));
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) view.getLayoutParams();
        if (lp != null) {
            lp.width = lp.height = dp(size);
            lp.leftMargin = dp(pick(4, 16, 8));
        }
        if (MaktubSkin.isOneUi()) {
            view.setBackground(new Fill(MaktubTokens.NAV, size / 2f));
            view.setElevation(dp(2));
        }
    }

    /** Distance from the status bar to a control of the given height (dp) centred in the top row. */
    public static int barOffset(int sizeDp) {
        return dp((barHeight() - sizeDp) / 2f);
    }

    /** Bottom edge of the screen, where the system draws its navigation bar. */
    public static int navigationBarColor() {
        return MaktubTokens.color(pick(MaktubTokens.SHEET, MaktubTokens.PAGE, MaktubTokens.CHAT_BOTTOM));
    }

    /** Solid page colour; HyperOS has a soft gradient. */
    public static Drawable page() {
        return new Page();
    }

    /** Rounded rectangle in one token. */
    public static final class Fill extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final float[] radii = new float[8];
        private final int token;
        private final float alpha;
        private int drawableAlpha = 255;

        public Fill(int token, float radius) {
            this(token, radius, radius, radius, radius, 1f);
        }

        public Fill(int token, float leftTop, float rightTop, float rightBottom, float leftBottom, float alpha) {
            this.token = token;
            this.alpha = alpha;
            final float[] corners = {leftTop, rightTop, rightBottom, leftBottom};
            for (int i = 0; i < 8; i++) {
                radii[i] = dpf2(corners[i / 2]);
            }
        }

        @Override
        protected void onBoundsChange(@NonNull android.graphics.Rect bounds) {
            path.rewind();
            rect.set(bounds);
            path.addRoundRect(rect, radii, Path.Direction.CW);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            final int color = MaktubTokens.color(token);
            paint.setColor(color);
            paint.setAlpha((int) (paint.getAlpha() * alpha * drawableAlpha / 255f));
            canvas.drawPath(path, paint);
        }

        @Override
        public void getOutline(@NonNull android.graphics.Outline outline) {
            outline.setRoundRect(getBounds(), Math.min(radii[0], Math.min(getBounds().width(), getBounds().height()) / 2f));
        }

        @Override public void setAlpha(int alpha) { drawableAlpha = alpha; invalidateSelf(); }
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static final class Page extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int top, middle, bottom, width, height;

        @Override
        public void draw(@NonNull Canvas canvas) {
            if (!MaktubSkin.isHyperOs()) {
                canvas.drawColor(MaktubTokens.color(MaktubTokens.PAGE));
                return;
            }
            final int t = MaktubTokens.color(MaktubTokens.CHAT_TOP), m = MaktubTokens.color(MaktubTokens.CHAT_MIDDLE), b = MaktubTokens.color(MaktubTokens.CHAT_BOTTOM);
            final int w = getBounds().width(), h = getBounds().height();
            if (paint.getShader() == null || t != top || m != middle || b != bottom || w != width || h != height) {
                // CSS linear-gradient(160deg)
                final double angle = Math.toRadians(160);
                final float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
                final float half = (Math.abs(w * sin) + Math.abs(h * cos)) / 2f;
                paint.setShader(new LinearGradient(w / 2f - sin * half, h / 2f + cos * half, w / 2f + sin * half, h / 2f - cos * half,
                    new int[]{top = t, middle = m, bottom = b}, new float[]{0, .46f, 1f}, Shader.TileMode.CLAMP));
                width = w;
                height = h;
            }
            canvas.drawRect(getBounds(), paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Round badge over the title: icon on PRIMARY_CONTAINER, or on a blue gradient in HyperOS. */
    public static Drawable badge(String icon) {
        return new Badge(icon);
    }

    /** The app's logo, as on the intro page. */
    public static Drawable logo() {
        return new Badge(null);
    }

    private static final class Badge extends Drawable {
        private final String icon;
        private final Drawable drawable;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int shaderColor;

        Badge(String icon) {
            this.icon = icon;
            drawable = icon == null ? ApplicationLoader.applicationContext.getDrawable(R.drawable.maktub_logo) : MaktubIcons.create(icon, 24, pick(1.9f, 1.8f, 1.8f), 0xFFFFFFFF);
        }

        @Override
        public int getIntrinsicWidth() {
            return dp(icon == null ? 132 : pick(112, 88, 80));
        }

        @Override
        public int getIntrinsicHeight() {
            return getIntrinsicWidth();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            final RectF rect = new RectF(getBounds());
            final float size = rect.width(), k = size / getIntrinsicWidth();
            paint.setShader(null);
            if (icon == null) {
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, MaktubBranding.LOGO_TOP, MaktubBranding.LOGO_BOTTOM, Shader.TileMode.CLAMP));
                canvas.drawOval(rect, paint);
                final int half = Math.round(size * .31f);
                drawable.setBounds(Math.round(rect.centerX()) - half, Math.round(rect.centerY()) - half, Math.round(rect.centerX()) + half, Math.round(rect.centerY()) + half);
                drawable.draw(canvas);
                return;
            }
            final float radius = dpf2(pick(56, 33, 24)) * k;
            int iconColor = MaktubTokens.color(MaktubTokens.ON_PRIMARY_CONTAINER);
            if (MaktubSkin.isHyperOs()) {
                final int fill = MaktubTokens.color(MaktubTokens.FILL);
                paint.setShader(new LinearGradient(rect.left + size * .29f, rect.top, rect.right - size * .29f, rect.bottom, 0xFF4C93FF, fill, Shader.TileMode.CLAMP));
                paint.setColor(0xFFFFFFFF);
                iconColor = 0xFFFFFFFF;
            } else {
                paint.setColor(MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER));
            }
            canvas.drawRoundRect(rect, radius, radius, paint);
            final int half = Math.round(dpf2(pick(52, 32, 37)) * k / 2f);
            drawable.setBounds(Math.round(rect.centerX()) - half, Math.round(rect.centerY()) - half, Math.round(rect.centerX()) + half, Math.round(rect.centerY()) + half);
            if (iconColor != shaderColor) {
                drawable.setColorFilter(new android.graphics.PorterDuffColorFilter(shaderColor = iconColor, android.graphics.PorterDuff.Mode.SRC_IN));
            }
            drawable.draw(canvas);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    public static int withAlpha(int token, float alpha) {
        final int color = MaktubTokens.color(token);
        return ColorUtils.setAlphaComponent(color, (int) (255 * alpha));
    }

    public static Drawable ripple(int token, float radius) {
        return Theme.createSimpleSelectorRoundRectDrawable(dp(radius), 0, withAlpha(token, .12f));
    }
}
