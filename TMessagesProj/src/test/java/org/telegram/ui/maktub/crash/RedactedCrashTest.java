package org.telegram.ui.maktub.crash;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.io.StringWriter;

public class RedactedCrashTest {

    @Test
    public void dropsMessagesThatCanHoldPersonalData() {
        final Throwable crash = new RuntimeException("Unable to open t.me/secret",
            new IllegalStateException(new FileNotFoundException("/sdcard/Telegram/passport of Ali.pdf")));
        final RedactedCrash sent = RedactedCrash.of(crash);

        assertEquals("java.lang.RuntimeException", sent.getMessage());
        assertEquals("java.lang.IllegalStateException", sent.getCause().getMessage());
        assertEquals("java.io.FileNotFoundException", sent.getCause().getCause().getMessage());
        assertNull(sent.getCause().getCause().getCause());

        final StringWriter printed = new StringWriter();
        sent.printStackTrace(new PrintWriter(printed));
        assertFalse(printed.toString().contains("secret"));
        assertFalse(printed.toString().contains("passport"));
    }

    @Test
    public void keepsRuntimeMessagesWithoutLongNumbers() {
        assertEquals("java.lang.IndexOutOfBoundsException: Index 5 out of bounds for length 3",
            RedactedCrash.of(new IndexOutOfBoundsException("Index 5 out of bounds for length 3")).getMessage());
        assertEquals("Bad notification for startForeground: channel=#private_1",
            RedactedCrash.message("android.app.RemoteServiceException", "Bad notification for startForeground: channel=777000123private_1"));
        assertNull(RedactedCrash.message("android.content.ActivityNotFoundException", "No Activity found { dat=tel:+998901234567 }"));
        assertNull(RedactedCrash.message("java.lang.NumberFormatException", "For input string: \"hello\""));
        assertNull(RedactedCrash.message("java.lang.NullPointerException", null));
    }

    @Test
    public void keepsTheStackAndTheOriginal() {
        final Throwable crash = new NullPointerException();
        final RedactedCrash sent = RedactedCrash.of(crash);
        assertSame(crash, sent.original);
        assertArrayEquals(crash.getStackTrace(), sent.getStackTrace());
    }

    @Test
    public void endsOnCausesThatLoop() {
        final Exception first = new Exception("a");
        final Exception second = new Exception("b", first);
        first.initCause(second);
        int depth = 0;
        for (Throwable t = RedactedCrash.of(first); t != null; t = t.getCause()) {
            depth++;
        }
        assertEquals(16, depth);
    }
}
