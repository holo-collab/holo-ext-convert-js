package org.teavm.classlib.java.io;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Vector;

/** Standard SequenceInputStream concatenating streams sequentially. */
public class TSequenceInputStream extends InputStream {
    private Enumeration<? extends InputStream> e;
    private InputStream in;

    public TSequenceInputStream(Enumeration<? extends InputStream> e) {
        this.e = e;
        try {
            nextStream();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public TSequenceInputStream(InputStream s1, InputStream s2) {
        Vector<InputStream> v = new Vector<>(2);
        if (s1 != null) v.addElement(s1);
        if (s2 != null) v.addElement(s2);
        this.e = v.elements();
        try {
            nextStream();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void nextStream() throws IOException {
        if (in != null) in.close();
        in = (e != null && e.hasMoreElements()) ? e.nextElement() : null;
    }

    @Override
    public int available() throws IOException {
        return in == null ? 0 : in.available();
    }

    @Override
    public int read() throws IOException {
        while (in != null) {
            int c = in.read();
            if (c != -1) return c;
            nextStream();
        }
        return -1;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        if (in == null) return -1;
        if (b == null) throw new NullPointerException();
        if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
        if (len == 0) return 0;
        do {
            int n = in.read(b, off, len);
            if (n > 0) return n;
            nextStream();
        } while (in != null);
        return -1;
    }

    @Override
    public void close() throws IOException {
        do {
            nextStream();
        } while (in != null);
        e = Collections.emptyEnumeration();
    }
}
