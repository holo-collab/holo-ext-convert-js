package android.util;

/** Log lines go to the host's log. */
public final class Log {
    public static final int VERBOSE = 2, DEBUG = 3, INFO = 4, WARN = 5, ERROR = 6, ASSERT = 7;

    private Log() {}

    private static int out(String level, String tag, String msg, Throwable e) {
        probe.Host.log(level + "/" + tag + ": " + msg + (e != null ? " " + e : ""));
        return 0;
    }

    public static int v(String t, String m) { return out("V", t, m, null); }
    public static int v(String t, String m, Throwable e) { return out("V", t, m, e); }
    public static int d(String t, String m) { return out("D", t, m, null); }
    public static int d(String t, String m, Throwable e) { return out("D", t, m, e); }
    public static int i(String t, String m) { return out("I", t, m, null); }
    public static int i(String t, String m, Throwable e) { return out("I", t, m, e); }
    public static int w(String t, String m) { return out("W", t, m, null); }
    public static int w(String t, String m, Throwable e) { return out("W", t, m, e); }
    public static int w(String t, Throwable e) { return out("W", t, "", e); }
    public static int e(String t, String m) { return out("E", t, m, null); }
    public static int e(String t, String m, Throwable e) { return out("E", t, m, e); }
    public static int wtf(String t, String m) { return out("WTF", t, m, null); }
    public static int wtf(String t, String m, Throwable e) { return out("WTF", t, m, e); }
    public static int println(int priority, String t, String m) { return out("P" + priority, t, m, null); }
    public static boolean isLoggable(String tag, int level) { return false; }

    public static String getStackTraceString(Throwable e) {
        if (e == null) return "";
        StringBuilder sb = new StringBuilder(e.toString());
        StackTraceElement[] st = e.getStackTrace();
        if (st != null) for (StackTraceElement s : st) sb.append("\n\tat ").append(s);
        return sb.toString();
    }
}
