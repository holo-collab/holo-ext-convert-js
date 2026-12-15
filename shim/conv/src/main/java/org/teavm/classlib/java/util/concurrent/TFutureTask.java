package org.teavm.classlib.java.util.concurrent;

/** A task and its result, run by whoever calls run (one thread: nothing waits). */
public class TFutureTask<V> implements Runnable, java.util.concurrent.Future<V> {
    private final java.util.concurrent.Callable<V> callable;
    private V result;
    private Throwable failure;
    private boolean done;
    private boolean cancelled;

    public TFutureTask(java.util.concurrent.Callable<V> callable) { this.callable = callable; }

    public TFutureTask(Runnable runnable, V result) {
        this.callable = () -> { runnable.run(); return result; };
    }

    public void run() {
        if (done) return;
        try {
            result = callable.call();
        } catch (Throwable e) {
            failure = e;
        }
        done = true;
    }

    @Override public boolean cancel(boolean mayInterrupt) { if (done) return false; cancelled = true; done = true; return true; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public boolean isDone() { return done; }

    @Override public V get() throws java.util.concurrent.ExecutionException {
        if (!done) run();
        if (cancelled) throw new java.util.concurrent.CancellationException();
        if (failure != null) throw new java.util.concurrent.ExecutionException(failure);
        return result;
    }

    @Override public V get(long timeout, java.util.concurrent.TimeUnit unit) throws java.util.concurrent.ExecutionException { return get(); }
}
