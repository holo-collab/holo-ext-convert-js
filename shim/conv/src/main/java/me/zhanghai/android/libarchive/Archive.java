package me.zhanghai.android.libarchive;

/** Minimal libarchive native-bridge stand-in for Jellyfin extension comic archive code paths. */
public final class Archive {
    private Archive() {}

    public static long readNew() {
        throw new UnsupportedOperationException("libarchive is not available in a module");
    }

    public static void readSupportFilterAll(long archive) {}
    public static void readSupportFormatAll(long archive) {}
    public static void setCharset(long archive, byte[] charset) {}
    public static void readOpenFileName(long archive, byte[] filename, long blockSize) {}
    public static long readNextHeader(long archive) { return 0L; }
    public static void readDataIntoFd(long archive, int fd) {}
    public static void readFree(long archive) {}
}
