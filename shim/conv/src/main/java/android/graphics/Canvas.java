package android.graphics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import probe.Host;

/** Canvas backed by a host Bitmap with batched rectangular pixel blitting and a transform save stack. */
public class Canvas {
    private static final class State {
        final float tx, ty, sx, sy;
        State(float tx, float ty, float sx, float sy) { this.tx = tx; this.ty = ty; this.sx = sx; this.sy = sy; }
    }

    private static final int BATCH_LIMIT = 512;
    private static final List<Canvas> pending = new ArrayList<>();

    private final Bitmap bitmap;
    private float tx;
    private float ty;
    private float sx = 1f;
    private float sy = 1f;
    private final List<State> stack = new ArrayList<>();
    private int[] ops;
    private int opCount;

    public Canvas(Bitmap bitmap) {
        this.bitmap = bitmap;
        if (bitmap != null) {
            if (bitmap.pendingCanvas != null && bitmap.pendingCanvas != this) {
                bitmap.pendingCanvas.flush();
            }
            bitmap.pendingCanvas = this;
        }
    }

    public int getWidth() { return bitmap == null ? 0 : bitmap.getWidth(); }
    public int getHeight() { return bitmap == null ? 0 : bitmap.getHeight(); }

    public int save() {
        int id = stack.size();
        stack.add(new State(tx, ty, sx, sy));
        return id;
    }

    public void restore() {
        if (!stack.isEmpty()) {
            State prev = stack.remove(stack.size() - 1);
            tx = prev.tx;
            ty = prev.ty;
            sx = prev.sx;
            sy = prev.sy;
        }
    }

    public void translate(float dx, float dy) {
        tx += dx * sx;
        ty += dy * sy;
    }

    public void scale(float sx, float sy) {
        this.sx *= sx;
        this.sy *= sy;
    }

    public void scale(float sx, float sy, float px, float py) {
        translate(px, py);
        scale(sx, sy);
        translate(-px, -py);
    }

    public void rotate(float degrees) {}
    public void rotate(float degrees, float px, float py) {}
    public boolean clipRect(float left, float top, float right, float bottom) { return true; }

    public void drawColor(int color) {
        if (bitmap != null) bitmap.eraseColor(color);
    }

    public void drawBitmap(Bitmap src, float left, float top, Paint paint) {
        if (src == null) return;
        blit(src, 0, 0, src.getWidth(), src.getHeight(), Math.round(left * sx + tx), Math.round(top * sy + ty), Math.round(src.getWidth() * sx), Math.round(src.getHeight() * sy));
    }

    public void drawBitmap(Bitmap src, Rect srcRect, Rect dstRect, Paint paint) {
        if (src == null || dstRect == null) return;
        int srcX = srcRect == null ? 0 : srcRect.left;
        int srcY = srcRect == null ? 0 : srcRect.top;
        int srcW = srcRect == null ? src.getWidth() : srcRect.width();
        int srcH = srcRect == null ? src.getHeight() : srcRect.height();
        int dstX = Math.round(dstRect.left * sx + tx);
        int dstY = Math.round(dstRect.top * sy + ty);
        int dstW = Math.round(dstRect.width() * sx);
        int dstH = Math.round(dstRect.height() * sy);
        blit(src, srcX, srcY, srcW, srcH, dstX, dstY, dstW, dstH);
    }

    public void drawBitmap(Bitmap src, Rect srcRect, RectF dstRect, Paint paint) {
        if (src == null || dstRect == null) return;
        drawBitmap(src, srcRect, new Rect(Math.round(dstRect.left), Math.round(dstRect.top), Math.round(dstRect.right), Math.round(dstRect.bottom)), paint);
    }

    public void drawBitmap(Bitmap src, Matrix matrix, Paint paint) {
        if (src == null) return;
        float mx = matrix == null ? 0f : matrix.tx;
        float my = matrix == null ? 0f : matrix.ty;
        drawBitmap(src, mx, my, paint);
    }

    void clearOps() {
        opCount = 0;
        pending.remove(this);
    }

    static void flushPending() {
        while (!pending.isEmpty()) {
            pending.get(pending.size() - 1).flush();
        }
    }

    void flush() {
        int n = opCount;
        opCount = 0;
        pending.remove(this);
        if (n == 0 || bitmap == null || bitmap.isRecycled()) {
            return;
        }
        byte[] req = new byte[7 + n * 36];
        req[0] = (byte) Bitmap.OP_BLIT_BATCH;
        Bitmap.putInt(req, 1, bitmap.handle);
        req[5] = (byte) ((n >>> 8) & 0xff);
        req[6] = (byte) (n & 0xff);
        int off = 7;
        for (int i = 0; i < n * 9; i++) {
            Bitmap.putInt(req, off, ops[i]);
            off += 4;
        }
        Host.img(req);
    }

    private void blit(Bitmap src, int sx0, int sy0, int sw, int sh, int dx0, int dy0, int dw, int dh) {
        if (bitmap == null || bitmap.isRecycled() || src.isRecycled() || sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) return;
        src.flush();
        if (ops == null) {
            ops = new int[64 * 9];
        } else if (opCount * 9 >= ops.length) {
            if (opCount >= BATCH_LIMIT) flush();
            else ops = Arrays.copyOf(ops, Math.min(BATCH_LIMIT, opCount * 2) * 9);
        }
        if (opCount == 0) pending.add(this);
        int p = opCount * 9;
        ops[p] = src.handle;
        ops[p + 1] = sx0;
        ops[p + 2] = sy0;
        ops[p + 3] = sw;
        ops[p + 4] = sh;
        ops[p + 5] = dx0;
        ops[p + 6] = dy0;
        ops[p + 7] = dw;
        ops[p + 8] = dh;
        opCount++;
    }

    public void drawCircle(float cx, float cy, float radius, Paint paint) {}
    public void drawPath(Path path, Paint paint) {}
    public void drawLine(float startX, float startY, float stopX, float stopY, Paint paint) {}
    public void drawText(String text, float x, float y, Paint paint) {}
    public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {}
}
