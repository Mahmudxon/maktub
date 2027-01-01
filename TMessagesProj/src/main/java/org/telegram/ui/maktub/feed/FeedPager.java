package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.RadialProgressView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Full-height pages that snap one at a time on a spring. It keeps the page on screen and one neighbour on each side,
 * so the next page is laid out, and its picture loaded, before the finger asks for it. The pictures of an album lie side
 * by side on their page and move on a spring of their own; {@link FeedSwipe} tells the two movements apart.
 */
final class FeedPager extends ViewGroup {

    interface Delegate {
        int typeOf(FeedItem item);

        FeedPage createPage(int type);

        void onPageSettled(int index, FeedItem item);

        /** Another page has become the nearest one, possibly while the finger is still down. */
        void onPageChanged(int index);

        /** A post that may not be copied has come on screen, even by its edge, or the last one has left. */
        void onProtectedShown();

        void onPulled();
    }

    private static final float PULL_DISTANCE = 0.11f;
    /** A thumb that misses the system's strip by this much, dp, still meant to go back. */
    private static final int EDGE_EXTRA = 8;

    private final Delegate delegate;
    private final HashMap<String, FeedPage> bound = new HashMap<>();
    private final HashMap<Integer, ArrayDeque<FeedPage>> pool = new HashMap<>();
    private List<FeedItem> items = new ArrayList<>();
    private final FloatValueHolder holder = new FloatValueHolder(0f);
    private final SpringAnimation spring = new SpringAnimation(holder);
    private final FloatValueHolder sideHolder = new FloatValueHolder(0f);
    private final SpringAnimation sideSpring = new SpringAnimation(sideHolder);
    /** The album being moved, how far, in its pictures, and where it will rest. */
    private FeedItem sideItem;
    private float side, sideStart;
    private int sideTarget, sideOrigin;
    private final RadialProgressView progress;
    private final int slop, minFling;
    private VelocityTracker velocity;
    private float position, downX, downY, downRawX, downRawY, startPosition;
    private String settledKey;
    /** {@code origin}: the page a drag counts from. */
    private int current, target, origin, insetTop, insetBottom, pointer;
    /** What the finger moves, from {@link FeedSwipe}: decided once in a gesture. */
    private int axis;
    /** Where the system's back gesture begins, px; 0 with navigation buttons. */
    private int gestureLeft, gestureRight;
    /** The finger came down there: it may be a back that the system has not taken, or never will. */
    private boolean fromEdge;
    private float edgeX, edgeY;
    /** What {@link #getStops} was when the finger came down. */
    private int downStops = 1;
    private final int[] location = new int[2];
    private boolean refreshing, active, pullTicked, protectedShown;
    private FeedItem removeWhenSettled;
    private Runnable onRemoved;

    FeedPager(Context context, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        final ViewConfiguration configuration = ViewConfiguration.get(context);
        slop = configuration.getScaledTouchSlop();
        minFling = configuration.getScaledMinimumFlingVelocity();
        setBackgroundColor(FeedStyle.BACKGROUND);
        setFocusable(true);
        progress = new RadialProgressView(context);
        progress.setSize(dp(26));
        progress.setProgressColor(0xFFFFFFFF);
        progress.setAlpha(0f);
        addView(progress);
        spring.setMinimumVisibleChange(0.0008f);
        spring.addUpdateListener((animation, value, v) -> moveTo(value));
        spring.addEndListener((animation, canceled, value, v) -> {
            if (!canceled) settle();
        });
        sideSpring.setMinimumVisibleChange(0.0008f);
        sideSpring.addUpdateListener((animation, value, v) -> moveSide(value));
        sideSpring.addEndListener((animation, canceled, value, v) -> {
            if (!canceled) settle();
        });
    }

    // MARK: data

    /** Shows the list again after a change, keeping the page the user is on. */
    void setItems(List<FeedItem> list) {
        final FeedItem on = current < items.size() ? items.get(current) : null;
        final int before = current;
        final float inside = position - before;
        items = new ArrayList<>(list);
        int index = on == null ? 0 : indexOf(on.key);
        final boolean kept = index >= 0;
        if (!kept) index = Math.min(before, Math.max(0, items.size() - 1));
        final int shift = index - before;
        final boolean moving = spring.isRunning();
        if (shift != 0) {
            startPosition += shift;
            origin += shift;
            target += shift;
        }
        current = index;
        position = index + (kept || inside < 0 ? inside : 0);
        if (moving && shift != 0) {
            final float to = clamp(target);
            spring.cancel();
            holder.setValue(position);
            spring.animateToFinalPosition(to);
        } else if (!moving) {
            holder.setValue(position);
        }
        // Pages whose item object was replaced or whose neighbour changed are bound again.
        for (String key : new ArrayList<>(bound.keySet())) {
            final int at = indexOf(key);
            final FeedItem old = bound.get(key).item;
            if (at >= 0 && items.get(at) == old) continue;
            recycle(key);
            if (at >= 0) items.get(at).shown = FeedSwipe.clamp(old.shown, items.get(at).stops() - 1);
        }
        fill();
        if (!moving) settle();
    }

    private int clamp(int index) {
        return FeedSwipe.clamp(index, items.size() - 1);
    }

    int indexOf(String key) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(key)) return i;
        }
        return -1;
    }

    int getCurrent() {
        return current;
    }

    FeedItem getCurrentItem() {
        return current >= 0 && current < items.size() ? items.get(current) : null;
    }

    FeedPage getCurrentPage() {
        final FeedItem item = getCurrentItem();
        return item == null ? null : bound.get(item.key);
    }

    boolean isMoving() {
        return axis != FeedSwipe.NONE || spring.isRunning() || sideSpring.isRunning();
    }

    void update(FeedItem item) {
        final FeedPage page = bound.get(item.key);
        if (page == null || page.item != item) return;
        page.bind(item);
        // The original it now shows may be a protected one.
        if (item.isProtected() != protectedShown) place();
    }

    void jumpTo(int index) {
        spring.cancel();
        current = target = clamp(index);
        position = current;
        holder.setValue(position);
        fill();
        settle();
    }

    void smoothTo(int index) {
        final int to = clamp(index);
        // Far away: jump next to it and glide the last step.
        if (Math.abs(to - current) > 2) {
            spring.cancel();
            current = to > current ? to - 1 : to + 1;
            position = current;
            holder.setValue(position);
            fill();
        }
        springTo(to, 0f);
    }

    /** Moves on to another picture or disc of the page on screen, unless the user is moving it. */
    void showPicture(FeedItem item, int picture) {
        if (item != getCurrentItem() || isMoving() || picture < 0 || picture >= item.stops()) return;
        takeSide(item);
        springSide(picture, 0f);
    }

    /** How many pictures or discs lie side by side on the page on screen. */
    int getStops() {
        final FeedItem item = getCurrentItem();
        return item == null ? 1 : item.stops();
    }

    /** Whether the page on screen has another picture on the side the finger comes from. */
    private boolean hasPicture(boolean fingerToLeft) {
        final FeedItem item = getCurrentItem();
        if (item == null) return false;
        final int to = (item == sideItem && sideSpring.isRunning() ? sideTarget : item.shown) + (fingerToLeft != LocaleController.isRTL ? 1 : -1);
        return to >= 0 && to < item.stops();
    }

    /** The tabs around the Feed may take a clearly sideways movement that the page has no use for. */
    boolean canTabsSlide(MotionEvent event) {
        return FeedSwipe.leavesToTabs(FeedSwipe.axis(event.getRawX() - downRawX, event.getRawY() - downRawY, slop), isMoving(), downStops, getStops());
    }

    /** Glides to the next page and only then takes the item out of the list. */
    void leave(FeedItem item, Runnable remove) {
        final int index = indexOf(item.key);
        if (index != current || index >= items.size() - 1) {
            remove.run();
            return;
        }
        removeWhenSettled = item;
        onRemoved = remove;
        springTo(index + 1, 0f);
    }

    void setInsets(int top, int bottom) {
        insetTop = top;
        insetBottom = bottom;
        for (FeedPage page : bound.values()) page.setInsets(top, bottom);
        requestLayout();
    }

    void setGestureInsets(int left, int right) {
        gestureLeft = left;
        gestureRight = right;
    }

    private boolean isAtEdge(float x) {
        getLocationInWindow(location);
        final float inWindow = location[0] + x;
        return gestureLeft > 0 && inWindow < gestureLeft + dp(EDGE_EXTRA)
            || gestureRight > 0 && inWindow > getRootView().getWidth() - gestureRight - dp(EDGE_EXTRA);
    }

    /** False while the tab is hidden, another screen is open or the app is in the background. */
    void setActive(boolean active) {
        if (this.active == active) return;
        this.active = active;
        final FeedPage page = getCurrentPage();
        if (page != null) page.setActive(active && !isMoving());
        if (active && !isMoving()) {
            settledKey = null;
            settle();
        }
    }

    void setRefreshing(boolean refreshing) {
        if (this.refreshing == refreshing) return;
        this.refreshing = refreshing;
        if (!refreshing && position < 0 && axis == FeedSwipe.NONE) springTo(0, 0f);
        updateProgress();
    }

    void release() {
        spring.cancel();
        sideSpring.cancel();
        for (String key : new ArrayList<>(bound.keySet())) recycle(key);
    }

    // MARK: pages

    private void fill() {
        final int from = Math.max(0, current - 1), to = Math.min(items.size() - 1, current + 1);
        for (String key : new ArrayList<>(bound.keySet())) {
            final int index = indexOf(key);
            if (index < from || index > to) recycle(key);
        }
        for (int i = from; i <= to; i++) {
            final FeedItem item = items.get(i);
            if (bound.containsKey(item.key)) continue;
            final int type = delegate.typeOf(item);
            final ArrayDeque<FeedPage> free = pool.get(type);
            FeedPage page = free == null ? null : free.poll();
            if (page == null) {
                page = delegate.createPage(type);
                addView(page);
            }
            page.setTag(type);
            page.setVisibility(VISIBLE);
            page.setInsets(insetTop, insetBottom);
            page.bind(item);
            bound.put(item.key, page);
            if (getWidth() > 0) {
                // Bound in the middle of a layout pass, a view inside can miss its request and keep the last item's size.
                forceLayout(page);
                measurePage(page);
                page.layout(0, 0, getWidth(), getHeight());
            }
        }
        place();
    }

    private void recycle(String key) {
        final FeedPage page = bound.remove(key);
        if (page == null) return;
        if (page.item == sideItem) {
            // Out of sight before it came to rest: it is found where it was going.
            if (sideSpring.isRunning()) sideItem.shown = sideTarget;
            sideSpring.cancel();
            sideItem = null;
        }
        page.setActive(false);
        page.unbind();
        page.setVisibility(GONE);
        final int type = (int) page.getTag();
        ArrayDeque<FeedPage> free = pool.get(type);
        if (free == null) pool.put(type, free = new ArrayDeque<>());
        free.add(page);
    }

    private static void forceLayout(View view) {
        view.forceLayout();
        if (!(view instanceof ViewGroup)) return;
        final ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) forceLayout(group.getChildAt(i));
    }

    private void measurePage(View page) {
        page.measure(MeasureSpec.makeMeasureSpec(getWidth() > 0 ? getWidth() : getMeasuredWidth(), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(getHeight() > 0 ? getHeight() : getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    boolean isProtectedShown() {
        return protectedShown;
    }

    private void place() {
        boolean isProtected = false;
        for (FeedPage page : bound.values()) {
            final int index = indexOf(page.item.key);
            final float offset = index - position;
            page.setTranslationY(offset * getHeight());
            page.setOffset(offset);
            isProtected |= page.item.isProtected() && Math.abs(offset) < 1f;
            page.setImportantForAccessibility(Math.abs(offset) < 0.5f ? IMPORTANT_FOR_ACCESSIBILITY_AUTO : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        updateProgress();
        if (protectedShown != isProtected) {
            protectedShown = isProtected;
            delegate.onProtectedShown();
        }
    }

    private void updateProgress() {
        final float pull = Math.max(0f, -position);
        progress.setAlpha(refreshing ? 1f : Math.min(1f, pull / PULL_DISTANCE));
        final float scale = refreshing ? 1f : 0.5f + 0.5f * Math.min(1f, pull / PULL_DISTANCE);
        progress.setScaleX(scale);
        progress.setScaleY(scale);
        progress.setTranslationY(insetTop + pull * getHeight() / 2f - dp(20));
        progress.setVisibility(pull > 0 ? VISIBLE : GONE);
    }

    private void moveTo(float value) {
        position = value;
        final int nearest = clamp(Math.round(value));
        if (nearest != current) {
            current = nearest;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            // Coming back to the page counts as settling on it again.
            settledKey = null;
            fill();
            delegate.onPageChanged(nearest);
        } else {
            place();
        }
    }

    /** Begins to move the item's pictures from where they are now. */
    private void takeSide(FeedItem item) {
        if (item == sideItem && sideSpring.isRunning()) {
            sideSpring.cancel();
            sideOrigin = sideTarget;
        } else {
            // Another page's album still on its way: that page has left the screen.
            if (sideSpring.isRunning()) {
                sideSpring.cancel();
                moveSide(sideTarget);
            }
            sideItem = item;
            side = sideOrigin = item.shown;
        }
        sideStart = side;
        sideHolder.setValue(side);
    }

    private void moveSide(float value) {
        side = value;
        final FeedPage page = sideItem == null ? null : bound.get(sideItem.key);
        if (page == null) return;
        final int before = sideItem.shown;
        page.setStop(value);
        if (sideItem.shown != before) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void springSide(int to, float startVelocity) {
        sideTarget = to;
        sideSpring.setSpring(force(to));
        sideHolder.setValue(side);
        sideSpring.setStartVelocity(startVelocity);
        sideSpring.animateToFinalPosition(to);
    }

    private static SpringForce force(int to) {
        final boolean still = FeedStyle.reducedMotion();
        return new SpringForce(to).setStiffness(still ? 2200f : 340f).setDampingRatio(still ? 1f : 0.88f);
    }

    private void springTo(int index, float startVelocity) {
        target = index;
        for (FeedPage page : bound.values()) {
            if (indexOf(page.item.key) != index) page.setActive(false);
        }
        spring.setSpring(force(index));
        holder.setValue(position);
        spring.setStartVelocity(startVelocity);
        spring.animateToFinalPosition(index);
    }

    private void settle() {
        if (isMoving() || items.isEmpty()) return;
        if (removeWhenSettled != null) {
            final Runnable remove = onRemoved;
            removeWhenSettled = null;
            onRemoved = null;
            remove.run();
            return;
        }
        final FeedPage page = getCurrentPage();
        if (page == null) return;
        if (active) {
            page.setActive(true);
            page.onSettled();
        }
        if (active && !items.get(current).key.equals(settledKey)) {
            settledKey = items.get(current).key;
            delegate.onPageSettled(current, items.get(current));
        }
    }

    // MARK: touch

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return track(event, true);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        track(event, false);
        return true;
    }

    private boolean track(MotionEvent event, boolean intercept) {
        if (items.isEmpty() || getHeight() == 0) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pointer = event.getPointerId(0);
                downX = event.getX();
                downY = event.getY();
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                startPosition = position;
                axis = FeedSwipe.NONE;
                fromEdge = isAtEdge(downX);
                edgeX = downX;
                edgeY = downY;
                downStops = getStops();
                pullTicked = false;
                if (velocity == null) velocity = VelocityTracker.obtain();
                else velocity.clear();
                velocity.addMovement(event);
                // A finger catches a page in flight.
                if (spring.isRunning() && Math.abs(position - target) > 0.02f) {
                    spring.cancel();
                    axis = FeedSwipe.VERTICAL;
                    origin = target;
                    return intercept;
                }
                break;
            case MotionEvent.ACTION_MOVE: {
                final int index = event.findPointerIndex(pointer);
                if (index < 0 || velocity == null) break;
                velocity.addMovement(event);
                final float x = event.getX(index), y = event.getY(index);
                if (axis == FeedSwipe.NONE) {
                    final int now = fromEdge ? FeedSwipe.edgeAxis(x - downX, y - downY, slop) : FeedSwipe.axis(x - downX, y - downY, slop);
                    if (now == FeedSwipe.VERTICAL) {
                        axis = now;
                        downY += Math.copySign(Math.min(slop, Math.abs(y - downY)), y - downY);
                        startPosition = position;
                        origin = Math.round(position);
                        spring.cancel();
                        getParent().requestDisallowInterceptTouchEvent(true);
                    } else if (now == FeedSwipe.SIDEWAYS && getStops() > 1) {
                        // Past the first and the last picture it only stretches; a page of one is left to the tabs.
                        axis = now;
                        downX += Math.copySign(slop, x - downX);
                        takeSide(getCurrentItem());
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                if (axis == FeedSwipe.NONE) break;
                if (intercept) return true;
                if (axis == FeedSwipe.SIDEWAYS) {
                    if (sideItem == null) return true;
                    final float moved = (downX - x) / getWidth() * (LocaleController.isRTL ? -1 : 1);
                    final float to = FeedSwipe.stretch(sideStart + moved, sideItem.stops() - 1, 0.3f, 0.3f);
                    sideHolder.setValue(to);
                    moveSide(to);
                    return true;
                }
                final float value = FeedSwipe.stretch(startPosition - (y - downY) / getHeight(), items.size() - 1, 0.38f, 0.3f);
                if (value <= -PULL_DISTANCE && !pullTicked) {
                    pullTicked = true;
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                }
                holder.setValue(value);
                moveTo(value);
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointer) {
                    final int other = event.getActionIndex() == 0 ? 1 : 0;
                    pointer = event.getPointerId(other);
                    fromEdge = false;
                    downX = event.getX(other);
                    downY = event.getY(other);
                    startPosition = position;
                    sideStart = side;
                    if (velocity != null) velocity.clear();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                final int was = axis;
                axis = FeedSwipe.NONE;
                if (was != FeedSwipe.NONE) finishDrag(event, was == FeedSwipe.SIDEWAYS);
                // A tap or a sideways swipe has caught a page in flight: it goes on to where it was going.
                if (was != FeedSwipe.VERTICAL && !spring.isRunning() && position != target) springTo(clamp(target), 0f);
                if (velocity != null) velocity.recycle();
                velocity = null;
                return was != FeedSwipe.NONE;
            }
        }
        return axis != FeedSwipe.NONE;
    }

    private void finishDrag(MotionEvent event, boolean sideways) {
        // The system has taken the finger for a gesture of its own, or it was a back all along: nothing moves on.
        final boolean cancelled = event.getActionMasked() == MotionEvent.ACTION_CANCEL;
        if (cancelled || fromEdge && !FeedSwipe.isAlong(event.getX() - edgeX, event.getY() - edgeY)) {
            if (!sideways) springTo(clamp(origin), 0f);
            else if (sideItem == null) settle();
            else springSide(FeedSwipe.clamp(sideOrigin, sideItem.stops() - 1), 0f);
            return;
        }
        float speed = 0;
        if (velocity != null) {
            velocity.addMovement(event);
            velocity.computeCurrentVelocity(1000);
            speed = sideways ? velocity.getXVelocity(pointer) * (LocaleController.isRTL ? 1 : -1) : -velocity.getYVelocity(pointer);
        }
        if (sideways) {
            if (sideItem == null) settle();
            else springSide(FeedSwipe.target(sideOrigin, side, speed, minFling * 4, sideItem.stops() - 1), speed / getWidth());
            return;
        }
        if (position <= -PULL_DISTANCE && !refreshing) {
            refreshing = true;
            springTo(0, 0f);
            delegate.onPulled();
            return;
        }
        springTo(FeedSwipe.target(origin, position, speed, minFling * 4, items.size() - 1), speed / getHeight());
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL && event.isFromSource(InputDevice.SOURCE_CLASS_POINTER) && !items.isEmpty()) {
            if (!spring.isRunning()) step(event.getAxisValue(MotionEvent.AXIS_VSCROLL) < 0);
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_PAGE_DOWN || keyCode == KeyEvent.KEYCODE_SPACE) return step(true);
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_PAGE_UP) return step(false);
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && stepSide(true)) return true;
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && stepSide(false)) return true;
        return super.onKeyDown(keyCode, event);
    }

    private boolean step(boolean forward) {
        final int to = current + (forward ? 1 : -1);
        if (to < 0 || to >= items.size()) return false;
        springTo(to, 0f);
        return true;
    }

    /** To the picture on the right or on the left. */
    private boolean stepSide(boolean right) {
        if (isMoving() || !hasPicture(right)) return false;
        final FeedItem item = getCurrentItem();
        showPicture(item, item.shown + (right != LocaleController.isRTL ? 1 : -1));
        return true;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.ScrollView");
        info.setScrollable(items.size() > 1);
        if (current < items.size() - 1) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        if (current > 0) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        if (hasPicture(true)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
        if (hasPicture(false)) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT);
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return step(true);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return step(false);
        if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId()) return stepSide(true);
        if (action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId()) return stepSide(false);
        return super.performAccessibilityAction(action, arguments);
    }

    // MARK: layout

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec), height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        final int w = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), h = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY);
        for (FeedPage page : bound.values()) page.measure(w, h);
        progress.measure(MeasureSpec.makeMeasureSpec(dp(40), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(40), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (FeedPage page : bound.values()) page.layout(0, 0, r - l, b - t);
        progress.layout((r - l - dp(40)) / 2, 0, (r - l + dp(40)) / 2, dp(40));
        place();
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        // A page entirely off the screen costs nothing.
        if (child instanceof FeedPage && Math.abs(child.getTranslationY()) >= getHeight()) return false;
        return super.drawChild(canvas, child, drawingTime);
    }
}
