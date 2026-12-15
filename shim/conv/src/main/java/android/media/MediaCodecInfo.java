package android.media;

/** Codec metadata placeholder: modules have no device media codecs. */
public class MediaCodecInfo {
    MediaCodecInfo() {}

    public String getName() { return ""; }
    public String getCanonicalName() { return ""; }
    public boolean isEncoder() { return false; }
    public String[] getSupportedTypes() { return new String[0]; }
    public boolean isHardwareAccelerated() { return false; }
    public boolean isSoftwareOnly() { return true; }
    public boolean isAlias() { return false; }
    public boolean isVendor() { return false; }
}
