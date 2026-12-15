package android.os;

/** Runs what is posted at once (the module has one thread and no message loop). */
public class Handler {
    public Handler() {}
    public Handler(Looper looper) {}
    public boolean post(Runnable r) { r.run(); return true; }
    public boolean postDelayed(Runnable r, long delayMillis) { r.run(); return true; }
    public void removeCallbacks(Runnable r) {}
    public Looper getLooper() { return Looper.getMainLooper(); }
}
