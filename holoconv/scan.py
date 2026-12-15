"""Static scan of an extension jar: which classes it refers to that the converter's runtime does not
have. Reads the class files' constant pools directly (no tools). Used to describe what an extension
API (for example the anime one) would need on the module side."""
import re
import struct
import zipfile
from pathlib import Path

from .settings import ROOT


def class_refs(data):
    """Class names a .class file refers to (constant pool Class entries and descriptor types)."""
    i = 10
    n = struct.unpack_from(">H", data, 8)[0]
    utf = {}
    classes = []
    descs = []
    k = 1
    while k < n:
        tag = data[i]
        if tag == 1:
            ln = struct.unpack_from(">H", data, i + 1)[0]
            utf[k] = data[i + 3:i + 3 + ln].decode("utf-8", "replace")
            i += 3 + ln
        elif tag in (3, 4):
            i += 5
        elif tag in (5, 6):
            i += 9
            k += 1
        elif tag == 7:
            classes.append(struct.unpack_from(">H", data, i + 1)[0])
            i += 3
        elif tag in (8, 16, 19, 20):
            i += 3
        elif tag in (9, 10, 11, 12, 17, 18):
            i += 5
        elif tag == 15:
            i += 4
        else:
            break
        k += 1
    out = set()
    for c in classes:
        name = utf.get(c, "")
        if name.startswith("["):
            out.update(re.findall(r"L([^;]+);", name))
        else:
            out.add(name)
    for u in utf.values():
        if u.startswith("(") or u.startswith("L") and u.endswith(";"):
            out.update(re.findall(r"L([\w/$]+);", u))
    return out


# JDK packages TeaVM runs although its class library lists them under another name (checked: converted
# extensions use them).
JDK_OK_PREFIXES = ("java/time/", "java/lang/invoke/")


def teavm_jdk_classes():
    """JDK classes TeaVM's class library implements (its T-prefixed classes under org/teavm/classlib)."""
    import glob
    have = set()
    for jar in glob.glob(str(Path.home() / ".gradle/caches/modules-2/files-2.1/org.teavm/teavm-classlib/*/*/teavm-classlib-*.jar")):
        if jar.endswith("-sources.jar"):
            continue
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if n.startswith("org/teavm/classlib/") and n.endswith(".class"):
                    d, f = n[len("org/teavm/classlib/"):].rsplit("/", 1)
                    if f.startswith("T") and d.split("/")[0] in ("java", "javax"):
                        have.add(d + "/" + f[1:-6])
    return have


def known_classes(S):
    """Classes the runtime has: library jars, the shim's own Java and Kotlin classes, TeaVM's JDK classes."""
    have = teavm_jdk_classes()
    for jar in (S.tools / "libs-patched").glob("*.jar"):
        with zipfile.ZipFile(jar) as z:
            have.update(n[:-6] for n in z.namelist() if n.endswith(".class"))
    base = ROOT / "shim" / "conv" / "src" / "main"
    for f in base.rglob("*.java"):
        rel = str(f.relative_to(base / "java"))[:-5]
        have.add(rel)
        if rel.startswith("org/teavm/classlib/"):      # a stand-in written in TeaVM's naming (T + JDK name)
            d, _, n = rel[len("org/teavm/classlib/"):].rpartition("/")
            if n.startswith("T"):
                have.add(d + "/" + n[1:])
    for f in base.rglob("*.kt"):
        txt = f.read_text()
        pk = re.search(r"^package ([\w.]+)", txt, re.M)
        if pk:
            have.add(pk.group(1).replace(".", "/") + "/" + f.stem + "Kt")
            jn = re.search(r'@file:JvmName\("(\w+)"\)', txt)
            if jn:
                have.add(pk.group(1).replace(".", "/") + "/" + jn.group(1))
            for m in re.finditer(r"^(?:\w+ )*(?:class|object|interface) (\w+)", txt, re.M):
                have.add(pk.group(1).replace(".", "/") + "/" + m.group(1))
    return have


def unresolved(S, jar, have=None):
    """Referenced classes that are neither in the jar, nor in the runtime, nor java.* / kotlin.* basics."""
    have = have if have is not None else known_classes(S)
    refs = set()
    own = set()
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            if n.endswith(".class"):
                own.add(n[:-6])
        for n in z.namelist():
            if n.endswith(".class"):
                refs |= class_refs(z.read(n))
    def known(r):
        return r in own or r in have or r.split("$")[0] in have or r.split("$")[0] in own

    miss = {r.split("$")[0] for r in refs if not known(r) and not r.startswith(
        ("kotlin/", "javax/annotation", "org/jetbrains/annotations") + JDK_OK_PREFIXES)}
    return sorted(miss)
