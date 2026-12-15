package probe.holo.java.security;

import java.util.Random;

/**
 * java.security.SecureRandom for the module. TeaVM's own class is a time-seeded generator; this one
 * asks the host for random bytes (the WASI random_get call, through getentropy) for every request.
 * How good the bytes are is up to the host: see REPORT2.md.
 */
public class SecureRandom extends Random {
    private final byte[] pool = new byte[256];
    private int poolPos = pool.length;

    public SecureRandom() {}

    public SecureRandom(byte[] seed) {}

    public static SecureRandom getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        switch (algorithm) {
            case "SHA1PRNG": case "NativePRNG": case "NativePRNGBlocking": case "NativePRNGNonBlocking": case "DRBG":
                return new SecureRandom();
            default:
                throw new java.security.NoSuchAlgorithmException(algorithm + " SecureRandom not available");
        }
    }

    public String getAlgorithm() { return "NativePRNG"; }

    /** Seeding adds nothing: the bytes come from the host. */
    public void setSeed(byte[] seed) {}

    @Override public void setSeed(long seed) {}

    public byte[] generateSeed(int n) {
        byte[] b = new byte[n];
        nextBytes(b);
        return b;
    }

    public void nextBytes(byte[] out) {
        for (int i = 0; i < out.length; i++) {
            if (poolPos == pool.length) {
                probe.Host.randomBytes(pool);
                poolPos = 0;
            }
            out[i] = pool[poolPos++];
        }
    }

    @Override protected int next(int bits) {
        byte[] b = new byte[4];
        nextBytes(b);
        int v = (b[0] & 255) << 24 | (b[1] & 255) << 16 | (b[2] & 255) << 8 | (b[3] & 255);
        return v >>> (32 - bits);
    }
}
