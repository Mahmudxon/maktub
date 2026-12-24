package org.telegram.messenger.ads;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.List;

/**
 * Full-page ad for the Feed. Recyclable: bind/unbind any number of times.
 * The media is never cropped or covered by text, and only the network's own assets open the ad,
 * so the page around them takes the tone of the picture instead of the picture itself.
 * The host sets the space of its own bars as this view's padding; the background still fills the whole page.
 */
@SuppressLint("ViewConstructor")
public class FeedAdCardView extends FrameLayout {

    private static final int RAIL_BUTTON = 56;
    private static final int BOTTOM_GAP = 22;

    private final TextView hiddenView;
    private final ImageView menuButton;
    private final LinearLayout menu;

    @Nullable
    private FeedAd ad;
    @Nullable
    private ViewGroup container;
    @Nullable
    private Runnable onHide;

    public FeedAdCardView(Context context) {
        super(context);

        hiddenView = text(15, 0xFFFFFFFF);
        hiddenView.setText(getString(R.string.FeedAdHidden));
        hiddenView.setVisibility(GONE);
        addView(hiddenView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));

        menuButton = new ImageView(context);
        menuButton.setScaleType(ImageView.ScaleType.CENTER);
        menuButton.setImageDrawable(new DotsDrawable());
        menuButton.setContentDescription(getString(R.string.FeedAdMenu));
        menuButton.setOnClickListener(v -> showMenu(!isMenuShown()));
        addView(menuButton, LayoutHelper.createFrame(RAIL_BUTTON, RAIL_BUTTON, Gravity.RIGHT | Gravity.BOTTOM, 0, 0, 16, BOTTOM_GAP));

        menu = new LinearLayout(context);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(4), dp(4), dp(4), dp(4));
        menu.setBackground(rounded(0xFF20242E, 20));
        menu.setElevation(dp(8));
        menu.setClickable(true);
        menu.setVisibility(GONE);
        menu.addView(menuItem(R.string.FeedAdHide, this::hide), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
        menu.addView(menuItem(R.string.FeedAdReport, this::report), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));
        addView(menu, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT | Gravity.BOTTOM, 0, 0, 80, BOTTOM_GAP));
    }

    /** Called after the user hides or reports the ad. The page should be removed; until then it says "Ad hidden". */
    public void setOnHideListener(@Nullable Runnable listener) {
        onHide = listener;
    }

    public void bind(FeedAd ad) {
        if (this.ad == ad && container != null) {
            return;
        }
        unbind();
        this.ad = ad;
        if (ad == null) {
            return;
        }
        final int tone = averageTone(ad.toneSource());
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{shade(tone, 0.30f), shade(tone, 0.16f), shade(tone, 0.08f)}));
        final MaktubSkin skin = MaktubSkin.current();
        final GradientDrawable rail = rounded(0x8512161E, skin == MaktubSkin.ONEUI ? 22 : 18);
        if (skin == MaktubSkin.HYPEROS) {
            rail.setStroke(dp(1), 0x29FFFFFF);
        }
        menuButton.setBackground(ripple(rail));
        if (ad.hidden) {
            showHidden();
            return;
        }
        hiddenView.setVisibility(GONE);
        menuButton.setVisibility(VISIBLE);

        container = ad.createContainer(getContext());
        final FeedAdViews views = new FeedAdViews();
        container.addView(createPage(ad, views), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(container, 0, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP, 0, 8, 0, BOTTOM_GAP));
        ad.bind(container, views);
        if (views.icon.getVisibility() != VISIBLE && !TextUtils.isEmpty(views.advertiser.getText())) {
            addMonogram(views);
        }
    }

    /** Detaches the ad's views. Does not destroy the ad. */
    public void unbind() {
        showMenu(false);
        if (container != null) {
            ad.unbind();
            removeView(container);
            container.removeAllViews();
            container = null;
        }
        ad = null;
    }

    private View createPage(FeedAd ad, FeedAdViews views) {
        final Context context = getContext();
        final MaktubSkin skin = MaktubSkin.current();
        final LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);

        // The networks' own information icon sits in the top right corner, so the header leaves it free.
        final FrameLayout top = new FrameLayout(context);
        final LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dp(48));
        views.icon = new ImageView(context);
        views.icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        views.icon.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        views.icon.setClipToOutline(true);
        header.addView(views.icon, LayoutHelper.createLinear(40, 40, 0, 0, 10, 0));
        final LinearLayout names = new LinearLayout(context);
        names.setOrientation(LinearLayout.VERTICAL);
        views.advertiser = text(15, 0xFFFFFFFF);
        views.advertiser.setTypeface(AndroidUtilities.bold());
        views.advertiser.setSingleLine();
        views.advertiser.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(views.advertiser);
        views.labelRow = new LinearLayout(context);
        views.label = text(13, 0xFFE3E7EE);
        views.label.setText(getString(R.string.FeedAdLabel));
        views.labelRow.addView(views.label);
        names.addView(views.labelRow);
        header.addView(names, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        top.addView(header, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 48, Gravity.TOP, 16, 0, 56, 0));
        views.options = new FrameLayout(context);
        top.addView(views.options, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.RIGHT | Gravity.TOP, 0, 8, 16, 0));
        page.addView(top, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        views.media = ad.createMediaView(context);
        final FitLayout media = new FitLayout(context, ad.mediaAspectRatio());
        media.addView(views.media);
        page.addView(media, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 0, 1f, 0, 12, 0, 12));

        final LinearLayout bottom = new LinearLayout(context);
        bottom.setOrientation(LinearLayout.VERTICAL);
        views.headline = text(22, 0xFFFFFFFF);
        views.headline.setTypeface(AndroidUtilities.bold());
        views.headline.setLetterSpacing(-0.01f);
        views.headline.setMaxLines(3);
        views.headline.setEllipsize(TextUtils.TruncateAt.END);
        bottom.addView(views.headline, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        views.body = text(15, 0xFFF1F3F7);
        views.body.setLineSpacing(dp(3), 1f);
        views.body.setMaxLines(4);
        views.body.setEllipsize(TextUtils.TruncateAt.END);
        bottom.addView(views.body, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        views.extras = new LinearLayout(context);
        views.extras.setOrientation(LinearLayout.VERTICAL);
        bottom.addView(views.extras, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        views.callToAction = text(15, MaktubTokens.color(MaktubTokens.ON_FILL));
        views.callToAction.setTypeface(AndroidUtilities.bold());
        views.callToAction.setGravity(Gravity.CENTER);
        views.callToAction.setSingleLine();
        views.callToAction.setEllipsize(TextUtils.TruncateAt.END);
        views.callToAction.setPadding(dp(16), 0, dp(16), 0);
        final int radius = skin == MaktubSkin.ONEUI ? 22 : skin == MaktubSkin.HYPEROS ? 16 : 14;
        views.callToAction.setBackground(ripple(rounded(MaktubTokens.color(MaktubTokens.FILL), radius)));
        bottom.addView(views.callToAction, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0, 10, 0, 0));
        page.addView(bottom, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 16, 0, 88, 0));
        return page;
    }

    /** The design's initials in place of a missing advertiser icon. */
    private void addMonogram(FeedAdViews views) {
        final StringBuilder initials = new StringBuilder();
        for (String word : views.advertiser.getText().toString().trim().split("[\\s.]+")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials.append(word.substring(0, 1).toUpperCase());
            }
        }
        final TextView view = text(14, MaktubTokens.color(MaktubTokens.ON_AV_PINK));
        view.setTypeface(AndroidUtilities.bold());
        view.setGravity(Gravity.CENTER);
        view.setText(initials);
        view.setBackground(rounded(MaktubTokens.color(MaktubTokens.AV_PINK), 20));
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ((ViewGroup) views.icon.getParent()).addView(view, 0, LayoutHelper.createLinear(40, 40, 0, 0, 10, 0));
    }

    // Menu

    private TextView menuItem(int title, Runnable action) {
        final TextView view = text(15, 0xFFFFFFFF);
        view.setText(getString(title));
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(16), 0, dp(16), 0);
        view.setBackground(ripple(rounded(0xFF20242E, 16)));
        view.setOnClickListener(v -> {
            showMenu(false);
            action.run();
        });
        return view;
    }

    private boolean isMenuShown() {
        return menu.getVisibility() == VISIBLE;
    }

    private void showMenu(boolean show) {
        menu.setVisibility(show ? VISIBLE : GONE);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        // While the menu is open, a tap elsewhere closes it and must not reach the ad.
        return isMenuShown() && event.getActionMasked() == MotionEvent.ACTION_DOWN && !hits(menu, event) && !hits(menuButton, event);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isMenuShown()) {
            showMenu(false);
            return true;
        }
        return super.onTouchEvent(event);
    }

    private static boolean hits(View view, MotionEvent event) {
        return event.getX() >= view.getLeft() && event.getX() < view.getRight()
            && event.getY() >= view.getTop() && event.getY() < view.getBottom();
    }

    private void hide() {
        if (ad == null) {
            return;
        }
        final FeedAd hidden = ad;
        hidden.hidden = true;
        unbind();
        ad = hidden;
        showHidden();
        if (onHide != null) {
            onHide.run();
        }
    }

    private void showHidden() {
        menuButton.setVisibility(GONE);
        hiddenView.setVisibility(VISIBLE);
    }

    private void report() {
        if (ad == null) {
            return;
        }
        final FeedAd reported = ad;
        final List<String> reasons = reported.reportReasons();
        final AlertDialog.Builder dialog = new AlertDialog.Builder(getContext());
        if (reasons.isEmpty()) {
            // The network takes reports only through its own icon; do not pretend otherwise.
            dialog.setTitle(getString(R.string.FeedAdReport));
            dialog.setMessage(formatString(R.string.FeedAdReportViaNetwork, reported.networkName()));
            dialog.setPositiveButton(getString(R.string.OK), null);
        } else {
            dialog.setTitle(getString(R.string.FeedAdReportTitle));
            dialog.setItems(reasons.toArray(new CharSequence[0]), (d, which) -> {
                reported.report(which);
                if (ad == reported) {
                    hiddenView.setText(getString(R.string.FeedAdReported));
                    hide();
                }
            });
            dialog.setNegativeButton(getString(R.string.Cancel), null);
        }
        dialog.show();
    }

    // Drawing helpers

    private TextView text(int size, int color) {
        final TextView view = new TextView(getContext());
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    private static GradientDrawable rounded(int color, int radius) {
        final GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private static Drawable ripple(GradientDrawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, content);
    }

    private static int averageTone(@Nullable Drawable drawable) {
        final int fallback = 0xFF3C5687;
        if (drawable == null || drawable.getIntrinsicWidth() <= 0) {
            return fallback;
        }
        final int size = 8;
        final Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        final Rect bounds = drawable.copyBounds();
        drawable.setBounds(0, 0, size, size);
        drawable.draw(new Canvas(bitmap));
        drawable.setBounds(bounds);
        long red = 0, green = 0, blue = 0, count = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                final int pixel = bitmap.getPixel(x, y);
                if (Color.alpha(pixel) > 128) {
                    red += Color.red(pixel);
                    green += Color.green(pixel);
                    blue += Color.blue(pixel);
                    count++;
                }
            }
        }
        bitmap.recycle();
        return count == 0 ? fallback : Color.rgb((int) (red / count), (int) (green / count), (int) (blue / count));
    }

    /** The tone at a fixed low brightness, so that white text is readable over any picture's color. */
    private static int shade(int color, float brightness) {
        final float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[1] = Math.min(hsv[1], 0.6f);
        hsv[2] = brightness;
        return Color.HSVToColor(hsv);
    }

    private static final class DotsDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotsDrawable() {
            paint.setColor(0xFFFFFFFF);
        }

        @Override
        public void draw(Canvas canvas) {
            final Rect bounds = getBounds();
            for (int i = -1; i <= 1; i++) {
                canvas.drawCircle(bounds.exactCenterX() + i * AndroidUtilities.dpf2(6.5f), bounds.exactCenterY(), AndroidUtilities.dpf2(1.9f), paint);
            }
        }

        @Override
        public int getIntrinsicWidth() {
            return dp(24);
        }

        @Override
        public int getIntrinsicHeight() {
            return dp(24);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** Gives its child the largest centered box of the media's own proportions, so nothing is cropped or distorted. */
    private static final class FitLayout extends FrameLayout {
        private final float ratio;

        FitLayout(Context context, float ratio) {
            super(context);
            this.ratio = ratio > 0 ? ratio : 1.91f;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            final int width = MeasureSpec.getSize(widthMeasureSpec);
            final int height = MeasureSpec.getSize(heightMeasureSpec);
            setMeasuredDimension(width, height);
            final int childWidth = Math.min(width, Math.round(height * ratio));
            final int childHeight = Math.min(height, Math.round(width / ratio));
            getChildAt(0).measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(childHeight, MeasureSpec.EXACTLY));
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            final View child = getChildAt(0);
            final int x = (getWidth() - child.getMeasuredWidth()) / 2;
            final int y = (getHeight() - child.getMeasuredHeight()) / 2;
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
        }
    }
}
