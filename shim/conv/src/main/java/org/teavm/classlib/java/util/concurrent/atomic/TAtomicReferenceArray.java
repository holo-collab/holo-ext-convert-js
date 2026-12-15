package org.teavm.classlib.java.util.concurrent.atomic;

/** Probe addition to TeaVM's class library: single-threaded AtomicReferenceArray. */
public class TAtomicReferenceArray<E> {
    private final Object[] array;
    public TAtomicReferenceArray(int length) { array = new Object[length]; }
    public TAtomicReferenceArray(E[] src) { array = src.clone(); }
    public final int length() { return array.length; }
    @SuppressWarnings("unchecked") public final E get(int i) { return (E) array[i]; }
    public final void set(int i, E v) { array[i] = v; }
    public final void lazySet(int i, E v) { array[i] = v; }
    @SuppressWarnings("unchecked") public final E getAndSet(int i, E v) { E old = (E) array[i]; array[i] = v; return old; }
    public final boolean compareAndSet(int i, E expect, E update) { if (array[i] != expect) return false; array[i] = update; return true; }
    public final boolean weakCompareAndSet(int i, E expect, E update) { return compareAndSet(i, expect, update); }
    public final boolean weakCompareAndSetVolatile(int i, E expect, E update) { return compareAndSet(i, expect, update); }
    public final E getPlain(int i) { return get(i); }
    public final void setPlain(int i, E v) { set(i, v); }
    public final E getAcquire(int i) { return get(i); }
    public final void setRelease(int i, E v) { set(i, v); }
}
