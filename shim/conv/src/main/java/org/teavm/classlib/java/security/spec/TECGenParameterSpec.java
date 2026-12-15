package org.teavm.classlib.java.security.spec;

/** Names only (key pairs are not generated in a module): the name of a curve. */
public class TECGenParameterSpec implements TAlgorithmParameterSpec {
    private final String name;

    public TECGenParameterSpec(String name) { this.name = name; }

    public String getName() { return name; }
}
