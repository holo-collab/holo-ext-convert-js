package android.provider;

import android.content.ContentResolver;

/** Settings namespaces: read-only defaults since a module has no device settings store. */
public class Settings {
    public static class Global {
        public static String getString(ContentResolver cr, String name) { return null; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
        public static long getLong(ContentResolver cr, String name, long def) { return def; }
        public static float getFloat(ContentResolver cr, String name, float def) { return def; }
    }

    public static class Secure {
        public static String getString(ContentResolver cr, String name) { return null; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
        public static long getLong(ContentResolver cr, String name, long def) { return def; }
        public static float getFloat(ContentResolver cr, String name, float def) { return def; }
    }

    public static class System {
        public static String getString(ContentResolver cr, String name) { return null; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
        public static long getLong(ContentResolver cr, String name, long def) { return def; }
        public static float getFloat(ContentResolver cr, String name, float def) { return def; }
    }
}
