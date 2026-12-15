package android.content;
public abstract class Context {
    public static final int MODE_PRIVATE = 0;
    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public String getPackageName() { return "app.holo.probe"; }
    public Context getApplicationContext() { return this; }
    /** The module has no system services: every lookup answers null. */
    public Object getSystemService(String name) { return null; }
    public final <T> T getSystemService(Class<T> c) { return null; }
    public ClassLoader getClassLoader() { return Context.class.getClassLoader(); }
    public android.content.res.Resources getResources() { return android.content.res.Resources.getSystem(); }
    /** There is no storage of the app's own to write to: the files folder is the root and nothing is created in it. */
    public java.io.File getFilesDir() { return new java.io.File("/"); }
    public java.io.File getCacheDir() { return new java.io.File("/"); }
    public ContentResolver getContentResolver() { return null; }
    /** No other app screens exist: starting one does nothing. */
    public void startActivity(Intent intent) {}
    public android.content.pm.ApplicationInfo getApplicationInfo() { return new android.content.pm.ApplicationInfo(); }
}
