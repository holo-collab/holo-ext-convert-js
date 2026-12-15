package probe.holo.java.security;

/** Key pairs in a module: EC on the P-256 curve is made here (see probe.holo.ec.P256). Asking for any other generator
 *  works (so code that only names one loads); generating such a pair fails with a clear text. */
public class KeyPairGenerator {
    private final String algorithm;

    private KeyPairGenerator(String algorithm) { this.algorithm = algorithm; }

    public static KeyPairGenerator getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        if (algorithm == null) throw new java.security.NoSuchAlgorithmException("no algorithm");
        return new KeyPairGenerator(algorithm);
    }

    /** The curve or size asked for; null = the default (P-256 for EC, as on Android). */
    private String shape;

    public String getAlgorithm() { return algorithm; }
    public void initialize(int keySize) { shape = String.valueOf(keySize); }
    public void initialize(int keySize, probe.holo.java.security.SecureRandom random) { initialize(keySize); }
    public void initialize(java.security.spec.AlgorithmParameterSpec params) {
        shape = params instanceof java.security.spec.ECGenParameterSpec ? ((java.security.spec.ECGenParameterSpec) params).getName() : "other parameters";
    }
    public void initialize(java.security.spec.AlgorithmParameterSpec params, probe.holo.java.security.SecureRandom random) { initialize(params); }

    private boolean isP256() {
        if (!"EC".equalsIgnoreCase(algorithm)) return false;
        if (shape == null) return true;
        switch (shape) {
            case "256": case "secp256r1": case "prime256v1": case "P-256": case "NIST P-256": return true;
            default: return false;
        }
    }

    public KeyPair generateKeyPair() {
        if (!isP256()) {
            String what = shape == null ? algorithm : algorithm + " " + shape;
            throw new IllegalStateException("key pair generation (" + what + ") is not available in a module");
        }
        byte[] seed = new byte[48];
        new SecureRandom().nextBytes(seed);
        Object[] pair = probe.holo.ec.EcKeys.generate(seed);
        return new KeyPair((java.security.PublicKey) pair[0], (java.security.PrivateKey) pair[1]);
    }

    public KeyPair genKeyPair() { return generateKeyPair(); }
}
