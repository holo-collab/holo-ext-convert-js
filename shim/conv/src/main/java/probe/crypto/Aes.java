package probe.crypto;

/** The AES block cipher (FIPS 197) with 128, 192 and 256 bit keys, using lookup tables built when the class loads. */
final class Aes {
    private static final byte[] SB = new byte[256];
    private static final byte[] ISB = new byte[256];
    private static final int[] TE0 = new int[256], TE1 = new int[256], TE2 = new int[256], TE3 = new int[256];
    private static final int[] TD0 = new int[256], TD1 = new int[256], TD2 = new int[256], TD3 = new int[256];

    static {
        // S-box from its definition: multiplicative inverse in GF(2^8), then the affine step.
        int p = 1, q = 1;
        do {
            p = (p ^ (p << 1) ^ ((p & 0x80) != 0 ? 0x1b : 0)) & 255;
            q ^= q << 1;
            q ^= q << 2;
            q ^= q << 4;
            q &= 255;
            if ((q & 0x80) != 0) q ^= 0x09;
            int x = q ^ rotl8(q, 1) ^ rotl8(q, 2) ^ rotl8(q, 3) ^ rotl8(q, 4);
            SB[p] = (byte) (x ^ 0x63);
        } while (p != 1);
        SB[0] = 0x63;
        for (int i = 0; i < 256; i++) ISB[SB[i] & 255] = (byte) i;
        for (int i = 0; i < 256; i++) {
            int s = SB[i] & 255;
            int e = mul(s, 2) << 24 | s << 16 | s << 8 | mul(s, 3);
            TE0[i] = e;
            TE1[i] = Integer.rotateRight(e, 8);
            TE2[i] = Integer.rotateRight(e, 16);
            TE3[i] = Integer.rotateRight(e, 24);
            int t = ISB[i] & 255;
            int d = mul(t, 14) << 24 | mul(t, 9) << 16 | mul(t, 13) << 8 | mul(t, 11);
            TD0[i] = d;
            TD1[i] = Integer.rotateRight(d, 8);
            TD2[i] = Integer.rotateRight(d, 16);
            TD3[i] = Integer.rotateRight(d, 24);
        }
    }

    private static int rotl8(int x, int n) { return ((x << n) | (x >>> (8 - n))) & 255; }

    private static int mul(int a, int b) {
        int r = 0;
        while (b != 0) {
            if ((b & 1) != 0) r ^= a;
            a = (a << 1) ^ ((a & 0x80) != 0 ? 0x11b : 0);
            b >>= 1;
        }
        return r & 255;
    }

    private final int rounds;
    private final int[] ek;
    private final int[] dk;

    /** Throws IllegalArgumentException unless the key has 16, 24 or 32 bytes. */
    Aes(byte[] key) {
        int nk = key.length / 4;
        if (key.length != 16 && key.length != 24 && key.length != 32) throw new IllegalArgumentException("Invalid AES key length: " + key.length + " bytes");
        rounds = nk + 6;
        int total = 4 * (rounds + 1);
        ek = new int[total];
        for (int i = 0; i < nk; i++) ek[i] = Digest.be32(key, 4 * i);
        int rcon = 1;
        for (int i = nk; i < total; i++) {
            int t = ek[i - 1];
            if (i % nk == 0) {
                t = subWord(Integer.rotateLeft(t, 8)) ^ (rcon << 24);
                rcon = mul(rcon, 2);
            } else if (nk > 6 && i % nk == 4) {
                t = subWord(t);
            }
            ek[i] = ek[i - nk] ^ t;
        }
        dk = new int[total];
        for (int r = 0; r <= rounds; r++) {
            for (int c = 0; c < 4; c++) {
                int w = ek[4 * (rounds - r) + c];
                dk[4 * r + c] = (r == 0 || r == rounds) ? w
                        : TD0[SB[w >>> 24] & 255] ^ TD1[SB[(w >>> 16) & 255] & 255] ^ TD2[SB[(w >>> 8) & 255] & 255] ^ TD3[SB[w & 255] & 255];
            }
        }
    }

    private static int subWord(int w) {
        return (SB[w >>> 24] & 255) << 24 | (SB[(w >>> 16) & 255] & 255) << 16 | (SB[(w >>> 8) & 255] & 255) << 8 | (SB[w & 255] & 255);
    }

    void encrypt(byte[] in, int io, byte[] out, int oo) {
        int s0 = Digest.be32(in, io) ^ ek[0], s1 = Digest.be32(in, io + 4) ^ ek[1];
        int s2 = Digest.be32(in, io + 8) ^ ek[2], s3 = Digest.be32(in, io + 12) ^ ek[3];
        int k = 4;
        for (int r = 1; r < rounds; r++) {
            int t0 = TE0[s0 >>> 24] ^ TE1[(s1 >>> 16) & 255] ^ TE2[(s2 >>> 8) & 255] ^ TE3[s3 & 255] ^ ek[k];
            int t1 = TE0[s1 >>> 24] ^ TE1[(s2 >>> 16) & 255] ^ TE2[(s3 >>> 8) & 255] ^ TE3[s0 & 255] ^ ek[k + 1];
            int t2 = TE0[s2 >>> 24] ^ TE1[(s3 >>> 16) & 255] ^ TE2[(s0 >>> 8) & 255] ^ TE3[s1 & 255] ^ ek[k + 2];
            int t3 = TE0[s3 >>> 24] ^ TE1[(s0 >>> 16) & 255] ^ TE2[(s1 >>> 8) & 255] ^ TE3[s2 & 255] ^ ek[k + 3];
            s0 = t0; s1 = t1; s2 = t2; s3 = t3;
            k += 4;
        }
        Digest.putBe32(out, oo, last(SB, s0, s1, s2, s3) ^ ek[k]);
        Digest.putBe32(out, oo + 4, last(SB, s1, s2, s3, s0) ^ ek[k + 1]);
        Digest.putBe32(out, oo + 8, last(SB, s2, s3, s0, s1) ^ ek[k + 2]);
        Digest.putBe32(out, oo + 12, last(SB, s3, s0, s1, s2) ^ ek[k + 3]);
    }

    void decrypt(byte[] in, int io, byte[] out, int oo) {
        int s0 = Digest.be32(in, io) ^ dk[0], s1 = Digest.be32(in, io + 4) ^ dk[1];
        int s2 = Digest.be32(in, io + 8) ^ dk[2], s3 = Digest.be32(in, io + 12) ^ dk[3];
        int k = 4;
        for (int r = 1; r < rounds; r++) {
            int t0 = TD0[s0 >>> 24] ^ TD1[(s3 >>> 16) & 255] ^ TD2[(s2 >>> 8) & 255] ^ TD3[s1 & 255] ^ dk[k];
            int t1 = TD0[s1 >>> 24] ^ TD1[(s0 >>> 16) & 255] ^ TD2[(s3 >>> 8) & 255] ^ TD3[s2 & 255] ^ dk[k + 1];
            int t2 = TD0[s2 >>> 24] ^ TD1[(s1 >>> 16) & 255] ^ TD2[(s0 >>> 8) & 255] ^ TD3[s3 & 255] ^ dk[k + 2];
            int t3 = TD0[s3 >>> 24] ^ TD1[(s2 >>> 16) & 255] ^ TD2[(s1 >>> 8) & 255] ^ TD3[s0 & 255] ^ dk[k + 3];
            s0 = t0; s1 = t1; s2 = t2; s3 = t3;
            k += 4;
        }
        Digest.putBe32(out, oo, last(ISB, s0, s3, s2, s1) ^ dk[k]);
        Digest.putBe32(out, oo + 4, last(ISB, s1, s0, s3, s2) ^ dk[k + 1]);
        Digest.putBe32(out, oo + 8, last(ISB, s2, s1, s0, s3) ^ dk[k + 2]);
        Digest.putBe32(out, oo + 12, last(ISB, s3, s2, s1, s0) ^ dk[k + 3]);
    }

    private static int last(byte[] box, int a, int b, int c, int d) {
        return (box[a >>> 24] & 255) << 24 | (box[(b >>> 16) & 255] & 255) << 16 | (box[(c >>> 8) & 255] & 255) << 8 | (box[d & 255] & 255);
    }
}
