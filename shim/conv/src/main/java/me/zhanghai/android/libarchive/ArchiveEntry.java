package me.zhanghai.android.libarchive;

/** Minimal libarchive ArchiveEntry stand-in. */
public final class ArchiveEntry {
    private ArchiveEntry() {}

    public static int filetype(long entry) { return 0; }
    public static byte[] pathname(long entry) { return new byte[0]; }
    public static String pathnameUtf8(long entry) { return ""; }
}
