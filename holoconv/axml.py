"""Reads the few things the converter needs from a compiled Android manifest (binary XML)."""
import struct


def _strings(b, off):
    typ, hsize, size, count, style_count, flags, start, _ = struct.unpack_from("<HHIIIIII", b, off)
    utf8 = bool(flags & 0x100)
    offs = struct.unpack_from(f"<{count}I", b, off + hsize)
    out = []
    base = off + start
    for o in offs:
        p = base + o
        if utf8:
            n = b[p]
            p += 1
            if n & 0x80:
                n = ((n & 0x7F) << 8) | b[p]
                p += 1
            m = b[p]
            p += 1
            if m & 0x80:
                m = ((m & 0x7F) << 8) | b[p]
                p += 1
            out.append(b[p:p + m].decode("utf-8", "replace"))
        else:
            n = struct.unpack_from("<H", b, p)[0]
            p += 2
            if n & 0x8000:
                n = ((n & 0x7FFF) << 16) | struct.unpack_from("<H", b, p)[0]
                p += 2
            out.append(b[p:p + 2 * n].decode("utf-16-le", "replace"))
    return out


def elements(b):
    """All start elements: (name, {attribute name: string value})."""
    strings = []
    res = []
    off = struct.unpack_from("<H", b, 2)[0]
    while off < len(b):
        typ, hsize, size = struct.unpack_from("<HHI", b, off)
        if typ == 0x0001:
            strings = _strings(b, off)
        elif typ == 0x0102:
            name_i = struct.unpack_from("<I", b, off + 20)[0]
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", b, off + 24)
            attrs = {}
            for i in range(attr_count):
                a = off + 16 + attr_start + i * attr_size
                _ns, an, raw, _sz, _r0, dtype, data = struct.unpack_from("<IIIHBBI", b, a)
                if raw != 0xFFFFFFFF:
                    v = strings[raw]
                elif dtype == 3:
                    v = strings[data]
                else:
                    v = str(data)
                attrs[strings[an]] = v
            res.append((strings[name_i], attrs))
        if size == 0:
            break
        off += size
    return res


def _text_elements(b):
    import xml.etree.ElementTree as ET
    out = []
    for el in ET.fromstring(b).iter():
        out.append((el.tag, {k.split("}")[-1]: v for k, v in el.attrib.items()}))
    return out


def package_and_entry(b):
    """(package, entry class names) of an extension manifest (compiled or plain XML)."""
    pkg = None
    classes = []
    for name, attrs in (_text_elements(b) if b[:5] == b"<?xml" else elements(b)):
        if name == "manifest":
            pkg = attrs.get("package")
        if name == "meta-data" and attrs.get("name", "") in ("tachiyomi.extension.class", "tachiyomi.animeextension.class"):
            for c in attrs.get("value", "").split(";"):
                c = c.strip()
                if c:
                    classes.append(pkg + c if c.startswith(".") else c)
    return pkg, classes
