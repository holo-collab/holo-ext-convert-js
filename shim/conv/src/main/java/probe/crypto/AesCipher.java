package probe.crypto;

/**
 * AES as javax.crypto.Cipher offers it: ECB, CBC, CTR and GCM, with PKCS5 padding or none.
 * Streaming: update() hands back what can be finished, doFinal() the rest. After doFinal the cipher
 * is back in the state init() left it (same key and IV), as with the JDK.
 * GCM keeps everything until doFinal (it returns nothing from update()); decryption must check the tag first.
 */
public final class AesCipher {
    /** A failure the caller maps to a checked exception: kind is "padding", "block" or "tag". */
    public static final class Failure extends RuntimeException {
        public final String kind;
        public Failure(String kind, String message) {
            super(message);
            this.kind = kind;
        }
    }

    private static final int ECB = 0, CBC = 1, CTR = 2, GCM = 3;
    private final int mode;
    private final boolean pad;
    private boolean encrypt;
    private Aes aes;
    private byte[] iv = new byte[0];
    private int tagBytes = 16;
    private byte[] chain;                       // CBC: previous ciphertext block; CTR: counter block
    private byte[] stream = new byte[16];       // CTR: current key stream block
    private int streamPos = 16;
    private byte[] pending = new byte[0];
    private byte[] aad = new byte[0];

    private AesCipher(int mode, boolean pad) {
        this.mode = mode;
        this.pad = pad;
    }

    /** "AES", "AES/CBC/PKCS5Padding", "AES/GCM/NoPadding" ...; null when not supported. */
    public static AesCipher forTransformation(String t) {
        String[] p = t.split("/");
        if (!p[0].equalsIgnoreCase("AES") || (p.length != 1 && p.length != 3)) return null;
        String m = p.length == 3 ? p[1].toUpperCase(java.util.Locale.ROOT) : "ECB";
        String pd = p.length == 3 ? p[2].toUpperCase(java.util.Locale.ROOT) : "PKCS5PADDING";
        boolean pad;
        if (pd.equals("PKCS5PADDING") || pd.equals("PKCS7PADDING")) pad = true;
        else if (pd.equals("NOPADDING")) pad = false;
        else return null;
        switch (m) {
            case "ECB": return new AesCipher(ECB, pad);
            case "CBC": return new AesCipher(CBC, pad);
            case "CTR": return pad ? null : new AesCipher(CTR, false);
            case "GCM": return pad ? null : new AesCipher(GCM, false);
            default: return null;
        }
    }

    public boolean needsIv() { return mode != ECB; }

    public byte[] iv() { return iv.length == 0 ? null : iv.clone(); }

    /** tagBits is only used by GCM. Throws IllegalArgumentException for a bad key, IV or tag length. */
    public void init(boolean encrypt, byte[] key, byte[] iv, int tagBits) {
        this.aes = new Aes(key);
        this.encrypt = encrypt;
        if (mode == ECB) {
            this.iv = new byte[0];
        } else if (mode == GCM) {
            if (iv == null || iv.length == 0) throw new IllegalArgumentException("GCM needs an IV");
            if (tagBits < 96 || tagBits > 128 || tagBits % 8 != 0) throw new IllegalArgumentException("Unsupported GCM tag length: " + tagBits);
            this.iv = iv.clone();
            this.tagBytes = tagBits / 8;
        } else {
            if (iv == null) {
                if (!encrypt) throw new IllegalArgumentException("Parameters missing");
                iv = new byte[16];
                probe.Host.randomBytes(iv);
            }
            if (iv.length != 16) throw new IllegalArgumentException("Wrong IV length: must be 16 bytes long");
            this.iv = iv.clone();
        }
        restart();
    }

    private void restart() {
        pending = new byte[0];
        aad = new byte[0];
        streamPos = 16;
        chain = mode == CBC || mode == CTR ? iv.clone() : null;
    }

    public void updateAAD(byte[] a, int off, int len) {
        if (mode != GCM) throw new IllegalStateException("AAD is only for GCM");
        byte[] n = new byte[aad.length + len];
        System.arraycopy(aad, 0, n, 0, aad.length);
        System.arraycopy(a, off, n, aad.length, len);
        aad = n;
    }

    public byte[] update(byte[] in, int off, int len) {
        append(in, off, len);
        int take;
        if (mode == GCM) take = 0;
        else if (mode == CTR) take = pending.length;
        else if (!encrypt && pad) take = pending.length >= 16 ? (pending.length - 1) / 16 * 16 : 0;
        else take = pending.length / 16 * 16;
        if (take == 0) return null;
        byte[] out = process(pending, 0, take);
        pending = slice(pending, take, pending.length - take);
        return out;
    }

    public byte[] doFinal(byte[] in, int off, int len) {
        append(in, off, len);
        byte[] data = pending;
        byte[] out;
        if (mode == GCM) {
            out = gcm(data);
        } else if (mode == CTR) {
            out = process(data, 0, data.length);
        } else if (encrypt) {
            if (pad) {
                int n = 16 - data.length % 16;
                byte[] padded = new byte[data.length + n];
                System.arraycopy(data, 0, padded, 0, data.length);
                for (int i = data.length; i < padded.length; i++) padded[i] = (byte) n;
                data = padded;
            } else if (data.length % 16 != 0) {
                throw new Failure("block", "Input length not multiple of 16 bytes");
            }
            out = process(data, 0, data.length);
        } else {
            if (data.length % 16 != 0) throw new Failure("block", "Input length must be multiple of 16 when decrypting with padded cipher");
            out = process(data, 0, data.length);
            if (pad) {
                int n = out.length == 0 ? 0 : out[out.length - 1] & 255;
                boolean ok = n >= 1 && n <= 16 && n <= out.length;
                for (int i = 0; ok && i < n; i++) if ((out[out.length - 1 - i] & 255) != n) ok = false;
                if (!ok) throw new Failure("padding", "Given final block not properly padded. Such issues can arise if a bad key is used during decryption.");
                out = slice(out, 0, out.length - n);
            }
        }
        restart();
        return out;
    }

    private void append(byte[] in, int off, int len) {
        byte[] n = new byte[pending.length + len];
        System.arraycopy(pending, 0, n, 0, pending.length);
        System.arraycopy(in, off, n, pending.length, len);
        pending = n;
    }

    private static byte[] slice(byte[] b, int off, int len) {
        byte[] r = new byte[len];
        System.arraycopy(b, off, r, 0, len);
        return r;
    }

    /** ECB, CBC and CTR over whole blocks (CTR: any length). */
    private byte[] process(byte[] in, int off, int len) {
        byte[] out = new byte[len];
        if (mode == CTR) {
            for (int i = 0; i < len; i++) {
                if (streamPos == 16) {
                    aes.encrypt(chain, 0, stream, 0);
                    for (int j = 15; j >= 0 && ++chain[j] == 0; j--) { }
                    streamPos = 0;
                }
                out[i] = (byte) (in[off + i] ^ stream[streamPos++]);
            }
            return out;
        }
        byte[] tmp = new byte[16];
        for (int o = 0; o < len; o += 16) {
            if (mode == ECB) {
                if (encrypt) aes.encrypt(in, off + o, out, o); else aes.decrypt(in, off + o, out, o);
            } else if (encrypt) {
                for (int i = 0; i < 16; i++) tmp[i] = (byte) (in[off + o + i] ^ chain[i]);
                aes.encrypt(tmp, 0, out, o);
                System.arraycopy(out, o, chain, 0, 16);
            } else {
                aes.decrypt(in, off + o, out, o);
                for (int i = 0; i < 16; i++) out[o + i] ^= chain[i];
                System.arraycopy(in, off + o, chain, 0, 16);
            }
        }
        return out;
    }

    // ---- GCM (NIST SP 800-38D) ----

    private byte[] gcm(byte[] data) {
        byte[] zero = new byte[16];
        byte[] hb = new byte[16];
        aes.encrypt(zero, 0, hb, 0);
        long hh = Digest.be64(hb, 0), hl = Digest.be64(hb, 8);
        byte[] j0 = new byte[16];
        if (iv.length == 12) {
            System.arraycopy(iv, 0, j0, 0, 12);
            j0[15] = 1;
        } else {
            long[] y = new long[2];
            ghashData(y, hh, hl, iv);
            byte[] lens = new byte[16];
            Digest.putBe64(lens, 8, (long) iv.length * 8);
            ghashBlock(y, hh, hl, lens, 0);
            Digest.putBe64(j0, 0, y[0]);
            Digest.putBe64(j0, 8, y[1]);
        }
        byte[] body = data;
        byte[] tag = null;
        if (!encrypt) {
            if (data.length < tagBytes) throw new Failure("tag", "Input data too short to contain an expected tag length of " + tagBytes + "bytes");
            tag = slice(data, data.length - tagBytes, tagBytes);
            body = slice(data, 0, data.length - tagBytes);
        }
        byte[] ctr = j0.clone();
        byte[] ks = new byte[16];
        byte[] result = new byte[body.length];
        for (int o = 0; o < body.length; o += 16) {
            for (int j = 15; j >= 12 && ++ctr[j] == 0; j--) { }
            aes.encrypt(ctr, 0, ks, 0);
            int n = Math.min(16, body.length - o);
            for (int i = 0; i < n; i++) result[o + i] = (byte) (body[o + i] ^ ks[i]);
        }
        byte[] cipherText = encrypt ? result : body;
        long[] y = new long[2];
        ghashData(y, hh, hl, aad);
        ghashData(y, hh, hl, cipherText);
        byte[] lens = new byte[16];
        Digest.putBe64(lens, 0, (long) aad.length * 8);
        Digest.putBe64(lens, 8, (long) cipherText.length * 8);
        ghashBlock(y, hh, hl, lens, 0);
        byte[] s = new byte[16];
        Digest.putBe64(s, 0, y[0]);
        Digest.putBe64(s, 8, y[1]);
        byte[] ej0 = new byte[16];
        aes.encrypt(j0, 0, ej0, 0);
        for (int i = 0; i < 16; i++) s[i] ^= ej0[i];
        if (encrypt) {
            byte[] out = new byte[result.length + tagBytes];
            System.arraycopy(result, 0, out, 0, result.length);
            System.arraycopy(s, 0, out, result.length, tagBytes);
            return out;
        }
        int diff = 0;
        for (int i = 0; i < tagBytes; i++) diff |= s[i] ^ tag[i];
        if (diff != 0) throw new Failure("tag", "Tag mismatch");
        return result;
    }

    /** y = (y xor block) * H over the data, zero padded to whole blocks. */
    private static void ghashData(long[] y, long hh, long hl, byte[] d) {
        byte[] blk = new byte[16];
        for (int o = 0; o < d.length; o += 16) {
            int n = Math.min(16, d.length - o);
            java.util.Arrays.fill(blk, (byte) 0);
            System.arraycopy(d, o, blk, 0, n);
            ghashBlock(y, hh, hl, blk, 0);
        }
    }

    private static void ghashBlock(long[] y, long hh, long hl, byte[] b, int off) {
        long x0 = y[0] ^ Digest.be64(b, off), x1 = y[1] ^ Digest.be64(b, off + 8);
        long z0 = 0, z1 = 0, v0 = hh, v1 = hl;
        for (int i = 0; i < 128; i++) {
            long bit = i < 64 ? (x0 >>> (63 - i)) & 1 : (x1 >>> (127 - i)) & 1;
            if (bit != 0) { z0 ^= v0; z1 ^= v1; }
            boolean lsb = (v1 & 1) != 0;
            v1 = (v1 >>> 1) | (v0 << 63);
            v0 >>>= 1;
            if (lsb) v0 ^= 0xe100000000000000L;
        }
        y[0] = z0;
        y[1] = z1;
    }
}
