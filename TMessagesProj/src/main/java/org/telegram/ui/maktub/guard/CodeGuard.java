package org.telegram.ui.maktub.guard;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewParent;
import android.webkit.WebView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.web.BotWebViewContainer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Keeps a login code away from strangers: warns over a web page that is not Telegram's when a code has come in the last
 * minutes, and before a message with a code is copied or forwarded. Pages in Chrome or another browser are left to {@link OutsideGuard}.
 */
public final class CodeGuard {

    static final long SERVICE_ID = 777000;

    public static final int COPY = 0, FORWARD = 1;

    static final int FRESH_SECONDS = 5 * 60;

    /** A message with a code: where and when, never the code. */
    static final class Arrival {
        final int account, messageId, date;

        Arrival(int account, int messageId, int date) {
            this.account = account;
            this.messageId = messageId;
            this.date = date;
        }

        boolean isFresh() {
            return UserConfig.getInstance(account).isClientActivated() && ago() < FRESH_SECONDS;
        }

        int ago() {
            return ConnectionsManager.getInstance(account).getCurrentTime() - date;
        }

        String key() {
            return UserConfig.getInstance(account).getClientUserId() + "_" + messageId;
        }
    }

    private static final ArrayList<Arrival> arrivals = new ArrayList<>();
    /** The web views that are in a window now, the last one on the top, with a way to close them; null: the container knows it. */
    private static final LinkedHashMap<WebView, Runnable> pages = new LinkedHashMap<>();
    /** A page, its site and a message the user has already been warned about. */
    private static final HashSet<Long> warned = new HashSet<>();

    private static GuardScreen screen;
    private static WebView screenPage;
    private static AlertDialog question;
    private static boolean allowed;

    private CodeGuard() {
    }

    // Codes

    private static int[] findCode(MessageObject message) {
        if (message == null || message.messageOwner == null || message.isOut() || message.getDialogId() != SERVICE_ID) {
            return null;
        }
        final TLRPC.Message owner = message.messageOwner;
        if (owner.action != null && !(owner.action instanceof TLRPC.TL_messageActionEmpty) || owner.from_id != null && owner.from_id.user_id != 0 && owner.from_id.user_id != SERVICE_ID) {
            return null;
        }
        boolean links = owner.reply_markup != null;
        final ArrayList<Integer> marks = new ArrayList<>();
        if (owner.entities != null) {
            for (int i = 0; i < owner.entities.size(); i++) {
                final TLRPC.MessageEntity entity = owner.entities.get(i);
                links |= entity instanceof TLRPC.TL_messageEntityUrl || entity instanceof TLRPC.TL_messageEntityTextUrl;
                // not the spoiler: MessageObject.spoilLoginCode() puts one on any digits of this chat
                if (entity instanceof TLRPC.TL_messageEntityCode || entity instanceof TLRPC.TL_messageEntityPre || entity instanceof TLRPC.TL_messageEntityBold) {
                    marks.add(entity.offset);
                    marks.add(entity.offset + entity.length);
                }
            }
        }
        final int[] array = new int[marks.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = marks.get(i);
        }
        return LoginCode.find(owner.message, array, links);
    }

    static void onMessages(int account, ArrayList<MessageObject> messages) {
        boolean added = false;
        for (int i = 0; messages != null && i < messages.size(); i++) {
            added |= remember(account, messages.get(i));
        }
        if (added) {
            AccountGuard.checkSoon(100);
            OutsideGuard.notifySoon();
        }
    }

    private static boolean remember(int account, MessageObject message) {
        if (message == null || message.messageOwner == null) {
            return false;
        }
        final Arrival arrival = new Arrival(account, message.getId(), message.messageOwner.date);
        if (!arrival.isFresh() || findCode(message) == null) {
            return false;
        }
        for (Arrival known : arrivals) {
            if (known.account == account && known.messageId == arrival.messageId) {
                return false;
            }
        }
        arrivals.add(arrival);
        return true;
    }

    /** The newest code of the last minutes, null when there is none. */
    static Arrival freshCode() {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                // came before this process or while nobody listened
                final ArrayList<MessageObject> last = MessagesController.getInstance(account).dialogMessage.get(SERVICE_ID);
                for (int i = 0; last != null && i < last.size(); i++) {
                    remember(account, last.get(i));
                }
            }
        }
        Arrival newest = null;
        for (int i = arrivals.size() - 1; i >= 0; i--) {
            final Arrival arrival = arrivals.get(i);
            if (!arrival.isFresh()) {
                arrivals.remove(i);
            } else if (newest == null || arrival.date > newest.date) {
                newest = arrival;
            }
        }
        return newest;
    }

    // Pages

    /** A web view that can show anybody's page. {@code close} closes it, null when it lives in a {@link BotWebViewContainer}. */
    public static void watch(WebView page, Runnable close) {
        CopyGuard.watch(page);
        page.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                pages.put(page, close);
                AccountGuard.checkSoon(500);
                CopyGuard.askSoon(500);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                pages.remove(page);
                CopyGuard.hide(page);
                AccountGuard.checkSoon(500); // the page under it
                if (screenPage == page) {
                    hide();
                }
            }
        });
    }

    /** Another address is open in the page. */
    public static void onPageChanged() {
        if (!pages.isEmpty()) {
            AccountGuard.checkSoon(500);
        }
    }

    static List<WebView> pages() {
        return new ArrayList<>(pages.keySet());
    }

    static void close(WebView page) {
        closePage(page, pages.get(page));
    }

    static boolean isStranger(WebView page) {
        if (!page.isShown()) {
            return false;
        }
        if (page instanceof BotWebViewContainer.MyWebView && ((BotWebViewContainer.MyWebView) page).isUrlDangerous()) {
            return true;
        }
        final String url = address(page);
        return !TelegramHosts.isBlank(url) && !TelegramHosts.isOwn(url);
    }

    /** The address of the page; an empty window that another page has opened and writes into belongs to that page. */
    static String address(WebView page) {
        return TelegramHosts.pageOr(page.getUrl(), page instanceof BotWebViewContainer.MyWebView ? ((BotWebViewContainer.MyWebView) page).urlFallback : null);
    }

    private static long warnedKey(WebView page, Arrival code) {
        final String host = TelegramHosts.host(address(page));
        long key = System.identityHashCode(page);
        key = key * 31 + (host == null ? 0 : host.hashCode());
        key = key * 31 + code.messageId;
        return key * 31 + code.account;
    }

    /** The page on the top that needs a warning. */
    private static WebView next(Arrival code) {
        WebView found = null;
        if (code != null) {
            for (WebView page : pages.keySet()) {
                if (isStranger(page) && !warned.contains(warnedKey(page, code))) {
                    found = page;
                }
            }
        }
        return found;
    }

    /** A code has just come and some page is open. */
    static boolean isWatching() {
        return !pages.isEmpty() && freshCode() != null;
    }

    static boolean isWaiting() {
        return !pages.isEmpty() && (screen == null || !screen.isShowing()) && next(freshCode()) != null;
    }

    static void show(Activity activity) {
        final Arrival code = freshCode();
        final WebView page = next(code);
        if (page == null) {
            return;
        }
        final GuardScreen next = new GuardScreen(activity);
        final Runnable stay = () -> {
            warned.add(warnedKey(page, code));
            hide();
            AccountGuard.checkSoon(400);
        };
        next.setPage(new GuardScreen.Page(GuardScreen.RED, GuardScreen.ICON_WARNING, getString(R.string.MaktubGuardPageTitle), AndroidUtilities.replaceTags(getString(R.string.MaktubGuardPageInfo)))
            .row(getString(R.string.MaktubGuardPage), TelegramHosts.host(address(page)))
            .row(getString(R.string.MaktubGuardAccount), LoginAlarm.accountName(code.account))
            .button(GuardScreen.DANGER, getString(R.string.MaktubGuardPageClose), () -> {
                final Runnable close = pages.get(page);
                hide();
                closePage(page, close);
                AccountGuard.quiet(1000);
            })
            .button(GuardScreen.TEXT, getString(R.string.MaktubGuardPageStay), stay), stay);
        AndroidUtilities.hideKeyboard(page);
        if (next.open()) {
            screen = next;
            screenPage = page;
            CopyGuard.giveWay(page);
            OutsideGuard.onTold(code);
        }
    }

    private static void closePage(WebView page, Runnable close) {
        if (close != null) {
            close.run();
            return;
        }
        for (ViewParent parent = page.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof BotWebViewContainer) {
                ((BotWebViewContainer) parent).closePage();
                return;
            }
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

    static void onDestroyed(Activity activity) {
        if (screen != null && screen.getActivity() == activity) {
            hide();
        }
    }

    // Copying and forwarding

    /**
     * Asks before a message with a login code leaves the chat of the service account.
     *
     * @param piece the part that is taken, null for the whole message
     * @param go repeats the action; it is let through then
     * @return true when the action has to stop: the question is on the screen
     */
    public static boolean holds(Context context, List<MessageObject> messages, CharSequence piece, int action, Runnable go) {
        if (allowed || messages == null) {
            return false;
        }
        for (MessageObject message : messages) {
            final int[] code = findCode(message);
            if (code != null && (piece == null || LoginCode.isGivenAway(message.messageOwner.message, code, piece.toString()))) {
                return ask(context, action, go);
            }
        }
        return false;
    }

    private static boolean ask(Context context, int action, Runnable go) {
        final Context target = AndroidUtilities.findActivity(context) != null ? context : LaunchActivity.instance;
        if (target == null) {
            return false;
        }
        if (question != null && question.isShowing()) {
            return true;
        }
        try {
            question = new AlertDialog.Builder(target)
                .setTitle(getString(R.string.MaktubGuardCodeTitle))
                .setMessage(AndroidUtilities.replaceTags(getString(R.string.MaktubGuardCodeInfo)))
                .setPositiveButton(getString(R.string.MaktubGuardCodeKeep), null)
                .setNegativeButton(getString(action == COPY ? R.string.MaktubGuardCodeCopy : R.string.MaktubGuardCodeForward), (dialog, which) -> {
                    allowed = true;
                    try {
                        go.run();
                    } finally {
                        allowed = false;
                    }
                })
                .create();
            question.setOnDismissListener(dialog -> question = null);
            question.show();
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            question = null;
            return false;
        }
    }

    /** Selected messages as a list: the chat keeps them in two sparse arrays. */
    @SafeVarargs
    public static ArrayList<MessageObject> list(android.util.SparseArray<MessageObject>... selected) {
        final ArrayList<MessageObject> result = new ArrayList<>();
        for (android.util.SparseArray<MessageObject> part : selected) {
            for (int i = 0; i < part.size(); i++) {
                result.add(part.valueAt(i));
            }
        }
        return result;
    }
}
