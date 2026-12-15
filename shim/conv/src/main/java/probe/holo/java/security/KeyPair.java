package probe.holo.java.security;

/** Names only (see KeyPairGenerator). */
public final class KeyPair {
    private final java.security.PublicKey publicKey;
    private final java.security.PrivateKey privateKey;

    public KeyPair(java.security.PublicKey publicKey, java.security.PrivateKey privateKey) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }

    public java.security.PublicKey getPublic() { return publicKey; }
    public java.security.PrivateKey getPrivate() { return privateKey; }
}
