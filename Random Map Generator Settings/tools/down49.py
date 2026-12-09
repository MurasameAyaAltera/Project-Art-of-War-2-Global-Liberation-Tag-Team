"""Turunkan class javac (v52) ke v49 tanpa StackMapTable (pengganti downgrade49 dari patch.py yang tak ikut di zip).
Pakai: python3 -I down49.py <masuk.class> <keluar.class>
Syarat: tanpa invokedynamic / MethodHandle (kompilasi dengan -XDstringConcat=inline, tanpa lambda). Atribut StackMapTable dibuang
dari semua Code; major jadi 49 (verifier tipe-inferensi lama tidak butuh StackMapTable)."""
import struct, sys

def u2(b, o): return struct.unpack_from(">H", b, o)[0]
def u4(b, o): return struct.unpack_from(">I", b, o)[0]

def downgrade(b):
    b = bytes(b)
    assert b[:4] == b"\xca\xfe\xba\xbe"
    n = u2(b, 8); p = 10; i = 1; utf = {}
    while i < n:
        t = b[p]
        if t == 1:
            ln = u2(b, p + 1); utf[i] = b[p + 3:p + 3 + ln].decode("utf-8", "replace"); p += 3 + ln
        elif t in (15, 16, 18): raise SystemExit("tag %d (invokedynamic/MethodHandle) tak didukung v49" % t)
        else:
            p += 1 + {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}[t]
        i += 2 if t in (5, 6) else 1
    out = bytearray(b[:p])
    out[6:8] = b"\x00\x00"; out[4:8] = struct.pack(">HH", 0, 49)
    pos = p
    out += b[pos:pos + 6]; pos += 6                      # access, this, super
    ic = u2(b, pos); out += b[pos:pos + 2 + 2 * ic]; pos += 2 + 2 * ic
    def sub_attrs(body, q):
        cnt = u2(body, q); q += 2; keep = []
        for _ in range(cnt):
            nm = u2(body, q); name = utf[nm]; ln = u4(body, q + 2); data = body[q + 6:q + 6 + ln]; q += 6 + ln
            if name == "StackMapTable": continue
            keep.append(struct.pack(">HI", nm, ln) + data)
        return struct.pack(">H", len(keep)) + b"".join(keep), q
    def copy_members(pos, code_ok):
        cnt = u2(b, pos); out.extend(b[pos:pos + 2]); pos += 2
        for _ in range(cnt):
            out.extend(b[pos:pos + 6]); ac = u2(b, pos + 6); pos += 8
            keep = []
            for _ in range(ac):
                nm = u2(b, pos); name = utf[nm]; ln = u4(b, pos + 2); data = b[pos + 6:pos + 6 + ln]; pos += 6 + ln
                if name == "Code" and code_ok:
                    cl = u4(data, 4); q = 8 + cl; el = u2(data, q); q += 2 + 8 * el
                    sub, _q = sub_attrs(data, q)
                    data = data[:q] + sub
                    ln = len(data)
                keep.append(struct.pack(">HI", nm, ln) + data)
            out.extend(struct.pack(">H", len(keep)) + b"".join(keep))
        return pos
    pos = copy_members(pos, False)                       # fields
    pos = copy_members(pos, True)                        # methods
    out.extend(b[pos:])                                  # atribut kelas (SourceFile dll)
    return bytes(out)

def check(b):
    assert struct.unpack(">HH", b[4:8]) == (0, 49)
    n = u2(b, 8); p = 10; i = 1; utf = {}
    while i < n:
        t = b[p]
        if t == 1:
            ln = u2(b, p + 1); utf[i] = b[p + 3:p + 3 + ln].decode("utf-8", "replace"); p += 3 + ln
        else: p += 1 + {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}[t]
        i += 2 if t in (5, 6) else 1
    p += 6; p += 2 + 2 * u2(b, p)
    for _ in range(2):
        cnt = u2(b, p); p += 2
        for _ in range(cnt):
            ac = u2(b, p + 6); p += 8
            for _ in range(ac):
                name = utf[u2(b, p)]; ln = u4(b, p + 2)
                assert name != "StackMapTable"
                if name == "Code":
                    d = b[p + 6:p + 6 + ln]; q = 8 + u4(d, 4); q += 2 + 8 * u2(d, q)
                    for _ in range(u2(d, q)):
                        assert utf[u2(d, q + 2)] != "StackMapTable"; q += 6 + u4(d, q + 4)
                p += 6 + ln
    assert p <= len(b)

if __name__ == "__main__":
    r = downgrade(open(sys.argv[1], "rb").read()); check(r); open(sys.argv[2], "wb").write(r); print("OK v49", sys.argv[2], len(r))
