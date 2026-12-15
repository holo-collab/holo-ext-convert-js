package android.hardware.display;

import android.view.Display;

/** Minimal VirtualDisplay stand-in for offscreen WebView rendering helpers. */
public final class VirtualDisplay {
    private final Display display = new Display();

    public Display getDisplay() { return display; }
    public void release() {}
}
