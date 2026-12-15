package org.teavm.classlib.java.security.interfaces;

import java.math.BigInteger;
import org.teavm.classlib.java.security.TPrivateKey;

public interface TECPrivateKey extends TPrivateKey, TECKey {
    BigInteger getS();
}
