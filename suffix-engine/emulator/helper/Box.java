import android.app.UiAutomation;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Reads the text box on the emulator's screen for the scripts beside it (`box.py` builds, starts
 * and asks it). It is run by the emulator's own `app_process`, as `uiautomator` is, and reads what
 * `uiautomator dump` reads: the text of the first text box of the window in front, as the
 * accessibility service sees it. The dump starts a program for every read and waits a second for
 * a quiet screen; this one stays, and answers one line for each line it is sent:
 *
 *   text     -> "text <the box's text>", "hint <its hint>" where the box is empty and shows one,
 *               or "nobox". Read again until two reads in a row agree, three seconds at most.
 *   empty    -> "yes" once the box holds no text, "no" if it still does after a second and a half.
 *   release  -> "ok". Lets go of the accessibility service.
 *   quit     -> ends the program.
 *
 * `text` and `empty` take hold of the accessibility service and keep it; whoever asks says
 * `release` before the keyboard is typed on, so that it is typed on as on a phone without one.
 * In a text a new line is written as \n, a tab as \t and a backslash twice.
 */
public class Box {
    private static final long TEXT_LIMIT = 3000;
    private static final long NO_BOX_BEFORE = 1000;
    private static final long EMPTY_LIMIT = 1500;

    private static HandlerThread thread;
    private static UiAutomation held;

    public static void main(String[] args) throws Exception {
        Looper.prepareMainLooper();  // the accessibility classes ask for it
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        thread = new HandlerThread("box");
        thread.start();
        out.println("ready");
        String line;
        while ((line = in.readLine()) != null) {
            try {
                if (line.equals("text")) {
                    out.println(text());
                } else if (line.equals("empty")) {
                    out.println(empty() ? "yes" : "no");
                } else if (line.equals("release")) {
                    release();
                    out.println("ok");
                } else if (line.equals("quit")) {
                    break;
                } else {
                    out.println("unknown " + line);
                }
            } catch (Exception failed) {
                out.println("failed " + escape(String.valueOf(failed)));
            }
        }
        try {
            release();
        } finally {
            System.exit(0);
        }
    }

    /** The box as two looks in a row show it. */
    private static String text() throws Exception {
        long begun = SystemClock.uptimeMillis();
        String last = null;
        while (true) {
            String seen = look();
            long passed = SystemClock.uptimeMillis() - begun;
            boolean tooEarly = "nobox".equals(seen) && passed < NO_BOX_BEFORE;  // a window just found may not have its boxes yet
            if (seen != null && seen.equals(last) && !tooEarly) {
                return seen;
            }
            if (passed > TEXT_LIMIT) {
                return seen != null ? seen : last != null ? last : "nobox";
            }
            last = seen;
            Thread.sleep(100);
        }
    }

    private static boolean empty() throws Exception {
        long begun = SystemClock.uptimeMillis();
        while (true) {
            String seen = look();
            if (seen != null && (seen.startsWith("hint ") || seen.equals("text "))) {
                return true;
            }
            if (SystemClock.uptimeMillis() - begun > EMPTY_LIMIT) {
                return false;
            }
            Thread.sleep(50);
        }
    }

    /** What the screen shows now: null while the window in front is not known yet. */
    private static String look() throws Exception {
        UiAutomation ui = connected();
        ui.clearCache();
        AccessibilityNodeInfo root = ui.getRootInActiveWindow();
        if (root == null) {
            return null;
        }
        AccessibilityNodeInfo box = find(root);
        if (box == null) {
            return "nobox";
        }
        CharSequence text = box.getText();
        return (box.isShowingHintText() ? "hint " : "text ") + escape(text == null ? "" : text.toString());
    }

    /** The first text box in the order of the tree, past what the user cannot see: as the screen dump lists them. */
    private static AccessibilityNodeInfo find(AccessibilityNodeInfo node) {
        CharSequence name = node.getClassName();
        if (name != null && (name.toString().equals("android.widget.EditText")
                || name.toString().equals("android.widget.AutoCompleteTextView"))) {
            return node;
        }
        for (int at = 0; at < node.getChildCount(); at++) {
            AccessibilityNodeInfo child = node.getChild(at);
            if (child == null || !child.isVisibleToUser()) {
                continue;
            }
            AccessibilityNodeInfo found = find(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // The three calls below are not in the public kit; `uiautomator` makes the same ones.
    private static UiAutomation connected() throws Exception {
        if (held == null) {
            Class<?> connection = Class.forName("android.app.UiAutomationConnection");
            Class<?> face = Class.forName("android.app.IUiAutomationConnection");
            Constructor<UiAutomation> make = UiAutomation.class.getDeclaredConstructor(Looper.class, face);
            make.setAccessible(true);
            UiAutomation ui = make.newInstance(thread.getLooper(), connection.getDeclaredConstructor().newInstance());
            Method connect = UiAutomation.class.getDeclaredMethod("connect");
            connect.setAccessible(true);
            connect.invoke(ui);
            held = ui;
        }
        return held;
    }

    private static void release() throws Exception {
        if (held != null) {
            UiAutomation ui = held;
            held = null;
            Method disconnect = UiAutomation.class.getDeclaredMethod("disconnect");
            disconnect.setAccessible(true);
            disconnect.invoke(ui);
        }
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}
