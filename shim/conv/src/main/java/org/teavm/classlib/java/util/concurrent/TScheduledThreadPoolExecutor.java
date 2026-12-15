package org.teavm.classlib.java.util.concurrent;

import java.util.concurrent.Callable;
import java.util.concurrent.Delayed;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Scheduled executor for a single-thread module: zero-delay one-shot tasks run immediately;
 * delayed or periodic background tasks return a cancellable pending handle without blocking.
 */
public class TScheduledThreadPoolExecutor extends TThreadPoolExecutor implements java.util.concurrent.ScheduledExecutorService {
    public TScheduledThreadPoolExecutor(int corePoolSize) {
        super(corePoolSize, Integer.MAX_VALUE, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingDeque<>());
    }

    public TScheduledThreadPoolExecutor(int corePoolSize, ThreadFactory threadFactory) {
        super(corePoolSize, Integer.MAX_VALUE, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingDeque<>(), threadFactory);
    }

    public TScheduledThreadPoolExecutor(int corePoolSize, RejectedExecutionHandler handler) {
        super(corePoolSize, Integer.MAX_VALUE, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingDeque<>(), handler);
    }

    public TScheduledThreadPoolExecutor(int corePoolSize, ThreadFactory threadFactory, RejectedExecutionHandler handler) {
        super(corePoolSize, Integer.MAX_VALUE, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingDeque<>(), threadFactory, handler);
    }

    @Override
    public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
        if (command == null || unit == null) throw new NullPointerException();
        if (isShutdown()) throw new RejectedExecutionException("Task rejected from executor: shut down");
        if (delay <= 0L) {
            Throwable err = null;
            try {
                execute(command);
            } catch (Throwable t) {
                err = t;
            }
            return new DoneScheduledFuture<>(null, err);
        }
        return new PendingScheduledFuture<>(Math.max(1L, unit.toNanos(delay)));
    }

    @Override
    public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
        if (callable == null || unit == null) throw new NullPointerException();
        if (isShutdown()) throw new RejectedExecutionException("Task rejected from executor: shut down");
        V v = null;
        Throwable err = null;
        try {
            v = callable.call();
        } catch (Throwable t) {
            err = t;
        }
        return new DoneScheduledFuture<>(v, err);
    }

    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long initialDelay, long period, TimeUnit unit) {
        if (command == null || unit == null) throw new NullPointerException();
        if (period <= 0L) throw new IllegalArgumentException();
        if (isShutdown()) throw new RejectedExecutionException("Task rejected from executor: shut down");
        return new PendingScheduledFuture<>(Math.max(0L, unit.toNanos(initialDelay)));
    }

    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long initialDelay, long delay, TimeUnit unit) {
        if (command == null || unit == null) throw new NullPointerException();
        if (delay <= 0L) throw new IllegalArgumentException();
        if (isShutdown()) throw new RejectedExecutionException("Task rejected from executor: shut down");
        return new PendingScheduledFuture<>(Math.max(0L, unit.toNanos(initialDelay)));
    }

    private static final class DoneScheduledFuture<V> implements ScheduledFuture<V> {
        private final V value;
        private final Throwable error;

        DoneScheduledFuture(V value, Throwable error) {
            this.value = value;
            this.error = error;
        }

        @Override public boolean cancel(boolean mayInterruptIfRunning) { return false; }
        @Override public boolean isCancelled() { return false; }
        @Override public boolean isDone() { return true; }
        @Override public long getDelay(TimeUnit unit) { return 0L; }

        @Override
        public int compareTo(Delayed other) {
            if (other == this) return 0;
            return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
        }

        @Override
        public V get() throws ExecutionException {
            if (error != null) throw new ExecutionException(error);
            return value;
        }

        @Override public V get(long timeout, TimeUnit unit) throws ExecutionException { return get(); }
    }

    private static final class PendingScheduledFuture<V> implements ScheduledFuture<V> {
        private final long delayNanos;
        private boolean cancelled;

        PendingScheduledFuture(long delayNanos) {
            this.delayNanos = delayNanos;
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            if (cancelled) return false;
            cancelled = true;
            return true;
        }

        @Override public boolean isCancelled() { return cancelled; }
        @Override public boolean isDone() { return cancelled; }
        @Override public long getDelay(TimeUnit unit) { return unit.convert(delayNanos, TimeUnit.NANOSECONDS); }

        @Override
        public int compareTo(Delayed other) {
            if (other == this) return 0;
            return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
        }

        @Override
        public V get() {
            throw new IllegalStateException("ScheduledFuture.get() would wait forever (single thread)");
        }

        @Override
        public V get(long timeout, TimeUnit unit) {
            return get();
        }
    }
}
