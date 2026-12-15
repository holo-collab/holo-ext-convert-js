package org.teavm.classlib.java.util.concurrent.locks;

/** Probe addition: one thread, so a lock is a hold counter; waiting would be a deadlock. */
public class TReentrantLock implements TLock {
    private int holds;
    public TReentrantLock() {}
    public TReentrantLock(boolean fair) {}
    @Override public void lock() { holds++; }
    @Override public void lockInterruptibly() { holds++; }
    @Override public boolean tryLock() { holds++; return true; }
    @Override public boolean tryLock(long time, java.util.concurrent.TimeUnit unit) { holds++; return true; }
    @Override public void unlock() { if (holds == 0) throw new IllegalMonitorStateException(); holds--; }
    public boolean isLocked() { return holds > 0; }
    public boolean isHeldByCurrentThread() { return holds > 0; }
    public int getHoldCount() { return holds; }
    @Override public TCondition newCondition() {
        return new TCondition() {
            @Override public void await() { throw new IllegalStateException("await on single thread"); }
            // Nobody else can signal us: a timed wait is a sleep (the host's), e.g. a rate limiter.
            @Override public long awaitNanos(long nanos) { if (nanos > 0) probe.Host.sleep((nanos + 999_999) / 1_000_000); return 0; }
            @Override public boolean await(long time, java.util.concurrent.TimeUnit unit) { awaitNanos(unit.toNanos(time)); return false; }
            @Override public void signal() {}
            @Override public void signalAll() {}
        };
    }
}
