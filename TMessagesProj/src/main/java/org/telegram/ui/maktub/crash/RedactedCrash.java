package org.telegram.ui.maktub.crash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A crash as it may leave the device: the types and stack traces of the exception and its causes, without messages
 * that could hold a file name, a link, an SQL query or typed text. Messages are kept only for the types listed here,
 * whose text comes from the runtime or the system and names classes, sizes and positions; long numbers are taken out of
 * those too, since a notification channel, for example, is named after the account's id.
 */
public final class RedactedCrash extends RuntimeException {

    private static final int MAX_CAUSES = 16;
    private static final int MAX_MESSAGE = 400;

    private static final Pattern LONG_NUMBER = Pattern.compile("\\d{5,}");

    private static final Set<String> SAFE_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "java.lang.NullPointerException",
        "java.lang.IndexOutOfBoundsException",
        "java.lang.ArrayIndexOutOfBoundsException",
        "java.lang.StringIndexOutOfBoundsException",
        "java.lang.ClassCastException",
        "java.lang.ArithmeticException",
        "java.lang.ArrayStoreException",
        "java.lang.NegativeArraySizeException",
        "java.lang.OutOfMemoryError",
        "java.lang.StackOverflowError",
        "java.lang.UnsatisfiedLinkError",
        "java.lang.NoClassDefFoundError",
        "java.lang.NoSuchMethodError",
        "java.lang.NoSuchFieldError",
        "java.lang.AbstractMethodError",
        "java.lang.IncompatibleClassChangeError",
        "java.lang.VerifyError",
        "java.util.ConcurrentModificationException",
        "android.view.WindowManager$BadTokenException",
        "android.os.TransactionTooLargeException"
    )));
    // Services and notifications the system refused: thrown without a line of our code, so only the message says which one.
    private static final String SAFE_PACKAGE = "android.app.";

    /** What really happened; for the handlers on the device, never sent. */
    public final transient Throwable original;

    private RedactedCrash(Throwable original, Throwable cause) {
        super(describe(original), cause);
        this.original = original;
        setStackTrace(original.getStackTrace());
    }

    public static RedactedCrash of(Throwable crash) {
        final List<Throwable> chain = new ArrayList<>();
        for (Throwable t = crash; t != null && chain.size() < MAX_CAUSES; t = t.getCause()) {
            chain.add(t);
        }
        RedactedCrash result = null;
        for (int i = chain.size() - 1; i >= 0; i--) {
            result = new RedactedCrash(chain.get(i), result);
        }
        return result;
    }

    private static String describe(Throwable t) {
        final String type = t.getClass().getName();
        final String message = message(type, t.getMessage());
        return message == null ? type : type + ": " + message;
    }

    /** The part of the message that may be sent, null: none. */
    static String message(String type, String message) {
        if (message == null || !SAFE_TYPES.contains(type) && !type.startsWith(SAFE_PACKAGE)) {
            return null;
        }
        final String text = message.length() > MAX_MESSAGE ? message.substring(0, MAX_MESSAGE) : message;
        return LONG_NUMBER.matcher(text).replaceAll("#");
    }

    /** The real stack trace is copied in the constructor. */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
