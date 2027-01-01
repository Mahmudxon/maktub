package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Layout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;
import java.util.Arrays;

/** A poll on its page, or whole in {@link FeedPollSheet}: the question, the answers and, after the vote, the results. */
@SuppressLint("ViewConstructor")
final class FeedPollView extends LinearLayout {

    interface Host {
        /** False while something lies over the poll: the touch is not for it. */
        boolean isFree();

        /** Nothing has moved for a moment. */
        boolean isStill();

        void onVote(ArrayList<byte[]> options);

        /** One of OPEN, TICK, EXPLAIN, ALL and PICK of {@link FeedPollRules}. */
        void onAction(int action);

        void onDoubleTap(float x, float y);
    }

    private static final int BUTTON_VOTE = -2, BUTTON_MORE = -3;
    /** After the results have come a late second tap must not open anything. */
    private static final int QUIET_MS = 700;
    /** Three sizes; the largest that fits the page is taken. In dp. */
    private static final int[] QUESTION = {30, 23, 18}, ANSWER = {16, 15, 14}, PAD = {14, 11, 8}, ROW = {50, 46, 40}, GAP = {8, 7, 6};
    private static final int LEAD = 50;
    private static final int LIGHT = 0x1CFFFFFF, GREEN = 0xFF2FB36B, RED = 0xFFE5484D, INK = 0xFF0B1B33;
    private static final String CHECK = "M6.500 12.500l3.700 3.700 7.300-8", CROSS = "M7.500 7.500l9 9M16.500 7.500l-9 9";
    private static final int MARK_NONE = 0, MARK_CHOSEN = 1, MARK_RIGHT = 2, MARK_WRONG = 3;

    private final Host host;
    /** The sheet has all the room it needs and no other gestures. */
    private final boolean inSheet;
    /** On the sheet and over the dark end of a picture the glass of the page cannot be seen. */
    private boolean light;
    private final int account, slop;
    private final AnimatedEmojiSpan.TextViewEmojis caption, question, solution;
    private final TextView kind, more, vote, solutionTitle, footer;
    private final LinearLayout list, explanation;
    private final ArrayList<Row> rows = new ArrayList<>();
    private final FeedPollRules.Tap tap = new FeedPollRules.Tap();
    private final TextPaint percentPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private FeedPoll poll;
    private int level, pressed = FeedPollRules.NONE;
    private boolean cut, running;
    private long changedAt;
    private ValueAnimator animator;
    private float progress = 1f;
    /** The answer tapped a moment ago: its vote waits, as the tap may be the first of two. */
    private byte[] pending;
    private final Runnable send = this::send;
    private final Runnable clock = new Runnable() {
        @Override
        public void run() {
            if (!running || poll == null || poll.closeDate == 0) return;
            refresh();
            if (!poll.isOver(now())) postDelayed(this, 1000);
        }
    };

    FeedPollView(Context context, int account, boolean inSheet, Host host) {
        super(context);
        this.account = account;
        this.inSheet = inSheet;
        this.host = host;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        caption = words(context, 15, FeedStyle.TEXT_BODY);
        addView(caption, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 16));
        question = words(context, 30, FeedStyle.TEXT);
        question.setTypeface(FeedStyle.title());
        question.setLetterSpacing(-0.012f);
        addView(question, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        kind = label(context, 13, FeedStyle.TEXT_META);
        addView(kind, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 6));
        list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        list.setClipChildren(false);
        addView(list, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        more = button(context, FeedStyle.TEXT, BUTTON_MORE);
        addView(more, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44, 0, 8, 0, 0));
        vote = button(context, INK, BUTTON_VOTE);
        vote.setBackground(FeedStyle.round(0xFFFFFFFF, FeedStyle.buttonRadius()));
        vote.setText(getString(R.string.PollSubmitVotesNoCaps));
        addView(vote, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 10, 0, 0));
        explanation = new LinearLayout(context);
        explanation.setOrientation(VERTICAL);
        explanation.setPadding(dp(14), dp(10), dp(14), dp(11));
        solutionTitle = label(context, 13, FeedStyle.TEXT_META);
        solutionTitle.setTypeface(FeedStyle.semibold());
        solutionTitle.setText(getString(R.string.QuizExplanationTitle));
        explanation.addView(solutionTitle);
        solution = words(context, 14, FeedStyle.TEXT_BODY);
        explanation.addView(solution, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
        addView(explanation, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 10, 0, 0));
        footer = label(context, 13, FeedStyle.TEXT_META);
        footer.setSingleLine(false);
        addView(footer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 12, 0, 0));
    }

    private static AnimatedEmojiSpan.TextViewEmojis words(Context context, int size, int color) {
        final AnimatedEmojiSpan.TextViewEmojis view = new AnimatedEmojiSpan.TextViewEmojis(context);
        view.setTypeface(FeedStyle.regular());
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        NotificationCenter.listenEmojiLoading(view);
        return view;
    }

    private static TextView label(Context context, int size, int color) {
        final TextView view = new TextView(context);
        view.setTypeface(FeedStyle.regular());
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    /** Pressed through this view's own touches, and by TalkBack. */
    private TextView button(Context context, int color, int target) {
        final TextView view = label(context, 15, color);
        view.setTypeface(FeedStyle.semibold());
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
                info.setClickable(true);
                info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action != AccessibilityNodeInfo.ACTION_CLICK) return super.performAccessibilityAction(host, action, args);
                onTarget(target, true);
                return true;
            }
        });
        return view;
    }

    private Drawable ground() {
        return light ? FeedStyle.round(LIGHT, FeedStyle.buttonRadius()) : FeedStyle.glass(FeedStyle.buttonRadius());
    }

    private int now() {
        return ConnectionsManager.getInstance(account).getCurrentTime();
    }

    FeedPoll getPoll() {
        return poll;
    }

    // MARK: size

    /**
     * Shows the poll as large as it can be within {@code room} pixels and returns its height. Only when it is too long
     * even at the smallest size does it take up to {@code most}; what does not fit there either is cut, and a button
     * leads to all of it. {@code same}: this poll is on screen and has changed.
     */
    int fit(FeedItem item, int width, int room, int most, boolean same) {
        final FeedPoll before = same ? poll : null;
        poll = item.poll;
        tap.cancel();
        press(FeedPollRules.NONE);
        light = inSheet || !item.isTextOnly();
        more.setBackground(ground());
        explanation.setBackground(ground());
        if (!same || !poll.takesVotes(now())) drop();
        if (before != null && (before.voted != poll.voted || before.results != poll.results)) changedAt = SystemClock.uptimeMillis();

        while (rows.size() < poll.answers.size()) {
            final Row row = new Row(getContext(), rows.size());
            rows.add(row);
            list.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
        caption.setVisibility(GONE);
        if (!inSheet && !TextUtils.isEmpty(item.text)) {
            final CharSequence styled = FeedText.flat(FeedText.style(item.text, item.entities, 0, item.text.length(), caption.getPaint(), false));
            FeedPostPage.set(caption, styled, width, 21, 3, getString(R.string.MaktubFeedReadMore), false, false);
        }
        explanation.setVisibility(poll.solution == null ? GONE : VISIBLE);
        if (poll.solution != null) {
            FeedPostPage.set(solution, FeedText.style(poll.solution, poll.solutionEntities, 0, poll.solution.length(), solution.getPaint(), false), width - dp(28), 20, Integer.MAX_VALUE, null, false, false);
        }
        cut = false;
        // The explanation of a quiz comes with the vote: if its place is there already, nothing has to shrink then.
        final int reserve = !inSheet && poll.quiz && poll.solution == null && poll.takesVotes(now()) ? dp(76) : 0;
        final int first = same ? level : 0;
        int height = grow(width, room, reserve, first);
        if (height > room && most > room) height = grow(width, most, reserve, first);
        if (height > most) height = shorten(width, most, height);
        refresh();
        animate(before != null);
        if (before != null && !before.voted && poll.voted) announceVote();
        setRunning(running);
        return height;
    }

    /** The largest size that fits, or the smallest one. */
    private int grow(int width, int room, int reserve, int first) {
        for (level = first; ; level++) {
            resize(width);
            final int height = measured(width);
            if (level == ANSWER.length - 1 || height + reserve <= room) return height;
        }
    }

    private void resize(int width) {
        final int length = poll.question.length(), wanted = length <= 40 ? 30 : length <= 90 ? 25 : length <= 160 ? 21 : 18;
        final int size = Math.min(wanted, QUESTION[level]);
        question.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        FeedPostPage.set(question, FeedText.style(poll.question, poll.questionEntities, 0, length, question.getPaint(), true), width, Math.round(size * 1.24f), Integer.MAX_VALUE, null, false, true);
        percentPaint.setTypeface(FeedStyle.semibold());
        percentPaint.setTextSize(dp(ANSWER[level] - 1));
        for (int i = 0; i < rows.size(); i++) {
            final Row row = rows.get(i);
            final boolean used = i < poll.answers.size();
            row.setVisibility(used ? VISIBLE : GONE);
            if (used) row.set(poll.answers.get(i), width);
        }
        updateMore();
        updateVote();
        updateFooter();
    }

    private int measured(int width) {
        measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return getMeasuredHeight();
    }

    private int shorten(int width, int room, int height) {
        if (explanation.getVisibility() == VISIBLE) {
            // A long explanation gives way first, down to two lines.
            final int line = dp(20), lines = solution.getLineCount() - (height - room + line - 1) / line;
            if (lines >= 2) {
                solution.setMaxLines(lines);
                solution.setEllipsize(TextUtils.TruncateAt.END);
                return measured(width);
            }
            explanation.setVisibility(GONE);
        }
        cut = true;
        updateMore();
        updateVote();
        question.setMaxLines(4);
        question.setEllipsize(TextUtils.TruncateAt.END);
        for (Row row : rows) row.text.setMaxLines(2);
        height = measured(width);
        // The last answers go first; the user's own stays as long as there is another.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = poll.answers.size() - 1; i > 0 && height > room; i--) {
                final Row row = rows.get(i);
                if (row.getVisibility() == GONE || pass == 0 && mark(row.answer) != MARK_NONE) continue;
                height -= row.getMeasuredHeight() + dp(GAP[level]);
                row.setVisibility(GONE);
            }
        }
        return measured(width);
    }

    // MARK: state

    /** Everything but the sizes: ticks, a vote on its way, the time that is left. */
    void refresh() {
        if (poll == null) return;
        updateKind();
        updateMore();
        updateVote();
        updateFooter();
        for (int i = 0; i < poll.answers.size(); i++) rows.get(i).update(poll.answers.get(i));
    }

    private void updateKind() {
        final StringBuilder text = new StringBuilder();
        if (poll.closed) text.append(getString(R.string.FinalResults)).append(" · ");
        if (poll.quiz) text.append(getString(poll.anonymous ? R.string.AnonymousQuizPoll : R.string.MaktubFeedQuizPublic));
        else text.append(getString(poll.anonymous ? R.string.AnonymousPoll : R.string.MaktubFeedPollPublic));
        if (poll.multiple) text.append(" · ").append(getString(R.string.PollMultiple));
        show(kind, text);
    }

    private void updateMore() {
        final boolean takes = poll.takesVotes(now());
        String text = null;
        if (poll.onlyInChannel) text = getString(takes ? R.string.MaktubFeedPollVoteThere : R.string.MaktubFeedPollOpen);
        else if (cut) text = formatString(R.string.MaktubFeedPollAll, poll.answers.size());
        else if (poll.attachment) text = getString(R.string.MaktubFeedPollOpen);
        else if (poll.open && takes) text = getString(R.string.PollAddAnOption);
        more.setVisibility(text == null ? GONE : VISIBLE);
        if (text != null) show(more, text);
    }

    private void updateVote() {
        // Nobody votes without having seen all the answers.
        vote.setVisibility(poll.multiple && !poll.onlyInChannel && !cut && poll.takesVotes(now()) ? VISIBLE : GONE);
        vote.setAlpha(poll.sending || poll.ticked().isEmpty() ? 0.5f : 1f);
    }

    private void updateFooter() {
        final StringBuilder text = new StringBuilder();
        if (poll.total == 0) text.append(getString(poll.quiz ? R.string.NoVotesQuiz : R.string.NoVotes));
        else if (poll.total > 0) text.append(formatPluralString(poll.quiz ? "Answer" : "Vote", poll.total));
        final int left = poll.closed || poll.closeDate == 0 ? 0 : poll.closeDate - now();
        if (left > 0) text.append(text.length() == 0 ? "" : " · ").append(LocaleController.formatPollEndTime(left, poll.hidden));
        if (poll.hidden && (poll.voted || left <= 0)) text.append(text.length() == 0 ? "" : "\n").append(getString(R.string.PollResultsWillLater));
        show(footer, text);
        footer.setVisibility(text.length() == 0 ? GONE : VISIBLE);
    }

    private static void show(TextView view, CharSequence text) {
        if (!TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private int mark(FeedPoll.Answer answer) {
        if (poll.quiz && (poll.voted || poll.closed)) {
            boolean known = false;
            for (FeedPoll.Answer one : poll.answers) known |= one.correct;
            if (known) return answer.correct ? MARK_RIGHT : answer.chosen ? MARK_WRONG : MARK_NONE;
        }
        return answer.chosen ? MARK_CHOSEN : MARK_NONE;
    }

    private void animate(boolean animated) {
        if (animator != null) animator.cancel();
        boolean changed = false;
        for (int i = 0; i < poll.answers.size(); i++) changed |= rows.get(i).settle();
        if (!animated || !changed || FeedStyle.reducedMotion()) {
            setProgress(1f);
            return;
        }
        setProgress(0f);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(450);
        animator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        animator.addUpdateListener(animation -> setProgress((float) animation.getAnimatedValue()));
        animator.start();
    }

    private void setProgress(float progress) {
        this.progress = progress;
        explanation.setAlpha(progress);
        for (Row row : rows) row.invalidate();
    }

    private void announceVote() {
        for (Row row : rows) {
            if (row.answer != null && row.answer.chosen) announceForAccessibility(row.describe());
        }
    }

    /** Counts the time down only on the page that is looked at. */
    void setRunning(boolean running) {
        this.running = running;
        removeCallbacks(clock);
        if (running) clock.run();
    }

    // MARK: touch

    private int targetAt(float x, float y) {
        if (isOn(more, x, y)) return BUTTON_MORE;
        if (isOn(vote, x, y)) return BUTTON_VOTE;
        final float inside = y - list.getTop();
        for (int i = 0; i < poll.answers.size(); i++) {
            final Row row = rows.get(i);
            if (row.getVisibility() != VISIBLE || x < 0 || x > getWidth() || inside < row.getTop() || inside > row.getBottom()) continue;
            // An answer that leads to the channel is like any other place of the page.
            return !isQuiet() && poll.onAnswer(cut, now()) == FeedPollRules.OPEN ? FeedPollRules.NONE : i;
        }
        return FeedPollRules.NONE;
    }

    private static boolean isOn(View view, float x, float y) {
        return view.getVisibility() == VISIBLE && x >= view.getLeft() && x <= view.getRight() && y >= view.getTop() && y <= view.getBottom();
    }

    private boolean isQuiet() {
        return SystemClock.uptimeMillis() - changedAt < QUIET_MS;
    }

    /** All touches are judged here: a swipe that begins on an answer, or a tap on a moving page, never votes. */
    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        if (poll == null) return false;
        final float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                final int target = host.isFree() ? targetAt(x, y) : FeedPollRules.NONE;
                if (target == FeedPollRules.NONE) return false;
                // The second tap of two has come in time: the first one waits for how it ends.
                removeCallbacks(send);
                tap.down(target, x, y, event.getEventTime(), host.isStill());
                press(tap.target());
                return true;
            case MotionEvent.ACTION_MOVE:
                tap.move(x, y, slop);
                press(tap.target());
                return true;
            case MotionEvent.ACTION_UP:
                final int tapped = tap.up(targetAt(x, y), x, y, slop, event.getEventTime(), host.isStill());
                press(FeedPollRules.NONE);
                onTapped(tapped, x, y);
                return true;
            default:
                tap.cancel();
                press(FeedPollRules.NONE);
                send();
                return true;
        }
    }

    private void press(int target) {
        if (pressed == target) return;
        pressed = target;
        more.setForeground(target == BUTTON_MORE ? FeedStyle.round(0x33FFFFFF, FeedStyle.buttonRadius()) : null);
        vote.setForeground(target == BUTTON_VOTE ? FeedStyle.round(0x22000000, FeedStyle.buttonRadius()) : null);
        for (Row row : rows) row.invalidate();
    }

    private void onTapped(int target, float x, float y) {
        if (pending != null) {
            final boolean same = target >= 0 && Arrays.equals(pending, poll.answers.get(target).option);
            if (target < 0) {
                send();
                return;
            }
            drop();
            refresh();
            if (same) {
                host.onDoubleTap(x, y);
                return;
            }
        }
        if (target != FeedPollRules.NONE) onTarget(target, inSheet);
    }

    private void onTarget(int target, boolean atOnce) {
        if (poll == null) return;
        if (target == BUTTON_MORE) {
            host.onAction(cut && !poll.onlyInChannel ? FeedPollRules.ALL : FeedPollRules.OPEN);
            return;
        }
        final int action = target >= 0 && isQuiet() ? FeedPollRules.NOTHING : poll.onAnswer(cut, now());
        if (target == BUTTON_VOTE) {
            if (action != FeedPollRules.TICK) return;
            final ArrayList<byte[]> options = poll.ticked();
            if (options.isEmpty()) host.onAction(FeedPollRules.PICK);
            else submit(options);
        } else if (action == FeedPollRules.TICK) {
            final FeedPoll.Answer answer = poll.answers.get(target);
            answer.ticked = !answer.ticked;
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            refresh();
            host.onAction(action);
        } else if (action == FeedPollRules.VOTE) {
            pending = poll.answers.get(target).option;
            refresh();
            if (atOnce) send();
            else postDelayed(send, ViewConfiguration.getDoubleTapTimeout());
        } else if (action != FeedPollRules.NOTHING && !(inSheet && action == FeedPollRules.OPEN)) {
            host.onAction(action);
        }
    }

    /** Sends the vote that waits for a possible second tap, if there is one. */
    void send() {
        if (pending == null) return;
        final ArrayList<byte[]> options = new ArrayList<>();
        options.add(pending);
        drop();
        submit(options);
    }

    private void submit(ArrayList<byte[]> options) {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        host.onVote(options);
        refresh();
    }

    private void drop() {
        removeCallbacks(send);
        pending = null;
    }

    void unbind() {
        setRunning(false);
        drop();
        tap.cancel();
        press(FeedPollRules.NONE);
        if (animator != null) animator.cancel();
        poll = null;
    }

    // MARK: an answer

    private final class Row extends FrameLayout {
        private final int index;
        final AnimatedEmojiSpan.TextViewEmojis text;
        FeedPoll.Answer answer;
        private String shownText;
        private int shownSize, shownMark;
        /** Where the bar and the numbers are, and where they come from. */
        private float bar, barFrom, results, resultsFrom;
        private int percent, percentFrom;
        private float marked, markedFrom;

        Row(Context context, int index) {
            super(context);
            this.index = index;
            setWillNotDraw(false);
            setClipChildren(false);
            text = words(context, 16, FeedStyle.TEXT);
            text.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            final boolean rtl = LocaleController.isRTL;
            addView(text, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL, rtl ? 14 : LEAD, 0, rtl ? LEAD : 14, 0));
        }

        void set(FeedPoll.Answer answer, int width) {
            this.answer = answer;
            final LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) getLayoutParams();
            params.topMargin = dp(GAP[level]);
            setMinimumHeight(dp(ROW[level]));
            setPadding(0, dp(PAD[level]), 0, dp(PAD[level]));
            final int size = ANSWER[level];
            if (size != shownSize || !answer.text.equals(shownText)) {
                shownSize = size;
                shownText = answer.text;
                text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
                FeedPostPage.set(text, FeedText.style(answer.text, answer.entities, 0, answer.text.length(), text.getPaint(), true), width - dp(LEAD + 14), Math.round(size * 1.28f), Integer.MAX_VALUE, null, false, false);
            }
            text.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
            text.setMaxLines(Integer.MAX_VALUE);
        }

        void update(FeedPoll.Answer answer) {
            this.answer = answer;
            setContentDescription(describe());
            invalidate();
        }

        /** Takes the new numbers; true when there is something to animate. */
        boolean settle() {
            barFrom = mix(barFrom, bar);
            resultsFrom = mix(resultsFrom, results);
            percentFrom = Math.round(mix(percentFrom, percent));
            markedFrom = mix(markedFrom, marked);
            results = poll.results ? 1f : 0f;
            percent = poll.results ? answer.percent : 0;
            bar = poll.results && poll.total > 0 ? Math.min(1f, answer.voters / (float) poll.total) : 0f;
            final int mark = mark(answer);
            marked = mark == MARK_NONE ? 0f : 1f;
            if (mark != MARK_NONE) shownMark = mark;
            return bar != barFrom || results != resultsFrom || marked != markedFrom;
        }

        private float mix(float from, float to) {
            return from + (to - from) * progress;
        }

        private boolean isSending() {
            return answer.sending || pending != null && Arrays.equals(pending, answer.option);
        }

        String describe() {
            final StringBuilder text = new StringBuilder(answer.text);
            if (poll.results) text.append(", ").append(answer.percent).append('%');
            if (answer.chosen) text.append(", ").append(getString(R.string.MaktubFeedPollYours));
            final int mark = mark(answer);
            if (mark == MARK_RIGHT) text.append(", ").append(getString(R.string.AccDescrQuizCorrectAnswer));
            else if (mark == MARK_WRONG) text.append(", ").append(getString(R.string.AccDescrQuizIncorrectAnswer));
            if (isSending()) text.append(", ").append(getString(R.string.Loading));
            return text.toString();
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (answer == null || poll == null) return;
            final boolean votes = poll.takesVotes(now()) && !poll.onlyInChannel && !cut;
            info.setClassName(!votes ? "android.widget.Button" : poll.multiple ? "android.widget.CheckBox" : "android.widget.RadioButton");
            info.setCheckable(votes || answer.chosen);
            info.setChecked(answer.ticked || answer.chosen);
            info.setClickable(true);
            info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
        }

        @Override
        public boolean performAccessibilityAction(int action, Bundle arguments) {
            if (action != AccessibilityNodeInfo.ACTION_CLICK) return super.performAccessibilityAction(action, arguments);
            onTarget(index, true);
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (answer == null || poll == null) return;
            final boolean rtl = LocaleController.isRTL;
            final float w = getWidth(), h = getHeight(), r = Math.min(h / 2f, dp(FeedStyle.buttonRadius()));
            rect.set(0, 0, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(light ? LIGHT : FeedStyle.GLASS);
            canvas.drawRoundRect(rect, r, r, paint);
            final float shown = mix(markedFrom, marked), length = w * mix(barFrom, bar);
            final int mark = shown > 0 ? shownMark : MARK_NONE;
            if (mark == MARK_RIGHT || mark == MARK_WRONG) {
                paint.setColor(mark == MARK_RIGHT ? GREEN : RED);
                paint.setAlpha((int) (0x2E * shown));
                canvas.drawRoundRect(rect, r, r, paint);
            }
            if (length > 0) {
                canvas.save();
                canvas.clipRect(rtl ? w - length : 0, 0, rtl ? w : length, h);
                paint.setColor(mark == MARK_RIGHT ? 0x8F000000 | GREEN & 0xFFFFFF : mark == MARK_WRONG ? 0x8F000000 | RED & 0xFFFFFF : mark == MARK_CHOSEN ? 0x52FFFFFF : 0x2BFFFFFF);
                canvas.drawRoundRect(rect, r, r, paint);
                canvas.restore();
            }
            if (pressed == index) {
                paint.setColor(0x26FFFFFF);
                canvas.drawRoundRect(rect, r, r, paint);
            }
            if (answer.chosen || answer.ticked) {
                stroke(canvas, r, dp(1.5f), 0xFFFFFFFF, answer.ticked ? 1f : shown);
            } else if (FeedStyle.hasRim() && !light) {
                stroke(canvas, r, dp(1), FeedStyle.GLASS_RIM, 1f);
            }
            final float x = rtl ? w - dp(LEAD / 2f) : dp(LEAD / 2f), y = h / 2f, numbers = mix(resultsFrom, results);
            if (numbers < 1f) drawChoice(canvas, x, y, 1f - numbers);
            if (numbers > 0f) {
                percentPaint.setColor(FeedStyle.TEXT);
                percentPaint.setAlpha((int) (255 * numbers));
                final String label = Math.round(mix(percentFrom, percent)) + "%";
                canvas.drawText(label, x - percentPaint.measureText(label) / 2f, y - (percentPaint.ascent() + percentPaint.descent()) / 2f, percentPaint);
            }
        }

        private void stroke(Canvas canvas, float r, float width, int color, float alpha) {
            rect.set(width / 2f, width / 2f, getWidth() - width / 2f, getHeight() - width / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            paint.setColor(color);
            paint.setAlpha((int) ((color >>> 24) * alpha));
            canvas.drawRoundRect(rect, r - width / 2f, r - width / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        /** Before the results: a circle for one answer, a square for several, and a turning arc while the vote is sent. */
        private void drawChoice(Canvas canvas, float x, float y, float alpha) {
            final float half = dp(10);
            rect.set(x - half, y - half, x + half, y + half);
            final boolean sending = isSending(), on = !sending && (answer.ticked || answer.chosen);
            paint.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.8f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha((int) (255 * alpha * (on || sending ? 1f : poll.takesVotes(now()) ? 0.7f : 0.3f)));
            if (sending) {
                final boolean still = FeedStyle.reducedMotion();
                canvas.drawArc(rect, still ? -90 : SystemClock.uptimeMillis() % 900 * 0.4f, 270, false, paint);
                if (!still) postInvalidateOnAnimation();
            } else {
                final float r = poll.multiple ? dp(6) : half;
                canvas.drawRoundRect(rect, r, r, paint);
                if (on) FeedStyle.drawIcon(canvas, CHECK, x - half, y - half, 2 * half, (int) (255 * alpha) << 24 | INK & 0xFFFFFF, false, 2.6f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            // On the corner, where it needs no room of its own.
            final float shown = mix(markedFrom, marked), r = dp(9) * shown;
            if (answer == null || poll == null || shown <= 0) return;
            final float x = LocaleController.isRTL ? dp(15) : getWidth() - dp(15), y = dp(1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(shownMark == MARK_RIGHT ? GREEN : shownMark == MARK_WRONG ? RED : 0xFFFFFFFF);
            canvas.drawCircle(x, y, r, paint);
            FeedStyle.drawIcon(canvas, shownMark == MARK_WRONG ? CROSS : CHECK, x - r * 0.85f, y - r * 0.85f, 1.7f * r, shownMark == MARK_CHOSEN ? INK : 0xFFFFFFFF, false, 3f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
