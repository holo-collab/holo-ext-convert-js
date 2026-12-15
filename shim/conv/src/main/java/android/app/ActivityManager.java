package android.app;

/** Minimal ActivityManager stand-in reporting plausible fixed device memory sizes. */
public class ActivityManager {
    public static class MemoryInfo {
        public long totalMem = 4L * 1024L * 1024L * 1024L;
        public long availMem = 2L * 1024L * 1024L * 1024L;
        public boolean lowMemory = false;

        public MemoryInfo() {}
    }

    public void getMemoryInfo(MemoryInfo outInfo) {
        if (outInfo == null) return;
        outInfo.totalMem = 4L * 1024L * 1024L * 1024L;
        outInfo.availMem = 2L * 1024L * 1024L * 1024L;
        outInfo.lowMemory = false;
    }
}
