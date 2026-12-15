package app.cash.quickjs;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** The upstream wrapper delegates script evaluation to the app host. */
public class QuickJs implements java.io.Closeable {
    private boolean closed;

    private QuickJs() {}

    public static QuickJs create() { return new QuickJs(); }

    public Object evaluate(String script) { return evaluate(script, "?"); }

    public Object evaluate(String script, String fileName) {
        if (closed) throw new IllegalStateException("The QuickJs instance is closed");
        return probe.JsHost.eval(script, fileName);
    }

    /** Packs fileName + NUL + sourceCode as pseudo-bytecode executed via evaluate() on the host. */
    public byte[] compile(String sourceCode, String fileName) {
        if (closed) throw new IllegalStateException("The QuickJs instance is closed");
        String fn = fileName == null ? "?" : fileName;
        String src = sourceCode == null ? "" : sourceCode;
        byte[] a = fn.getBytes(StandardCharsets.UTF_8);
        byte[] b = src.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream out = new ByteArrayOutputStream(a.length + 1 + b.length);
        out.write(a, 0, a.length);
        out.write(0);
        out.write(b, 0, b.length);
        return out.toByteArray();
    }

    public Object execute(byte[] bytecode) {
        if (closed) throw new IllegalStateException("The QuickJs instance is closed");
        if (bytecode == null) throw new IllegalArgumentException("null bytecode");
        int split = -1;
        for (int i = 0; i < bytecode.length; i++) {
            if (bytecode[i] == 0) { split = i; break; }
        }
        String fn = split >= 0 ? new String(bytecode, 0, split, StandardCharsets.UTF_8) : "?";
        String src = split >= 0
                ? new String(bytecode, split + 1, bytecode.length - split - 1, StandardCharsets.UTF_8)
                : new String(bytecode, StandardCharsets.UTF_8);
        return evaluate(src, fn);
    }

    @Override public void close() { closed = true; }
}
