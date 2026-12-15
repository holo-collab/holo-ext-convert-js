package org.teavm.classlib.java.util.concurrent;

/** A queue for a one-thread module: nothing else can touch it while it is read. */
public class TConcurrentLinkedQueue<E> extends java.util.LinkedList<E> {
    public TConcurrentLinkedQueue() {}
    public TConcurrentLinkedQueue(java.util.Collection<? extends E> c) { addAll(c); }
}
