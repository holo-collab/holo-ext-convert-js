package probe.holo.java.util.regex;

/** Stand-in for java.util.regex.MatchResult (used by extensions and Kotlin Regex alongside Pattern/Matcher). */
public interface MatchResult {
    int start();
    int start(int group);
    default int start(String name) { throw new UnsupportedOperationException("start(String)"); }
    int end();
    int end(int group);
    default int end(String name) { throw new UnsupportedOperationException("end(String)"); }
    String group();
    String group(int group);
    default String group(String name) { throw new UnsupportedOperationException("group(String)"); }
    int groupCount();
}
