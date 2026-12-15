package org.teavm.classlib.java.util.concurrent;

/** One thread: acquiring more permits than are free would wait forever, so it is reported as an error instead. */
public class TSemaphore {
    private int permits;

    public TSemaphore(int permits) { this.permits = permits; }
    public TSemaphore(int permits, boolean fair) { this.permits = permits; }

    public void acquire() { acquire(1); }

    public void acquire(int n) {
        if (permits < n) throw new IllegalStateException("Semaphore.acquire would block forever (single thread)");
        permits -= n;
    }

    public void acquireUninterruptibly() { acquire(1); }

    public boolean tryAcquire() { return tryAcquire(1); }

    public boolean tryAcquire(int n) {
        if (permits < n) return false;
        permits -= n;
        return true;
    }

    public boolean tryAcquire(long timeout, java.util.concurrent.TimeUnit unit) { return tryAcquire(1); }
    public boolean tryAcquire(int n, long timeout, java.util.concurrent.TimeUnit unit) { return tryAcquire(n); }
    public void release() { permits++; }
    public void release(int n) { permits += n; }
    public int availablePermits() { return permits; }
}
