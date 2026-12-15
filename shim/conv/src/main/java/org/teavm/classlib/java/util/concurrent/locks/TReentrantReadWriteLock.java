package org.teavm.classlib.java.util.concurrent.locks;

public class TReentrantReadWriteLock {
    private final ReadLock readLock = new ReadLock();
    private final WriteLock writeLock = new WriteLock();
    public TReentrantReadWriteLock() {}
    public TReentrantReadWriteLock(boolean fair) {}
    public ReadLock readLock() { return readLock; }
    public WriteLock writeLock() { return writeLock; }
    public int getReadHoldCount() { return readLock.getHoldCount(); }
    public int getWriteHoldCount() { return writeLock.getHoldCount(); }
    public static class ReadLock extends TReentrantLock { }
    public static class WriteLock extends TReentrantLock { }
}
