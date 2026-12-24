package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

/** A full-screen page of {@link FeedPager}. */
abstract class FeedPage extends FrameLayout {

    FeedItem item;
    protected int insetTop, insetBottom;
    private float radius;

    FeedPage(Context context) {
        super(context);
        setClipChildren(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
    }

    void bind(FeedItem item) {
        this.item = item;
    }

    void unbind() {
        item = null;
    }

    /** Free space the page leaves for the status bar and for the bottom bar. */
    void setInsets(int top, int bottom) {
        if (insetTop == top && insetBottom == bottom) return;
        insetTop = top;
        insetBottom = bottom;
        onInsets();
    }

    protected void onInsets() {
    }

    /** A moving page becomes a card: a little smaller, its corners rounded; at rest it fills the screen. 0 to 1. */
    static float lift(float offset) {
        final float away = Math.min(1f, Math.abs(offset));
        return FeedStyle.reducedMotion() ? 0f : Math.min(1f, away * 3f) * Math.min(1f, (1f - away) * 3f + 0.4f);
    }

    /** Which of the page's pictures or discs is on screen; between two of them it is a fraction. */
    void setStop(float at) {
    }

    /** The page's distance from the screen, in pages: 0 on screen, 1 right below, -1 right above. */
    void setOffset(float offset) {
        final float lift = lift(offset);
        final float scale = 1f - 0.045f * lift;
        setScaleX(scale);
        setScaleY(scale);
        final float now = dp(30) * lift;
        if (now != radius) {
            radius = now;
            setClipToOutline(now > 0);
            invalidateOutline();
        }
    }

    /** The page came to rest on screen, or left. */
    void setActive(boolean active) {
    }

    /** The pager rests on this page, at one of its pictures. Called again after every change of the list. */
    void onSettled() {
    }
}
