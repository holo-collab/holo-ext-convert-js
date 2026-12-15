package org.teavm.classlib.java.util.concurrent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/** Executors for a one-thread module: see TThreadPoolExecutor, every pool runs its tasks at once on the caller's thread. */
public final class TExecutors {
    private TExecutors() {}

    private static ExecutorService pool() {
        return new java.util.concurrent.ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingDeque<>());
    }

    public static ExecutorService newFixedThreadPool(int n) { return pool(); }
    public static ExecutorService newFixedThreadPool(int n, java.util.concurrent.ThreadFactory f) { return pool(); }
    public static ExecutorService newCachedThreadPool() { return pool(); }
    public static ExecutorService newCachedThreadPool(java.util.concurrent.ThreadFactory f) { return pool(); }
    public static ExecutorService newSingleThreadExecutor() { return pool(); }
    public static ExecutorService newSingleThreadExecutor(java.util.concurrent.ThreadFactory f) { return pool(); }
    public static ExecutorService newWorkStealingPool() { return pool(); }
    public static ExecutorService newWorkStealingPool(int n) { return pool(); }
    public static ExecutorService newVirtualThreadPerTaskExecutor() { return pool(); }

    public static java.util.concurrent.ScheduledExecutorService newSingleThreadScheduledExecutor() {
        return new java.util.concurrent.ScheduledThreadPoolExecutor(1);
    }

    public static java.util.concurrent.ScheduledExecutorService newSingleThreadScheduledExecutor(java.util.concurrent.ThreadFactory f) {
        return new java.util.concurrent.ScheduledThreadPoolExecutor(1, f);
    }

    public static java.util.concurrent.ScheduledExecutorService newScheduledThreadPool(int corePoolSize) {
        return new java.util.concurrent.ScheduledThreadPoolExecutor(corePoolSize);
    }

    public static java.util.concurrent.ScheduledExecutorService newScheduledThreadPool(int corePoolSize, java.util.concurrent.ThreadFactory f) {
        return new java.util.concurrent.ScheduledThreadPoolExecutor(corePoolSize, f);
    }
}
