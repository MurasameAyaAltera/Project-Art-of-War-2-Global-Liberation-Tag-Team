"""Patch byte di tempat: hanya menambah entri constant pool; panjang & offset bytecode (StackMap) tetap.
Pakai: python3 -I patch.py [--reuse-patched] <jar_asli> <dir_class_baru> <jar_hasil>
--reuse-patched: jar masukan SUDAH hasil patch (rm3+); hanya 3 kelas baru diganti, a/e/Maps tak disentuh.
Selain itu SELURUH aowtool/*.class di jar diganti dengan res/aowtool/*.class (salinan RandomGen/AowMap/... editor, v49; dibuat tools/mkaowtool.py)."""
import sys, struct, zipfile, os

def parse(b):
    n = struct.unpack_from(">H", b, 8)[0]
    p, i, cp = 10, 1, {}
    while i < n:
        t = b[p]
        size = {1: None, 3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}[t]
        if t == 1:
            size = 2 + struct.unpack_from(">H", b, p + 1)[0]
        cp[i] = (t, p + 1, b[p + 1:p + 1 + size])
        p += 1 + size
        i += 2 if t in (5, 6) else 1
    return n, cp, p

def utf(cp, i): return cp[i][2][2:].decode("utf-8", "replace")
def u2(x, o=0): return struct.unpack_from(">H", x, o)[0]

def methodref(cp, owner, name, desc):
    hit = [i for i, (t, _, d) in cp.items() if t == 10
           and utf(cp, u2(cp[u2(d)][2])) == owner
           and utf(cp, u2(cp[u2(d, 2)][2])) == name
           and utf(cp, u2(cp[u2(d, 2)][2], 2)) == desc]
    assert len(hit) == 1, (owner, name, desc, hit)
    return hit[0]

def append(b, entries):
    n, _, end = parse(b)
    return b[:8] + struct.pack(">H", n + len(entries)) + b[10:end] + b"".join(entries) + b[end:]

def U(s): return b"\x01" + struct.pack(">H", len(s)) + s.encode()

def patch_a(b):
    n, cp, _ = parse(b)
    refs = [methodref(cp, "sfx", "pt", "(Ljavax/microedition/lcdui/Graphics;Ljavax/microedition/lcdui/Canvas;)V"),
            methodref(cp, "sfx", "ky", "(I)Z")]
    b = bytearray(b)
    for r in refs:                       # ganti class_index Methodref: sfx -> rmn
        struct.pack_into(">H", b, cp[r][1], n + 1)
    return append(bytes(b), [U("rmn"), b"\x07" + struct.pack(">H", n)])

def patch_e(b):
    n, cp, _ = parse(b)
    old = methodref(cp, "e", "a", "(IZ)Z")
    new = n + 5
    b = append(b, [U("rmn"), b"\x07" + struct.pack(">H", n), U("gate"), U("(Le;)V"),
                   b"\x0c" + struct.pack(">HH", n + 2, n + 3),   # n+4 NameAndType
                   b"\x0a" + struct.pack(">HH", n + 1, n + 4)])  # n+5 Methodref
    # aload_0; bipush 10; iconst_1; invokevirtual e.a(IZ)Z; pop   (8 byte)
    find = b"\x2a\x10\x0a\x04\xb6" + struct.pack(">H", old) + b"\x57"
    # aload_0; invokestatic rmn.gate(e); nop x4                    (8 byte)
    repl = b"\x2a\xb8" + struct.pack(">H", new) + b"\0\0\0\0"
    # pola harus ada sesudah blok "iload u; bipush 7; iadd; putfield u" milik cabang di==7
    hits = [i for i in range(len(b)) if b.startswith(find, i) and b[i - 6:i - 3] == b"\x10\x07\x60"]
    assert len(hits) == 1, hits
    i = hits[0]
    return b[:i] + repl + b[i + 8:]

def patch_maps(b):
    """Panggilan fresh/readSeed/writeSeed di crk/Maps dialihkan ke crk/RSet (hanya class_index)."""
    n, cp, _ = parse(b)
    refs = [methodref(cp, "crk/Maps", name, desc) for name, desc in
            (("fresh", "(J)J"), ("readSeed", "()J"), ("writeSeed", "(J)V"))]
    b = bytearray(b)
    for r in refs:
        struct.pack_into(">H", b, cp[r][1], n + 1)
    return append(bytes(b), [U("crk/RSet"), b"\x07" + struct.pack(">H", n)])


# ---- downgrade kelas baru ke format v49 (CLDC/J2ME/ASM V1_5) ------------------------------------
# javac --release 8 menghasilkan v52 + StackMapTable (frame terkompresi). Hanya mengganti nomor versi
# membuat kelas "v49 palsu": JVM mengabaikan frame itu, tetapi ASM (JL-Mod Plus) menolaknya:
# "Class versions V1_5 or less must use F_NEW frames." Kelas v49 asli tidak punya StackMapTable
# (verifier lama memakai inferensi tipe), jadi atribut itu dibuang. Bytecode/offset TIDAK berubah.
BAD_TAGS = {15: "MethodHandle", 16: "MethodType", 17: "Dynamic", 18: "InvokeDynamic", 19: "Module", 20: "Package"}
BAD_CLASS_ATTRS = {"BootstrapMethods", "NestHost", "NestMembers", "Record", "PermittedSubclasses", "Module"}

def _layout(b):
    """-> (cp_utf8{idx:str}, tags set, offset sesudah cp)"""
    n = u2(b, 8); p = 10; i = 1; names = {}; tags = set()
    while i < n:
        t = b[p]; tags.add(t)
        if t == 1:
            l = u2(b, p + 1); names[i] = b[p + 3:p + 3 + l].decode("utf-8", "replace"); p += 3 + l
        else:
            p += 1 + {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}[t]
        i += 2 if t in (5, 6) else 1
    return names, tags, p

def _attrs(b, p):
    c = u2(b, p); p += 2; out = []
    for _ in range(c):
        ln = struct.unpack_from(">I", b, p + 2)[0]
        out.append((u2(b, p), b[p + 6:p + 6 + ln])); p += 6 + ln
    return out, p

def _pack(attrs):
    return struct.pack(">H", len(attrs)) + b"".join(struct.pack(">HI", i, len(d)) + d for i, d in attrs)

def downgrade49(b, label=""):
    names, tags, p = _layout(b)
    bad = [BAD_TAGS[t] for t in tags if t in BAD_TAGS]
    assert not bad, "%s: fitur >v49 di constant pool: %s (lambda/indy? tulis ulang tanpa itu)" % (label, bad)
    access = u2(b, p); p += 6                       # access, this, super
    nif = u2(b, p); p += 2 + 2 * nif
    head = b[:p]
    out = [head]; removed = 0
    for kind in ("fields", "methods"):
        cnt = u2(b, p); out.append(b[p:p + 2]); p += 2
        for _ in range(cnt):
            macc = u2(b, p)
            if kind == "methods" and access & 0x0200:        # interface: tak boleh ada default/static (v52)
                nm = names[u2(b, p + 2)]
                assert macc & 0x0400 or nm == "<clinit>", "%s: metode interface non-abstract %s" % (label, nm)
            out.append(b[p:p + 6]); p += 6
            attrs, p = _attrs(b, p); new = []
            for ni, d in attrs:
                if names.get(ni) == "Code":
                    cl = struct.unpack_from(">I", d, 4)[0]; q = 8 + cl
                    q += 2 + 8 * u2(d, q)                     # exception_table
                    sub, _e = _attrs(d, q)
                    keep = [(i, x) for i, x in sub if names.get(i) != "StackMapTable"]
                    removed += len(sub) - len(keep)
                    d = d[:q] + _pack(keep)
                new.append((ni, d))
            out.append(_pack(new))
    attrs, p = _attrs(b, p)
    assert p == len(b), "%s: sisa byte tak terduga" % label
    bad = [names.get(i) for i, _ in attrs if names.get(i) in BAD_CLASS_ATTRS]
    assert not bad, "%s: atribut kelas >v49: %s" % (label, bad)
    out.append(_pack(attrs))
    r = bytearray(b"".join(out)); r[4:8] = struct.pack(">HH", 0, 49)
    return bytes(r), removed

def check49(b, label=""):
    """Self-check: versi 49, tak ada StackMapTable di Code, tak ada tag constant pool v52."""
    names, tags, p = _layout(b)
    assert struct.unpack_from(">HH", b, 4) == (0, 49), label
    assert not (tags & set(BAD_TAGS)), label
    p += 6; p += 2 + 2 * u2(b, p)
    for _ in range(2):
        cnt = u2(b, p); p += 2
        for _ in range(cnt):
            p += 6; attrs, p = _attrs(b, p)
            for ni, d in attrs:
                if names.get(ni) == "Code":
                    q = 8 + struct.unpack_from(">I", d, 4)[0]; q += 2 + 8 * u2(d, q)
                    assert "StackMapTable" not in [names.get(i) for i, _ in _attrs(d, q)[0]], label + ": masih ada StackMapTable"

RES = ("rmbg.png", "rmhl.png")
AOWDIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "res", "aowtool")
RESDIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "res")
reuse = "--reuse-patched" in sys.argv
src, classes, dst = [a for a in sys.argv[1:] if not a.startswith("--")]
new = {"rmn.class": None, "crk/RSet.class": None, "crk/RPost.class": None}   # RPost diganti
for k in new:
    d, rm = downgrade49(open(os.path.join(classes, k), "rb").read(), k)   # v49 sungguhan (tanpa StackMapTable)
    check49(d, k)
    print("v49 %-16s StackMapTable dibuang: %d" % (k, rm))
    new[k] = d
aow = {}
for f in sorted(os.listdir(AOWDIR)):
    if f.endswith(".class"):
        d = open(os.path.join(AOWDIR, f), "rb").read(); check49(d, f); aow["aowtool/" + f] = d
assert "aowtool/RandomGen.class" in aow and "aowtool/AowMap.class" in aow, "res/aowtool kosong (jalankan tools/mkaowtool.py)"
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zo:
    if reuse:
        assert {"rmn.class", "crk/RSet.class", "a.class", "e.class"} <= set(zi.namelist()), "bukan jar rm3"
    else:
        assert not {"rmn.class", "crk/RSet.class", *RES} & set(zi.namelist()), "jar sudah dipatch; pakai jar v4 asli (atau --reuse-patched)"
    for it in zi.infolist():
        if it.filename in new or it.filename in RES or it.filename in aow or it.filename.startswith("aowtool/"): continue
        d = zi.read(it)
        if not reuse:
            if it.filename == "a.class": d = patch_a(d)
            if it.filename == "e.class": d = patch_e(d)
            if it.filename == "crk/Maps.class": d = patch_maps(d)
        zo.writestr(it, d)
    for k, d in new.items():
        zo.writestr(k, d)
    for k, d in sorted(aow.items()):
        zo.writestr(k, d)
    print("aowtool diganti: %d kelas" % len(aow))
    for k in RES:                              # latar panel + sprite sorotan (dibuat tools/mkres.py)
        zo.writestr(k, open(os.path.join(RESDIR, k), "rb").read())
print("OK ->", dst)
