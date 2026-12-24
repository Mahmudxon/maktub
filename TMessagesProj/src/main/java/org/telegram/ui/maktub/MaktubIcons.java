package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.PathParser;

/** The design's icons: paths on a 24 x 24 grid, drawn at any size. */
public final class MaktubIcons {

    public static final String CHATS = "M12,3.8c4.7,0 8.5,3.4 8.5,7.6s-3.8,7.6 -8.5,7.6c-1.2,0 -2.3,-0.2 -3.3,-0.6L4.3,19.8l1.2,-3.7C4.3,14.8 3.5,13.2 3.5,11.4C3.5,7.2 7.3,3.8 12,3.8z";
    public static final String CONTACTS = "M8.2,8.5a3.8,3.8 0 1,0 7.6,0a3.8,3.8 0 1,0 -7.6,0zM4.5,20.2c0,-3.4 3.4,-5.8 7.5,-5.8s7.5,2.4 7.5,5.8";
    public static final String CONTACTS_FULL = CONTACTS + "c0,0.4 -0.3,0.8 -0.8,0.8H5.3c-0.5,0 -0.8,-0.4 -0.8,-0.8z";
    public static final String FEED = "M7.5 3.8h9M6.5 7.5h11a2.5 2.5 0 0 1 2.5 2.5v8a2.5 2.5 0 0 1 -2.5 2.5h-11A2.5 2.5 0 0 1 4 18v-8a2.5 2.5 0 0 1 2.5 -2.5zM10.3 11.3v5.4l4.5 -2.7z";
    public static final String FEED_FULL = "M7.5 2.9h9a0.9 0.9 0 0 1 0 1.8h-9a0.9 0.9 0 0 1 0 -1.8zM6.5 6.7h11A3.3 3.3 0 0 1 20.8 10v8a3.3 3.3 0 0 1 -3.3 3.3h-11A3.3 3.3 0 0 1 3.2 18v-8a3.3 3.3 0 0 1 3.3 -3.3zM10 11v6l5 -3z";
    public static final String SETTINGS = "M9.59,5.00L9.84,2.65L14.16,2.65L14.41,5.00L15.24,5.35L17.09,3.86L20.14,6.91L18.65,8.76L19.00,9.59L21.35,9.84L21.35,14.16L19.00,14.41L18.65,15.24L20.14,17.09L17.09,20.14L15.24,18.65L14.41,19.00L14.16,21.35L9.84,21.35L9.59,19.00L8.76,18.65L6.91,20.14L3.86,17.09L5.35,15.24L5.00,14.41L2.65,14.16L2.65,9.84L5.00,9.59L5.35,8.76L3.86,6.91L6.91,3.86L8.76,5.35zM8.8,12a3.2,3.2 0 1,0 6.4,0a3.2,3.2 0 1,0 -6.4,0z";
    public static final String SEARCH = "M4,10.5a6.5,6.5 0 1,0 13,0a6.5,6.5 0 1,0 -13,0zM15.5 15.5L20.5 20.5";
    public static final String NEW_CHAT = "M12,4.2c4.6,0 8.3,3.4 8.3,7.6s-3.7,7.6 -8.3,7.6c-1.3,0 -2.5,-0.3 -3.6,-0.8L4.4,19.8l1.1,-3.5C4.4,15 3.7,13.5 3.7,11.8C3.7,7.6 7.4,4.2 12,4.2zM12,8.6v6.4M8.8,11.8h6.4";

    public static final String BACK = "M20 12H4.5M11 5l-7 7 7 7";
    public static final String BACK_CHEVRON = "M15 4.5L7.5 12l7.5 7.5";

    private static final String NEW_CHAT_LINE = "M4.5 11.5A7.5 7.5 0 0 1 12 4a7.5 7.5 0 0 1 7.5 7.5M12 19a7.7 7.7 0 0 1-3-.6L4.8 19.7l1.1-3.7a7.4 7.4 0 0 1-1.4-4.5M17.5 14.5v6M14.5 17.5h6";

    private MaktubIcons() {
    }

    /** The icon of the new-chat button of the current skin, white. */
    public static Drawable newChat() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? create(NEW_CHAT, 32, 1.75f, 0xFFFFFFFF) : create(NEW_CHAT_LINE, 25, 1.8f, 0xFFFFFFFF);
    }

    /** The back arrow of inner screens in the current skin, white: tint it. */
    public static Drawable back() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? create(BACK, 24, 1.9f, 0xFFFFFFFF) : create(BACK_CHEVRON, MaktubSkin.isOneUi() ? 22 : 25, 1.8f, 0xFFFFFFFF);
    }

    public static Path path(String data) {
        final Path path = PathParser.createPathFromPathData(data);
        path.setFillType(Path.FillType.EVEN_ODD);
        return path;
    }

    /** {@code strokeWidth} is in units of the 24 grid; 0 fills the path. */
    public static Drawable create(String data, float sizeDp, float strokeWidth, int color) {
        return new Icon(path(data), Math.round(dpf2(sizeDp)), strokeWidth, color);
    }

    private static final class Icon extends Drawable {
        private final Path source;
        private final Path path = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private final int size;
        private final float strokeWidth;

        Icon(Path source, int size, float strokeWidth, int color) {
            this.source = source;
            this.size = size;
            this.strokeWidth = strokeWidth;
            paint.setColor(color);
            paint.setStyle(strokeWidth > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onBoundsChange(@NonNull android.graphics.Rect bounds) {
            final float scale = Math.min(bounds.width(), bounds.height()) / 24f;
            matrix.setScale(scale, scale);
            matrix.postTranslate(bounds.exactCenterX() - 12 * scale, bounds.exactCenterY() - 12 * scale);
            source.transform(matrix, path);
            path.setFillType(Path.FillType.EVEN_ODD);
            paint.setStrokeWidth(strokeWidth * scale);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            canvas.drawPath(path, paint);
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
