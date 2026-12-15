package probe;

import org.teavm.extension.spi.reflection.SimpleReflectionPolicy;

/** Compile-time: what may be found by reflection in the module (TeaVM keeps no metadata otherwise). */
public class ProbeReflectionPolicy extends SimpleReflectionPolicy {
    @Override
    protected void setup() {
        // keiyoushi core's KeiSource swaps HttpSource's lazy `headers` delegate by reflection.
        selectClass("eu.kanade.tachiyomi.source.online.HttpSource").reflectableFields(named("headers$delegate"));
    }
}
