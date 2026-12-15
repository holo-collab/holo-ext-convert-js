package org.teavm.classlib.java.security;

/** Names only: a module runs without a security manager. */
public abstract class TPermission {
    private final String name;

    public TPermission(String name) { this.name = name; }

    public String getName() { return name; }
    public abstract boolean implies(TPermission p);
}
