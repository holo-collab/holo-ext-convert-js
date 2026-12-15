package org.teavm.classlib.java.util.concurrent;

public interface TDelayed extends Comparable<java.util.concurrent.Delayed> {
    long getDelay(java.util.concurrent.TimeUnit unit);
}
