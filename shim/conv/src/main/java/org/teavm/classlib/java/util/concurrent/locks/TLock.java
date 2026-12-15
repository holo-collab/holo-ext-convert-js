package org.teavm.classlib.java.util.concurrent.locks;

public interface TLock {
    void lock();
    void lockInterruptibly() throws InterruptedException;
    boolean tryLock();
    boolean tryLock(long time, java.util.concurrent.TimeUnit unit) throws InterruptedException;
    void unlock();
    TCondition newCondition();
}
