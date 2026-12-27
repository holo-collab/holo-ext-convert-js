package android.os;

import java.util.ArrayList;
import java.util.List;

/** Runs what is posted at once (the module has one thread and no message loop), with deferred flush support for WebView polls. */
public class Handler {
    private static int deferDepth = 0;
    private static boolean flushing = false;
    private static final List<Runnable> delayed = new ArrayList<Runnable>();

    public Handler() {}
    public Handler(Looper looper) {}

    public static void beginDefer() {
        deferDepth++;
    }

    public static void endDeferOnly() {
        if (deferDepth > 0) deferDepth--;
    }

    public static void endDeferAndFlush() {
        if (deferDepth > 0) deferDepth--;
        flushDelayed();
    }

    public static void flushDelayed() {
        if (flushing || delayed.isEmpty()) return;
        flushing = true;
        try {
            List<Runnable> batch = new ArrayList<Runnable>(delayed);
            delayed.clear();
            for (int i = 0; i < batch.size(); i++) {
                batch.get(i).run();
            }
        } finally {
            flushing = false;
        }
    }

    public boolean post(Runnable r) {
        if (r == null) return false;
        r.run();
        return true;
    }

    public boolean postDelayed(Runnable r, long delayMillis) {
        if (r == null) return false;
        if (delayMillis > 0 && (deferDepth > 0 || flushing)) {
            delayed.add(r);
            return true;
        }
        r.run();
        return true;
    }

    public void removeCallbacks(Runnable r) {
        if (r != null) delayed.remove(r);
    }

    public Looper getLooper() { return Looper.getMainLooper(); }
}
