package org.teavm.classlib.java.util.concurrent;

/** Set kept as a list in insertion order (no other thread can change it while it is read). */
public class TCopyOnWriteArraySet<E> extends java.util.AbstractSet<E> {
    private final java.util.ArrayList<E> items = new java.util.ArrayList<>();

    public TCopyOnWriteArraySet() {}

    public TCopyOnWriteArraySet(java.util.Collection<? extends E> c) { addAll(c); }

    @Override public java.util.Iterator<E> iterator() { return new java.util.ArrayList<>(items).iterator(); }
    @Override public int size() { return items.size(); }
    @Override public boolean contains(Object o) { return items.contains(o); }

    @Override public boolean add(E e) {
        if (items.contains(e)) return false;
        items.add(e);
        return true;
    }

    @Override public boolean remove(Object o) { return items.remove(o); }
    @Override public void clear() { items.clear(); }
}
