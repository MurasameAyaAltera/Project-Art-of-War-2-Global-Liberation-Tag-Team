"""Ubah akses method private -> public di e.class (hanya flag, isi kode tak berubah).
Pakai: python3 -I pubflag.py <e.class masuk> <e.class keluar>      (patch al()V, c(B)V, a(I)V; Stage 2B: + j()V, aj()V lewat PUBFLAG_EXTRA)
Catatan: a(I)V (private di jar) ikut dipublikkan karena javac menolak e.a(int) dan alur Misi >= 2 memanggil E.a(106).
       python3 -I pubflag.py --list <e.class> [nama ...]            (daftar method: flag, nama, deskriptor)
Tambahan method lewat env PUBFLAG_EXTRA="a(I)V,..." (nama+deskriptor)."""
import struct, sys, os

def u2(b, o): return struct.unpack_from(">H", b, o)[0]

def parse(b):
    n = u2(b, 8); p = 10; i = 1; utf = {}
    while i < n:
        t = b[p]
        size = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}.get(t)
        if t == 1:
            size = 2 + u2(b, p + 1); utf[i] = b[p + 3:p + 3 + u2(b, p + 1)].decode("utf-8", "replace")
        elif size is None:
            raise SystemExit("tag constant pool tak dikenal %d" % t)
        p += 1 + size
        i += 2 if t in (5, 6) else 1
    return utf, p

def methods(b):
    """Hasil: daftar (offset_flag, flag, nama, deskriptor)."""
    utf, p = parse(b)
    p += 6; p += 2 + 2 * u2(b, p)                  # access/this/super, interfaces
    fc = u2(b, p); p += 2
    for _ in range(fc):                            # fields
        ac = u2(b, p + 6); p += 8
        for _ in range(ac): p += 6 + struct.unpack_from(">I", b, p + 2)[0]
    cnt = u2(b, p); p += 2
    out = []
    for _ in range(cnt):
        out.append((p, u2(b, p), utf[u2(b, p + 2)], utf[u2(b, p + 4)]))
        ac = u2(b, p + 6); p += 8
        for _ in range(ac): p += 6 + struct.unpack_from(">I", b, p + 2)[0]
    return out

if __name__ == "__main__":
    a = sys.argv[1:]
    if a and a[0] == "--list":
        b = open(a[1], "rb").read()
        for off, fl, nm, ds in methods(b):
            if len(a) == 2 or nm in a[2:]: print("0x%04x %s%s" % (fl, nm, ds))
        sys.exit(0)
    src, dst = a
    targets = {("al", "()V"), ("c", "(B)V"), ("a", "(I)V")}
    for x in filter(None, os.environ.get("PUBFLAG_EXTRA", "").split(",")):
        nm, ds = x.split("(", 1); targets.add((nm, "(" + ds))
    b = bytearray(open(src, "rb").read())
    done = set()
    for off, fl, nm, ds in methods(bytes(b)):
        if (nm, ds) in targets:
            if fl & 0x0001:            # sudah public (jar masukan sudah ber-pubflag, mis. AoW_2_GL_cc.jar): idempoten
                done.add((nm, ds))
                continue
            assert fl & 0x0002, "%s%s bukan private (0x%04x)" % (nm, ds, fl)
            struct.pack_into(">H", b, off, (fl & ~0x0002) | 0x0001)
            done.add((nm, ds))
    assert done == targets, "method tak ditemukan: %s" % (targets - done)
    open(dst, "wb").write(b)
    print("OK pubflag:", ", ".join("%s%s" % t for t in sorted(done)))
