package android.content;

/** Minimal ComponentName stand-in holding package and class names. */
public final class ComponentName {
    private final String pkg;
    private final String cls;

    public ComponentName(Context pkg, String cls) {
        this.pkg = pkg == null ? "" : pkg.getPackageName();
        this.cls = cls == null ? "" : cls;
    }

    public ComponentName(String pkg, String cls) {
        this.pkg = pkg == null ? "" : pkg;
        this.cls = cls == null ? "" : cls;
    }

    public String getPackageName() { return pkg; }
    public String getClassName() { return cls; }
}
