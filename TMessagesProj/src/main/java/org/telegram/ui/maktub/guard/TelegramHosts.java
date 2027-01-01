package org.telegram.ui.maktub.guard;

import java.util.Locale;

/** Which web pages belong to Telegram itself. Compares whole host names, so that telegram.org.vote.uz is a stranger. */
public final class TelegramHosts {

    // telegra.ph is absent on purpose: anybody writes there
    private static final String[] OWN = {"telegram.org", "telegram.me", "telegram.dog", "t.me"};

    private TelegramHosts() {
    }

    /** Nothing is loaded yet: neither ours nor a stranger's. */
    public static boolean isBlank(String url) {
        return url == null || url.trim().isEmpty() || url.trim().toLowerCase(Locale.ROOT).startsWith("about:");
    }

    /** The address of a page, or of the page that has opened it while it has none of its own. */
    public static String pageOr(String url, String opener) {
        return isBlank(url) ? opener : url;
    }

    /** A link to a web page that is not Telegram's. */
    public static boolean isStrangerLink(String url) {
        final String start = url == null ? "" : url.trim().toLowerCase(Locale.ROOT);
        return (start.startsWith("http://") || start.startsWith("https://")) && !isOwn(url);
    }

    /** True for an https page of Telegram. Anything unusual in the address makes it a stranger. */
    public static boolean isOwn(String url) {
        final String host = host(url);
        if (host == null || !url.trim().toLowerCase(Locale.ROOT).startsWith("https://")) {
            return false;
        }
        for (String own : OWN) {
            if (host.equals(own) || host.endsWith("." + own)) {
                return true;
            }
        }
        return false;
    }

    /** The host of an http(s) address, null when there is none or it is written in an odd way. */
    public static String host(String url) {
        if (url == null) {
            return null;
        }
        final String address = url.trim().toLowerCase(Locale.ROOT);
        final int start = address.startsWith("https://") ? 8 : address.startsWith("http://") ? 7 : -1;
        if (start < 0) {
            return null;
        }
        int end = start;
        while (end < address.length() && "/?#\\".indexOf(address.charAt(end)) < 0) {
            end++;
        }
        String host = address.substring(start, end);
        final int port = host.indexOf(':');
        if (port >= 0) {
            for (int i = port + 1; i < host.length(); i++) {
                if (host.charAt(i) < '0' || host.charAt(i) > '9') {
                    return null;
                }
            }
            host = host.substring(0, port);
        }
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty() || host.startsWith(".") || host.contains("..")) {
            return null;
        }
        for (int i = 0; i < host.length(); i++) {
            final char c = host.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '.')) {
                return null; // user@host, letters of other alphabets
            }
        }
        return host;
    }
}
