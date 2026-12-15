package okhttp3.internal.publicsuffix;

/** Replaces OkHttp's class of this name (its Default list read the list from the class path). */
public final class PublicSuffixList_jvmKt {
    private PublicSuffixList_jvmKt() {}

    public static PublicSuffixList getDefault(PublicSuffixList.Companion c) { return new EmbeddedPublicSuffixList(); }
}
