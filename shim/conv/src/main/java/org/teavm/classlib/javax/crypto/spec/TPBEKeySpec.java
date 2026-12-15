package org.teavm.classlib.javax.crypto.spec;

public class TPBEKeySpec implements java.security.spec.KeySpec {
    private char[] password;
    private final byte[] salt;
    private final int iterationCount;
    private final int keyLength;

    public TPBEKeySpec(char[] password) {
        this.password = password == null ? new char[0] : password.clone();
        this.salt = null;
        this.iterationCount = 0;
        this.keyLength = 0;
    }

    public TPBEKeySpec(char[] password, byte[] salt, int iterationCount, int keyLength) {
        if (salt == null) throw new NullPointerException("the salt parameter must be non-null");
        if (salt.length == 0) throw new IllegalArgumentException("the salt parameter must not be empty");
        if (iterationCount <= 0) throw new IllegalArgumentException("invalid iterationCount value");
        if (keyLength <= 0) throw new IllegalArgumentException("invalid keyLength value");
        this.password = password == null ? new char[0] : password.clone();
        this.salt = salt.clone();
        this.iterationCount = iterationCount;
        this.keyLength = keyLength;
    }

    public TPBEKeySpec(char[] password, byte[] salt, int iterationCount) {
        this(password, salt, iterationCount, 1);
    }

    public final void clearPassword() { if (password != null) java.util.Arrays.fill(password, ' '); password = null; }

    public final char[] getPassword() {
        if (password == null) throw new IllegalStateException("password has been cleared");
        return password.clone();
    }

    public final byte[] getSalt() { return salt == null ? null : salt.clone(); }
    public final int getIterationCount() { return iterationCount; }
    public final int getKeyLength() { return keyLength; }
}
