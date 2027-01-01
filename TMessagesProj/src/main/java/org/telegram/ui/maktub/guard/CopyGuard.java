package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.web.BotWebViewContainer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Warns over a page that copies Telegram, or asks for a phone number in its name, before anything is typed there. The page is
 * looked at by res/raw/maktub_page.js, which answers with one letter: no text and no address leaves the page, and nothing leaves the
 * phone or is written down. The questions come from here, as the page could stop a timer of its own. When a code comes,
 * {@link CodeGuard} warns as before. See .maktub/GUARD_PAGES.md.
 */
final class CopyGuard {

    /** DISGUISE: the word Telegram in letters of two alphabets. With a field for a number or a code it is as certain as the marks of a copy. */
    private static final int FIELD = 1, LIKELY = 2, CERTAIN = 4, DISGUISE = 8, ALL = 15;
    /** Often at first: the warning has to come before the number is typed. */
    private static final long FIRST = 300, SOON = 700, LATER = 2500;
    private static final int SOON_COUNT = 15, MAX_FRAMES = 40;

    /** One web view and what is known about the page in it. */
    private static final class Page {
        /** Mini apps speak of Telegram all the time and shops in them ask for a number: only the marks of the copies count there. */
        final boolean bot;
        final ArrayList<JavaScriptReplyProxy> frames = new ArrayList<>();
        /** The sites where the user has chosen to stay. */
        final HashSet<String> stayed = new HashSet<>();
        boolean listening;
        String host;
        int found, asked;

        Page(boolean bot) {
            this.bot = bot;
        }

        /** The field and the word may be in different frames. */
        boolean isCertain() {
            return (found & CERTAIN) != 0 || (found & (FIELD | DISGUISE)) == (FIELD | DISGUISE);
        }

        void clear(String host) {
            frames.clear();
            this.host = host;
            found = 0;
            asked = 0;
        }
    }

    private static final WeakHashMap<WebView, Page> pages = new WeakHashMap<>();
    /** The softer warning comes once for a site. */
    private static final HashSet<String> told = new HashSet<>();
    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Runnable ask = CopyGuard::ask;

    private static String script;
    private static GuardScreen screen;
    private static WebView screenPage;
    private static boolean screenCertain;

    /** Only for a test: as if the web view were an old one. */
    static boolean direct;

    private CopyGuard() {
    }

    static void watch(WebView view) {
        final Page page = new Page(!(view instanceof BotWebViewContainer.MyWebView) || ((BotWebViewContainer.MyWebView) view).bot);
        pages.put(view, page);
        try {
            if (direct || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) || !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                return;
            }
            final String name = "m" + UUID.randomUUID().toString().replace("-", "");
            final Set<String> everywhere = Collections.singleton("*");
            WebViewCompat.addWebMessageListener(view, name, everywhere, (from, message, origin, isMain, frame) -> onAnswer(page, message, origin, isMain, frame));
            WebViewCompat.addDocumentStartJavaScript(view, script(name), everywhere);
            page.listening = true;
        } catch (Exception ignore) {
            // an old web view: the main frame is asked directly
        }
    }

    static String script(String name) {
        if (script == null) {
            script = AndroidUtilities.readRes(R.raw.maktub_page);
        }
        return script.replace("$NAME$", name);
    }

    private static void onAnswer(Page page, WebMessageCompat message, Uri origin, boolean isMain, JavaScriptReplyProxy frame) {
        final String data = message.getType() == WebMessageCompat.TYPE_STRING ? message.getData() : null;
        if (data == null || data.length() != 1) {
            return;
        }
        if (data.charAt(0) == 'h') { // a document has started
            if (isMain) {
                page.clear(TelegramHosts.host(String.valueOf(origin)));
            } else if (page.frames.size() >= MAX_FRAMES) {
                page.frames.remove(1); // never the main one
            }
            page.frames.add(frame);
            page.asked = 0;
            askSoon(FIRST);
        } else if (!TelegramHosts.isOwn(String.valueOf(origin))) {
            onFound(page, data.charAt(0) - 'A');
        }
    }

    private static void onFound(Page page, int answer) {
        if (answer > 0 && answer <= ALL && (page.found | answer) != page.found) {
            page.found |= answer;
            AccountGuard.checkSoon(0);
        }
    }

    static void askSoon(long delay) {
        handler.removeCallbacks(ask);
        handler.postDelayed(ask, delay);
    }

    private static void ask() {
        if (!AccountGuard.isOnScreen()) {
            return; // goes on with the next onResume
        }
        long delay = 0;
        for (WebView view : CodeGuard.pages()) {
            final Page page = pages.get(view);
            if (page == null || page.isCertain() || !CodeGuard.isStranger(view)) {
                continue;
            }
            try {
                if (page.listening) {
                    for (int i = 0; i < page.frames.size(); i++) {
                        page.frames.get(i).postMessage("");
                    }
                } else {
                    askDirectly(view, page);
                }
            } catch (Exception ignore) {
                // the page is gone
            }
            final long next = page.asked++ < SOON_COUNT ? SOON : LATER;
            delay = delay == 0 ? next : Math.min(delay, next);
        }
        if (!CodeGuard.pages().isEmpty()) { // one that is hidden, or Telegram's own, may change too
            askSoon(delay == 0 ? LATER : delay);
        }
    }

    /** Without frames and databases. */
    private static void askDirectly(WebView view, Page page) {
        final String host = TelegramHosts.host(CodeGuard.address(view));
        if (page.host == null ? host != null : !page.host.equals(host)) {
            page.clear(host);
        }
        view.evaluateJavascript(script(""), answer -> {
            if (answer != null && answer.length() == 3 && (host == null ? page.host == null : host.equals(page.host))) {
                onFound(page, answer.charAt(1) - 'A'); // in quotes
            }
        });
    }

    // The warning

    /** CERTAIN or LIKELY when the page needs a warning now, else 0. */
    private static int level(WebView view) {
        final Page page = pages.get(view);
        if (page == null || !CodeGuard.isStranger(view)) {
            return 0;
        }
        final String host = host(view);
        if (page.host != null && !page.host.equals(host)) {
            return 0; // on the way to another page
        }
        if (page.isCertain()) {
            return page.stayed.contains(host) ? 0 : CERTAIN;
        }
        return (page.found & LIKELY) == 0 || page.bot || told.contains(host) ? 0 : LIKELY;
    }

    private static String host(WebView view) {
        return String.valueOf(TelegramHosts.host(CodeGuard.address(view)));
    }

    private static WebView next() {
        WebView found = null;
        for (WebView view : CodeGuard.pages()) {
            if (level(view) != 0) {
                found = view;
            }
        }
        return found;
    }

    static boolean isWaiting() {
        return (screen == null || !screen.isShowing()) && next() != null;
    }

    static void show(Activity activity) {
        final WebView view = next();
        if (view == null) {
            return;
        }
        final boolean certain = level(view) == CERTAIN;
        final GuardScreen next = new GuardScreen(activity);
        final Runnable stay = () -> {
            remember(view, certain);
            hide();
            AccountGuard.checkSoon(400);
        };
        final Runnable close = () -> {
            hide();
            CodeGuard.close(view);
            AccountGuard.quiet(1000);
        };
        next.setPage(new GuardScreen.Page(certain ? GuardScreen.RED : GuardScreen.BLUE, GuardScreen.ICON_WARNING,
            getString(certain ? R.string.MaktubGuardCopyTitle : R.string.MaktubGuardLikeTitle),
            AndroidUtilities.replaceTags(getString(certain ? R.string.MaktubGuardCopyInfo : R.string.MaktubGuardLikeInfo)))
            .row(getString(R.string.MaktubGuardPage), TelegramHosts.host(CodeGuard.address(view)))
            .button(certain ? GuardScreen.DANGER : GuardScreen.MAIN, getString(R.string.MaktubGuardPageClose), close)
            .button(GuardScreen.TEXT, getString(R.string.MaktubGuardPageStay), stay), stay);
        AndroidUtilities.hideKeyboard(view);
        if (next.open()) {
            screen = next;
            screenPage = view;
            screenCertain = certain;
        }
    }

    /** Only what was shown: after the softer warning the red one still comes, even for something found in the meantime. */
    private static void remember(WebView view, boolean certain) {
        final Page page = pages.get(view);
        final String host = host(view);
        told.add(host);
        if (page != null && certain) {
            page.stayed.add(host);
        }
    }

    /** The warning about a code takes this one's place; it is not repeated after it. */
    static void giveWay(WebView view) {
        if (screenPage == view) {
            remember(view, screenCertain);
            hide();
        }
    }

    /** The page has left the window. */
    static void hide(WebView view) {
        if (screenPage == view) {
            hide();
        }
    }

    private static void hide() {
        final GuardScreen old = screen;
        screen = null;
        screenPage = null;
        if (old != null) {
            old.close();
        }
    }

    /** Only for a test: what was found in each page, as a number, and in how many frames. */
    static String describe() {
        final StringBuilder text = new StringBuilder();
        for (WebView view : CodeGuard.pages()) {
            final Page page = pages.get(view);
            text.append(page.found).append('/').append(page.frames.size()).append('/').append(page.asked).append(page.listening ? " " : "d ");
        }
        return text.toString();
    }

    static void onDestroyed(Activity activity) {
        if (screen != null && screen.getActivity() == activity) {
            hide();
        }
    }
}
