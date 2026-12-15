package org.teavm.classlib.java.util.concurrent;

/** Probe addition: single thread, so awaiting an open latch is a bug and reported as such. */
public class TCountDownLatch {
    private long count;
    public TCountDownLatch(int count) { this.count = count; }
    public void await() { if (count > 0) throw new IllegalStateException("CountDownLatch.await would block forever"); }
    public boolean await(long t, java.util.concurrent.TimeUnit u) { return count == 0; }
    public void countDown() { if (count > 0) count--; }
    public long getCount() { return count; }
}
