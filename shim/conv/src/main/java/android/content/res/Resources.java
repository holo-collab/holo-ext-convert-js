package android.content.res;

import android.util.DisplayMetrics;

/** Minimal Android Resources stand-in returning default configuration and display metrics. */
public class Resources {
    private static final Resources SYSTEM = new Resources();
    private final Configuration configuration = new Configuration();
    private final DisplayMetrics displayMetrics = new DisplayMetrics();

    public static Resources getSystem() { return SYSTEM; }
    public Configuration getConfiguration() { return configuration; }
    public DisplayMetrics getDisplayMetrics() { return displayMetrics; }
}
