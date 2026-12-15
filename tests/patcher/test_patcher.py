"""The call-site rewriter: a class compiled against a stand-in that has the dex-style name maxAge_LRDsOJo ends up calling
the real library's maxAge-LRDsOJo (D8 and dex2jar turn '-' in Kotlin's inline-class names into '_').
Run: python3 -m unittest discover -s tests/patcher   (needs the tools folder from `holo-convert setup`)"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))


def tools_dir():
    import json
    s = json.loads((ROOT / "settings.json").read_text()) if (ROOT / "settings.json").exists() else {}
    return Path(s.get("work", ROOT / "work")) / "tools"


class Rewrite(unittest.TestCase):
    def test_dex_style_duration_name(self):
        t = tools_dir()
        if not (t / "asm.jar").exists():
            self.skipTest("run holo-convert setup first")
        base = ROOT / "work" / "patcher-test"
        shutil.rmtree(base, ignore_errors=True)
        (base / "src/okhttp3").mkdir(parents=True)
        (base / "src/x").mkdir(parents=True)
        (base / "src/org/jsoup").mkdir(parents=True)
        (base / "src/org/jsoup/Connection.java").write_text("package org.jsoup; public interface Connection { }")
        (base / "src/org/jsoup/Jsoup.java").write_text("package org.jsoup; public class Jsoup { public static Connection connect(String u) { return null; } }")
        (base / "src/okhttp3/CacheControl.java").write_text(
            "package okhttp3; public class CacheControl { public static class Builder { public Builder maxAge_LRDsOJo(long d) { return this; } "
            "public Builder keepMe_other(long d) { return this; } } }")
        (base / "src/kotlin").mkdir(parents=True)
        (base / "src/kotlin/Result.java").write_text(
            "package kotlin; public class Result { public static Object constructor_impl(Object o) { return o; } "
            "public static Result box_impl(Object o) { return null; } public static boolean other_impl_not(Object o) { return true; } }")
        (base / "src/kotlin/time").mkdir(parents=True)
        (base / "src/kotlin/time/Duration.java").write_text(
            "package kotlin.time; public class Duration { public static long minus_LRDsOJo(long a, long b) { return a - b; } "
            "public static boolean equals_impl0(long a, long b) { return a == b; } public static long plus_with_underscores(long a, long b) { return a + b; } "
            "public static class Companion { public long getZERO_UwyO8pc() { return 0; } } }")
        (base / "src/kotlinx/coroutines").mkdir(parents=True)
        (base / "src/kotlinx/coroutines/DelayKt.java").write_text(
            "package kotlinx.coroutines; public class DelayKt { public static Object delay_VtjQ1oo(long a, Object c) { return null; } public static Object keep_it_here(long a) { return null; } public static boolean getASSERTIONS_ENABLED() { return false; } }")
        (base / "src/x/Caller.java").write_text(
            "package x; public class Caller { public Object go() throws Exception { okhttp3.CacheControl.Builder b = new okhttp3.CacheControl.Builder(); "
            "kotlin.Result.constructor_impl(b); kotlin.Result.box_impl(b); kotlin.Result.other_impl_not(b); "
            "kotlin.time.Duration.minus_LRDsOJo(1, 2); kotlin.time.Duration.plus_with_underscores(1, 2); kotlin.time.Duration.equals_impl0(1, 2); new kotlin.time.Duration.Companion().getZERO_UwyO8pc(); "
            "kotlinx.coroutines.DelayKt.delay_VtjQ1oo(1, null); kotlinx.coroutines.DelayKt.keep_it_here(1); kotlinx.coroutines.DelayKt.getASSERTIONS_ENABLED(); "
            "java.util.UUID.nameUUIDFromBytes(new byte[0]); "
            "java.util.UUID u = new java.util.UUID(1L, 2L); u.getMostSignificantBits(); u.getLeastSignificantBits(); u.compareTo(u); "
            "java.nio.charset.Charset.forName(\"GBK\"); "
            "ClassLoader.getSystemResources(\"x\"); "
            "new SecurityManager() { { getClassContext(); } }; "
            "System.getSecurityManager().getSecurityContext(); "
            "java.security.AccessController.getContext().checkPermission(null); "
            "Thread th = new Thread(new ThreadGroup(\"A\"), () -> {}, \"t\", 8388608L); th.start(); try { th.join(); } catch (Exception e) {} th.interrupt(); "
            "Object lk = new Object(); synchronized (lk) { try { lk.wait(5L, 1); lk.wait(5L); lk.wait(); } catch (Exception e) {} } "
            "org.jsoup.Jsoup.connect(\"https://a.invalid/\"); "
            "java.util.regex.Pattern p = java.util.regex.Pattern.compile(\"a\"); java.util.regex.Matcher m = p.matcher(\"a\"); java.util.regex.MatchResult mr = m; m.find(); mr.groupCount(); "
            "java.lang.invoke.VarHandle.fullFence(); java.lang.invoke.VarHandle.acquireFence(); "
            "return b.maxAge_LRDsOJo(5).keepMe_other(1); } }")
        (base / "classes").mkdir()
        subprocess.run(["javac", "-d", str(base / "classes")] + [str(p) for p in (base / "src").rglob("*.java")], check=True)
        (base / "in").mkdir()
        subprocess.run(["jar", "cf", str(base / "in/t.jar"), "-C", str(base / "classes"), "."], check=True)
        out = base / "out"
        subprocess.run(["java", "-cp", f"{t / 'asm.jar'}:{t / 'asm-commons.jar'}:{t / 'patcher'}", "Patcher", str(base / "in"), str(out)],
                       check=True, capture_output=True)
        p = subprocess.run(["javap", "-c", "-p", "-cp", str(out / "t.jar"), "x.Caller"], capture_output=True, text=True, check=True).stdout
        self.assertIn("maxAge-LRDsOJo", p)
        self.assertNotIn("maxAge_LRDsOJo", p)
        self.assertIn("keepMe_other", p)           # other names with an underscore are left alone
        self.assertIn("kotlin/Result.\"constructor-impl\"", p)     # the same dex rename for kotlin.Result's functions
        self.assertIn("kotlin/Result.\"box-impl\"", p)
        self.assertNotIn("constructor_impl", p)
        self.assertIn("kotlin/time/Duration.\"minus-LRDsOJo\"", p)       # and for kotlin.time.Duration (name + 7 characters)
        self.assertIn("\"getZERO-UwyO8pc\"", p)
        self.assertIn("plus_with_underscores", p)
        self.assertIn("kotlinx/coroutines/DelayKt.\"delay-VtjQ1oo\"", p)  # kotlinx coroutines take Duration too
        self.assertIn("keep_it_here", p)
        self.assertIn("getASSERTIONS_ENABLED", p)                         # an all-capitals ending is not a Kotlin mangling
        self.assertIn("probe/holo/java/util/UUID.\"<init>\":(JJ)V", p)
        self.assertIn("probe/holo/java/util/UUID.nameUUIDFromBytes", p)
        self.assertIn("probe/Compat.charsetForName", p)
        self.assertIn("probe/Compat.getSystemResources", p)
        self.assertIn("java/lang/Thread.\"<init>\":(Ljava/lang/Runnable;Ljava/lang/String;)V", p)   # a thread with a group and a stack size
        self.assertIn("class probe/holo/java/lang/ThreadGroup", p)
        self.assertIn("probe/Compat.getSecurityContext", p)               # no security manager in a module
        self.assertIn("probe/Compat.accessCheck", p)
        self.assertIn("probe/Compat.threadStart", p)                       # start, join and interrupt of a thread: one thread only
        self.assertIn("probe/Compat.threadJoin", p)
        self.assertIn("probe/Compat.objectWait:(Ljava/lang/Object;JI)V", p)   # nothing can wake a waiter: one thread only
        self.assertIn("probe/Compat.objectWait:(Ljava/lang/Object;J)V", p)
        self.assertIn("probe/Compat.objectWait:(Ljava/lang/Object;)V", p)
        self.assertNotIn("java/lang/Object.wait", p)
        self.assertIn("probe/Compat.jsoupConnect", p)                      # jsoup's own downloader needs Java networking
        self.assertIn("\"equals-impl0\"", p)                              # the "-impl0" form (equals of an inline class)
        self.assertIn("other_impl_not", p)
        self.assertIn("probe/holo/java/util/regex/Pattern", p)
        self.assertIn("probe/holo/java/util/regex/Matcher", p)
        self.assertIn("probe/holo/java/util/regex/MatchResult", p)
        self.assertIn("probe/Compat.varHandleFence", p)
        p1 = subprocess.run(["javap", "-c", "-p", "-cp", str(out / "t.jar"), "x.Caller$1"], capture_output=True, text=True, check=True).stdout
        self.assertIn("probe/Compat.getClassContext", p1)
        shutil.rmtree(base, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
