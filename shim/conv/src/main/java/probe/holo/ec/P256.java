package probe.holo.ec;

import java.math.BigInteger;

/**
 * The P-256 curve (secp256r1) for modules: key pairs, the public key's X.509 form and SHA-256 ECDSA signatures in
 * the JDK's DER form. Plain big-number arithmetic, so it runs the same in a module and on the JVM. Randomness comes
 * from the caller (the module's SecureRandom asks the host).
 */
public final class P256 {
    private P256() {}

    static final BigInteger P = new BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16);
    static final BigInteger B = new BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16);
    static final BigInteger N = new BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551", 16);
    static final BigInteger GX = new BigInteger("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296", 16);
    static final BigInteger GY = new BigInteger("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5", 16);
    private static final BigInteger THREE = BigInteger.valueOf(3);

    /** SubjectPublicKeyInfo for an EC key on P-256, up to the uncompressed point's leading 0x04. */
    private static final byte[] SPKI_PREFIX = hex("3059301306072a8648ce3d020106082a8648ce3d030107034200");

    /** A private key from random bytes (at least 40, so that the reduction leaves no noticeable bias). */
    public static BigInteger privateFromSeed(byte[] seed) {
        if (seed.length < 40) throw new IllegalArgumentException("need at least 40 random bytes");
        return new BigInteger(1, seed).mod(N.subtract(BigInteger.ONE)).add(BigInteger.ONE);
    }

    /** The public point {x, y} of a private key. */
    public static BigInteger[] publicPoint(BigInteger d) {
        if (d.signum() <= 0 || d.compareTo(N) >= 0) throw new IllegalArgumentException("private key out of range");
        return toAffine(multiply(new BigInteger[] {GX, GY, BigInteger.ONE}, d));
    }

    /** The public key as the JDK's PublicKey.getEncoded() gives it (X.509, uncompressed point). */
    public static byte[] publicKeyX509(BigInteger[] q) {
        byte[] out = new byte[SPKI_PREFIX.length + 65];
        System.arraycopy(SPKI_PREFIX, 0, out, 0, SPKI_PREFIX.length);
        out[SPKI_PREFIX.length] = 4;
        put32(q[0], out, SPKI_PREFIX.length + 1);
        put32(q[1], out, SPKI_PREFIX.length + 33);
        return out;
    }

    /** SHA256withECDSA over data, DER-encoded as the JDK's Signature.sign() gives it. kSeed: at least 40 random bytes. */
    public static byte[] signSha256(BigInteger d, byte[] data, byte[] kSeed) {
        BigInteger e = new BigInteger(1, sha256(data));
        byte[] seed = kSeed.clone();
        for (int round = 0; ; round++) {
            BigInteger k = privateFromSeed(seed);
            BigInteger r = toAffine(multiply(new BigInteger[] {GX, GY, BigInteger.ONE}, k))[0].mod(N);
            if (r.signum() != 0) {
                BigInteger s = k.modInverse(N).multiply(e.add(r.multiply(d))).mod(N);
                if (s.signum() != 0) return der(r, s);
            }
            seed = sha256(concat(seed, new byte[] {(byte) round}));
            seed = concat(seed, new byte[8]);
        }
    }

    /** Checks a DER SHA256withECDSA signature against the public point q. */
    public static boolean verifySha256(BigInteger[] q, byte[] data, byte[] sig) {
        BigInteger[] rs;
        try { rs = parseDer(sig); } catch (RuntimeException ex) { return false; }
        BigInteger r = rs[0], s = rs[1];
        if (r.signum() <= 0 || r.compareTo(N) >= 0 || s.signum() <= 0 || s.compareTo(N) >= 0) return false;
        BigInteger e = new BigInteger(1, sha256(data));
        BigInteger w = s.modInverse(N);
        BigInteger[] a = multiply(new BigInteger[] {GX, GY, BigInteger.ONE}, e.multiply(w).mod(N));
        BigInteger[] b = multiply(new BigInteger[] {q[0], q[1], BigInteger.ONE}, r.multiply(w).mod(N));
        BigInteger[] sum = add(a, b);
        if (sum[2].signum() == 0) return false;
        return toAffine(sum)[0].mod(N).equals(r);
    }

    // Points in Jacobian form {X, Y, Z}; Z = 0 is the point at infinity.

    private static BigInteger[] multiply(BigInteger[] pt, BigInteger k) {
        BigInteger[] acc = {BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO};
        for (int i = k.bitLength() - 1; i >= 0; i--) {
            acc = twice(acc);
            if (k.testBit(i)) acc = add(acc, pt);
        }
        return acc;
    }

    private static BigInteger[] twice(BigInteger[] pt) {
        BigInteger x = pt[0], y = pt[1], z = pt[2];
        if (z.signum() == 0 || y.signum() == 0) return new BigInteger[] {BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO};
        BigInteger delta = z.multiply(z).mod(P);
        BigInteger gamma = y.multiply(y).mod(P);
        BigInteger beta = x.multiply(gamma).mod(P);
        BigInteger alpha = THREE.multiply(x.subtract(delta)).multiply(x.add(delta)).mod(P);
        BigInteger x3 = alpha.multiply(alpha).subtract(beta.shiftLeft(3)).mod(P);
        BigInteger z3 = y.add(z).pow(2).subtract(gamma).subtract(delta).mod(P);
        BigInteger y3 = alpha.multiply(beta.shiftLeft(2).subtract(x3)).subtract(gamma.multiply(gamma).shiftLeft(3)).mod(P);
        return new BigInteger[] {x3, y3, z3};
    }

    private static BigInteger[] add(BigInteger[] p1, BigInteger[] p2) {
        if (p1[2].signum() == 0) return p2;
        if (p2[2].signum() == 0) return p1;
        BigInteger z1s = p1[2].multiply(p1[2]).mod(P), z2s = p2[2].multiply(p2[2]).mod(P);
        BigInteger u1 = p1[0].multiply(z2s).mod(P), u2 = p2[0].multiply(z1s).mod(P);
        BigInteger s1 = p1[1].multiply(z2s).multiply(p2[2]).mod(P), s2 = p2[1].multiply(z1s).multiply(p1[2]).mod(P);
        if (u1.equals(u2)) {
            if (!s1.equals(s2)) return new BigInteger[] {BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO};
            return twice(p1);
        }
        BigInteger h = u2.subtract(u1).mod(P), r = s2.subtract(s1).mod(P);
        BigInteger h2 = h.multiply(h).mod(P), h3 = h2.multiply(h).mod(P), u1h2 = u1.multiply(h2).mod(P);
        BigInteger x3 = r.multiply(r).subtract(h3).subtract(u1h2.shiftLeft(1)).mod(P);
        BigInteger y3 = r.multiply(u1h2.subtract(x3)).subtract(s1.multiply(h3)).mod(P);
        BigInteger z3 = h.multiply(p1[2]).multiply(p2[2]).mod(P);
        return new BigInteger[] {x3, y3, z3};
    }

    private static BigInteger[] toAffine(BigInteger[] pt) {
        if (pt[2].signum() == 0) throw new ArithmeticException("point at infinity");
        BigInteger zi = pt[2].modInverse(P), zi2 = zi.multiply(zi).mod(P);
        return new BigInteger[] {pt[0].multiply(zi2).mod(P), pt[1].multiply(zi2).multiply(zi).mod(P)};
    }

    // Encoding helpers.

    private static byte[] der(BigInteger r, BigInteger s) {
        byte[] rb = r.toByteArray(), sb = s.toByteArray();
        int len = 2 + rb.length + 2 + sb.length;
        byte[] out = new byte[2 + len];
        int i = 0;
        out[i++] = 0x30; out[i++] = (byte) len;
        out[i++] = 0x02; out[i++] = (byte) rb.length; System.arraycopy(rb, 0, out, i, rb.length); i += rb.length;
        out[i++] = 0x02; out[i++] = (byte) sb.length; System.arraycopy(sb, 0, out, i, sb.length);
        return out;
    }

    private static BigInteger[] parseDer(byte[] sig) {
        if (sig.length < 8 || sig[0] != 0x30 || (sig[1] & 0xff) != sig.length - 2) throw new IllegalArgumentException("not DER");
        int i = 2;
        BigInteger[] out = new BigInteger[2];
        for (int k = 0; k < 2; k++) {
            if (sig[i++] != 0x02) throw new IllegalArgumentException("not an integer");
            int n = sig[i++] & 0xff;
            byte[] v = new byte[n];
            System.arraycopy(sig, i, v, 0, n);
            i += n;
            out[k] = new BigInteger(v);
        }
        if (i != sig.length) throw new IllegalArgumentException("trailing bytes");
        return out;
    }

    private static void put32(BigInteger v, byte[] out, int off) {
        byte[] b = v.toByteArray();
        int start = b.length > 32 ? b.length - 32 : 0, n = b.length - start;
        System.arraycopy(b, start, out, off + 32 - n, n);
    }

    private static byte[] sha256(byte[] data) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(data);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static byte[] hex(String s) {
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return out;
    }
}
