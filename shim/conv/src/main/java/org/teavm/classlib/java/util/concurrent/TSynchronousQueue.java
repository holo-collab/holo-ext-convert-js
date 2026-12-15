package org.teavm.classlib.java.util.concurrent;

/** Hand-over queue as the thread pool stand-ins use it: with one thread, a put or take that would wait fails (see TLinkedBlockingQueue). */
public class TSynchronousQueue<E> extends TLinkedBlockingQueue<E> {
    public TSynchronousQueue() { super(); }
    public TSynchronousQueue(boolean fair) { super(); }
}
