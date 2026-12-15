package org.teavm.classlib.java.util;

import java.util.Locale;

/** Probe addition: java.util.Locale.Builder (language/region only). */
public final class TLocale$Builder {
    private String language = "", region = "";
    public TLocale$Builder() {}
    public TLocale$Builder setLocale(Locale l) { language = l.getLanguage(); region = l.getCountry(); return this; }
    public TLocale$Builder setLanguage(String l) { language = l == null ? "" : l; return this; }
    public TLocale$Builder setRegion(String r) { region = r == null ? "" : r; return this; }
    public TLocale$Builder setScript(String s) { return this; }
    public TLocale$Builder setVariant(String v) { return this; }
    public TLocale$Builder setLanguageTag(String t) { Locale l = probe.Compat.forLanguageTag(t); return setLocale(l); }
    public TLocale$Builder clear() { language = ""; region = ""; return this; }
    public Locale build() { return new Locale(language, region); }
}
