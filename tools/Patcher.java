import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Mechanical step of the probe converter: rewrites call sites of JDK methods that TeaVM's class
 * library does not have into static calls on probe/Compat. Same table for every jar (libraries
 * and extensions alike).
 *
 * Usage: java Patcher <in-dir-of-jars> <out-dir>
 */
public class Patcher {
    /** owner.name+desc -> static replacement (owner, name, desc). Instance calls take the receiver first. */
    static final Map<String, String[]> REDIRECT = new HashMap<>();
    static {
        r("java/util/Locale", "forLanguageTag", "(Ljava/lang/String;)Ljava/util/Locale;", "forLanguageTag", "(Ljava/lang/String;)Ljava/util/Locale;");
        r("java/util/Locale", "toLanguageTag", "()Ljava/lang/String;", "toLanguageTag", "(Ljava/util/Locale;)Ljava/lang/String;");
        r("java/util/Locale", "getISOLanguages", "()[Ljava/lang/String;", "localeGetISOLanguages", "()[Ljava/lang/String;");
        r("java/util/Locale", "getISO3Language", "()Ljava/lang/String;", "localeGetISO3Language", "(Ljava/util/Locale;)Ljava/lang/String;");
        r("java/lang/Thread", "setContextClassLoader", "(Ljava/lang/ClassLoader;)V", "setContextClassLoader", "(Ljava/lang/Thread;Ljava/lang/ClassLoader;)V");
        r("java/lang/Thread", "getContextClassLoader", "()Ljava/lang/ClassLoader;", "getContextClassLoader", "(Ljava/lang/Thread;)Ljava/lang/ClassLoader;");
        r("java/lang/ClassLoader", "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;", "loadClass", "(Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/lang/Class;");
        r("java/lang/Runtime", "availableProcessors", "()I", "availableProcessors", "(Ljava/lang/Runtime;)I");
        r("java/lang/Thread", "yield", "()V", "yieldThread", "()V");
        r("java/lang/ClassLoader", "getResources", "(Ljava/lang/String;)Ljava/util/Enumeration;", "getResources", "(Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/util/Enumeration;");
        r("java/lang/ClassLoader", "getSystemResources", "(Ljava/lang/String;)Ljava/util/Enumeration;", "getSystemResources", "(Ljava/lang/String;)Ljava/util/Enumeration;");
        r("java/lang/ClassLoader", "getResource", "(Ljava/lang/String;)Ljava/net/URL;", "getResource", "(Ljava/lang/ClassLoader;Ljava/lang/String;)Ljava/net/URL;");
        r("java/nio/charset/Charset", "isSupported", "(Ljava/lang/String;)Z", "charsetIsSupported", "(Ljava/lang/String;)Z");
        r("java/nio/charset/Charset", "forName", "(Ljava/lang/String;)Ljava/nio/charset/Charset;", "charsetForName", "(Ljava/lang/String;)Ljava/nio/charset/Charset;");
        r("java/net/URL", "openStream", "()Ljava/io/InputStream;", "urlOpenStream", "(Ljava/net/URL;)Ljava/io/InputStream;");
        r("java/net/URL", "openConnection", "()Ljava/net/URLConnection;", "openConnection", "(Ljava/net/URL;)Ljava/net/URLConnection;");
        r("java/net/URLConnection", "guessContentTypeFromName", "(Ljava/lang/String;)Ljava/lang/String;", "guessContentTypeFromName", "(Ljava/lang/String;)Ljava/lang/String;");
        r("org/jsoup/Jsoup", "connect", "(Ljava/lang/String;)Lorg/jsoup/Connection;", "jsoupConnect", "(Ljava/lang/String;)Lorg/jsoup/Connection;");
        r("java/lang/Thread", "sleep", "(J)V", "sleep", "(J)V");
        r("java/util/concurrent/ConcurrentHashMap", "newKeySet", "()Ljava/util/HashSet;", "newKeySet", "()Ljava/util/HashSet;");
        // One thread only: a started thread runs to its end at once, so joining it has nothing to wait for.
        r("java/lang/Thread", "start", "()V", "threadStart", "(Ljava/lang/Thread;)V");
        r("java/lang/Thread", "join", "()V", "threadJoin", "(Ljava/lang/Thread;)V");
        r("java/lang/Thread", "join", "(J)V", "threadJoin", "(Ljava/lang/Thread;J)V");
        r("java/lang/Thread", "interrupt", "()V", "threadInterrupt", "(Ljava/lang/Thread;)V");
        // Nothing can wake a waiter with one thread: a timed wait runs out its time, an endless one fails clearly.
        r("java/lang/Object", "wait", "()V", "objectWait", "(Ljava/lang/Object;)V");
        r("java/lang/Object", "wait", "(J)V", "objectWait", "(Ljava/lang/Object;J)V");
        r("java/lang/Object", "wait", "(JI)V", "objectWait", "(Ljava/lang/Object;JI)V");
        r("java/lang/SecurityManager", "getSecurityContext", "()Ljava/lang/Object;", "getSecurityContext", "(Ljava/lang/SecurityManager;)Ljava/lang/Object;");
        r("java/lang/SecurityManager", "getClassContext", "()[Ljava/lang/Class;", "getClassContext", "(Ljava/lang/SecurityManager;)[Ljava/lang/Class;");
        r("java/security/AccessControlContext", "checkPermission", "(Ljava/security/Permission;)V", "accessCheck", "(Ljava/security/AccessControlContext;Ljava/security/Permission;)V");
        r("kotlinx/coroutines/Dispatchers", "getIO", "()Lkotlinx/coroutines/CoroutineDispatcher;", "ioDispatcher", "()Lkotlinx/coroutines/CoroutineDispatcher;");
        r("kotlinx/coroutines/Dispatchers", "getDefault", "()Lkotlinx/coroutines/CoroutineDispatcher;", "ioDispatcher", "()Lkotlinx/coroutines/CoroutineDispatcher;");
        r("kotlinx/coroutines/Dispatchers", "getMain", "()Lkotlinx/coroutines/MainCoroutineDispatcher;", "mainDispatcher", "()Lkotlinx/coroutines/MainCoroutineDispatcher;");
        r("java/lang/reflect/Method", "isDefault", "()Z", "methodIsDefault", "(Ljava/lang/reflect/Method;)Z");
        r("java/lang/Class", "getResource", "(Ljava/lang/String;)Ljava/net/URL;", "getResource", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/net/URL;");
        // Regex methods on java.lang.String: compile via probe.holo.java.util.regex.Pattern (RE2J with JDK fallback).
        r("java/lang/String", "matches", "(Ljava/lang/String;)Z", "regexMatches", "(Ljava/lang/String;Ljava/lang/String;)Z");
        r("java/lang/String", "replaceAll", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", "regexReplaceAll", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;");
        r("java/lang/String", "replaceFirst", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", "regexReplaceFirst", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;");
        r("java/lang/String", "split", "(Ljava/lang/String;)[Ljava/lang/String;", "regexSplit", "(Ljava/lang/String;Ljava/lang/String;)[Ljava/lang/String;");
        r("java/lang/String", "split", "(Ljava/lang/String;I)[Ljava/lang/String;", "regexSplit", "(Ljava/lang/String;Ljava/lang/String;I)[Ljava/lang/String;");
        r("java/lang/Class", "getGenericSuperclass", "()Ljava/lang/reflect/Type;", "getGenericSuperclass", "(Ljava/lang/Class;)Ljava/lang/reflect/Type;");
        // VarHandle memory fences: one thread only, so memory fences are no-ops.
        r("java/lang/invoke/VarHandle", "fullFence", "()V", "varHandleFence", "()V");
        r("java/lang/invoke/VarHandle", "acquireFence", "()V", "varHandleFence", "()V");
        r("java/lang/invoke/VarHandle", "releaseFence", "()V", "varHandleFence", "()V");
        r("java/lang/invoke/VarHandle", "loadLoadFence", "()V", "varHandleFence", "()V");
        r("java/lang/invoke/VarHandle", "storeStoreFence", "()V", "varHandleFence", "()V");
        // TeaVM JS leaves Throwable.getStackTrace() empty in release builds; kotlinx.coroutines' StackTraceRecoveryKt
        // dereferences stackTrace[0].fileName in <clinit> and crashes coroutine exception propagation when empty.
        r("java/lang/Throwable", "getStackTrace", "()[Ljava/lang/StackTraceElement;", "getStackTrace", "(Ljava/lang/Throwable;)[Ljava/lang/StackTraceElement;");
        // Native Rust HTML5 DOM + Jsoup accelerators
        r("org/jsoup/Jsoup", "parse", "(Ljava/lang/String;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/lang/String;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parse", "(Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parse", "(Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parse", "(Ljava/lang/String;Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/lang/String;Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parse", "(Ljava/io/InputStream;Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/io/InputStream;Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parse", "(Ljava/io/InputStream;Ljava/lang/String;Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;", "jsoupParse", "(Ljava/io/InputStream;Ljava/lang/String;Ljava/lang/String;Lorg/jsoup/parser/Parser;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parseBodyFragment", "(Ljava/lang/String;)Lorg/jsoup/nodes/Document;", "jsoupParseBodyFragment", "(Ljava/lang/String;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/Jsoup", "parseBodyFragment", "(Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;", "jsoupParseBodyFragment", "(Ljava/lang/String;Ljava/lang/String;)Lorg/jsoup/nodes/Document;");
        r("org/jsoup/parser/Parser", "unescapeEntities", "(Ljava/lang/String;Z)Ljava/lang/String;", "jsoupUnescapeEntities", "(Ljava/lang/String;Z)Ljava/lang/String;");
        r("org/jsoup/internal/StringUtil", "stripControlChars", "(Ljava/lang/String;)Ljava/lang/String;", "stripControlChars", "(Ljava/lang/String;)Ljava/lang/String;");
        r("org/jsoup/select/QueryParser", "parse", "(Ljava/lang/String;)Lorg/jsoup/select/Evaluator;", "queryParserParse", "(Ljava/lang/String;)Lorg/jsoup/select/Evaluator;");
        // Fast locale-independent case conversion (avoids JS toLocaleLowerCase/toLanguageTag overhead)
        r("java/lang/String", "toLowerCase", "(Ljava/util/Locale;)Ljava/lang/String;", "stringToLowerCase", "(Ljava/lang/String;Ljava/util/Locale;)Ljava/lang/String;");
        r("java/lang/String", "toUpperCase", "(Ljava/util/Locale;)Ljava/lang/String;", "stringToUpperCase", "(Ljava/lang/String;Ljava/util/Locale;)Ljava/lang/String;");
        // Virtual/final instance redirects (skipped for INVOKESPECIAL super calls below)
        r("org/jsoup/nodes/Element", "parent", "()Lorg/jsoup/nodes/Element;", "elementParent", "(Lorg/jsoup/nodes/Element;)Lorg/jsoup/nodes/Element;");
        r("org/jsoup/nodes/Document", "parent", "()Lorg/jsoup/nodes/Element;", "elementParent", "(Lorg/jsoup/nodes/Element;)Lorg/jsoup/nodes/Element;");
        r("org/jsoup/nodes/Node", "parent", "()Lorg/jsoup/nodes/Node;", "nodeParent", "(Lorg/jsoup/nodes/Node;)Lorg/jsoup/nodes/Node;");
        r("org/jsoup/nodes/Node", "parentNode", "()Lorg/jsoup/nodes/Node;", "nodeParentNode", "(Lorg/jsoup/nodes/Node;)Lorg/jsoup/nodes/Node;");
        r("org/jsoup/nodes/Node", "parentElement", "()Lorg/jsoup/nodes/Element;", "nodeParentElement", "(Lorg/jsoup/nodes/Node;)Lorg/jsoup/nodes/Element;");
        r("okhttp3/ResponseBody", "string", "()Ljava/lang/String;", "responseBodyString", "(Lokhttp3/ResponseBody;)Ljava/lang/String;");
        r("okhttp3/ResponseBody", "bytes", "()[B", "responseBodyBytes", "(Lokhttp3/ResponseBody;)[B");
        r("okhttp3/ResponseBody", "byteStream", "()Ljava/io/InputStream;", "responseBodyByteStream", "(Lokhttp3/ResponseBody;)Ljava/io/InputStream;");
    }

    /**
     * JDK classes that are replaced by a stand-in class of the same shape (every reference to them, in field
     * and method types, in calls and in casts, points to the stand-in instead). Used where TeaVM's own class
     * cannot be replaced by a T-prefixed one.
     */
    static final Map<String, String> CLASS_MAP = new HashMap<>();
    static {
        // Hoster scripts run in the app; bundled Rhino must not retain its own interpreter.
        for (String name : new String[] {"Context", "Scriptable", "ScriptableObject", "NativeObject", "NativeJSON"})
            CLASS_MAP.put("org/mozilla/javascript/" + name, "probe/rhino/" + name);
        // TeaVM's SecureRandom is seeded from the clock and drags in browser classes; the stand-in asks the host.
        CLASS_MAP.put("java/security/SecureRandom", "probe/holo/java/security/SecureRandom");
        // No thread groups in a module; a plain class so that code which makes one still loads.
        CLASS_MAP.put("java/util/concurrent/ConcurrentHashMap$KeySetView", "java/util/HashSet");
        CLASS_MAP.put("javax/lang/model/SourceVersion", "probe/holo/javax/lang/model/SourceVersion");
        CLASS_MAP.put("java/lang/ThreadGroup", "probe/holo/java/lang/ThreadGroup");
        // Key pairs: names only (generating one fails with a clear text).
        CLASS_MAP.put("java/text/StringCharacterIterator", "probe/holo/java/text/StringCharacterIterator");
        CLASS_MAP.put("java/security/KeyPair", "probe/holo/java/security/KeyPair");
        CLASS_MAP.put("java/security/KeyPairGenerator", "probe/holo/java/security/KeyPairGenerator");
        // Linear-time RE2J with JDK fallback (avoids stack overflow on long input in Java's recursive regex engine).
        CLASS_MAP.put("java/util/regex/Pattern", "probe/holo/java/util/regex/Pattern");
        CLASS_MAP.put("java/util/regex/Matcher", "probe/holo/java/util/regex/Matcher");
        CLASS_MAP.put("java/util/regex/MatchResult", "probe/holo/java/util/regex/MatchResult");
        CLASS_MAP.put("java/util/UUID", "probe/holo/java/util/UUID");
    }

    static int rewritten;

    static void r(String owner, String name, String desc, String newName, String newDesc) {
        REDIRECT.put(owner + "." + name + desc, new String[] {"probe/Compat", newName, newDesc});
    }

    public static void main(String[] args) throws Exception {
        File in = new File(args[0]), out = new File(args[1]);
        out.mkdirs();
        for (File f : in.listFiles()) {
            if (!f.getName().endsWith(".jar")) continue;
            int before = rewritten;
            patch(f, new File(out, f.getName()));
            System.err.println(f.getName() + ": " + (rewritten - before) + " call sites redirected");
        }
    }

    static void patch(File src, File dst) throws Exception {
        try (ZipFile zin = new ZipFile(src); ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(dst))) {
            Enumeration<? extends ZipEntry> en = zin.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String n = e.getName();
                // All external references are remapped to the small host-facing API. Keeping these
                // definitions would shadow that API or pull the interpreter back into the module.
                if (n.startsWith("org/mozilla/javascript/")) continue;
                // Signatures no longer match rewritten classes.
                if (n.startsWith("META-INF/") && (n.endsWith(".SF") || n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC") || n.equals("META-INF/MANIFEST.MF"))) continue;
                byte[] bytes;
                try (InputStream is = zin.getInputStream(e)) { bytes = is.readAllBytes(); }
                if (e.getName().endsWith(".class") && !e.getName().startsWith("META-INF/")) bytes = patchClass(bytes);
                zout.putNextEntry(new ZipEntry(e.getName()));
                zout.write(bytes);
                zout.closeEntry();
            }
        }
    }

    static byte[] patchClass(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        boolean[] changed = {false};
        reader.accept(new ClassRemapper(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exc) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, desc, sig, exc)) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String mname, String mdesc, boolean itf) {
                        // Android packages (dex2jar, D8) write Kotlin's "-" in inline-class method names as "_": the real
                        // OkHttp has maxAge-LRDsOJo (a kotlin.time.Duration argument), the package calls maxAge_LRDsOJo.
                        if (owner.startsWith("okhttp3/") && mname.endsWith("_LRDsOJo")) {
                            mname = mname.substring(0, mname.length() - 8) + "-LRDsOJo";
                            rewritten++;
                            changed[0] = true;
                        }
                        // Same rename for the functions of kotlin.Result and the other inline classes of the Kotlin library
                        // (constructor-impl, box-impl, exceptionOrNull-impl ...): dex names have "_impl".
                        if (owner.startsWith("kotlin/") && (mname.endsWith("_impl") || mname.endsWith("_impl0"))) {
                            mname = mname.substring(0, mname.lastIndexOf('_')) + "-" + mname.substring(mname.lastIndexOf('_') + 1);
                            rewritten++;
                            changed[0] = true;
                        }
                        // kotlin.time.Duration (an inline class): the name plus "_" and seven characters of mangling
                        // (minus-LRDsOJo, getZERO-UwyO8pc) comes out of dex tools with "_".
                        if ((owner.startsWith("kotlin/time/Duration") || owner.startsWith("kotlinx/coroutines/")) && mname.matches(".*_[A-Za-z0-9]{7}") && mname.substring(mname.length() - 7).matches(".*[a-z].*") && mname.substring(mname.length() - 7).matches(".*[A-Z0-9].*")) {
                            int cut = mname.length() - 8;
                            mname = mname.substring(0, cut) + "-" + mname.substring(cut + 1);
                            rewritten++;
                            changed[0] = true;
                        }
                        // A thread with a group and a stack size (an extension runs a script engine on a big stack): the group and
                        // the size are dropped; stack: thread, group, runnable, name, size -> thread, runnable, name.
                        if (op == Opcodes.INVOKESPECIAL && owner.equals("java/lang/Thread") && mname.equals("<init>")
                                && mdesc.equals("(Lprobe/holo/java/lang/ThreadGroup;Ljava/lang/Runnable;Ljava/lang/String;J)V")) {
                            super.visitInsn(Opcodes.POP2);
                            super.visitInsn(Opcodes.DUP2_X1);
                            super.visitInsn(Opcodes.POP2);
                            super.visitInsn(Opcodes.POP);
                            super.visitMethodInsn(op, owner, mname, "(Ljava/lang/Runnable;Ljava/lang/String;)V", itf);
                            rewritten++;
                            changed[0] = true;
                            return;
                        }
                        String[] to = (op == Opcodes.INVOKESPECIAL) ? null : REDIRECT.get(owner + "." + mname + mdesc);
                        if (to == null && op == Opcodes.INVOKEVIRTUAL && mname.equals("setContextClassLoader")) {
                            // Thread subclasses (kotlinx's scheduler Worker) call it on themselves.
                            to = REDIRECT.get("java/lang/Thread." + mname + mdesc);
                            if (to != null) {
                                // receiver is a Thread subclass: the static takes Thread, which is fine.
                            }
                        }
                        if (to == null && op == Opcodes.INVOKEVIRTUAL && mname.equals("getClassContext") && mdesc.equals("()[Ljava/lang/Class;")) {
                            // SecurityManager subclasses invoke getClassContext() on `this`.
                            to = REDIRECT.get("java/lang/SecurityManager." + mname + mdesc);
                        }
                        if (to == null && op == Opcodes.INVOKEVIRTUAL && mname.equals("getStackTrace") && mdesc.equals("()[Ljava/lang/StackTraceElement;")) {
                            // Exception/Throwable subclasses call getStackTrace() on subclasses.
                            to = REDIRECT.get("java/lang/Throwable." + mname + mdesc);
                        }
                        if (to != null) {
                            rewritten++;
                            changed[0] = true;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, to[0], to[1], to[2], false);
                        } else {
                            super.visitMethodInsn(op, owner, mname, mdesc, itf);
                        }
                    }
                };
            }
        }, new SimpleRemapper(CLASS_MAP) {
            @Override public String map(String name) {
                String m = super.map(name);
                if (m != null && !m.equals(name)) changed[0] = true;
                return m;
            }
        }), 0);
        return changed[0] ? writer.toByteArray() : bytes;
    }
}
