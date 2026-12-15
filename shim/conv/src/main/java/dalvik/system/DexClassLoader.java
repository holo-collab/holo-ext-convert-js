package dalvik.system;

/** Dex loading is not supported inside a module. */
public class DexClassLoader extends ClassLoader {
    public DexClassLoader(String dexPath, String optimizedDirectory, String librarySearchPath, ClassLoader parent) {
        throw new UnsupportedOperationException("DexClassLoader is not available in a module");
    }
}
