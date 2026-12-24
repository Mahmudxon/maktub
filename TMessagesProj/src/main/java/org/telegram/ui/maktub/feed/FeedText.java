package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.LineHeightSpan;
import android.text.style.ReplacementSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;

import org.telegram.messenger.Emoji;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Splits a post into a headline and a body and styles both for a dark, full-screen page. */
final class FeedText {

    private static final int HEADLINE_MAX = 110;
    private static final int LINK_COLOR = 0xFFBBD6FF;

    /** Offsets in the post's text. An empty headline or body has equal offsets. */
    static final class Split {
        int headStart, headEnd, bodyStart, bodyEnd;

        boolean hasHeadline() {
            return headEnd > headStart;
        }

        boolean hasBody() {
            return bodyEnd > bodyStart;
        }
    }

    /**
     * The headline is the first paragraph when it is short, else the first sentence when that is short, else nothing.
     * {@code textPage}: the post is only text, and a short one is all headline.
     */
    static Split split(String text, boolean textPage) {
        final Split split = new Split();
        if (text == null) return split;
        int start = 0, end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) start++;
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        split.headStart = split.headEnd = start;
        split.bodyStart = start;
        split.bodyEnd = end;
        if (start == end) return split;

        int line = text.indexOf('\n', start);
        if (line < 0 || line > end) line = end;
        int head = -1;
        if (startsWithItem(text.substring(start, line))) {
            head = -1;
        } else if (line - start <= HEADLINE_MAX) {
            head = line;
        } else {
            final int sentence = sentenceEnd(text, start, Math.min(line, start + HEADLINE_MAX));
            if (sentence > start + 12) head = sentence;
        }
        if (textPage && end - start <= 160 && text.indexOf('\n', start) < 0) head = end;
        // One short line under a picture is a caption, not a headline without a body.
        if (!textPage && head == end && end - start > 60) head = -1;
        if (head < 0) return split;
        split.headEnd = head;
        while (split.headEnd > start && Character.isWhitespace(text.charAt(split.headEnd - 1))) split.headEnd--;
        while (head < end && Character.isWhitespace(text.charAt(head))) head++;
        split.bodyStart = head;
        return split;
    }

    private static int sentenceEnd(String text, int start, int limit) {
        for (int i = start; i < limit; i++) {
            final char c = text.charAt(i);
            if ((c == '.' || c == '!' || c == '?' || c == '…') && (i + 1 >= text.length() || Character.isWhitespace(text.charAt(i + 1)))) {
                return i + 1;
            }
        }
        return -1;
    }

    /** Type size in dp a text page's headline starts from: the shorter, the bigger. It gets smaller until it fits. */
    static int headlineSize(int length, int largest) {
        if (length <= 18) return largest + 18;
        if (length <= 36) return largest + 8;
        if (length <= 64) return largest;
        if (length <= 100) return largest - 4;
        if (length <= 160) return largest - 8;
        return largest - 12;
    }

    /** Type size in dp of the body on a text page. */
    static int bodySize(int length) {
        return length <= 260 ? 20 : length <= 520 ? 18 : 17;
    }

    /** At most {@code maxLines} lines, and no word broken in the middle. */
    static boolean fits(CharSequence text, TextPaint paint, int width, float lineHeight, int maxLines) {
        final StaticLayout layout = layout(text, paint, width, lineHeight, true);
        if (layout.getLineCount() > maxLines) return false;
        for (int i = 1; i < layout.getLineCount(); i++) {
            final int start = layout.getLineStart(i);
            if (start > 0 && start < text.length() && Character.isLetterOrDigit(text.charAt(start - 1)) && Character.isLetterOrDigit(text.charAt(start))) return false;
        }
        return true;
    }

    /** How many emoji the text is made of, or 0 when there is anything else in it. */
    static int emojiOnly(CharSequence styled) {
        if (!(styled instanceof Spanned)) return 0;
        final Spanned text = (Spanned) styled;
        int count = 0;
        for (int i = 0; i < text.length(); ) {
            if (Character.isWhitespace(text.charAt(i))) {
                i++;
                continue;
            }
            final ReplacementSpan[] spans = text.getSpans(i, i + 1, ReplacementSpan.class);
            if (spans.length == 0) return 0;
            count++;
            i = Math.max(i + 1, text.getSpanEnd(spans[0]));
        }
        return count;
    }

    // MARK: paragraphs and lists

    private static final Pattern BULLET = Pattern.compile("^[ \\t]*[•●○◦▪▫■□·‣➤►▶→✓✔✅☑][\\uFE0F]?[ \\t]+");
    private static final Pattern COUNTED = Pattern.compile("^[ \\t]*(?:[-–—*]|\\d{1,2}[.)]|\\d\\uFE0F?\\u20E3)[ \\t]*(?=\\S)");

    /** Where the words of a list item start, or 0. Emoji in front of a line count as its bullet. */
    private static int marker(Spanned text, int start, int end) {
        final CharSequence line = text.subSequence(start, end);
        Matcher matcher = BULLET.matcher(line);
        if (matcher.find()) return matcher.end();
        matcher = COUNTED.matcher(line);
        if (matcher.find() && (matcher.end() >= line.length() || Character.isWhitespace(line.charAt(matcher.end() - 1)) || line.charAt(matcher.end() - 1) == '\u20E3')) return matcher.end();
        final ReplacementSpan[] spans = end > start ? text.getSpans(start, start + 1, ReplacementSpan.class) : new ReplacementSpan[0];
        if (spans.length > 0) {
            int at = text.getSpanEnd(spans[0]) - start;
            final int from = at;
            while (at < line.length() && line.charAt(at) == ' ') at++;
            if (at > from && at < line.length()) return at;
        }
        return 0;
    }

    private static boolean isBullet(Spanned text, int start, int end) {
        return BULLET.matcher(text.subSequence(start, end)).find();
    }

    /** The post opens with a list, so its first line is no headline. */
    static boolean startsWithItem(CharSequence line) {
        return BULLET.matcher(line).find() || COUNTED.matcher(line).find() && Character.isDigit(line.charAt(0));
    }

    /**
     * Sets a body like a page of a book: an empty line between paragraphs becomes a gap of {@code gap} pixels, and the
     * lines of a list item hang under its words, not under the bullet.
     */
    static CharSequence paragraphs(CharSequence source, TextPaint paint, float lineHeight, int gap, int itemGap) {
        final SpannableStringBuilder text = new SpannableStringBuilder(source);
        // One empty line is enough anywhere.
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != '\n') continue;
            int to = i + 1, breaks = 1;
            for (int j = i + 1; j < text.length() && Character.isWhitespace(text.charAt(j)); j++) {
                if (text.charAt(j) == '\n') {
                    breaks++;
                    to = j + 1;
                }
            }
            if (breaks > 1) {
                if (to - i > 2) text.replace(i, to, "\n\n");
                i++;
            }
        }
        final Paint.FontMetrics metrics = paint.getFontMetrics();
        final int extra = Math.round(Math.max(0, lineHeight - (metrics.descent - metrics.ascent)));
        boolean previous = false;
        for (int start = 0; start < text.length(); ) {
            int end = TextUtils.indexOf(text, '\n', start);
            if (end < 0) end = text.length();
            if (end == start) {
                set(text, new EmptyLine(Math.max(1, gap - extra)), start, start + 1);
                start++;
                continue;
            }
            final int words = marker(text, start, end);
            // A dash, a number or an emoji makes a list only together with another one.
            int next = end + 1;
            while (next < text.length() && text.charAt(next) == '\n') next++;
            int nextEnd = next < text.length() ? TextUtils.indexOf(text, '\n', next) : -1;
            if (nextEnd < 0) nextEnd = text.length();
            final boolean followed = words > 0 && next < text.length() && marker(text, next, nextEnd) > 0;
            final boolean item = words > 0 && (previous || followed || isBullet(text, start, end));
            final int paragraphEnd = Math.min(text.length(), end + 1);
            if (item) {
                final int indent = (int) Math.ceil(Layout.getDesiredWidth(text, start, start + words, paint));
                set(text, new LeadingMarginSpan.Standard(0, indent), start, paragraphEnd);
                if (followed && next == end + 1) set(text, new GapBelow(itemGap), start, paragraphEnd);
            }
            previous = item;
            start = end + 1;
        }
        return text;
    }

    /** A caption's few lines have no room for empty ones. */
    static CharSequence flat(CharSequence source) {
        final SpannableStringBuilder text = new SpannableStringBuilder(source);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != '\n') continue;
            int to = i + 1;
            while (to < text.length() && Character.isWhitespace(text.charAt(to))) to++;
            text.replace(i, to, " ");
        }
        return text;
    }

    private static final class EmptyLine implements LineHeightSpan {
        private final int height;

        EmptyLine(int height) {
            this.height = height;
        }

        @Override
        public void chooseHeight(CharSequence text, int start, int end, int spanStart, int lineHeight, Paint.FontMetricsInt metrics) {
            metrics.top = metrics.ascent = -height;
            metrics.bottom = metrics.descent = 0;
        }
    }

    /** Room under the last line of a paragraph. */
    private static final class GapBelow implements LineHeightSpan {
        private final int gap;

        GapBelow(int gap) {
            this.gap = gap;
        }

        @Override
        public void chooseHeight(CharSequence text, int start, int end, int spanStart, int lineHeight, Paint.FontMetricsInt metrics) {
            if (!(text instanceof Spanned) || end < ((Spanned) text).getSpanEnd(this)) return;
            metrics.descent += gap;
            metrics.bottom += gap;
        }
    }

    /** Lines of the laid out text that end within {@code height}. */
    static int linesWithin(CharSequence text, TextPaint paint, int width, float lineHeight, int height) {
        final StaticLayout layout = layout(text, paint, width, lineHeight, false);
        int lines = 0;
        while (lines < layout.getLineCount() && layout.getLineBottom(lines) <= height) lines++;
        // Not a heading or an empty line alone at the end.
        while (lines > 1 && lines < layout.getLineCount() && TextUtils.getTrimmedLength(text.subSequence(layout.getLineStart(lines - 1), layout.getLineEnd(lines - 1))) == 0) lines--;
        return lines;
    }

    /**
     * The part of the post between two offsets with its entities. Links are coloured, not clickable: a tap on a page
     * opens the post. A spoiler stays hidden here; the channel itself shows it.
     */
    static CharSequence style(String text, ArrayList<TLRPC.MessageEntity> entities, int start, int end, TextPaint paint, boolean headline) {
        if (text == null || end <= start) return "";
        final SpannableStringBuilder full = new SpannableStringBuilder(text);
        if (entities != null) {
            for (int i = 0; i < entities.size(); i++) {
                final TLRPC.MessageEntity entity = entities.get(i);
                final int from = Math.max(0, entity.offset), to = Math.min(full.length(), entity.offset + entity.length);
                if (to <= from) continue;
                if (entity instanceof TLRPC.TL_messageEntitySpoiler) {
                    for (int j = from; j < to; j++) {
                        if (!Character.isWhitespace(full.charAt(j))) full.replace(j, j + 1, "░");
                    }
                } else if (entity instanceof TLRPC.TL_messageEntityItalic) {
                    set(full, new StyleSpan(Typeface.ITALIC), from, to);
                } else if (entity instanceof TLRPC.TL_messageEntityStrike) {
                    set(full, new StrikethroughSpan(), from, to);
                } else if (headline) {
                    continue;
                } else if (entity instanceof TLRPC.TL_messageEntityBold) {
                    set(full, new StyleSpan(Typeface.BOLD), from, to);
                } else if (entity instanceof TLRPC.TL_messageEntityUnderline) {
                    set(full, new UnderlineSpan(), from, to);
                } else if (entity instanceof TLRPC.TL_messageEntityCode || entity instanceof TLRPC.TL_messageEntityPre) {
                    set(full, new TypefaceSpan("monospace"), from, to);
                } else if (entity instanceof TLRPC.TL_messageEntityBlockquote) {
                    set(full, new QuoteBar(), from, to);
                } else if (entity instanceof TLRPC.TL_messageEntityUrl || entity instanceof TLRPC.TL_messageEntityTextUrl
                    || entity instanceof TLRPC.TL_messageEntityMention || entity instanceof TLRPC.TL_messageEntityMentionName
                    || entity instanceof TLRPC.TL_messageEntityHashtag || entity instanceof TLRPC.TL_messageEntityCashtag
                    || entity instanceof TLRPC.TL_messageEntityEmail || entity instanceof TLRPC.TL_messageEntityPhone
                    || entity instanceof TLRPC.TL_messageEntityBotCommand) {
                    set(full, new ForegroundColorSpan(LINK_COLOR), from, to);
                }
            }
        }
        final Paint.FontMetricsInt metrics = paint.getFontMetricsInt();
        CharSequence result = levelEmoji(Emoji.replaceEmoji(full, metrics, false), metrics);
        if (entities != null && result.length() == text.length()) {
            result = MessageObject.replaceAnimatedEmoji(result, entities, metrics);
        }
        return result.subSequence(start, Math.min(end, result.length()));
    }

    /** An emoji hangs from the bottom of its line; with the lines set apart that is below the words. Puts it back on them. */
    static CharSequence levelEmoji(CharSequence source, Paint.FontMetricsInt metrics) {
        if (!(source instanceof Spannable)) return source;
        final Spannable text = (Spannable) source;
        for (Emoji.EmojiSpan span : text.getSpans(0, text.length(), Emoji.EmojiSpan.class)) {
            final int start = text.getSpanStart(span), end = text.getSpanEnd(span), flags = text.getSpanFlags(span);
            final Emoji.EmojiSpan level = new LevelEmoji(span, metrics);
            text.removeSpan(span);
            text.setSpan(level, start, end, flags);
        }
        return text;
    }

    private static final class LevelEmoji extends Emoji.EmojiSpan {
        LevelEmoji(Emoji.EmojiSpan span, Paint.FontMetricsInt metrics) {
            super(span.getDrawable(), span.getVerticalAlignment(), metrics);
            emoji = span.emoji;
            scale = span.scale;
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            super.draw(canvas, text, start, end, x, top, y, Math.min(bottom, y + fontMetrics.descent), paint);
        }
    }

    private static void set(Spannable text, Object span, int start, int end) {
        text.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    static StaticLayout layout(CharSequence text, TextPaint paint, int width, float lineHeight, boolean balanced) {
        final Paint.FontMetrics metrics = paint.getFontMetrics();
        final float natural = metrics.descent - metrics.ascent;
        final StaticLayout.Builder builder = StaticLayout.Builder.obtain(text, 0, text.length(), paint, Math.max(1, width))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(Math.max(0, lineHeight - natural), 1f)
            .setBreakStrategy(balanced ? Layout.BREAK_STRATEGY_BALANCED : Layout.BREAK_STRATEGY_SIMPLE)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        return builder.build();
    }

    /** Cuts the text so that it and the bold {@code more} label take at most {@code maxLines}; {@code always} adds the label to whole text too. */
    static CharSequence withMore(CharSequence text, String more, boolean always, TextPaint paint, int width, float lineHeight, int maxLines, Typeface bold) {
        if (TextUtils.isEmpty(text) || maxLines <= 0) return "";
        final StaticLayout whole = layout(text, paint, width, lineHeight, false);
        final boolean cut = whole.getLineCount() > maxLines;
        if (!cut && !always) return text;
        int end = cut ? whole.getLineEnd(maxLines - 1) : text.length();
        while (true) {
            while (end > 0 && (Character.isWhitespace(text.charAt(end - 1)) || cut && ".,;:…".indexOf(text.charAt(end - 1)) >= 0)) end--;
            final SpannableStringBuilder result = new SpannableStringBuilder(text.subSequence(0, end));
            if (cut) result.append('…');
            result.append(' ');
            final int from = result.length();
            result.append(more.replace(' ', '\u00A0'));
            result.setSpan(new BoldSpan(bold), from, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            result.setSpan(new ForegroundColorSpan(0xFFFFFFFF), from, result.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (end <= 0 || layout(result, paint, width, lineHeight, false).getLineCount() <= maxLines) return result;
            // Back to the previous word; a word longer than a line loses a character at a time.
            int previous = end - 1;
            while (previous > 0 && !Character.isWhitespace(text.charAt(previous - 1))) previous--;
            end = previous > 0 && end - previous < 40 ? previous : end - 1;
            if (end > 0 && Character.isLowSurrogate(text.charAt(end))) end--;
        }
    }

    static final class BoldSpan extends android.text.style.MetricAffectingSpan {
        private final Typeface typeface;

        BoldSpan(Typeface typeface) {
            this.typeface = typeface;
        }

        @Override
        public void updateMeasureState(TextPaint paint) {
            paint.setTypeface(typeface);
        }

        @Override
        public void updateDrawState(TextPaint paint) {
            paint.setTypeface(typeface);
        }
    }

    /** A quote on a page: a white bar and an indent. */
    static final class QuoteBar implements LeadingMarginSpan {
        @Override
        public int getLeadingMargin(boolean first) {
            return dp(13);
        }

        @Override
        public void drawLeadingMargin(Canvas canvas, Paint paint, int x, int dir, int top, int baseline, int bottom, CharSequence text, int start, int end, boolean first, Layout layout) {
            final int color = paint.getColor();
            final Paint.Style style = paint.getStyle();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xB3FFFFFF);
            canvas.drawRect(dir > 0 ? x : x - dp(3), top, dir > 0 ? x + dp(3) : x, bottom, paint);
            paint.setColor(color);
            paint.setStyle(style);
        }
    }

    private FeedText() {}
}
