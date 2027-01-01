package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.text.Layout;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.Components.AnimatedEmojiSpan;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;

import java.util.ArrayList;
import java.util.List;

/** A post or a story: the picture, the text over it, the channel above and the actions on the right. */
@SuppressLint("ViewConstructor")
final class FeedPostPage extends FeedPage {

    interface Delegate {
        void onOpen(FeedPostPage page, FeedItem item);

        void onOpenAuthor(FeedItem item);

        /** The card of the post this one answers. */
        void onOpenReply(FeedItem item);

        void onReact(FeedItem item, String emoji);

        List<String> allowedReactions(FeedItem item);

        void onComments(FeedPostPage page, FeedItem item);

        void onShare(FeedItem item);

        void onSave(FeedItem item);

        void onMore(FeedItem item, View anchor);

        void onJoin(FeedItem item);

        void onOpenLink(FeedItem item);

        boolean isMuted();

        void setMuted(boolean muted);

        /** The disc on screen has ended and the post's next one plays. */
        void onNextTrack(FeedItem item, int index);

        void onVote(FeedItem item, ArrayList<byte[]> options);

        /** What a tap on a poll does besides voting, see {@link FeedPollRules}. */
        void onPoll(FeedItem item, int action);
    }

    private static final int SIDE = 16, COLUMN = 88;
    /** Lines longer than this are hard to read. */
    private static final int READING_WIDTH = 600;

    final FeedMediaView media;
    private final Delegate delegate;
    private final FrameLayout content;
    private final Scrim scrim;
    private final LinearLayout header, bottom, column;
    private final FeedAvatarView avatar;
    private final TextView author, meta, join, similar, counter, sensitive;
    private final AnimatedEmojiSpan.TextViewEmojis big, bigBody, title, body;
    private final LinearLayout link;
    /** The post this one answers: over the words of a text post, or over a caption. */
    private final FeedReplyCard groundReply, captionReply;
    private int replyLines;
    /** The card has changed on screen; its height follows once the page is out of sight. */
    private boolean replyChanged;
    private int replyState;
    private boolean wasGround;
    private float away;
    private final FeedPollView poll;
    /** When the page or its picture last moved. */
    private long movedAt;
    private final TextView linkTitle, linkSite;
    private final FeedActionButton react, comments, share, save, more;
    private final FeedReactionPicker picker;
    private final FeedBurstView burst;
    private final ImageView sound;
    private final VideoLine line;
    private final PlayBadge play;
    private final GestureDetector gestures;
    private final Segments segments;
    /** Two are enough: the disc on screen and the one that comes or goes. */
    private final FeedDiscView[] discs = new FeedDiscView[2];
    private final FeedTrackView track;
    private final Rail rail;
    private float stop;
    /** The picture or disc that has had its chance to play by itself, and the one the user paused; -1 for none. */
    private int started = -1, pausedByHand = -1;
    private int attempts;
    private boolean ending;
    private final Runnable autoplay = this::playAudio;
    private boolean active, holding, buffering, waitingForPlay;
    private String shownReaction;
    private int laidOutWidth, laidOutHeight;

    private final Runnable hold = new Runnable() {
        @Override
        public void run() {
            holding = true;
            react.setPressed(false);
            openPicker();
        }
    };

    @SuppressLint("ClickableViewAccessibility")
    FeedPostPage(Context context, int account, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        media = new FeedMediaView(context, account);
        addView(media, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        scrim = new Scrim(context);
        addView(scrim, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        play = new PlayBadge(context);
        addView(play, LayoutHelper.createFrame(72, 72, Gravity.CENTER));
        content = new FrameLayout(context);
        content.setClipChildren(false);
        addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        for (int i = 0; i < discs.length; i++) {
            discs[i] = new FeedDiscView(context, account);
            content.addView(discs[i], LayoutHelper.createFrame(120, 120));
        }
        FeedAudio.listen(this, account, this::onPlayer);

        big = text(context, FeedStyle.headline(), 38, FeedStyle.TEXT);
        big.setLetterSpacing(-0.021f);
        content.addView(big, frame(LayoutHelper.MATCH_PARENT, Gravity.TOP, 24, 24));
        bigBody = text(context, FeedStyle.regular(), 17, FeedStyle.TEXT_BODY);
        content.addView(bigBody, frame(LayoutHelper.MATCH_PARENT, Gravity.TOP, 24, COLUMN));

        groundReply = new FeedReplyCard(context);
        groundReply.setOnClickListener(v -> openReply());
        content.addView(groundReply, LayoutHelper.createFrame(100, 60, Gravity.TOP | Gravity.LEFT, 24, 0, 0, 0));

        header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        avatar = new FeedAvatarView(context);
        row.addView(avatar, LayoutHelper.createLinear(40, 40));
        join = label(context, FeedStyle.semibold(), 14, 0xFF0B1B33);
        // The same width before and after joining, whatever the length of the name.
        final int joinWidth = dp(32) + (int) Math.ceil(Math.max(join.getPaint().measureText(getString(R.string.MaktubFeedJoin)), join.getPaint().measureText(getString(R.string.MaktubFeedJoined))));
        final LinearLayout names = new LinearLayout(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                // The button after the name gets its room first.
                final int taken = join.getVisibility() == GONE ? 0 : joinWidth + dp(14);
                super.onMeasure(MeasureSpec.makeMeasureSpec(Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - taken), MeasureSpec.getMode(widthMeasureSpec)), heightMeasureSpec);
            }
        };
        names.setOrientation(LinearLayout.VERTICAL);
        author = label(context, FeedStyle.semibold(), 15, FeedStyle.TEXT);
        // A name that does not fit runs while its page is on screen, see setActive.
        author.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        author.setMarqueeRepeatLimit(-1);
        author.setHorizontalFadingEdgeEnabled(true);
        names.addView(author);
        meta = label(context, FeedStyle.regular(), 13, FeedStyle.TEXT_META);
        names.addView(meta);
        row.addView(names, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0f, Gravity.CENTER_VERTICAL, 10, 0, 0, 0));
        join.setGravity(Gravity.CENTER);
        ScaleStateListAnimator.apply(join);
        final LinearLayout.LayoutParams joinParams = new LinearLayout.LayoutParams(joinWidth, dp(44));
        joinParams.gravity = Gravity.CENTER_VERTICAL;
        joinParams.leftMargin = dp(14);
        row.addView(join, joinParams);
        header.addView(row);
        similar = label(context, FeedStyle.semibold(), 12, FeedStyle.TEXT);
        similar.setGravity(Gravity.CENTER_VERTICAL);
        similar.setPadding(dp(9), 0, dp(12), 0);
        similar.setCompoundDrawablePadding(dp(6));
        similar.setBackground(FeedStyle.glass(14));
        final FeedStyle.IconDrawable spark = new FeedStyle.IconDrawable(FeedStyle.SPARK, FeedStyle.TEXT, true);
        spark.setBounds(0, 0, dp(15), dp(15));
        similar.setCompoundDrawables(spark, null, null, null);
        header.addView(similar, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 28, 0, 8, 0, 0));
        content.addView(header, frame(LayoutHelper.MATCH_PARENT, Gravity.TOP, SIDE, SIDE));

        bottom = new LinearLayout(context);
        bottom.setOrientation(LinearLayout.VERTICAL);
        track = new FeedTrackView(context, account);
        bottom.addView(track);
        captionReply = new FeedReplyCard(context);
        captionReply.setOnClickListener(v -> openReply());
        bottom.addView(captionReply, LayoutHelper.createLinear(100, 60));
        title = text(context, FeedStyle.title(), 22, FeedStyle.TEXT);
        title.setLetterSpacing(-0.009f);
        bottom.addView(title);
        body = text(context, FeedStyle.regular(), 15, FeedStyle.TEXT_BODY);
        bottom.addView(body);
        link = new LinearLayout(context);
        link.setOrientation(LinearLayout.VERTICAL);
        link.setPadding(dp(14), dp(10), dp(14), dp(10));
        link.setBackground(FeedStyle.pressable(FeedStyle.glass(FeedStyle.buttonRadius()), 0x33FFFFFF, FeedStyle.buttonRadius()));
        linkTitle = label(context, FeedStyle.semibold(), 14, FeedStyle.TEXT);
        linkTitle.setMaxLines(2);
        linkTitle.setSingleLine(false);
        link.addView(linkTitle);
        linkSite = label(context, FeedStyle.regular(), 13, FeedStyle.TEXT_META);
        link.addView(linkSite);
        link.setOnClickListener(v -> delegate.onOpenLink(item));
        ScaleStateListAnimator.apply(link, 0.03f, 1.2f);
        bottom.addView(link, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 12, 0, 0));
        content.addView(bottom, frame(LayoutHelper.MATCH_PARENT, Gravity.BOTTOM, SIDE, COLUMN));

        poll = new FeedPollView(context, account, false, new FeedPollView.Host() {
            @Override
            public boolean isFree() {
                return item != null && !picker.isOpen();
            }

            @Override
            public boolean isStill() {
                return active && away == 0f && SystemClock.uptimeMillis() - movedAt >= FeedPollRules.STILL_MS;
            }

            @Override
            public void onVote(ArrayList<byte[]> options) {
                delegate.onVote(item, options);
            }

            @Override
            public void onAction(int action) {
                if (action == FeedPollRules.OPEN) delegate.onOpen(FeedPostPage.this, item);
                else delegate.onPoll(item, action);
            }

            @Override
            public void onDoubleTap(float x, float y) {
                heart(x + poll.getLeft(), y + poll.getTop());
            }
        });
        content.addView(poll, LayoutHelper.createFrame(100, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT));

        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        react = action(context, FeedStyle.HEART, R.string.MaktubFeedReact, null);
        react.setOnTouchListener((v, event) -> onReactTouch(event));
        react.setOnClickListener(v -> toggleHeart());
        react.setOnLongClickListener(v -> {
            openPicker();
            return true;
        });
        comments = action(context, FeedStyle.COMMENT, R.string.MaktubFeedComments, v -> delegate.onComments(this, item));
        share = action(context, FeedStyle.SHARE, R.string.MaktubFeedShare, v -> delegate.onShare(item));
        save = action(context, FeedStyle.SAVE, R.string.MaktubFeedSave, v -> {
            ((FeedActionButton) v).pop();
            delegate.onSave(item);
        });
        more = action(context, null, R.string.MaktubFeedMore, v -> delegate.onMore(item, v));
        content.addView(column, frame(LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM | Gravity.RIGHT, 0, SIDE));

        sound = FeedStyle.iconButton(context, FeedStyle.MUTED, FeedStyle.TEXT, FeedStyle.pressable(FeedStyle.glass(FeedStyle.actionRadius()), 0x33FFFFFF, FeedStyle.actionRadius()));
        sound.setOnClickListener(v -> {
            if (delegate.isMuted()) FeedAudio.pauseAnything();
            delegate.setMuted(!delegate.isMuted());
            updateSound();
        });
        ScaleStateListAnimator.apply(sound);
        content.addView(sound, LayoutHelper.createFrame(48, 48, Gravity.TOP | Gravity.RIGHT, 0, 0, SIDE, 0));
        counter = label(context, FeedStyle.semibold(), 13, FeedStyle.TEXT);
        counter.setGravity(Gravity.CENTER);
        counter.setPadding(dp(12), 0, dp(12), 0);
        counter.setBackground(FeedStyle.glass(16));
        content.addView(counter, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 32, Gravity.TOP | Gravity.RIGHT, 0, 0, SIDE, 0));

        sensitive = label(context, FeedStyle.semibold(), 14, FeedStyle.TEXT);
        sensitive.setGravity(Gravity.CENTER);
        sensitive.setPadding(dp(18), 0, dp(18), 0);
        sensitive.setBackground(FeedStyle.glass(20));
        sensitive.setText(getString(R.string.MaktubFeedSensitive));
        content.addView(sensitive, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.CENTER));
        rail = new Rail(context);
        content.addView(rail, LayoutHelper.createFrame(200, 4, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        line = new VideoLine(context);
        content.addView(line, frame(LayoutHelper.MATCH_PARENT, Gravity.BOTTOM, SIDE, SIDE));
        line.getLayoutParams().height = dp(3);
        segments = new Segments(context);
        content.addView(segments, frame(LayoutHelper.MATCH_PARENT, Gravity.TOP, SIDE, SIDE));
        segments.getLayoutParams().height = dp(3);

        picker = new FeedReactionPicker(context, emoji -> {
            closePicker();
            sendReaction(emoji);
        });
        content.addView(picker, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 56, Gravity.BOTTOM | Gravity.RIGHT, 0, 0, 80, 0));
        burst = new FeedBurstView(context);
        addView(burst, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (item == null) return false;
                if (picker.isOpen()) {
                    closePicker();
                } else if (waitingForPlay && play.contains(e.getX() - play.getLeft(), e.getY() - play.getTop())) {
                    startVideo();
                } else if (isSpoiler()) {
                    reveal();
                } else {
                    delegate.onOpen(FeedPostPage.this, item);
                }
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (item == null) return false;
                heart(e.getX(), e.getY());
                return true;
            }
        });
        gestures.setIsLongpressEnabled(false);
        row.setOnClickListener(v -> delegate.onOpenAuthor(item));
        join.setOnClickListener(v -> delegate.onJoin(item));

        media.setListener(index -> {
            updateCounter();
            updateVideoViews();
        });
        media.video.setListener(new FeedVideo.Listener() {
            @Override
            public void onProgress(float progress) {
                line.set(progress);
            }

            @Override
            public void onBuffering(boolean value) {
                buffering = value;
                line.setBuffering(value && active);
            }

            @Override
            public void onFailed() {
                offerPlay(true);
            }

            @Override
            public void onSilenced() {
                delegate.setMuted(true);
                updateSound();
            }
        });
    }

    /** Two taps on the page. */
    private void heart(float x, float y) {
        closePicker();
        final List<String> allowed = delegate.allowedReactions(item);
        if (allowed != null && !allowed.isEmpty() && !contains(allowed, "❤")) {
            // The channel turned hearts off: say so by offering what it has.
            openPicker();
            return;
        }
        if (allowed != null && allowed.isEmpty()) return;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        burst.burst(x, y);
        if (!FeedStyle.sameEmoji(item.myReaction, "❤")) delegate.onReact(item, "❤");
        react.pop();
    }

    private static boolean contains(List<String> list, String emoji) {
        for (String value : list) {
            if (FeedStyle.sameEmoji(value, emoji)) return true;
        }
        return false;
    }

    private static FrameLayout.LayoutParams frame(int width, int gravity, int left, int right) {
        return LayoutHelper.createFrame(width, LayoutHelper.WRAP_CONTENT, gravity, left, 0, right, 0);
    }

    private static AnimatedEmojiSpan.TextViewEmojis text(Context context, android.graphics.Typeface typeface, int size, int color) {
        final AnimatedEmojiSpan.TextViewEmojis view = new AnimatedEmojiSpan.TextViewEmojis(context);
        view.setTypeface(typeface);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        NotificationCenter.listenEmojiLoading(view);
        return view;
    }

    private static TextView label(Context context, android.graphics.Typeface typeface, int size, int color) {
        final TextView view = new TextView(context);
        view.setTypeface(typeface);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setSingleLine();
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private FeedActionButton action(Context context, String icon, int description, OnClickListener listener) {
        final FeedActionButton button = new FeedActionButton(context, icon);
        button.setContentDescription(getString(description));
        if (listener != null) button.setOnClickListener(listener);
        column.addView(button, LayoutHelper.createLinear(56, 56, 0, column.getChildCount() == 0 ? 0 : 8, 0, 0));
        return button;
    }

    // MARK: content

    @Override
    void bind(FeedItem item) {
        final boolean same = this.item == item;
        super.bind(item);
        media.bind(item);
        final boolean story = item.type == FeedItem.STORY;
        if (!same) {
            picker.setVisibility(GONE);
            line.set(0f);
            buffering = false;
            shownReaction = item.myReaction;
            avatar.set(item.peer, item.author, item.tone, story, !item.media.isEmpty());
            author.setText(item.author);
            started = pausedByHand = -1;
            stop = -1;
            // An album is found at the picture it was left at.
            setStop(FeedSwipe.clamp(item.shown, item.stops() - 1));
            comments.setLoading(false);
        } else {
            // The pictures may have been built anew.
            media.setPosition(stop);
            rail.set(item.stops(), stop);
        }
        final String time = FeedFormat.ago(item.date);
        meta.setText(story ? formatString(R.string.MaktubFeedStoryTime, time) : time);
        segments.setVisibility(story && item.segments > 1 ? VISIBLE : GONE);
        segments.set(item.segments, item.segment);

        final boolean canJoin = item.type == FeedItem.POST && item.recommended;
        join.setVisibility(canJoin ? VISIBLE : GONE);
        join.setText(getString(item.joined ? R.string.MaktubFeedJoined : R.string.MaktubFeedJoin));
        join.setTextColor(item.joined ? 0xFFFFFFFF : 0xFF0B1B33);
        join.setBackground(FeedStyle.pressable(FeedStyle.round(item.joined ? 0x33FFFFFF : 0xFFFFFFFF, FeedStyle.buttonRadius()), 0x33000000, FeedStyle.buttonRadius()));
        final boolean ofContact = !TextUtils.isEmpty(item.contactName);
        similar.setVisibility(item.recommended && (ofContact || !TextUtils.isEmpty(item.similarTo)) ? VISIBLE : GONE);
        if (similar.getVisibility() == VISIBLE) similar.setText(ofContact ? formatString(R.string.MaktubFeedContactChannel, item.contactName) : formatString(R.string.MaktubFeedSimilarTo, item.similarTo));

        final boolean on = item.myReaction != null;
        final String icon = on ? FeedStyle.iconFor(item.myReaction) : FeedStyle.HEART;
        if (icon != null) react.setIcon(icon);
        else react.setEmoji(item.myReaction);
        react.setOn(on, true, same);
        if (same && on && !TextUtils.equals(shownReaction, item.myReaction)) react.pop();
        shownReaction = item.myReaction;
        react.setLabel(FeedFormat.countOrEmpty(item.reactions));
        react.setContentDescription(getString(R.string.MaktubFeedReact) + (item.reactions > 0 ? ": " + item.reactions : ""));
        final List<String> allowed = delegate.allowedReactions(item);
        react.setVisibility(allowed != null && allowed.isEmpty() ? GONE : VISIBLE);
        comments.setVisibility(item.canComment || story ? VISIBLE : GONE);
        comments.setLabel(FeedFormat.countOrEmpty(item.comments));
        comments.setContentDescription(getString(story ? R.string.MaktubFeedReply : R.string.MaktubFeedComments) + (item.comments > 0 ? ": " + item.comments : ""));
        // A protected post can be neither passed on nor kept.
        share.setVisibility(story || item.noforwards ? GONE : VISIBLE);
        share.setLabel(FeedFormat.countOrEmpty(item.shares));
        save.setVisibility(story || item.noforwards ? GONE : VISIBLE);
        save.setOn(item.saved, false, same);
        updateCounter();
        updateVideoViews();
        final boolean ground = item.isTextOnly();
        // After the buttons, whose number the words must clear.
        final int state = item.reply == null ? FeedReply.GONE : item.reply.state;
        if (!same) {
            away = 1f;
            layoutText(true);
        } else if (ground != wasGround) {
            // Its pictures came after its words.
            avatar.set(item.peer, item.author, item.tone, story, !ground);
            layoutText(true);
        } else if (state != replyState) {
            // Words on screen never move: what has come fits into the place kept for it.
            final FeedReplyCard card = replyCard();
            if (card.getVisibility() == VISIBLE) card.bind(item.reply, replyLines);
            replyChanged = true;
            settleReply();
        }
        if (same && item.poll != null) {
            if (item.poll != poll.getPoll()) layoutPoll(true);
            else poll.refresh();
        }
        replyState = state;
        wasGround = ground;
        updateMargins();
        setContentDescription(item.author + ". " + (TextUtils.isEmpty(item.text) ? "" : item.text) + (item.poll == null ? "" : " " + item.poll.question));
    }

    @Override
    void unbind() {
        poll.send();
        poll.unbind();
        super.unbind();
        removeCallbacks(hold);
        media.unbind();
        groundReply.unbind();
        captionReply.unbind();
        active = false;
    }

    private FeedReplyCard replyCard() {
        return item.poll != null || item.isTextOnly() && !item.hasAudio() ? groundReply : captionReply;
    }

    private void openReply() {
        if (item != null && item.reply != null) delegate.onOpenReply(item);
    }

    private void settleReply() {
        if (replyChanged && away >= 1f) layoutText(true);
    }

    /** Shows the original's card and returns its height, or 0 for none. {@code room}: for the card and the words under it. */
    private int layoutReply(int width, int room, int most) {
        replyChanged = false;
        groundReply.setVisibility(GONE);
        captionReply.setVisibility(GONE);
        final FeedReply reply = item.reply;
        if (reply == null || reply.state == FeedReply.GONE) return 0;
        replyLines = Math.min(most, FeedReplyRules.lines(room / AndroidUtilities.density, reply.state == FeedReply.WAITING));
        if (replyLines == 0) return 0;
        final FeedReplyCard card = replyCard();
        card.setVisibility(VISIBLE);
        final ViewGroup.LayoutParams params = card.getLayoutParams();
        params.width = width;
        params.height = card.fit(reply, width, replyLines);
        card.requestLayout();
        return params.height;
    }

    /** Splits the text for this page's size. */
    private void layoutText(boolean force) {
        final int w = getWidth() > 0 ? getWidth() : getMeasuredWidth(), h = getHeight() > 0 ? getHeight() : getMeasuredHeight();
        if (item == null || w == 0 || h == 0 || !force && w == laidOutWidth && h == laidOutHeight) return;
        laidOutWidth = w;
        laidOutHeight = h;
        final boolean ground = item.isTextOnly() && !item.hasAudio();
        final String text = item.fallbackLabel != null ? item.fallbackLabel.toString() : item.text;
        final FeedText.Split split = FeedText.split(text, ground);
        final String moreLabel = getString(item.type == FeedItem.STORY ? R.string.MaktubFeedOpenStory : R.string.MaktubFeedReadMore);
        big.setVisibility(GONE);
        bigBody.setVisibility(GONE);
        title.setVisibility(GONE);
        body.setVisibility(GONE);
        poll.setVisibility(item.poll == null ? GONE : VISIBLE);
        ((LayoutParams) groundReply.getLayoutParams()).leftMargin = dp(item.poll != null && !ground ? SIDE : 24);
        if (item.poll != null) {
            track.setVisibility(GONE);
            link.setVisibility(GONE);
            layoutPoll(false);
            return;
        }
        final int columnWidth = columnWidth(w, SIDE);
        final boolean hasLink = item.linkUrl != null && !TextUtils.isEmpty(item.linkTitle);
        link.setVisibility(hasLink ? VISIBLE : GONE);
        if (hasLink) {
            linkTitle.setText(item.linkTitle);
            linkSite.setText(item.linkSite);
        }

        track.setVisibility(item.hasAudio() ? VISIBLE : GONE);
        if (!ground) {
            scrim.setStrength(item.hasAudio() ? 0.55f : 1f);
            // Under the header there must be room for the picture too, or for the disc.
            final boolean card = layoutReply(columnWidth, h - insetTop - insetBottom - dp(item.hasAudio() ? 380 : 260), 2) > 0;
            final int above = card ? dp(12) : item.hasAudio() ? dp(18) : 0;
            ((LinearLayout.LayoutParams) captionReply.getLayoutParams()).topMargin = item.hasAudio() ? dp(18) : 0;
            ((LinearLayout.LayoutParams) title.getLayoutParams()).topMargin = above;
            if (split.hasHeadline()) {
                set(title, FeedText.style(text, item.entities, split.headStart, split.headEnd, title.getPaint(), true), columnWidth, 28, 3, null, false, true);
            }
            if (split.hasBody()) {
                final CharSequence styled = FeedText.flat(FeedText.style(text, item.entities, split.bodyStart, split.bodyEnd, body.getPaint(), false));
                set(body, styled, columnWidth, 21, split.hasHeadline() ? 3 : 5, moreLabel, item.type == FeedItem.POST, false);
                ((LinearLayout.LayoutParams) body.getLayoutParams()).topMargin = title.getVisibility() == VISIBLE ? dp(10) : above;
            }
            return;
        }

        scrim.setStrength(0.55f);
        final int from = split.hasHeadline() ? split.headStart : split.bodyStart, to = split.hasHeadline() ? split.headEnd : split.bodyEnd;
        final boolean longRead = split.hasBody() && (split.bodyEnd - split.bodyStart > 140 || text.indexOf('\n', split.bodyStart) >= 0) || !split.hasHeadline();
        // Room for the line about the similar channel. Words that need all the room start right here.
        final int top = insetTop + dp(item.recommended ? 144 : 96), bar = h - insetBottom - (hasLink ? dp(84) : 0), end = bar - dp(22);
        final int headerEnd = insetTop + dp(item.recommended ? 92 : 56), buttons = h - insetBottom - dp(22 + 12) - columnHeight();
        final int reply = layoutReply(columnWidth(w, 24), end - top, 3), over = reply == 0 ? 0 : reply + dp(18);
        // Lower than before, a headline can reach the buttons: then it is set again beside them.
        if (!layoutGround(split, text, from, to, longRead, headerEnd, bar, top, end, buttons, over, moreLabel, false)) {
            layoutGround(split, text, from, to, longRead, headerEnd, bar, top, end, buttons, over, moreLabel, true);
        }
    }

    /** The poll in the middle of the page, or under its picture. {@code same}: it has changed on screen, so its top stays. */
    private void layoutPoll(boolean same) {
        final int w = laidOutWidth, h = laidOutHeight;
        if (w == 0) return;
        final boolean ground = item.isTextOnly();
        scrim.setStrength(ground ? 0.55f : 1f);
        final int side = ground ? 24 : SIDE, width = columnWidth(w, side);
        final int headerEnd = insetTop + dp(item.recommended ? 92 : 56), top = headerEnd + dp(20), bar = h - insetBottom, end = bar - under();
        int over = groundReply.getVisibility() == VISIBLE ? groundReply.getLayoutParams().height + dp(18) : 0;
        if (!same) {
            final int reply = layoutReply(width, end - top - dp(160), 2);
            over = reply == 0 ? 0 : reply + dp(18);
        }
        final LayoutParams params = (LayoutParams) poll.getLayoutParams();
        // A picture keeps some room, unless the answers need it.
        final int room = end - top - over, height = poll.fit(item, width, ground ? room : room - dp(170), room, same);
        int y = ground ? FeedCenter.top(headerEnd, bar, top, end, over + height) + over : end - height;
        if (same && ground) y = Math.max(top + over, Math.min(params.topMargin, end - height));
        params.width = width;
        params.leftMargin = dp(side);
        params.topMargin = y;
        ((LayoutParams) groundReply.getLayoutParams()).topMargin = y - over;
        content.requestLayout();
    }

    private static int columnWidth(int width, int side) {
        return Math.min(width - dp(side + COLUMN), dp(READING_WIDTH));
    }

    /**
     * The words of a text post, and the card {@code over} them, as one group in the middle. False when the headline runs
     * under the buttons.
     */
    private boolean layoutGround(FeedText.Split split, String text, int from, int to, boolean longRead, int headerEnd, int bar, int top, int end, int buttons, int over, String moreLabel, boolean narrow) {
        final int w = laidOutWidth, right = dp(narrow ? COLUMN : 24), width = w - dp(24) - right;
        final LayoutParams bigParams = (LayoutParams) big.getLayoutParams(), bodyParams = (LayoutParams) bigBody.getLayoutParams();
        int height = 0;
        boolean picture = false;
        big.setGravity(Gravity.START);
        if (split.hasHeadline()) {
            int size = FeedText.headlineSize(to - from, FeedStyle.headlineLargest());
            if (longRead) size = Math.min(size, FeedStyle.headlineLargest() + 4);
            final int emoji = split.hasBody() ? 0 : FeedText.emojiOnly(FeedText.style(text, item.entities, from, to, big.getPaint(), true));
            if (emoji > 0 && emoji <= 12) {
                // Nothing but emoji: they are the picture.
                picture = true;
                size = emoji <= 3 ? 88 : emoji <= 6 ? 64 : 48;
                big.setGravity(Gravity.CENTER);
            }
            CharSequence styled;
            int lineHeight;
            while (true) {
                big.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
                lineHeight = Math.round(size * 1.21f);
                styled = FeedText.style(text, item.entities, from, to, big.getPaint(), true);
                if (size <= 24 || FeedText.fits(styled, big.getPaint(), width, dp(lineHeight), to - from <= 64 ? 4 : longRead ? 4 : 7)) break;
                size -= 2;
            }
            set(big, styled, width, lineHeight, Math.max(2, (end - top - over) * 3 / 5 / dp(lineHeight)), null, false, true);
            height = heightOf(big, width);
        }
        final int head = height;
        if (split.hasBody()) {
            final int gap = split.hasHeadline() ? dp(16) : 0, length = split.bodyEnd - split.bodyStart;
            final int bodySize = FeedText.bodySize(length), bodyLine = Math.round(bodySize * 1.5f);
            bigBody.setTextSize(TypedValue.COMPLEX_UNIT_DIP, bodySize);
            final CharSequence styled = FeedText.paragraphs(FeedText.style(text, item.entities, split.bodyStart, split.bodyEnd, bigBody.getPaint(), false), bigBody.getPaint(), dp(bodyLine), dp(bodySize * 0.8f), dp(6));
            final int bodyWidth = columnWidth(w, 24);
            final int lines = Math.max(2, FeedText.linesWithin(styled, bigBody.getPaint(), bodyWidth, dp(bodyLine), end - top - over - head - gap));
            set(bigBody, styled, bodyWidth, bodyLine, lines, moreLabel, false, false);
            height += gap + heightOf(bigBody, bodyWidth);
            bodyParams.topMargin = head + gap;
        }
        // Of the words; the card stands over them.
        int y = FeedCenter.top(headerEnd, bar, top, end, over + height) + over;
        if (split.hasHeadline() && !narrow && y + head > buttons) {
            final Layout layout = big.getLayout();
            for (int i = 0; layout != null && i < layout.getLineCount(); i++) {
                if (y + layout.getLineBottom(i) <= buttons || layout.getLineRight(i) <= w - dp(24 + COLUMN)) continue;
                // A line of emoji keeps its size and moves up a little instead.
                if (!picture) return false;
                y = Math.max(top + over, buttons - head);
                break;
            }
        }
        ((LayoutParams) groundReply.getLayoutParams()).topMargin = y - over;
        bigParams.topMargin = y;
        bigParams.rightMargin = right;
        bodyParams.topMargin += y;
        return true;
    }

    private int columnHeight() {
        int visible = 0;
        for (int i = 0; i < column.getChildCount(); i++) {
            if (column.getChildAt(i).getVisibility() == VISIBLE) visible++;
        }
        return Math.max(0, visible * dp(64) - dp(8));
    }

    private static int heightOf(TextView view, int width) {
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }

    static void set(TextView view, CharSequence text, int width, int lineHeight, int maxLines, String more, boolean always, boolean balanced) {
        final float line = dp(lineHeight);
        final Paint.FontMetrics metrics = view.getPaint().getFontMetrics();
        view.setLineSpacing(Math.max(0, line - (metrics.descent - metrics.ascent)), 1f);
        view.setBreakStrategy(balanced ? Layout.BREAK_STRATEGY_BALANCED : Layout.BREAK_STRATEGY_SIMPLE);
        view.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        if (more != null) {
            text = FeedText.withMore(text, more, always, view.getPaint(), width, line, maxLines, FeedStyle.title());
            view.setMaxLines(Integer.MAX_VALUE);
            view.setEllipsize(null);
        } else {
            view.setMaxLines(maxLines);
            view.setEllipsize(TextUtils.TruncateAt.END);
        }
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? GONE : VISIBLE);
    }

    private void updateCounter() {
        final int count = item == null ? 0 : item.stops();
        rail.setVisibility(count > 1 ? VISIBLE : GONE);
        counter.setVisibility(count > 1 ? VISIBLE : GONE);
        if (count > 1) counter.setText(formatString(R.string.MaktubFeedAlbumCounter, item.shown + 1, count));
    }

    private void updateVideoViews() {
        final FeedItem.Media now = media.getCurrentMedia();
        final boolean isVideo = now != null && now.isVideo() && !now.spoiler;
        sensitive.setVisibility(now != null && now.spoiler ? VISIBLE : GONE);
        sound.setVisibility(isVideo ? VISIBLE : GONE);
        line.setVisibility(isVideo ? VISIBLE : GONE);
        if (!isVideo) offerPlay(false);
        updateSound();
        // The sound button and the album's counter share the corner.
        final boolean both = isVideo && counter.getVisibility() == VISIBLE;
        ((LayoutParams) counter.getLayoutParams()).topMargin = insetTop + dp(both ? 64 : 16);
        final int right = isVideo ? 80 : counter.getVisibility() == VISIBLE ? 80 : SIDE;
        ((LayoutParams) header.getLayoutParams()).rightMargin = dp(right);
    }

    /** The volume was turned up: whoever does that wants to hear the video. Music and calls keep the key to themselves. */
    void onVolumeUp() {
        if (sound.getVisibility() != VISIBLE || !delegate.isMuted() || FeedAudio.isBusy()) return;
        delegate.setMuted(false);
        updateSound();
    }

    private void updateSound() {
        final boolean muted = delegate.isMuted();
        media.video.setMuted(muted);
        sound.setImageDrawable(new FeedStyle.IconDrawable(muted ? FeedStyle.MUTED : FeedStyle.SOUND, FeedStyle.TEXT, false));
        sound.setContentDescription(getString(muted ? R.string.MaktubFeedSoundOn : R.string.MaktubFeedSoundOff));
    }

    @Override
    protected void onInsets() {
        updateMargins();
        updateVideoViews();
        layoutText(true);
    }

    /** What the words and the buttons leave free under them: the video's line, and an album's rail over it. */
    private int under() {
        return dp(item != null && item.stops() > 1 ? 30 : 22);
    }

    private void updateMargins() {
        final int top = insetTop + dp(8), base = insetBottom + under();
        ((LayoutParams) header.getLayoutParams()).topMargin = top;
        ((LayoutParams) sound.getLayoutParams()).topMargin = top;
        ((LayoutParams) segments.getLayoutParams()).topMargin = insetTop + dp(2);
        ((LayoutParams) bottom.getLayoutParams()).bottomMargin = base;
        ((LayoutParams) column.getLayoutParams()).bottomMargin = base;
        ((LayoutParams) line.getLayoutParams()).bottomMargin = insetBottom + dp(7);
        ((LayoutParams) rail.getLayoutParams()).bottomMargin = insetBottom + dp(16);
        // Level with the heart, which is the column's first button.
        ((LayoutParams) picker.getLayoutParams()).bottomMargin = base + columnHeight() - dp(56);
        content.requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int w = MeasureSpec.getSize(widthMeasureSpec), h = MeasureSpec.getSize(heightMeasureSpec);
        if (item != null && (w != laidOutWidth || h != laidOutHeight)) {
            setMeasuredDimension(w, h);
            layoutText(false);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    // MARK: discs

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // The words' own height decides how far up the picture darkens.
        final boolean hasPoll = item != null && item.poll != null, over = item != null && !item.isTextOnly() && (hasPoll || bottom.getMeasuredHeight() > 0);
        final View words = !hasPoll ? bottom : groundReply.getVisibility() == VISIBLE ? groundReply : poll;
        scrim.setCaption(over ? b - t - words.getTop() + dp(10) : 0);
        if (item == null || !item.hasAudio()) return;
        // The disc, its title and the caption are one group in the middle.
        final int w = r - l, h = b - t, bar = h - insetBottom, end = bar - under(), below = dp(24) + bottom.getMeasuredHeight();
        final int headerEnd = insetTop + dp(item.recommended ? 92 : 56), top = headerEnd + dp(20);
        final int size = FeedCenter.disc(headerEnd, bar, top, end, below, column.getTop() - dp(12), w - dp(2 * COLUMN), Math.min(dp(300), w - dp(72)), dp(96));
        final int y = FeedCenter.top(headerEnd, bar, top, end, size + below), x = (w - size) / 2;
        for (FeedDiscView disc : discs) {
            disc.measure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY));
            disc.layout(x, y, x + size, y + size);
        }
        bottom.layout(bottom.getLeft(), y + size + dp(24), bottom.getRight(), y + size + below);
        placeDiscs();
    }

    private void placeDiscs() {
        final int count = item == null ? 0 : item.audio.size(), first = (int) stop;
        for (int i = first; i <= first + 1; i++) {
            final FeedDiscView disc = discs[i % 2];
            final float offset = i - stop, away = Math.abs(offset);
            final boolean on = i < count && away < 1f;
            disc.setVisibility(on ? VISIBLE : GONE);
            if (!on) {
                disc.setShown(false);
                continue;
            }
            disc.bind(item.audio.get(i), (FeedMediaView.toneOf(item) + i) % 7);
            disc.setShown(active);
            disc.setTranslationX(offset * (LocaleController.isRTL ? -getWidth() : getWidth()));
            disc.setAlpha(Math.max(0f, 1f - away * 1.3f));
        }
        if (count == 0) return;
        boolean performers = false;
        for (FeedAudio audio : item.audio) performers |= !audio.performer.isEmpty();
        track.bind(item.audio.get(Math.min(count - 1, item.shown)), performers);
        track.setAlpha(Math.max(0f, 1f - 2f * Math.abs(item.shown - stop)));
    }

    private FeedAudio shownAudio() {
        return item != null && item.shown < item.audio.size() ? item.audio.get(item.shown) : null;
    }

    /** Starts the disc on screen, unless the user listens to something else or is in a call. */
    private void playAudio() {
        final FeedAudio audio = shownAudio();
        if (!active || audio == null || pausedByHand == item.shown || audio.isCurrent()) return;
        if (SharedConfig.isWaitingForPasscodeEnter) {
            postDelayed(autoplay, 500);
            return;
        }
        if (FeedAudio.isBusy()) return;
        if (FeedAudio.isOtherAppPlaying()) {
            // It may be the end of the last page's own sound: look again before giving up.
            if (attempts-- > 0) postDelayed(autoplay, 400);
            return;
        }
        audio.play();
    }

    private void stopAudio() {
        removeCallbacks(autoplay);
        final FeedAudio audio = shownAudio();
        if (audio != null) audio.stop();
    }

    private void onPlayer() {
        final FeedAudio audio = shownAudio();
        if (!active || audio == null || ending) return;
        if (audio.hasEnded()) {
            // The player is still in the middle of ending it, and could begin it again if the user likes repeats.
            ending = true;
            final FeedItem ended = item;
            final int index = item.shown;
            post(() -> {
                ending = false;
                audio.stop();
                if (active && item == ended && item.shown == index && index + 1 < item.audio.size()) delegate.onNextTrack(item, index + 1);
            });
        } else if (audio.isPlaying()) {
            pausedByHand = -1;
        } else if (audio.isOurs() && !audio.isLoading()) {
            pausedByHand = item.shown;
        }
    }

    // MARK: spoiler

    private boolean isSpoiler() {
        final FeedItem.Media now = media.getCurrentMedia();
        return now != null && now.spoiler;
    }

    private void reveal() {
        for (FeedItem.Media one : item.media) one.spoiler = false;
        final float at = stop;
        media.unbind();
        media.bind(item);
        media.setPosition(at);
        updateVideoViews();
        started = -1;
        onSettled();
    }

    // MARK: motion

    @Override
    void setStop(float at) {
        if (item == null || stop == at) return;
        stop = at;
        movedAt = SystemClock.uptimeMillis();
        if (item.shown != Math.round(at)) {
            // The next picture or disc starts only once the pager rests on it.
            stopAudio();
            started = pausedByHand = -1;
            item.shown = Math.round(at);
        }
        media.setPosition(at);
        rail.set(item.stops(), at);
        placeDiscs();
        updateCounter();
    }

    @Override
    void setOffset(float offset) {
        super.setOffset(offset);
        final float h = getHeight(), away = Math.min(1f, Math.abs(offset));
        if (this.away != away) movedAt = SystemClock.uptimeMillis();
        this.away = away;
        settleReply();
        final boolean still = FeedStyle.reducedMotion();
        // The picture lags behind its page, the words run a little ahead of it and fade.
        media.setTranslationY(still ? 0 : -offset * h * FeedMediaView.LAG);
        media.setScaleX(still ? 1f : 1f + away * 0.1f);
        media.setScaleY(still ? 1f : 1f + away * 0.1f);
        // The words and the buttons arrive one after another, the upper ones first, and leave in the same order:
        // nothing ever runs into its neighbour.
        final boolean leaves = offset < 0;
        lag(header, still ? 0 : offset, leaves ? 120 : 28);
        lag(groundReply, still ? 0 : offset, leaves ? 114 : 50);
        lag(big, still ? 0 : offset, leaves ? 108 : 72);
        lag(bigBody, still ? 0 : offset, leaves ? 72 : 132);
        lag(bottom, still ? 0 : offset, 84);
        lag(poll, still ? 0 : offset, leaves ? 96 : 84);
        for (int i = 0; i < column.getChildCount(); i++) lag(column.getChildAt(i), still ? 0 : offset, 48 + 26 * (leaves ? column.getChildCount() - 1 - i : i));
        // Gone from the screen: whatever was paused here plays by itself next time.
        if (away >= 1f) pausedByHand = -1;
        content.setAlpha(still ? 1f : Math.max(0f, 1f - away * 1.5f));
        play.setTranslationY(media.getTranslationY());
        if (away > 0.3f) closePicker();
    }

    private static void lag(View view, float offset, int distance) {
        view.setTranslationY(offset * dp(distance));
    }

    @Override
    void setActive(boolean active) {
        if (this.active == active) return;
        this.active = active;
        author.setSelected(active);
        placeDiscs();
        if (!active) poll.send();
        poll.setRunning(active && item != null && item.poll != null);
        if (active) {
            // The sound may have been turned on or off on another page.
            updateSound();
        } else {
            started = -1;
            stopAudio();
            media.video.pause();
            line.setBuffering(false);
            closePicker();
        }
    }

    @Override
    void onSettled() {
        if (!active || item == null || started == item.shown) return;
        started = item.shown;
        final FeedItem.Media now = media.getCurrentMedia();
        if (now != null && now.isVideo() && !now.spoiler) startVideo();
        attempts = 3;
        playAudio();
    }

    private void startVideo() {
        offerPlay(false);
        media.video.play();
        line.setBuffering(buffering);
    }

    private void offerPlay(boolean offer) {
        waitingForPlay = offer;
        play.setVisibility(offer ? VISIBLE : GONE);
    }

    // MARK: touch

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        gestures.onTouchEvent(event);
        return true;
    }

    /** Hold the heart, slide to a reaction, let go. */
    private boolean onReactTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                holding = false;
                postDelayed(hold, 350);
                react.setPressed(true);
                react.getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (holding) picker.hover(event.getRawX(), event.getRawY());
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                react.setPressed(false);
                if (holding) {
                    picker.release();
                } else if (event.getX() >= 0 && event.getY() >= 0 && event.getX() <= react.getWidth() && event.getY() <= react.getHeight()) {
                    react.performClick();
                }
                holding = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                react.setPressed(false);
                holding = false;
                return true;
        }
        return true;
    }

    private void toggleHeart() {
        if (item == null) return;
        if (picker.isOpen()) {
            closePicker();
            return;
        }
        if (item.myReaction != null) {
            sendReaction(item.myReaction);
            return;
        }
        final List<String> allowed = delegate.allowedReactions(item);
        if (allowed != null && !contains(allowed, "❤")) openPicker();
        else sendReaction("❤");
    }

    private void sendReaction(String emoji) {
        final boolean heart = FeedStyle.sameEmoji(emoji, "❤") && !FeedStyle.sameEmoji(item.myReaction, "❤");
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        delegate.onReact(item, emoji);
        if (heart) burst.burst(getWidth() / 2f, getHeight() * 0.44f);
    }

    void openPicker() {
        if (item == null || picker.isOpen()) return;
        List<String> allowed = delegate.allowedReactions(item);
        if (allowed == null) {
            allowed = new ArrayList<>();
            for (String[] quick : FeedStyle.QUICK) allowed.add(quick[0]);
        }
        if (allowed.isEmpty()) return;
        react.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        picker.show(allowed, item.myReaction);
    }

    void setCommentsLoading(boolean loading) {
        comments.setLoading(loading);
    }

    boolean isPickerOpen() {
        return picker.isOpen();
    }

    void closePicker() {
        picker.hide();
    }

    // MARK: pieces

    /** The design's two gradients that keep white text readable over any picture. */
    private static final class Scrim extends View {
        private final Paint top = new Paint(), bottom = new Paint();
        private float strength = 1f;
        private int caption = -1;

        Scrim(Context context) {
            super(context);
        }

        void setStrength(float strength) {
            if (this.strength == strength) return;
            this.strength = strength;
            invalidate();
        }

        /** The caption's height from the bottom of the page; 0 when no words lie over a picture. */
        void setCaption(int caption) {
            if (this.caption == caption) return;
            this.caption = caption;
            shade(getHeight());
            invalidate();
        }

        private void shade(int h) {
            if (h == 0) return;
            if (caption <= 0) {
                bottom.setShader(new LinearGradient(0, h, 0, 0, new int[] {0xE0060A12, 0xB8060A12, 0x57060A12, 0x00060A12}, new float[] {0f, 0.24f, 0.4f, 0.56f}, Shader.TileMode.CLAMP));
                return;
            }
            final FeedShade shade = new FeedShade(h, caption, dp(150));
            final int[] colors = new int[shade.alpha.length];
            for (int i = 0; i < colors.length; i++) colors[i] = Math.round(255 * shade.alpha[i]) << 24 | 0x060A12;
            bottom.setShader(new LinearGradient(0, h, 0, 0, colors, shade.at, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            shade(h);
            top.setShader(new LinearGradient(0, 0, 0, h, new int[] {0xB8060A12, 0x80060A12, 0x00060A12}, new float[] {0f, 0.11f, 0.24f}, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            bottom.setAlpha((int) (255 * strength));
            top.setAlpha((int) (255 * strength));
            canvas.drawRect(0, 0, getWidth(), getHeight(), bottom);
            canvas.drawRect(0, 0, getWidth(), getHeight(), top);
        }
    }

    /** The video's progress; while it buffers the line breathes. */
    private static final class VideoLine extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private float progress;
        private boolean buffering;

        VideoLine(Context context) {
            super(context);
        }

        void set(float progress) {
            this.progress = progress;
            invalidate();
        }

        void setBuffering(boolean buffering) {
            this.buffering = buffering;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float r = getHeight() / 2f;
            final float wave = buffering ? 0.5f + 0.5f * (float) Math.sin(SystemClock.uptimeMillis() / 260d) : 0f;
            rect.set(0, 0, getWidth(), getHeight());
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha((int) (82 + 90 * wave));
            canvas.drawRoundRect(rect, r, r, paint);
            rect.right = getWidth() * progress;
            paint.setAlpha(255);
            canvas.drawRoundRect(rect, r, r, paint);
            if (buffering) postInvalidateOnAnimation();
        }
    }

    /** How many stories the person has and which one this is. */
    private static final class Segments extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int count, index;

        Segments(Context context) {
            super(context);
        }

        void set(int count, int index) {
            this.count = Math.min(count, 40);
            this.index = index;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (count <= 0) return;
            final float gap = count > 20 ? dp(2) : dp(4), width = (getWidth() - gap * (count - 1)) / count;
            for (int i = 0; i < count; i++) {
                rect.set(i * (width + gap), 0, i * (width + gap) + width, getHeight());
                paint.setColor(i <= index ? 0xFFFFFFFF : 0x59FFFFFF);
                canvas.drawRoundRect(rect, getHeight() / 2f, getHeight() / 2f, paint);
            }
        }
    }

    /** Where the page is in its album: a dash for each picture, in the order they lie. */
    private static final class Rail extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int count;
        private float at;

        Rail(Context context) {
            super(context);
        }

        void set(int count, float at) {
            this.count = count;
            this.at = at;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (count < 2) return;
            final float r = getHeight() / 2f, gap = dp(count > 20 ? 2 : 4), length = Math.min(dp(20), (getWidth() - gap * (count - 1)) / count);
            final float left = (getWidth() - length * count - gap * (count - 1)) / 2f;
            for (int i = 0; i < count; i++) {
                final float x = left + (LocaleController.isRTL ? count - 1 - i : i) * (length + gap), near = Math.max(0f, 1f - Math.abs(i - at));
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha((int) (0x59 + (0xFF - 0x59) * near));
                paint.setShadowLayer(dp(1), 0, 0, 0x40000000);
                canvas.drawRoundRect(x, 0, x + length, getHeight(), r, r, paint);
            }
        }
    }

    private static final class PlayBadge extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PlayBadge(Context context) {
            super(context);
            setBackground(FeedStyle.glass(36));
            setVisibility(GONE);
            setContentDescription(getString(R.string.MaktubFeedPlay));
        }

        boolean contains(float x, float y) {
            return getVisibility() == VISIBLE && x >= -dp(16) && y >= -dp(16) && x <= getWidth() + dp(16) && y <= getHeight() + dp(16);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            FeedStyle.drawIcon(canvas, FeedStyle.PLAY, dp(20), dp(20), dp(32), 0xFFFFFFFF, true, 1.6f, paint);
        }
    }
}
