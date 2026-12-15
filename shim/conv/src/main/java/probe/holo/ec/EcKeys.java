package probe.holo.ec;

import java.math.BigInteger;

/** P-256 keys made in a module (see P256). */
public final class EcKeys {
    private EcKeys() {}

    public static final class Public implements java.security.PublicKey {
        final BigInteger[] point;
        Public(BigInteger[] point) { this.point = point; }
        @Override public String getAlgorithm() { return "EC"; }
        @Override public String getFormat() { return "X.509"; }
        @Override public byte[] getEncoded() { return P256.publicKeyX509(point); }
    }

    public static final class Private implements java.security.PrivateKey {
        final BigInteger d;
        Private(BigInteger d) { this.d = d; }
        @Override public String getAlgorithm() { return "EC"; }
        @Override public String getFormat() { return "PKCS#8"; }
        /** Not offered: the key stays inside the module. */
        @Override public byte[] getEncoded() { return null; }
    }

    /** A new P-256 key pair from the given random bytes (at least 40). */
    public static Object[] generate(byte[] seed) {
        BigInteger d = P256.privateFromSeed(seed);
        return new Object[] {new Public(P256.publicPoint(d)), new Private(d)};
    }

    public static byte[] sign(java.security.PrivateKey key, byte[] data, byte[] kSeed) {
        return P256.signSha256(((Private) key).d, data, kSeed);
    }

    public static boolean verify(java.security.PublicKey key, byte[] data, byte[] sig) {
        return P256.verifySha256(((Public) key).point, data, sig);
    }
}
