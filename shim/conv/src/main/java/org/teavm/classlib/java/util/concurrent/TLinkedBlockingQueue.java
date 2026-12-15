package org.teavm.classlib.java.util.concurrent;

/** Queue for a one-thread module: waiting for room or for an element that nobody else can add would wait forever, so it is an error. */
public class TLinkedBlockingQueue<E> extends java.util.LinkedList<E> implements java.util.concurrent.BlockingQueue<E> {
    private final int capacity;

    public TLinkedBlockingQueue() { this(Integer.MAX_VALUE); }

    public TLinkedBlockingQueue(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException();
        this.capacity = capacity;
    }

    public TLinkedBlockingQueue(java.util.Collection<? extends E> c) {
        this(Integer.MAX_VALUE);
        addAll(c);
    }

    @Override public void put(E e) {
        if (!offer(e)) throw new IllegalStateException("LinkedBlockingQueue.put would block forever (single thread)");
    }

    @Override public boolean offer(E e, long timeout, java.util.concurrent.TimeUnit unit) { return offer(e); }

    @Override public boolean offer(E e) {
        if (size() >= capacity) return false;
        return super.offer(e);
    }

    @Override public boolean add(E e) {
        if (!offer(e)) throw new IllegalStateException("Queue full");
        return true;
    }

    @Override public E take() {
        E e = poll();
        if (e == null) throw new IllegalStateException("LinkedBlockingQueue.take would block forever (single thread)");
        return e;
    }

    @Override public E poll(long timeout, java.util.concurrent.TimeUnit unit) { return poll(); }

    @Override public int remainingCapacity() { return capacity - size(); }

    @Override public int drainTo(java.util.Collection<? super E> c) { return drainTo(c, Integer.MAX_VALUE); }

    @Override public int drainTo(java.util.Collection<? super E> c, int max) {
        int n = 0;
        for (E e; n < max && (e = poll()) != null; n++) c.add(e);
        return n;
    }
}
