package probe.crypto;

/** PBKDF2 (RFC 8018) over HMAC. */
public final class Pbkdf2 {
    private Pbkdf2() {}

    /** [prf] is the Java HMAC name ("HmacSHA512"); returns null when it is not supported. keyBits must be a multiple of 8. */
    public static byte[] derive(String prf, byte[] password, byte[] salt, int iterations, int keyBits) {
        Hmac h = Hmac.forName(prf);
        if (h == null) return null;
        int hl = h.length();
        int want = keyBits / 8;
        byte[] out = new byte[want];
        h.init(password.length == 0 ? new byte[1] : password);
        byte[] block = new byte[salt.length + 4];
        System.arraycopy(salt, 0, block, 0, salt.length);
        for (int i = 1, pos = 0; pos < want; i++, pos += hl) {
            Digest.putBe32(block, salt.length, i);
            h.update(block, 0, block.length);
            byte[] u = h.doFinal();
            byte[] t = u.clone();
            for (int c = 1; c < iterations; c++) {
                h.update(u, 0, u.length);
                u = h.doFinal();
                for (int k = 0; k < t.length; k++) t[k] ^= u[k];
            }
            System.arraycopy(t, 0, out, pos, Math.min(hl, want - pos));
        }
        return out;
    }
}
