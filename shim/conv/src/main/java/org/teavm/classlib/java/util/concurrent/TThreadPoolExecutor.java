package org.teavm.classlib.java.util.concurrent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Thread pool for a module that has one thread: every task runs at once, on the caller's thread, inside execute() or
 * submit(). Sizes, queues, keep-alive times and thread factories are accepted and ignored.
 * (Code that waits for another thread to finish a task would wait forever; the module has no other thread.)
 */
public class TThreadPoolExecutor implements java.util.concurrent.ExecutorService {
    private boolean shut;
    private final int core;
    private final int max;
    private long done;

    public TThreadPoolExecutor(int core, int max, long keepAlive, TimeUnit unit, BlockingQueue<Runnable> queue) {
        this.core = core;
        this.max = max;
    }

    public TThreadPoolExecutor(int core, int max, long keepAlive, TimeUnit unit, BlockingQueue<Runnable> queue, java.util.concurrent.ThreadFactory f) {
        this(core, max, keepAlive, unit, queue);
    }

    public TThreadPoolExecutor(int core, int max, long keepAlive, TimeUnit unit, BlockingQueue<Runnable> queue, java.util.concurrent.RejectedExecutionHandler h) {
        this(core, max, keepAlive, unit, queue);
    }

    public TThreadPoolExecutor(int core, int max, long keepAlive, TimeUnit unit, BlockingQueue<Runnable> queue,
                               java.util.concurrent.ThreadFactory f, java.util.concurrent.RejectedExecutionHandler h) {
        this(core, max, keepAlive, unit, queue);
    }

    public int getCorePoolSize() { return core; }
    public int getMaximumPoolSize() { return max; }
    public int getPoolSize() { return 0; }
    public int getActiveCount() { return 0; }
    public long getCompletedTaskCount() { return done; }
    public void setCorePoolSize(int n) {}
    public void setMaximumPoolSize(int n) {}
    public void allowCoreThreadTimeOut(boolean b) {}

    @Override public void execute(Runnable r) {
        if (shut) throw new RejectedExecutionException("Task rejected from executor: shut down");
        try {
            r.run();
        } finally {
            done++;
        }
    }

    @Override public void shutdown() { shut = true; }

    @Override public List<Runnable> shutdownNow() {
        shut = true;
        return new ArrayList<>();
    }

    @Override public boolean isShutdown() { return shut; }
    @Override public boolean isTerminated() { return shut; }
    @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }

    @Override public <T> Future<T> submit(Callable<T> task) {
        if (shut) throw new RejectedExecutionException("Task rejected from executor: shut down");
        T v = null;
        Throwable err = null;
        try {
            v = task.call();
        } catch (Throwable t) {
            err = t;
        }
        done++;
        return new Finished<>(v, err);
    }

    @Override public <T> Future<T> submit(Runnable task, T result) {
        return submit(() -> {
            task.run();
            return result;
        });
    }

    @Override public Future<?> submit(Runnable task) { return submit(task, null); }

    @Override public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks) {
        List<Future<T>> out = new ArrayList<>();
        for (Callable<T> c : tasks) out.add(submit(c));
        return out;
    }

    @Override public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks, long timeout, TimeUnit unit) { return invokeAll(tasks); }

    @Override public <T> T invokeAny(Collection<? extends Callable<T>> tasks) throws ExecutionException {
        ExecutionException last = null;
        for (Callable<T> c : tasks) {
            try {
                return c.call();
            } catch (Exception e) {
                last = new ExecutionException(e);
            }
        }
        if (last == null) throw new IllegalArgumentException();
        throw last;
    }

    @Override public <T> T invokeAny(Collection<? extends Callable<T>> tasks, long timeout, TimeUnit unit) throws ExecutionException { return invokeAny(tasks); }

    private static final class Finished<V> implements Future<V> {
        private final V value;
        private final Throwable error;

        Finished(V value, Throwable error) {
            this.value = value;
            this.error = error;
        }

        @Override public boolean cancel(boolean b) { return false; }
        @Override public boolean isCancelled() { return false; }
        @Override public boolean isDone() { return true; }

        @Override public V get() throws ExecutionException {
            if (error != null) throw new ExecutionException(error);
            return value;
        }

        @Override public V get(long timeout, TimeUnit unit) throws ExecutionException { return get(); }
    }
}
