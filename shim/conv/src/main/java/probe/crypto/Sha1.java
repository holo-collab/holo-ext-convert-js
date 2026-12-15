package probe.crypto;

final class Sha1 extends Digest {
    private int h0, h1, h2, h3, h4;
    private final int[] w = new int[80];

    Sha1() {
        super("SHA-1", 64, 20, false);
        init();
    }

    @Override void init() { h0 = 0x67452301; h1 = 0xefcdab89; h2 = 0x98badcfe; h3 = 0x10325476; h4 = 0xc3d2e1f0; }

    @Override void compress(byte[] in, int off) {
        for (int i = 0; i < 16; i++) w[i] = be32(in, off + 4 * i);
        for (int i = 16; i < 80; i++) w[i] = Integer.rotateLeft(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);
        int a = h0, b = h1, c = h2, d = h3, e = h4;
        for (int i = 0; i < 80; i++) {
            int f, k;
            if (i < 20) { f = (b & c) | (~b & d); k = 0x5a827999; }
            else if (i < 40) { f = b ^ c ^ d; k = 0x6ed9eba1; }
            else if (i < 60) { f = (b & c) | (b & d) | (c & d); k = 0x8f1bbcdc; }
            else { f = b ^ c ^ d; k = 0xca62c1d6; }
            int t = Integer.rotateLeft(a, 5) + f + e + k + w[i];
            e = d; d = c; c = Integer.rotateLeft(b, 30); b = a; a = t;
        }
        h0 += a; h1 += b; h2 += c; h3 += d; h4 += e;
    }

    @Override byte[] output() {
        byte[] o = new byte[20];
        putBe32(o, 0, h0); putBe32(o, 4, h1); putBe32(o, 8, h2); putBe32(o, 12, h3); putBe32(o, 16, h4);
        return o;
    }
}
