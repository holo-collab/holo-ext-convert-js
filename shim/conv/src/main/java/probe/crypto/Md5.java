package probe.crypto;

final class Md5 extends Digest {
    private static final int[] S = {7, 12, 17, 22, 5, 9, 14, 20, 4, 11, 16, 23, 6, 10, 15, 21};
    private int a, b, c, d;
    private final int[] x = new int[16];

    Md5() {
        super("MD5", 64, 16, true);
        init();
    }

    @Override void init() { a = 0x67452301; b = 0xefcdab89; c = 0x98badcfe; d = 0x10325476; }

    @Override void compress(byte[] in, int off) {
        for (int i = 0; i < 16; i++) x[i] = le32(in, off + 4 * i);
        int aa = a, bb = b, cc = c, dd = d;
        for (int i = 0; i < 64; i++) {
            int f, g;
            if (i < 16) { f = (bb & cc) | (~bb & dd); g = i; }
            else if (i < 32) { f = (dd & bb) | (~dd & cc); g = (5 * i + 1) & 15; }
            else if (i < 48) { f = bb ^ cc ^ dd; g = (3 * i + 5) & 15; }
            else { f = cc ^ (bb | ~dd); g = (7 * i) & 15; }
            int tmp = dd;
            dd = cc;
            cc = bb;
            bb = bb + Integer.rotateLeft(aa + f + Tables.MD5_K[i] + x[g], S[(i >> 4) * 4 + (i & 3)]);
            aa = tmp;
        }
        a += aa; b += bb; c += cc; d += dd;
    }

    @Override byte[] output() {
        byte[] o = new byte[16];
        putLe32(o, 0, a); putLe32(o, 4, b); putLe32(o, 8, c); putLe32(o, 12, d);
        return o;
    }
}
