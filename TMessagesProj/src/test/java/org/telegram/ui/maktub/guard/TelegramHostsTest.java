package org.telegram.ui.maktub.guard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TelegramHostsTest {

    @Test
    public void pagesOfTelegram() {
        for (String url : new String[]{
            "https://telegram.org", "https://web.telegram.org/k/#@durov", "https://my.telegram.org/auth", "https://core.telegram.org/api",
            "https://t.me/durov", "https://durov.t.me", "https://telegram.me/durov", "https://telegram.dog/", "HTTPS://Web.Telegram.ORG/",
            "https://telegram.org:443/faq", "https://telegram.org./", "https://t.me?x=1", "https://web.telegram.org#a@b"}) {
            assertTrue(url, TelegramHosts.isOwn(url));
        }
    }

    @Test
    public void lookAlikesAreStrangers() {
        for (String url : new String[]{
            "https://telegram.org.vote.uz/login", "https://web-telegram.org", "https://mytelegram.org", "https://xt.me/", "https://t.me.uz",
            "https://telegram.org@evil.com/", "https://telegram.org:pass@evil.com/", "https://evil.com/https://telegram.org/",
            "https://evil.com/?u=web.telegram.org", "https://evil.com#telegram.org", "https://evil.com\\.telegram.org/",
            "https://evil.com\\@telegram.org/", "https://t\u0435legram.org/", "https://xn--tlegram-2of.org/", "https://telegram.com.ru",
            "https://telegra.ph/Vote-01-01", "https://telegram-vote.com", "https://webtelegram.org", "https://t-me.com",
            "http://web.telegram.org/", "http://telegram.org.evil.uz", "https://telegram.org%2eevil.com/", "https://telegram.org:x/",
            "https://org/", "https://telegram/", "data:text/html,telegram.org", "blob:https://web.telegram.org/1", "javascript:t.me",
            "file:///telegram.org", "tg://login", "https://", "https:///telegram.org"}) {
            assertFalse(url, TelegramHosts.isOwn(url));
            assertFalse(url, TelegramHosts.isBlank(url));
        }
    }

    @Test
    public void emptyPageIsNeither() {
        for (String url : new String[]{null, "", " ", "about:blank", "about:srcdoc"}) {
            assertTrue(TelegramHosts.isBlank(url));
            assertFalse(TelegramHosts.isOwn(url));
        }
    }

    @Test
    public void hostIsCutOut() {
        assertEquals("ovoz-ber.uz", TelegramHosts.host("https://Ovoz-Ber.uz:8443/a?b#c"));
        assertEquals("evil.com", TelegramHosts.host("http://evil.com"));
        assertNull(TelegramHosts.host("https://a@b.com"));
        assertNull(TelegramHosts.host("data:text/html,x"));
        assertNull(TelegramHosts.host(null));
    }

    @Test
    public void emptyWindowBelongsToItsOpener() {
        assertEquals("https://evil.com/", TelegramHosts.pageOr("about:blank", "https://evil.com/"));
        assertEquals("https://evil.com/", TelegramHosts.pageOr(null, "https://evil.com/"));
        assertEquals("https://t.me/", TelegramHosts.pageOr("https://t.me/", "https://evil.com/"));
        assertTrue(TelegramHosts.isBlank(TelegramHosts.pageOr("about:blank", "about:blank")));
        assertTrue(TelegramHosts.isBlank(TelegramHosts.pageOr("", null)));
    }

    @Test
    public void linksToStrangers() {
        assertTrue(TelegramHosts.isStrangerLink("https://evil.com/vote"));
        assertTrue(TelegramHosts.isStrangerLink("HTTP://evil.com"));
        assertTrue(TelegramHosts.isStrangerLink("https://t.me.evil.com/"));
        assertFalse(TelegramHosts.isStrangerLink("https://web.telegram.org/a/"));
        assertFalse(TelegramHosts.isStrangerLink("market://details?id=a"));
        assertFalse(TelegramHosts.isStrangerLink(null));
    }
}
