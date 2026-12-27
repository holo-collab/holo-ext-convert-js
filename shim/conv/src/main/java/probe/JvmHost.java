package probe;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Reference host for running the same code on a normal JVM (never compiled by TeaVM). */
public final class JvmHost implements Host.Impl {
    private static final Map<Integer, BufferedImage> IMAGES = new HashMap<>();
    private static int nextImageId = 1;

    @Override public long nowMillis() { return System.currentTimeMillis(); }

    @Override public void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }

    @Override public byte[] http(byte[] req) {
        try {
            int[] pos = {0};
            String method = line(req, pos), url = line(req, pos);
            String replay = System.getenv("HOLO_REPLAY");
            if (replay != null) {
                java.nio.file.Path f = java.nio.file.Path.of(replay, String.format("%016x.bin", fnv(method, url)));
                if (java.nio.file.Files.exists(f)) { System.err.println("  jvm replay " + method + " " + url); return java.nio.file.Files.readAllBytes(f); }
            }
            int n = Integer.parseInt(line(req, pos));
            HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod(method);
            for (int i = 0; i < n; i++) {
                String k = line(req, pos), v = line(req, pos);
                if (k.equalsIgnoreCase("Accept-Encoding")) v = v.replace("zstd, ", "").replace(", zstd", "").replace("zstd", "");
                c.addRequestProperty(k, v);
            }
            int blen = Integer.parseInt(line(req, pos));
            if (blen > 0) { c.setDoOutput(true); c.getOutputStream().write(req, pos[0], blen); }
            long sent = System.currentTimeMillis();
            int status = c.getResponseCode();
            InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
            byte[] body = in == null ? new byte[0] : in.readAllBytes();
            StringBuilder sb = new StringBuilder();
            sb.append(status).append('\n').append(c.getResponseMessage() == null ? "" : c.getResponseMessage()).append('\n')
              .append(sent).append('\n').append(System.currentTimeMillis()).append('\n');
            StringBuilder hs = new StringBuilder(); int hn = 0;
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null) continue;
                for (String v : e.getValue()) { hs.append(e.getKey()).append('\n').append(v).append('\n'); hn++; }
            }
            sb.append(hn).append('\n').append(hs);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            out.write(body);
            System.err.println("  jvm http " + method + " " + url + " -> " + status + ", " + body.length + " bytes");
            return out.toByteArray();
        } catch (Exception e) {
            System.err.println("  jvm http error " + e);
            return null;
        }
    }

    @Override public byte[] img(byte[] req) {
        if (req == null || req.length == 0) return null;
        try {
            int op = req[0] & 0xff;
            ByteBuffer in = ByteBuffer.wrap(req, 1, req.length - 1);
            switch (op) {
                case 1: { // DECODE
                    BufferedImage raw = ImageIO.read(new ByteArrayInputStream(req, 1, req.length - 1));
                    if (raw == null) return err("decode failed");
                    BufferedImage argb = new BufferedImage(raw.getWidth(), raw.getHeight(), BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = argb.createGraphics();
                    g.drawImage(raw, 0, 0, null);
                    g.dispose();
                    return okDims(alloc(argb), argb.getWidth(), argb.getHeight());
                }
                case 2: { // CREATE
                    int w = in.getInt(), h = in.getInt(), color = in.getInt();
                    if (w <= 0 || h <= 0) return err("width and height must be > 0");
                    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    if (color != 0) erase(img, color);
                    return okDims(alloc(img), w, h);
                }
                case 3: { // CROP
                    BufferedImage src = IMAGES.get(in.getInt());
                    if (src == null) return err("recycled or unknown bitmap");
                    int x = in.getInt(), y = in.getInt(), w = in.getInt(), h = in.getInt();
                    if (w <= 0 || h <= 0) return err("width and height must be > 0");
                    BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    blit(src, x, y, w, h, out, 0, 0, w, h);
                    return okDims(alloc(out), w, h);
                }
                case 4: { // BLIT_BATCH
                    BufferedImage dst = IMAGES.get(in.getInt());
                    if (dst == null) return err("recycled or unknown bitmap");
                    int count = in.getShort() & 0xffff;
                    for (int i = 0; i < count; i++) {
                        int srcId = in.getInt();
                        BufferedImage src = IMAGES.get(srcId);
                        if (src == null) return err("recycled or unknown bitmap");
                        if (src == dst) src = copyOf(dst);
                        blit(src, in.getInt(), in.getInt(), in.getInt(), in.getInt(),
                             dst, in.getInt(), in.getInt(), in.getInt(), in.getInt());
                    }
                    return new byte[]{1};
                }
                case 5: { // ERASE
                    BufferedImage img = IMAGES.get(in.getInt());
                    if (img == null) return err("recycled or unknown bitmap");
                    erase(img, in.getInt());
                    return new byte[]{1};
                }
                case 6: { // ENCODE
                    BufferedImage img = IMAGES.get(in.getInt());
                    if (img == null) return err("recycled or unknown bitmap");
                    int fmt = in.get() & 0xff, quality = Math.max(1, Math.min(100, in.get() & 0xff));
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    if (fmt == 0) {
                        BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = rgb.createGraphics();
                        g.drawImage(img, 0, 0, java.awt.Color.WHITE, null);
                        g.dispose();
                        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
                        ImageWriteParam p = writer.getDefaultWriteParam();
                        p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        p.setCompressionQuality(quality / 100f);
                        writer.setOutput(new MemoryCacheImageOutputStream(out));
                        writer.write(null, new IIOImage(rgb, null, null), p);
                        writer.dispose();
                    } else if (fmt == 1) {
                        ImageIO.write(img, "png", out);
                    } else {
                        return err("unsupported jvm encode format " + fmt);
                    }
                    byte[] enc = out.toByteArray();
                    byte[] res = new byte[1 + enc.length];
                    res[0] = 1;
                    System.arraycopy(enc, 0, res, 1, enc.length);
                    return res;
                }
                case 7: { // FREE
                    IMAGES.remove(in.getInt());
                    return new byte[]{1};
                }
                case 8: { // GET_PIXELS
                    BufferedImage img = IMAGES.get(in.getInt());
                    if (img == null) return err("recycled or unknown bitmap");
                    int x = in.getInt(), y = in.getInt(), w = in.getInt(), h = in.getInt();
                    ByteBuffer out = ByteBuffer.allocate(1 + w * h * 4).put((byte) 1);
                    for (int r = 0; r < h; r++) {
                        int sy = y + r;
                        for (int c = 0; c < w; c++) {
                            int sx = x + c;
                            out.putInt((sy >= 0 && sy < img.getHeight() && sx >= 0 && sx < img.getWidth()) ? img.getRGB(sx, sy) : 0);
                        }
                    }
                    return out.array();
                }
                case 9: { // SET_PIXELS
                    BufferedImage img = IMAGES.get(in.getInt());
                    if (img == null) return err("recycled or unknown bitmap");
                    int x = in.getInt(), y = in.getInt(), w = in.getInt(), h = in.getInt();
                    for (int r = 0; r < h; r++) {
                        int dy = y + r;
                        for (int c = 0; c < w; c++) {
                            int argb = in.getInt();
                            int dx = x + c;
                            if (dy >= 0 && dy < img.getHeight() && dx >= 0 && dx < img.getWidth()) img.setRGB(dx, dy, argb);
                        }
                    }
                    return new byte[]{1};
                }
                default: return err("unknown op " + op);
            }
        } catch (Exception e) {
            return err(String.valueOf(e));
        }
    }

    private static int alloc(BufferedImage img) { int id = nextImageId++; IMAGES.put(id, img); return id; }
    private static byte[] okDims(int id, int w, int h) { return ByteBuffer.allocate(13).put((byte) 1).putInt(id).putInt(w).putInt(h).array(); }
    private static byte[] err(String msg) {
        byte[] b = msg.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[1 + b.length];
        out[0] = 0;
        System.arraycopy(b, 0, out, 1, b.length);
        return out;
    }
    private static void erase(BufferedImage img, int argb) {
        int[] row = new int[img.getWidth()];
        java.util.Arrays.fill(row, argb);
        for (int y = 0; y < img.getHeight(); y++) img.setRGB(0, y, img.getWidth(), 1, row, 0, img.getWidth());
    }
    private static BufferedImage copyOf(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        copy.createGraphics().drawImage(src, 0, 0, null);
        return copy;
    }
    private static void blit(BufferedImage src, int sx0, int sy0, int sw, int sh, BufferedImage dst, int dx0, int dy0, int dw, int dh) {
        if (sw <= 0 || sh <= 0 || dw <= 0 || dh <= 0) return;
        for (int row = 0; row < dh; row++) {
            int dy = dy0 + row;
            if (dy < 0 || dy >= dst.getHeight()) continue;
            int sy = sy0 + (int) (((long) row * sh) / dh);
            if (sy < 0 || sy >= src.getHeight()) continue;
            for (int col = 0; col < dw; col++) {
                int dx = dx0 + col;
                if (dx < 0 || dx >= dst.getWidth()) continue;
                int sx = sx0 + (int) (((long) col * sw) / dw);
                if (sx < 0 || sx >= src.getWidth()) continue;
                dst.setRGB(dx, dy, src.getRGB(sx, sy));
            }
        }
    }

    static long fnv(String a, String b) {
        long h = 1469598103934665603L; // same (non-standard) basis as host.c
        for (byte x : (a + b).getBytes(StandardCharsets.UTF_8)) { h ^= (x & 0xff); h *= 0x100000001b3L; }
        return h;
    }

    private static String line(byte[] b, int[] pos) {
        int s = pos[0], e = s;
        while (b[e] != '\n') e++;
        pos[0] = e + 1;
        return new String(b, s, e - s, StandardCharsets.UTF_8);
    }

    /** JVM entry: java -Dprobe.jvm=1 -cp ... probe.JvmHost "popular en 1" ... */
    public static void main(String[] args) {
        for (String cmd : args) {
            long t0 = System.currentTimeMillis();
            String out;
            try { out = "OK\n" + (EntryClass.ANIME ? AnimeRunner.INSTANCE.run(cmd) : Runner.INSTANCE.run(cmd)); WebViewHost.clearAsked(); } catch (Throwable t) { if (WebViewHost.challengeUrl != null) t = WebViewHost.tagged(WebViewHost.challengeUrl); java.io.StringWriter w = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(w)); out = "ERROR " + w; }
            System.out.println("=== command: " + cmd + "\njvm_wall_ms\t" + (System.currentTimeMillis() - t0) + "\n" + out);
        }
    }
}
