package org.teavm.classlib.java.util.concurrent;

public interface TRejectedExecutionHandler {
    void rejectedExecution(Runnable r, java.util.concurrent.ThreadPoolExecutor executor);
}
