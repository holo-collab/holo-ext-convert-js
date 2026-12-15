package org.teavm.classlib.java.util.concurrent.locks;

/** Locks for a module with one thread: nothing else can hold the lock, so every question has the easy answer. */
public class TStampedLock {
    public TStampedLock() {}

    public long writeLock() { return 256L; }
    public long readLock() { return 257L; }
    public long tryOptimisticRead() { return 256L; }
    public boolean validate(long stamp) { return true; }
    public void unlockWrite(long stamp) {}
    public void unlockRead(long stamp) {}
    public void unlock(long stamp) {}
    public long tryConvertToWriteLock(long stamp) { return 256L; }
    public boolean isWriteLocked() { return false; }
}
