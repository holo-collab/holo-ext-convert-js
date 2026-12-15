package android.os;

/** There is one thread: the main looper is the only one. */
public class Looper {
    private static final Looper MAIN = new Looper();
    public static Looper getMainLooper() { return MAIN; }
    public static Looper myLooper() { return MAIN; }
    public Thread getThread() { return Thread.currentThread(); }
}
