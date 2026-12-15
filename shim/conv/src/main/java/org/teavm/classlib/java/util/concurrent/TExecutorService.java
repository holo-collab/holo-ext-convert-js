package org.teavm.classlib.java.util.concurrent;

public interface TExecutorService extends java.util.concurrent.Executor {
    void shutdown();
    java.util.List<Runnable> shutdownNow();
    boolean isShutdown();
    boolean isTerminated();
    boolean awaitTermination(long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException;
    <T> java.util.concurrent.Future<T> submit(java.util.concurrent.Callable<T> task);
    <T> java.util.concurrent.Future<T> submit(Runnable task, T result);
    java.util.concurrent.Future<?> submit(Runnable task);
    <T> java.util.List<java.util.concurrent.Future<T>> invokeAll(java.util.Collection<? extends java.util.concurrent.Callable<T>> tasks) throws InterruptedException;
    <T> java.util.List<java.util.concurrent.Future<T>> invokeAll(java.util.Collection<? extends java.util.concurrent.Callable<T>> tasks, long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException;
    <T> T invokeAny(java.util.Collection<? extends java.util.concurrent.Callable<T>> tasks) throws InterruptedException, java.util.concurrent.ExecutionException;
    <T> T invokeAny(java.util.Collection<? extends java.util.concurrent.Callable<T>> tasks, long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException, java.util.concurrent.ExecutionException, java.util.concurrent.TimeoutException;
}
