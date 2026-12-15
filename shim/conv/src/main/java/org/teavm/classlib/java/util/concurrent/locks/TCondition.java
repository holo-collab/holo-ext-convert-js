package org.teavm.classlib.java.util.concurrent.locks;

public interface TCondition {
    void await() throws InterruptedException;
    long awaitNanos(long nanos) throws InterruptedException;
    boolean await(long time, java.util.concurrent.TimeUnit unit) throws InterruptedException;
    void signal();
    void signalAll();
}
