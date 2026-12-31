package org.telegram.ui.maktub.guard;

import java.util.regex.Pattern;

/**
 * Finds the login code in a text of Telegram's service account. The text comes in the language of the account, so no word
 * of it is looked at: only the shape. "Login code: 12345. Do not give…" is five or six digits right after a colon, alone
 * on a line or marked by an entity, in the first paragraph. The code of my.telegram.org is letters and digits on a line
 * of their own under a line that ends with a colon. Notices about a login carry a time or an IP address, a code never does.
 */
public final class LoginCode {

    private static final Pattern NOTICE = Pattern.compile("(?<!\\d)\\d{1,2}:\\d{2}(?!\\d)|(?<![\\d.])\\d{1,3}(?:\\.\\d{1,3}){3}(?![\\d.])");
    private static final String DASHES = "-\u2010\u2011\u2012\u2013";
    /** Direction marks and quotes that may stand around the code. */
    private static final String WRAPPERS = "\u200e\u200f\u061c\u202a\u202b\u202c\u202d\u202e\u2066\u2067\u2068\u2069\u200b\ufeff\"'`«»“”„‘’*";
    private static final String COLONS = ":\uff1a\ufe55\u055d\u1361";
    private static final String STOPS = ".!?,;\u3002\uff01\uff0c\uff1b\uff0e\uff61\u06d4\u061f\u060c\u061b\u0589\u0964\u1362\u2014\u2026";

    private LoginCode() {
    }

    /**
     * @param marks starts and ends of the parts marked as code or bold: start, end, start, end...
     * @param links whether the text has links or buttons; a message with a code in the middle of a sentence has none
     * @return start and end of the code, null when this is no message with a code
     */
    public static int[] find(String text, int[] marks, boolean links) {
        if (text == null || text.isEmpty() || NOTICE.matcher(ascii(text)).find()) {
            return null;
        }
        int[] weak = null;
        int weakCount = 0;
        final int paragraph = firstParagraph(text);
        for (int i = 0; i < text.length(); i++) {
            if (!isDigit(text.charAt(i))) {
                continue;
            }
            final int start = i;
            int digits = 0, dashes = 0, dashAt = -1;
            while (i < text.length()) {
                final char c = text.charAt(i);
                if (isDigit(c)) {
                    digits++;
                } else if (DASHES.indexOf(c) >= 0 && i + 1 < text.length() && isDigit(text.charAt(i + 1))) {
                    dashes++;
                    dashAt = digits;
                } else {
                    break;
                }
                i++;
            }
            final int end = i;
            if (digits < 5 || digits > 6 || dashes > 1 || dashes == 1 && (dashAt < 2 || digits - dashAt < 2) || !isAlone(text, start, end)) {
                continue;
            }
            final boolean marked = isMarked(marks, start, end);
            final int before = skipBack(text, start), after = skipForward(text, end);
            final boolean lineStart = before < 0 || text.charAt(before) == '\n';
            final boolean lineEnd = after >= text.length() || text.charAt(after) == '\n';
            final boolean stops = lineEnd || STOPS.indexOf(text.charAt(after)) >= 0;
            if (!stops) {
                continue;
            }
            if (marked || lineStart && lineEnd || start < paragraph && (lineStart || COLONS.indexOf(text.charAt(before)) >= 0)) {
                return new int[]{start, end};
            }
            if (digits == 5 && !links && isFirstSentence(text, start) && !ascii(text.substring(start, end)).endsWith("000")) {
                weak = new int[]{start, end};
                weakCount++;
            }
        }
        if (weakCount == 1) {
            return weak;
        }
        return findWebCode(text);
    }

    /** Whether a piece of the message gives the code away. */
    public static boolean isGivenAway(String text, int[] code, String piece) {
        if (text == null || code == null || piece == null) {
            return false;
        }
        final String secret = plain(text.substring(code[0], code[1])), part = plain(piece);
        // four digits out of five are a code too
        return !part.isEmpty() && (part.contains(secret) || part.length() >= secret.length() - 1 && secret.contains(part));
    }

    private static int[] findWebCode(String text) {
        boolean afterColon = false;
        for (int start = 0; start <= text.length(); ) {
            int end = text.indexOf('\n', start);
            if (end < 0) {
                end = text.length();
            }
            int from = start, to = end;
            while (from < to && isSpace(text.charAt(from))) from++;
            while (to > from && isSpace(text.charAt(to - 1))) to--;
            if (from < to) {
                if (afterColon && isWebCode(text, from, to)) {
                    return new int[]{from, to};
                }
                afterColon = COLONS.indexOf(text.charAt(to - 1)) >= 0;
            }
            start = end + 1;
        }
        return null;
    }

    private static boolean isWebCode(String text, int from, int to) {
        if (to - from < 8 || to - from > 16) {
            return false;
        }
        boolean lower = false, upper = false, digit = false;
        for (int i = from; i < to; i++) {
            final char c = text.charAt(i);
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper |= i > from; // a capital at the start is an ordinary word
            } else if (c != '-' && c != '_') {
                return false;
            }
        }
        return lower && upper || digit && (lower || upper);
    }

    /** Not a part of a word, a link, a price, a version, a phone number or a build number in brackets. */
    private static boolean isAlone(String text, int start, int end) {
        if (start > 0) {
            final char c = text.charAt(start - 1);
            if (isWordLetter(c) || isMoney(c) || ".,/+#(@_=&%~\u2212".indexOf(c) >= 0 || DASHES.indexOf(c) >= 0) {
                return false;
            }
        }
        if (end < text.length()) {
            final char c = text.charAt(end);
            if (isWordLetter(c) || isMoney(c) || "/)%_=&@°".indexOf(c) >= 0 || DASHES.indexOf(c) >= 0) {
                return false;
            }
            return ".,:".indexOf(c) < 0 || end + 1 >= text.length() || !isDigit(text.charAt(end + 1));
        }
        return true;
    }

    /** Languages without spaces write the code right next to a word. */
    private static boolean isWordLetter(char c) {
        if (!Character.isLetter(c) || Character.isIdeographic(c)) {
            return false;
        }
        final Character.UnicodeScript script = Character.UnicodeScript.of(c);
        return script != Character.UnicodeScript.HANGUL && script != Character.UnicodeScript.HIRAGANA && script != Character.UnicodeScript.KATAKANA
            && script != Character.UnicodeScript.THAI && script != Character.UnicodeScript.LAO && script != Character.UnicodeScript.KHMER
            && script != Character.UnicodeScript.MYANMAR;
    }

    private static boolean isMoney(char c) {
        return Character.getType(c) == Character.CURRENCY_SYMBOL;
    }

    private static boolean isDigit(char c) {
        return Character.isDigit(c);
    }

    private static boolean isSpace(char c) {
        return c != '\n' && (Character.isWhitespace(c) || Character.isSpaceChar(c) || WRAPPERS.indexOf(c) >= 0);
    }

    private static int skipBack(String text, int start) {
        int i = start - 1;
        while (i >= 0 && isSpace(text.charAt(i))) i--;
        return i;
    }

    private static int skipForward(String text, int end) {
        int i = end;
        while (i < text.length() && isSpace(text.charAt(i))) i++;
        return i;
    }

    private static boolean isMarked(int[] marks, int start, int end) {
        for (int i = 0; marks != null && i + 1 < marks.length; i += 2) {
            // the mark may take in the full stop
            if (marks[i] <= start && marks[i + 1] >= end && marks[i] >= start - 1 && marks[i + 1] <= end + 1) {
                return true;
            }
        }
        return false;
    }

    private static int firstParagraph(String text) {
        int from = 0;
        while (from < text.length() && (text.charAt(from) == '\n' || isSpace(text.charAt(from)))) from++;
        final int end = text.indexOf("\n\n", from);
        return end < 0 ? text.length() : end;
    }

    private static boolean isFirstSentence(String text, int start) {
        for (int i = 0; i < start; i++) {
            final char c = text.charAt(i);
            if (c == '\n' || c != ',' && c != '\u060c' && c != '\uff0c' && STOPS.indexOf(c) >= 0) {
                return false;
            }
        }
        return true;
    }

    /** The same text with the digits of any alphabet as 0-9. */
    private static String ascii(String text) {
        final StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            result.append(isDigit(c) ? (char) ('0' + Character.digit(c, 10)) : c);
        }
        return result.toString();
    }

    private static String plain(String text) {
        final String ascii = ascii(text);
        final StringBuilder result = new StringBuilder(ascii.length());
        for (int i = 0; i < ascii.length(); i++) {
            if (Character.isLetterOrDigit(ascii.charAt(i))) {
                result.append(ascii.charAt(i));
            }
        }
        return result.toString();
    }
}
