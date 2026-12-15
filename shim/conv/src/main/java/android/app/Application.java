package android.app;
import android.content.SharedPreferences;
public class Application extends android.content.ContextWrapper {
    public static final Application instance = new Application();
    // There is no file system for the module: these folders only exist as names (writes fail, as on a read-only disk).
    public java.io.File getCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getExternalCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getCodeCacheDir() { return new java.io.File("/cache"); }
    public java.io.File getFilesDir() { return new java.io.File("/files"); }
    public interface ActivityLifecycleCallbacks {
        void onActivityCreated(Activity activity, android.os.Bundle savedInstanceState);
        void onActivityStarted(Activity activity);
        void onActivityResumed(Activity activity);
        void onActivityPaused(Activity activity);
        void onActivityStopped(Activity activity);
        void onActivitySaveInstanceState(Activity activity, android.os.Bundle outState);
        void onActivityDestroyed(Activity activity);
    }

    // The module has no screens, so there are no activities to report: the callbacks are accepted and never called.
    public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {}
    public void unregisterActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {}

    @Override public SharedPreferences getSharedPreferences(String name, int mode) { return new probe.HostPrefs(name); }
}
