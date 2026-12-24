package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeProvider;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LiteMode;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.voip.AcceptDeclineView;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;

/**
 * Answers or declines a call. The default skin has a handle to slide to either side, with both words beside it also
 * working as buttons; the other two have a red and a green circle, to tap or to pull. After a busy line the same
 * controls close the screen or call again.
 */
public class CallAcceptView extends View {

    /** Height in dp over the system bar, and where the controls start from its bottom. */
    public static final int HEIGHT = 260, CONTROLS_TOP = 254;
    private static final int PULL = 72;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Rect acceptRect = new Rect(), declineRect = new Rect(), knobRect = new Rect();
    private final int touchSlop;
    private final boolean animate = LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS);

    private AcceptDeclineView.Listener listener;
    private AcceptDeclineView.AcceptDeclineAccessibilityNodeProvider accessibilityNodeProvider;
    private Drawable endIcon, answerIcon, answerVideoIcon, closeIcon, retryIcon;

    private boolean retry, video, ringing;
    /** What the finger holds: -1 decline, 1 accept, 2 the handle, 0 nothing. */
    private int held;
    private float startX, startY, pull;
    private boolean moved;
    private ValueAnimator backAnimator;

    public CallAcceptView(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        final int size = CallStyle.isGrid() ? 38 : 36;
        endIcon = MaktubIcons.create(CallStyle.ICON_END, size, 0, 0xFFFFFFFF);
        answerIcon = MaktubIcons.create(CallStyle.ICON_ANSWER, size, 0, 0xFFFFFFFF);
        answerVideoIcon = MaktubIcons.create(CallStyle.ICON_ANSWER_VIDEO, size, 0, 0xFFFFFFFF);
        closeIcon = MaktubIcons.create(CallStyle.ICON_CLOSE, 32, 2f, 0xFFFFFFFF);
        retryIcon = answerIcon;
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(MaktubSkin.isOneUi() ? 17 : 16));
        textPaint.setTypeface(MaktubFonts.weight(MaktubSkin.isHyperOs() ? 500 : 600));
    }

    public void setListener(AcceptDeclineView.Listener listener) {
        this.listener = listener;
    }

    public void setVideo(boolean video) {
        this.video = video;
        invalidate();
    }

    private boolean overVideo;

    public void setOverVideo(boolean overVideo) {
        this.overVideo = overVideo;
        invalidate();
    }

    public void setRetryMod(boolean retry) {
        this.retry = retry;
        ringing = !retry;
        invalidate();
    }

    public void stopAnimations() {
        ringing = false;
        invalidate();
    }

    private String declineText() {
        return LocaleController.getString(retry ? R.string.Close : R.string.DeclineCall);
    }

    private String acceptText() {
        return LocaleController.getString(retry ? R.string.RetryCall : R.string.AcceptCall);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (CallStyle.isGrid()) {
            final int step = Math.min(dp(108), w / 2 - dp(66)), half = dp(42), cy = h - dp(192);
            declineRect.set(w / 2 - step - half, cy - half, w / 2 - step + half, cy + half);
            acceptRect.set(w / 2 + step - half, cy - half, w / 2 + step + half, cy + half);
        } else {
            final int width = Math.min(w - dp(48), dp(420)), left = (w - width) / 2, top = h - dp(64 + 96), side = (width - dp(112)) / 2;
            declineRect.set(left, top, left + side, top + dp(96));
            acceptRect.set(left + width - side, top, left + width, top + dp(96));
            knobRect.set(left + side, top + dp(8), left + side + dp(112), top + dp(88));
        }
    }

    private float maxPull() {
        return CallStyle.isGrid() ? dp(110) : knobRect.left - declineRect.left - dp(8);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                final int x = (int) event.getX(), y = (int) event.getY();
                held = knobRect.contains(x, y) ? 2 : near(declineRect, x, y) ? -1 : near(acceptRect, x, y) ? 1 : 0;
                if (held == 0) {
                    return false;
                }
                if (backAnimator != null) {
                    backAnimator.cancel();
                }
                startX = event.getX();
                startY = event.getY();
                pull = 0;
                moved = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (held != 0) {
                    final float dx = event.getX() - startX, dy = event.getY() - startY;
                    final float distance = held == 2 || !CallStyle.isGrid() ? Math.abs(dx) : (float) Math.hypot(dx, dy);
                    if (!moved && distance > touchSlop) {
                        moved = true;
                    }
                    if (moved) {
                        pull = held == 2 ? Math.max(-maxPull(), Math.min(maxPull(), dx)) : Math.min(maxPull(), distance);
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                final int what = held;
                final boolean up = event.getActionMasked() == MotionEvent.ACTION_UP;
                int result = 0;
                if (up && what == 2) {
                    result = pull >= dp(PULL) ? 1 : pull <= -dp(PULL) ? -1 : 0;
                } else if (up && what != 0 && (!moved || CallStyle.isGrid() && pull >= dp(PULL))) {
                    result = what;
                }
                getParent().requestDisallowInterceptTouchEvent(false);
                if (up && what == 2 && !moved) {
                    // a tap on the handle shows that it slides
                    backAnimator = ValueAnimator.ofFloat(0, dp(20), 0);
                } else {
                    backAnimator = ValueAnimator.ofFloat(pull, 0);
                }
                backAnimator.addUpdateListener(a -> {
                    pull = (float) a.getAnimatedValue();
                    invalidate();
                });
                backAnimator.setDuration(240);
                backAnimator.setInterpolator(CubicBezierInterpolator.DEFAULT);
                backAnimator.start();
                if (what != 2) {
                    held = 0;
                }
                if (result != 0 && listener != null) {
                    if (result > 0) {
                        listener.onAccept();
                    } else {
                        listener.onDecline();
                    }
                }
                return true;
            }
        }
        return false;
    }

    private boolean near(Rect rect, int x, int y) {
        final int bottom = CallStyle.isGrid() ? dp(38) : 0;
        return x >= rect.left && x < rect.right && y >= rect.top && y < rect.bottom + bottom;
    }

    private Drawable acceptIcon() {
        return retry ? retryIcon : video ? answerVideoIcon : answerIcon;
    }

    /** Degrees the phone shakes by while it rings. */
    private float shake() {
        if (!ringing || !animate) {
            return 0;
        }
        final float t = System.currentTimeMillis() % 1600 / 1600f;
        return t > .5f ? 0 : (float) Math.sin(t * 2 * Math.PI * 6) * 14f * (1f - t * 2f);
    }

    private static void icon(Canvas canvas, Drawable icon, float cx, float cy, float rotation, int color) {
        final int half = icon.getIntrinsicWidth() / 2;
        canvas.save();
        canvas.rotate(rotation, cx, cy);
        icon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        icon.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
        icon.draw(canvas);
        canvas.restore();
    }

    private void label(Canvas canvas, String text, float cx, float cy, int width, int color, float alpha) {
        textPaint.setColor(color);
        textPaint.setAlpha((int) (255 * alpha));
        final Paint.FontMetrics metrics = textPaint.getFontMetrics();
        canvas.drawText(TextUtils.ellipsize(text, textPaint, width, TextUtils.TruncateAt.END).toString(), cx, cy - (metrics.ascent + metrics.descent) / 2f, textPaint);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (CallStyle.isGrid()) {
            circle(canvas, declineRect, -1);
            circle(canvas, acceptRect, 1);
        } else {
            slider(canvas);
        }
        if (ringing && animate && isShown()) {
            postInvalidateOnAnimation();
        }
    }

    private void circle(Canvas canvas, Rect bounds, int side) {
        final boolean accept = side > 0, mine = held == side;
        final float t = mine ? pull / maxPull() : 0, cx = bounds.exactCenterX(), cy = bounds.exactCenterY(), radius = bounds.width() / 2f;
        final int color = accept ? CallStyle.answer() : retry ? CallStyle.tile(overVideo) : CallStyle.end();
        final float alpha = held != 0 && !mine ? .4f + .6f * (1f - Math.min(1f, Math.abs(pull) / dp(PULL))) : 1f;
        if (t > 0) {
            paint.setColor(accept ? CallStyle.answer() : CallStyle.end());
            paint.setAlpha((int) (255 * .34f));
            canvas.drawCircle(cx, cy, radius + (dpf2(88) - radius) * t, paint);
        }
        paint.setColor(color);
        paint.setAlpha((int) (paint.getAlpha() * alpha));
        canvas.drawCircle(cx, cy, radius, paint);
        if (MaktubSkin.isHyperOs()) {
            paint.setColor(0x3DFFFFFF);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            canvas.drawCircle(cx, cy, radius - dp(1) / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        final Drawable icon = accept ? acceptIcon() : retry ? closeIcon : endIcon;
        icon(canvas, icon, cx, cy, accept ? shake() : 0, !accept && retry ? CallStyle.on(overVideo) : 0xFFFFFFFF);
        final int text = accept ? CallStyle.answerText(overVideo) : retry ? CallStyle.on(overVideo) : CallStyle.declineText(overVideo);
        label(canvas, accept ? acceptText() : declineText(), cx, bounds.bottom + dp(24), dp(150), text, alpha * (1f - Math.min(1f, t * 2f)));
    }

    private void slider(Canvas canvas) {
        final float offset = held == 2 || pull != 0 ? pull : 0, t = Math.max(-1f, Math.min(1f, offset / dp(PULL)));
        final boolean dark = CallStyle.dark();
        final int side = t > 0 ? (dark ? 0xFF0B5345 : 0xFFC4EBD0) : (dark ? 0xFF5A2348 : 0xFFFFDAD6);
        rect.set(declineRect.left, declineRect.top, acceptRect.right, acceptRect.bottom);
        paint.setColor(ColorUtils.blendARGB(CallStyle.tile(false), side, Math.abs(t)));
        canvas.drawRoundRect(rect, dp(48), dp(48), paint);
        label(canvas, declineText(), declineRect.exactCenterX() + dp(2), declineRect.exactCenterY(), declineRect.width() - dp(16), CallStyle.declineText(false), 1f - Math.abs(t));
        label(canvas, acceptText(), acceptRect.exactCenterX() - dp(2), acceptRect.exactCenterY(), acceptRect.width() - dp(16), CallStyle.answerText(false), 1f - Math.abs(t));
        rect.set(knobRect);
        rect.offset(offset, 0);
        final int knob = Math.abs(t) >= 1f ? (t > 0 ? CallStyle.answer() : CallStyle.end()) : CallStyle.active();
        final int onKnob = Math.abs(t) >= 1f ? (t > 0 && dark ? 0xFF00210C : 0xFFFFFFFF) : CallStyle.onKnob();
        paint.setColor(knob);
        paint.setShadowLayer(dp(2), 0, dp(1), 0x4D000C1E);
        canvas.drawRoundRect(rect, dp(40), dp(40), paint);
        paint.clearShadowLayer();
        // towards "Decline" the phone turns over, as if it were put down
        icon(canvas, acceptIcon(), rect.centerX(), rect.centerY(), video || retry ? shake() : shake() + 135f * Math.max(0, -t), onKnob);
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        return accessibilityNodeProvider != null && accessibilityNodeProvider.onHoverEvent(event) || super.onHoverEvent(event);
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        if (accessibilityNodeProvider == null) {
            accessibilityNodeProvider = new AcceptDeclineView.AcceptDeclineAccessibilityNodeProvider(this, 2) {

                private final int[] location = new int[2];

                @Override
                protected CharSequence getVirtualViewText(int virtualViewId) {
                    return virtualViewId == 0 ? acceptText() : declineText();
                }

                @Override
                protected void getVirtualViewBoundsInScreen(int virtualViewId, Rect outRect) {
                    getVirtualViewBoundsInParent(virtualViewId, outRect);
                    getLocationOnScreen(location);
                    outRect.offset(location[0], location[1]);
                }

                @Override
                protected void getVirtualViewBoundsInParent(int virtualViewId, Rect outRect) {
                    outRect.set(virtualViewId == 0 ? acceptRect : declineRect);
                }

                @Override
                protected void onVirtualViewClick(int virtualViewId) {
                    if (listener != null) {
                        if (virtualViewId == 0) {
                            listener.onAccept();
                        } else {
                            listener.onDecline();
                        }
                    }
                }
            };
        }
        return accessibilityNodeProvider;
    }
}
