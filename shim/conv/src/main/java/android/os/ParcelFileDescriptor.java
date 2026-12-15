package android.os;

import java.io.Closeable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Minimal ParcelFileDescriptor stand-in for extensions importing PdfRenderer or libarchive fd helpers. */
public class ParcelFileDescriptor implements Closeable {
    public static final int MODE_READ_ONLY = 0x10000000;

    private final File file;

    private ParcelFileDescriptor(File file) {
        this.file = file;
    }

    public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
        if (file == null) throw new FileNotFoundException("null file");
        return new ParcelFileDescriptor(file);
    }

    public File getFile() { return file; }
    public int getFd() { return -1; }

    @Override
    public void close() throws IOException {}
}
