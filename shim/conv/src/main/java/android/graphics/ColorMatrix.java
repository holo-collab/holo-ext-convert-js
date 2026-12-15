package android.graphics;

/** 4x5 color transform matrix stand-in. */
public class ColorMatrix {
    private final float[] matrix = new float[20];

    public ColorMatrix() {
        matrix[0] = matrix[6] = matrix[12] = matrix[18] = 1f;
    }

    public ColorMatrix(float[] src) {
        if (src != null) System.arraycopy(src, 0, matrix, 0, Math.min(src.length, 20));
    }

    public float[] getArray() { return matrix; }
}
