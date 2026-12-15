package probe.crypto;

/** SHA-512, or SHA-384 (other start values, shorter output). */
final class Sha512 extends Digest {
    private final boolean is384;
    private final long[] h = new long[8];
    private final long[] w = new long[80];

    Sha512(boolean is384) {
        super(is384 ? "SHA-384" : "SHA-512", 128, is384 ? 48 : 64, false);
        this.is384 = is384;
        init();
    }

    @Override void init() { System.arraycopy(is384 ? Tables.SHA384_H : Tables.SHA512_H, 0, h, 0, 8); }

    @Override void compress(byte[] in, int off) {
        for (int i = 0; i < 16; i++) w[i] = be64(in, off + 8 * i);
        for (int i = 16; i < 80; i++) {
            long s0 = Long.rotateRight(w[i - 15], 1) ^ Long.rotateRight(w[i - 15], 8) ^ (w[i - 15] >>> 7);
            long s1 = Long.rotateRight(w[i - 2], 19) ^ Long.rotateRight(w[i - 2], 61) ^ (w[i - 2] >>> 6);
            w[i] = w[i - 16] + s0 + w[i - 7] + s1;
        }
        long a = h[0], b = h[1], c = h[2], d = h[3], e = h[4], f = h[5], g = h[6], hh = h[7];
        for (int i = 0; i < 80; i++) {
            long s1 = Long.rotateRight(e, 14) ^ Long.rotateRight(e, 18) ^ Long.rotateRight(e, 41);
            long ch = (e & f) ^ (~e & g);
            long t1 = hh + s1 + ch + Tables.SHA512_K[i] + w[i];
            long s0 = Long.rotateRight(a, 28) ^ Long.rotateRight(a, 34) ^ Long.rotateRight(a, 39);
            long maj = (a & b) ^ (a & c) ^ (b & c);
            long t2 = s0 + maj;
            hh = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2;
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e; h[5] += f; h[6] += g; h[7] += hh;
    }

    @Override byte[] output() {
        byte[] o = new byte[is384 ? 48 : 64];
        for (int i = 0; i < o.length / 8; i++) putBe64(o, 8 * i, h[i]);
        return o;
    }
}
