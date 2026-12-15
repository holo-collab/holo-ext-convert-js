package probe;

import org.teavm.extension.spi.substitution.SubstitutionPolicy;
import org.teavm.extension.spi.substitution.SubstitutionSink;

/**
 * Compile-time: TeaVM replaces java.* classes by its own T-prefixed ones (org.teavm.classlib.java.TName).
 * The same rule is applied to the javax packages the stand-ins cover, so javax.crypto.Cipher becomes
 * org.teavm.classlib.javax.crypto.TCipher.
 */
public class HoloSubstitutionPolicy implements SubstitutionPolicy {
    @Override
    public void contribute(SubstitutionSink sink) {
        sink.selectClasses(n -> n.startsWith("javax.crypto.")
                        || n.startsWith("javax.net.")
                        || n.startsWith("javax.security.")
                        || n.startsWith("org.ietf.jgss."))
                .packagePrefix("org.teavm.classlib.")
                .simpleNamePrefix("T");
    }
}
