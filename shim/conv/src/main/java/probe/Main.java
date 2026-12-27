package probe;

/** Module entry: serve host commands until the host says stop. */
public final class Main {
    public static void main(String[] args) {
        System.setProperty("kotlinx.coroutines.stacktrace.recovery", "false");
        while (true) {
            String cmd = Host.nextCommand();
            if (cmd == null) {
                break;
            }
            long t0 = Host.nowMillis();
            Host.setHttpMillis(0);
            Host.setHttpCalls(0);
            WebViewHost.challengeUrl = null;
            String out;
            byte[] binary = null;
            try {
                if (!EntryClass.ANIME && cmd.startsWith("image_bytes ")) {
                    binary = Runner.INSTANCE.runBytes(cmd);
                    out = "OK\n";
                } else {
                    out = "OK\n" + (EntryClass.ANIME ? AnimeRunner.INSTANCE.run(cmd) : Runner.INSTANCE.run(cmd));
                }
                WebViewHost.clearAsked();
            } catch (Throwable t) {
                if (WebViewHost.challengeUrl != null) t = WebViewHost.tagged(WebViewHost.challengeUrl);
                StringBuilder sb = new StringBuilder("ERROR ").append(t).append('\n');
                StackTraceElement[] st = t.getStackTrace();
                if (st != null) for (int i = 0; i < Math.min(st.length, 40); i++) sb.append("    at ").append(st[i]).append('\n');
                Throwable c = t.getCause();
                while (c != null) {
                    sb.append("caused by ").append(c).append('\n');
                    c = c.getCause();
                }
                out = sb.toString();
            }
            long total = Host.nowMillis() - t0;
            String timings = "time_total_ms\t" + total + "\ntime_http_ms\t" + Host.getHttpMillis()
                    + "\nhttp_calls\t" + Host.getHttpCalls() + "\n";
            if (binary != null) {
                byte[] prefix = (timings + out).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                byte[] full = new byte[prefix.length + binary.length];
                System.arraycopy(prefix, 0, full, 0, prefix.length);
                System.arraycopy(binary, 0, full, prefix.length, binary.length);
                Host.resultBytes(full);
            } else {
                Host.result(timings + out);
            }
        }
    }
}
