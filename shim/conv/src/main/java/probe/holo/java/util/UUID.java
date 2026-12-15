package probe.holo.java.util;

/** Full 128-bit UUID stand-in supporting (long, long) construction, bit accessors and Comparable. */
public final class UUID implements java.io.Serializable, Comparable<UUID> {
    private final long mostSigBits;
    private final long leastSigBits;

    public UUID(long mostSigBits, long leastSigBits) {
        this.mostSigBits = mostSigBits;
        this.leastSigBits = leastSigBits;
    }

    public long getMostSignificantBits() { return mostSigBits; }
    public long getLeastSignificantBits() { return leastSigBits; }

    public int version() {
        return (int) ((mostSigBits >> 12) & 0x0fL);
    }

    public int variant() {
        return (int) ((leastSigBits >>> (64 - (leastSigBits >>> 62))) & (leastSigBits >> 63));
    }

    private static UUID fromBytes(byte[] b) {
        long msb = 0L;
        long lsb = 0L;
        for (int i = 0; i < 8; i++) msb = (msb << 8) | (b[i] & 0xffL);
        for (int i = 8; i < 16; i++) lsb = (lsb << 8) | (b[i] & 0xffL);
        return new UUID(msb, lsb);
    }

    public static UUID randomUUID() {
        byte[] b = new byte[16];
        probe.Host.randomBytes(b);
        b[6] = (byte) ((b[6] & 0x0f) | 0x40);
        b[8] = (byte) ((b[8] & 0x3f) | 0x80);
        return fromBytes(b);
    }

    public static UUID nameUUIDFromBytes(byte[] name) {
        byte[] d;
        try {
            d = java.security.MessageDigest.getInstance("MD5").digest(name);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        d[6] = (byte) ((d[6] & 0x0f) | 0x30);
        d[8] = (byte) ((d[8] & 0x3f) | 0x80);
        return fromBytes(d);
    }

    public static UUID fromString(String name) {
        if (name == null) throw new NullPointerException("UUID string is null");
        String[] parts = name.split("-");
        if (parts.length != 5) throw new IllegalArgumentException("Invalid UUID string: " + name);
        long msb = (Long.parseLong(parts[0], 16) << 32)
                | (Long.parseLong(parts[1], 16) << 16)
                | Long.parseLong(parts[2], 16);
        long lsb = (Long.parseLong(parts[3], 16) << 48)
                | Long.parseLong(parts[4], 16);
        return new UUID(msb, lsb);
    }

    @Override
    public int compareTo(UUID val) {
        if (this.mostSigBits != val.mostSigBits) {
            return this.mostSigBits < val.mostSigBits ? -1 : 1;
        }
        return this.leastSigBits == val.leastSigBits ? 0 : (this.leastSigBits < val.leastSigBits ? -1 : 1);
    }

    private static void appendHex(StringBuilder sb, long val, int digits) {
        for (int shift = (digits - 1) * 4; shift >= 0; shift -= 4) {
            sb.append("0123456789abcdef".charAt((int) ((val >>> shift) & 0xfL)));
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(36);
        appendHex(sb, mostSigBits >>> 32, 8);
        sb.append('-');
        appendHex(sb, (mostSigBits >>> 16) & 0xffffL, 4);
        sb.append('-');
        appendHex(sb, mostSigBits & 0xffffL, 4);
        sb.append('-');
        appendHex(sb, (leastSigBits >>> 48) & 0xffffL, 4);
        sb.append('-');
        appendHex(sb, leastSigBits & 0xffffffffffffL, 12);
        return sb.toString();
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof UUID)) return false;
        UUID o = (UUID) obj;
        return mostSigBits == o.mostSigBits && leastSigBits == o.leastSigBits;
    }

    @Override
    public int hashCode() {
        long hilo = mostSigBits ^ leastSigBits;
        return ((int) (hilo >> 32)) ^ (int) hilo;
    }
}
