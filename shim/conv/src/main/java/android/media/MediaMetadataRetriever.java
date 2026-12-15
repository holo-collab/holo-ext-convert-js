package android.media;

import java.util.Map;

/** There is no media file to read in a module: every question about a file answers "unknown" (null), as the real
 *  class does for a value the file does not have. Extensions use it to read a video's length. */
public class MediaMetadataRetriever {
    public static final int METADATA_KEY_DURATION = 9;
    public static final int METADATA_KEY_VIDEO_WIDTH = 18;
    public static final int METADATA_KEY_VIDEO_HEIGHT = 19;

    public MediaMetadataRetriever() {}
    public void setDataSource(String uri, Map<String, String> headers) {}
    public void setDataSource(String path) {}
    public String extractMetadata(int keyCode) { return null; }
    public void release() {}
    public void close() {}
}
