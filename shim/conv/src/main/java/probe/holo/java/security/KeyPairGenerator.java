package probe.holo.java.security;

/** Key pair generation is not offered in a module: asking for a generator works (so code that only names one loads),
 *  generating a pair fails with a clear text. */
public class KeyPairGenerator {
    private final String algorithm;

    private KeyPairGenerator(String algorithm) { this.algorithm = algorithm; }

    public static KeyPairGenerator getInstance(String algorithm) throws java.security.NoSuchAlgorithmException {
        if (algorithm == null) throw new java.security.NoSuchAlgorithmException("no algorithm");
        return new KeyPairGenerator(algorithm);
    }

    public String getAlgorithm() { return algorithm; }
    public void initialize(int keySize) {}
    public void initialize(int keySize, probe.holo.java.security.SecureRandom random) {}
    public void initialize(java.security.spec.AlgorithmParameterSpec params) {}
    public void initialize(java.security.spec.AlgorithmParameterSpec params, probe.holo.java.security.SecureRandom random) {}

    public KeyPair generateKeyPair() {
        throw new IllegalStateException("key pair generation (" + algorithm + ") is not available in a module");
    }

    public KeyPair genKeyPair() { return generateKeyPair(); }
}
