package probe.crypto;

/** SHA-256, or SHA-224 (other start values, shorter output). */
final class Sha256 extends Digest {
    private final boolean is224;
    private final int[] h = new int[8];
    private final int[] w = new int[64];

    Sha256(boolean is224) {
        super(is224 ? "SHA-224" : "SHA-256", 64, is224 ? 28 : 32, false);
        this.is224 = is224;
        init();
    }

    @Override void init() { System.arraycopy(is224 ? Tables.SHA224_H : Tables.SHA256_H, 0, h, 0, 8); }

    @Override void compress(byte[] in, int off) {
        for (int i = 0; i < 16; i++) w[i] = be32(in, off + 4 * i);
        for (int i = 16; i < 64; i++) {
            int s0 = Integer.rotateRight(w[i - 15], 7) ^ Integer.rotateRight(w[i - 15], 18) ^ (w[i - 15] >>> 3);
            int s1 = Integer.rotateRight(w[i - 2], 17) ^ Integer.rotateRight(w[i - 2], 19) ^ (w[i - 2] >>> 10);
            w[i] = w[i - 16] + s0 + w[i - 7] + s1;
        }
        int a = h[0], b = h[1], c = h[2], d = h[3], e = h[4], f = h[5], g = h[6], hh = h[7];
        for (int i = 0; i < 64; i++) {
            int s1 = Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25);
            int ch = (e & f) ^ (~e & g);
            int t1 = hh + s1 + ch + Tables.SHA256_K[i] + w[i];
            int s0 = Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22);
            int maj = (a & b) ^ (a & c) ^ (b & c);
            int t2 = s0 + maj;
            hh = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2;
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e; h[5] += f; h[6] += g; h[7] += hh;
    }

    @Override byte[] output() {
        byte[] o = new byte[is224 ? 28 : 32];
        for (int i = 0; i < o.length / 4; i++) putBe32(o, 4 * i, h[i]);
        return o;
    }
}
