package probe;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import org.teavm.extension.spi.resources.ResourcesPolicy;

/** Compile-time: embeds the extension's own files (assets/...) listed by the converter, and OkHttp's public suffix list. */
public class ProbeResourcesPolicy implements ResourcesPolicy {
    @Override
    public String[] supplyResources(Collection<? extends String> availableClassNames) {
        var out = new ArrayList<String>();
        // OkHttp's public suffix list (cookie domains, topPrivateDomain): see okhttp3.internal.publicsuffix.EmbeddedPublicSuffixList
        out.add("okhttp3/internal/publicsuffix/PublicSuffixDatabase.list");
        try (var in = ProbeResourcesPolicy.class.getClassLoader().getResourceAsStream("probe-resources.txt")) {
            if (in != null) {
                var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line; (line = r.readLine()) != null;) if (!line.isBlank()) out.add(line.trim());
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return out.toArray(new String[0]);
    }
}
