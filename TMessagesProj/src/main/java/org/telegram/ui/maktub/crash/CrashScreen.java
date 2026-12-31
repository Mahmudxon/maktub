package org.telegram.ui.maktub.crash;

import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.EmptyBaseFragment;

import java.util.regex.Pattern;

/** Tells the crash reports which screen is open: only the name of its class, never what it shows. */
public final class CrashScreen {

    public interface Listener {
        void onScreen(String name);
    }

    private static final Pattern UNNAMED = Pattern.compile("\\$\\d+$");

    private static volatile Listener listener;
    private static Class<?> last;

    private CrashScreen() {}

    public static void setListener(Listener value) {
        listener = value;
    }

    /** Called for every screen and tab that comes to the front, on the UI thread. */
    public static void shown(BaseFragment fragment) {
        final Listener current = listener;
        if (current == null || fragment.getClass() == last) {
            return;
        }
        final String name = name(fragment.getClass());
        if (name != null) {
            last = fragment.getClass();
            current.onScreen(name);
        }
    }

    /** Unnamed variants of a screen (X$1) go by the screen they extend; null: a helper without a screen of its own. */
    static String name(Class<?> type) {
        while (type != null && UNNAMED.matcher(type.getName()).find()) {
            type = type.getSuperclass();
        }
        if (type == null || type == BaseFragment.class || type == EmptyBaseFragment.class || type == Object.class) {
            return null;
        }
        return type.getName().substring(type.getName().lastIndexOf('.') + 1);
    }
}
