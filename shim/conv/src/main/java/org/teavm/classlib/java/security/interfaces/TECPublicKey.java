package org.teavm.classlib.java.security.interfaces;

import org.teavm.classlib.java.security.TPublicKey;

public interface TECPublicKey extends TPublicKey, TECKey {
    java.security.spec.ECPoint getW();
}
