package probe.rhino;

/** The scope operations used by converted hosters. */
public interface Scriptable {
    Object get(String name, Scriptable start);
    void put(String name, Scriptable start, Object value);
}
