package org.telegram.ui.maktub.feed;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;

import androidx.core.graphics.PathParser;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.HashMap;

/** What the Feed looks like in each skin. Pages are dark in every theme. */
final class FeedStyle {

    static final int BACKGROUND = 0xFF0B1018;
    static final int GLASS = 0x9E12161E;
    static final int GLASS_RIM = 0x29FFFFFF;
    static final int TEXT = 0xFFFFFFFF;
    static final int TEXT_BODY = 0xFFF1F3F7;
    static final int TEXT_META = 0xFFE3E7EE;

    static final String HEART = "M12 20.5S3.5 15.6 3.5 9.4A4.7 4.7 0 0 1 12 6.6a4.7 4.7 0 0 1 8.5 2.8c0 6.2-8.500 11.100-8.500 11.100z";
    static final String THUMB = "M7 10.500v10H4v-10zM7 11l3.500-6.500a2 2 0 0 1 3.800 1V10h4.200a2 2 0 0 1 2 2.300l-1 6.500a2 2 0 0 1-2 1.700H7";
    static final String FIRE = "M12 21c-4 0-6.500-2.600-6.500-6 0-2.700 1.600-4.600 3-6.200 0.300 1.400 1 2.400 2 2.700-0.300-2.600 0.500-5.500 3-8.500 0.500 3 2 4.600 3.300 6.100 1.200 1.400 1.700 3 1.700 4.900 0 3.400-2.500 7-6.500 7z";
    static final String LAUGH = "M12 20.500a8.500 8.500 0 1 0 0-17 8.500 8.500 0 0 0 0 17zM8.500 14.200c0.800 1.200 2 1.900 3.500 1.900s2.700-0.700 3.500-1.900M9 9.700v0.200M15 9.700v0.200";
    static final String WOW = "M12 20.500a8.500 8.500 0 1 0 0-17 8.500 8.500 0 0 0 0 17zM12 16.500a1.800 1.800 0 1 0 0-3.600 1.800 1.800 0 0 0 0 3.600zM9 9.200v0.200M15 9.200v0.200";
    static final String COMMENT = "M12 4c4.700 0 8.500 3.300 8.500 7.400s-3.800 7.400-8.500 7.400c-1.200 0-2.300-0.200-3.300-0.600L4.300 19.800l1.200-3.700c-1.200-1.300-2-2.900-2-4.700C3.500 7.300 7.300 4 12 4z";
    static final String SHARE = "M14 5.500l6.500 6-6.500 6v-3.700c-5 0-8 1.500-10.500 4.700 0.500-5.500 4-9 10.500-9.500z";
    static final String SAVE = "M6.500 4h11v16.500L12 16.500l-5.500 4z";
    static final String SPARK = "M12 3.500l2 6.500 6.500 2-6.500 2-2 6.500-2-6.500-6.500-2 6.500-2z";
    static final String MUTED = "M4 9.500v5h3.500L12 18.500v-13L7.500 9.500zM16 9.500l5 5M21 9.500l-5 5";
    static final String SOUND = "M4 9.500v5h3.500L12 18.500v-13L7.500 9.500zM15.500 9a4.200 4.200 0 0 1 0 6M18 6.500a7.800 7.800 0 0 1 0 11";
    static final String PLAY = "M8 5.500v13l11-6.500z";
    static final String UP = "M12 19.500V5M5.500 11.500L12 5l6.500 6.500";

    /** Quick reactions, in the design's order: emoji and icon. */
    static final String[][] QUICK = {{"❤", HEART}, {"👍", THUMB}, {"🔥", FIRE}, {"😁", LAUGH}, {"🤯", WOW}};

    private static final HashMap<String, Path> paths = new HashMap<>();

    static Path path(String data) {
        Path path = paths.get(data);
        if (path == null) {
            path = PathParser.createPathFromPathData(data);
            paths.put(data, path);
        }
        return path;
    }

    static String iconFor(String emoji) {
        if (emoji != null) {
            final String plain = emoji.replace("\uFE0F", "");
            for (String[] quick : QUICK) {
                if (quick[0].equals(plain)) return quick[1];
            }
        }
        return null;
    }

    /** A face filled with one colour would lose its eyes and mouth: it stays an outline when chosen. */
    static boolean fillable(String icon) {
        return !LAUGH.equals(icon) && !WOW.equals(icon);
    }

    static boolean sameEmoji(String a, String b) {
        return a != null && b != null && a.replace("\uFE0F", "").equals(b.replace("\uFE0F", ""));
    }

    private static int pick(int def, int oneui, int hyperos) {
        final MaktubSkin skin = MaktubSkin.current();
        return skin == MaktubSkin.ONEUI ? oneui : skin == MaktubSkin.HYPEROS ? hyperos : def;
    }

    static boolean hasRim() {
        return MaktubSkin.isHyperOs();
    }

    static int actionRadius() {
        return pick(18, 22, 18);
    }

    static int buttonRadius() {
        return pick(14, 22, 16);
    }

    static int headlineLargest() {
        return pick(38, 38, 37);
    }

    static int color(int token) {
        return MaktubTokens.color(token, Theme.isCurrentThemeDark());
    }

    // The maker's own system font is the skin's font: Google Sans or Roboto, One UI Sans, MiSans.
    static Typeface weight(int weight) {
        return MaktubFonts.weight(weight);
    }

    static Typeface headline() {
        return weight(pick(700, 700, 500));
    }

    static Typeface title() {
        return weight(pick(700, 700, 600));
    }

    static Typeface semibold() {
        return weight(600);
    }

    static Typeface regular() {
        return weight(400);
    }

    /** Pages keep still when the system or the app asks for less motion. */
    static boolean reducedMotion() {
        return AndroidUtilities.getAnimatorDurationScale() == 0f || !SharedConfig.animationsEnabled();
    }

    static Drawable round(int color, float radiusDp) {
        final GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(AndroidUtilities.dp(radiusDp));
        return drawable;
    }

    static Drawable glass(float radiusDp) {
        final GradientDrawable drawable = (GradientDrawable) round(GLASS, radiusDp);
        if (hasRim()) drawable.setStroke(AndroidUtilities.dp(1), GLASS_RIM);
        return drawable;
    }

    static Drawable pressable(Drawable background, int ripple, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(ripple), background, round(0xFFFFFFFF, radiusDp));
    }

    /** Paints a 24-unit outline icon of the design into a square. */
    static void drawIcon(android.graphics.Canvas canvas, String data, float x, float y, float size, int color, boolean filled, float stroke, Paint paint) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(size / 24f, size / 24f);
        paint.setColor(color);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        canvas.drawPath(path(data), paint);
        canvas.restore();
    }

    static class IconDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String data;
        private final int color;
        private final boolean filled;

        IconDrawable(String data, int color, boolean filled) {
            this.data = data;
            this.color = color;
            this.filled = filled;
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            drawIcon(canvas, data, getBounds().left, getBounds().top, getBounds().width(), color, filled, filled ? 0f : 1.9f, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }

        @Override
        public int getIntrinsicWidth() {
            return AndroidUtilities.dp(24);
        }

        @Override
        public int getIntrinsicHeight() {
            return AndroidUtilities.dp(24);
        }
    }

    static android.widget.ImageView iconButton(Context context, String icon, int color, Drawable background) {
        final android.widget.ImageView view = new android.widget.ImageView(context);
        view.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        view.setImageDrawable(new IconDrawable(icon, color, false));
        view.setBackground(background);
        return view;
    }

    private FeedStyle() {}

    /** These screens have no action bar to ask for the right colour of the clock. Posted: the stack is settled by then. */
    static void updateSystemBars() {
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.needCheckSystemBarColors));
    }
}
