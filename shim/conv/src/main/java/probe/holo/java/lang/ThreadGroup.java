package probe.holo.java.lang;

/** Stands in for java.lang.ThreadGroup: a module has no thread groups; code that makes one (to run a script engine on its
 *  own big-stack thread) still loads. The rewriter drops the group when it builds the thread. */
public class ThreadGroup {
    private final String name;

    public ThreadGroup(String name) { this.name = name; }

    public final String getName() { return name; }
}
