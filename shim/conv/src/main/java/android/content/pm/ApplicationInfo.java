package android.content.pm;

/** What the module answers about "its app": a release build of the host app, nothing debuggable. */
public class ApplicationInfo {
    public static final int FLAG_SYSTEM = 1, FLAG_DEBUGGABLE = 2, FLAG_HAS_CODE = 4, FLAG_ALLOW_BACKUP = 32768;

    public int flags = FLAG_HAS_CODE;
    public String packageName = "eu.kanade.tachiyomi";
    public String name = null;
    public String processName = "eu.kanade.tachiyomi";
    public String sourceDir = "";
    public String publicSourceDir = "";
    public String dataDir = "";
    public String nativeLibraryDir = "";
    public int targetSdkVersion = 34;
    public int minSdkVersion = 26;
    public boolean enabled = true;
    public int uid = 0;
}
