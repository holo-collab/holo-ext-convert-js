package org.teavm.classlib.java.util.concurrent.locks;

/** Probe addition: nothing else can unpark us, so parking returns at once. */
public final class TLockSupport {
    private TLockSupport() {}
    public static void park() {}
    public static void park(Object blocker) {}
    public static void parkNanos(long nanos) {}
    public static void parkNanos(Object blocker, long nanos) {}
    public static void parkUntil(long deadline) {}
    public static void unpark(Thread t) {}
}
