package org.teavm.classlib.java.security;

public final class TAllPermission extends TPermission {
    public TAllPermission() { super("<all permissions>"); }
    public TAllPermission(String name, String actions) { super("<all permissions>"); }

    @Override public boolean implies(TPermission p) { return true; }
}
