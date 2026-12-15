package okhttp3.internal.publicsuffix;

import java.io.InputStream;
import okio.Source;

/**
 * OkHttp reads its public suffix list from a class-path resource, which the module does not have. The list is
 * embedded in the module instead (the same file OkHttp ships: PublicSuffixDatabase.list, see probe.ProbeResourcesPolicy).
 */
public final class EmbeddedPublicSuffixList extends BasePublicSuffixList {
    static final String RESOURCE = "/okhttp3/internal/publicsuffix/PublicSuffixDatabase.list";

    @Override public Object getPath() { return RESOURCE; }

    @Override public Source listSource() {
        InputStream in = EmbeddedPublicSuffixList.class.getResourceAsStream(RESOURCE);
        if (in == null) throw new IllegalStateException("the public suffix list is not in the module");
        return okio.Okio.source(in);
    }
}
