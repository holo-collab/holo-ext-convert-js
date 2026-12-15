package android.os;

/** Minimal HandlerThread stand-in; single-threaded so start() is a no-op and getLooper() returns the main looper. */
public class HandlerThread extends Thread {
    public HandlerThread(String name) {
        super(name);
    }

    @Override
    public void start() {}

    public Looper getLooper() { return Looper.getMainLooper(); }
    public boolean quitSafely() { return true; }
}
