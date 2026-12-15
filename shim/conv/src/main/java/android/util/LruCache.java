package android.util;

public class LruCache<K, V> {
    private final java.util.LinkedHashMap<K, V> map = new java.util.LinkedHashMap<>();
    private int maxSize;
    public LruCache(int maxSize) { this.maxSize = maxSize; }
    protected int sizeOf(K key, V value) { return 1; }
    private int currentSize() { int n = 0; for (java.util.Map.Entry<K, V> e : map.entrySet()) n += sizeOf(e.getKey(), e.getValue()); return n; }
    public final V get(K key) { V v = map.remove(key); if (v != null) map.put(key, v); return v; }
    public final V put(K key, V value) { V old = map.remove(key); map.put(key, value); trimToSize(maxSize); return old; }
    public final V remove(K key) { return map.remove(key); }
    public void trimToSize(int max) {
        while (currentSize() > max && !map.isEmpty()) { K k = map.keySet().iterator().next(); map.remove(k); }
    }
    public final void evictAll() { map.clear(); }
    public final int size() { return currentSize(); }
    public final int maxSize() { return maxSize; }
    public final void resize(int maxSize) { this.maxSize = maxSize; trimToSize(maxSize); }
}
