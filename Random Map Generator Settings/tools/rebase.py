"""Rekonstruksi basis (setara jar v4 asli) dari jar rm3: balik patch a/e/crk/Maps, buang rmn/RSet/RPost.
Pakai: python3 -I tools/rebase.py <jar_rm3> <jar_basis>
Tiap patch hanya mengganti class_index/byte in-place dan MENAMBAH entri cp di akhir -> bisa dibalik persis."""
import sys, struct, zipfile
sys.argv, _argv = sys.argv[:1] + ["--none"], sys.argv  # patch.py memproses argv saat diimpor; hindari
src, dst = _argv[1:3]
def parse(b):
    n = struct.unpack_from(">H", b, 8)[0]; p, i, cp = 10, 1, {}
    while i < n:
        t = b[p]; size = {1: None, 3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}[t]
        if t == 1: size = 2 + struct.unpack_from(">H", b, p + 1)[0]
        cp[i] = (t, p, b[p + 1:p + 1 + size]); p += 1 + size; i += 2 if t in (5, 6) else 1
    return n, cp, p
def u2(x, o=0): return struct.unpack_from(">H", x, o)[0]
def utf(cp, i): return cp[i][2][2:].decode()
def cls_idx(cp, name):
    r = [i for i, (t, _, d) in cp.items() if t == 7 and utf(cp, u2(d)) == name]; assert len(r) >= 1, name; return r
def trunc(b, k, n):  # buang k entri terakhir cp (n = count lama)
    n0, cp, end = parse(b); assert n0 == n
    cut = cp[n - k][1]
    return b[:8] + struct.pack(">H", n - k) + b[10:cut] + b[end:]
def refs(b, cp, owner_idx, names):
    out = []
    for i, (t, _, d) in cp.items():
        if t == 10 and u2(d) == owner_idx:
            nt = cp[u2(d, 2)][2]; out.append((i, utf(cp, u2(nt)), utf(cp, u2(nt, 2))))
    return out
def unpatch_ref_owner(b, new_cls, old_cls, want, ncut):
    n, cp, _ = parse(b); ni = cls_idx(cp, new_cls); oi = cls_idx(cp, old_cls)
    assert len(ni) == 1 and ni[0] == n - 1, (new_cls, ni, n)   # kelas baru = entri cp terakhir
    b = bytearray(b)
    for i, (t, p, d) in cp.items():
        if t == 10 and u2(d) == ni[0]:
            nt = cp[u2(d, 2)][2]
            if (utf(cp, u2(nt)), utf(cp, u2(nt, 2))) in want: struct.pack_into(">H", b, p + 1, oi[0])
    return trunc(bytes(b), ncut, n)
def un_a(b):
    n, cp, _ = parse(b)
    return unpatch_ref_owner(b, "rmn", "sfx", {("pt", "(Ljavax/microedition/lcdui/Graphics;Ljavax/microedition/lcdui/Canvas;)V"), ("ky", "(I)Z")}, 2)
def un_maps(b):
    return unpatch_ref_owner(b, "crk/RSet", "crk/Maps", {("fresh", "(J)J"), ("readSeed", "()J"), ("writeSeed", "(J)V")}, 2)
def un_e(b):
    n, cp, _ = parse(b)
    old = [i for i, (t, _, d) in cp.items() if t == 10 and utf(cp, u2(cp[u2(d)][2])) == "e"
           and (utf(cp, u2(cp[u2(d, 2)][2])), utf(cp, u2(cp[u2(d, 2)][2], 2))) == ("a", "(IZ)Z")]
    assert len(old) == 1; new = n - 1                       # Methodref rmn.gate = entri terakhir
    repl = b"\x2a\xb8" + struct.pack(">H", new) + b"\0\0\0\0"
    orig = b"\x2a\x10\x0a\x04\xb6" + struct.pack(">H", old[0]) + b"\x57"
    hits = [i for i in range(len(b)) if b.startswith(repl, i) and b[i - 6:i - 3] == b"\x10\x07\x60"]
    assert len(hits) == 1, hits; i = hits[0]
    return trunc(b[:i] + orig + b[i + 8:], 6, n)
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zo:
    assert {"rmn.class", "crk/RSet.class", "crk/RPost.class"} <= set(zi.namelist()), "bukan jar rm3"
    for it in zi.infolist():
        if it.filename in ("rmn.class", "crk/RSet.class", "crk/RPost.class", "rmbg.png", "rmhl.png"): continue
        d = zi.read(it)
        if it.filename == "a.class": d = un_a(d)
        if it.filename == "e.class": d = un_e(d)
        if it.filename == "crk/Maps.class": d = un_maps(d)
        zo.writestr(it, d)
print("OK basis ->", dst)
