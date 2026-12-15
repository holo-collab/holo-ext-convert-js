package android.hardware.display;

import android.view.Surface;

/** Minimal DisplayManager stand-in returning a stub VirtualDisplay. */
public final class DisplayManager {
    public VirtualDisplay createVirtualDisplay(String name, int width, int height, int densityDpi, Surface surface, int flags) {
        return new VirtualDisplay();
    }
}
