"""Stage 5: save terpisah per menu. Patch e.class (v45, StackMap CLDC) di dalam jar.
Pakai: python3 -I savesplit.py <jar masukan> <jar hasil> [rmn.class] [crk/CCamp.class]

e.an() (SAVE di Pause) dan e.ao() (LOAD) membangun nama store "aow21" + (H == 0 ? "1" : "4"):
    aload_0; getfield H; ifne +9; ldc_w "1"; goto +6; ldc_w "4"        (16 byte)
diganti menjadi (panjang sama, tak ada offset yang bergeser):
    aload_0; invokestatic rmn.svn(Le;)Ljava/lang/String;  (an)   /  rmn.ldn(Le;)Ljava/lang/String;  (ao)
    nop x 12
Dua entri StackMap milik cabang ternary itu (offset +13 dan +16) dibuang: cabangnya sudah tidak ada,
frame lain tidak berubah. an() berisi pola 2 kali (deleteRecordStore + openRecordStore), ao() 1 kali.
Juga: 0/s0 id 40 "Delete Map" (yatim sejak Stage 3; hanya judul layar 57 yang tak terjangkau) -> "Random Map",
supaya layar CONTINUE/NEW GAME (di 5) bisa berjudul RANDOM MAP (id judul > 127 terbaca negatif = tanpa judul).
Idempoten: e.class yang sudah dipatch dibiarkan."""
import struct, sys, zipfile

def u1(b, o): return b[o]
def u2(b, o): return struct.unpack_from(">H", b, o)[0]
def u4(b, o): return struct.unpack_from(">I", b, o)[0]

class CF:
    def __init__(self, b):
        assert b[:4] == b"\xca\xfe\xba\xbe"
        self.b = bytearray(b)
        n = u2(b, 8); p = 10; i = 1
        self.cp = [None]          # (tag, data bytes, value)
        while i < n:
            t = b[p]
            if t == 1:
                ln = u2(b, p + 1); raw = bytes(b[p:p + 3 + ln]); val = b[p + 3:p + 3 + ln].decode("utf-8", "replace"); p += 3 + ln
            else:
                sz = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}[t]
                raw = bytes(b[p:p + 1 + sz]); val = None; p += 1 + sz
            self.cp.append((t, raw, val))
            if t in (5, 6): self.cp.append(None); i += 2
            else: i += 1
        self.cp_end = p
    def utf(self, i): return self.cp[i][2]
    def find_utf(self, s):
        for i, e in enumerate(self.cp):
            if e and e[0] == 1 and e[2] == s: return i
        return 0
    def find_class(self, name):
        for i, e in enumerate(self.cp):
            if e and e[0] == 7 and self.utf(u2(e[1], 1)) == name: return i
        return 0
    def find_string(self, s):
        for i, e in enumerate(self.cp):
            if e and e[0] == 8 and self.utf(u2(e[1], 1)) == s: return i
        return 0
    def find_field(self, cls, name, desc):
        for i, e in enumerate(self.cp):
            if e and e[0] == 9:
                c, nt = u2(e[1], 1), u2(e[1], 3)
                if self.utf(u2(self.cp[c][1], 1)) != cls: continue
                nn, dd = u2(self.cp[nt][1], 1), u2(self.cp[nt][1], 3)
                if self.utf(nn) == name and self.utf(dd) == desc: return i
        return 0
    def add(self, raw, wide=False):
        self.cp.append((raw[0], raw, raw[3:].decode() if raw[0] == 1 else None))
        return len(self.cp) - 1
    def add_utf(self, s):
        i = self.find_utf(s)
        if i: return i
        e = s.encode(); return self.add(bytes([1]) + struct.pack(">H", len(e)) + e)
    def add_methodref(self, cls_idx, name, desc):
        n = self.add_utf(name); d = self.add_utf(desc)
        nt = self.add(bytes([12]) + struct.pack(">HH", n, d))
        return self.add(bytes([10]) + struct.pack(">HH", cls_idx, nt))
    def methods(self):
        """[(name, desc, code_attr_offset)] ; offset = posisi awal atribut Code (name_index) di self.b"""
        b = self.b; p = self.cp_end + 6
        ic = u2(b, p); p += 2 + 2 * ic
        fc = u2(b, p); p += 2
        for _ in range(fc):
            ac = u2(b, p + 6); p += 8
            for _ in range(ac): p += 6 + u4(b, p + 2)
        mc = u2(b, p); p += 2; out = []
        for _ in range(mc):
            nm, ds = self.utf(u2(b, p + 2)), self.utf(u2(b, p + 4)); ac = u2(b, p + 6); p += 8
            code = None
            for _ in range(ac):
                if self.utf(u2(b, p)) == "Code": code = p
                p += 6 + u4(b, p + 2)
            out.append((nm, ds, code))
        return out
    def serialize(self):
        body = bytearray(self.b[:8]) + struct.pack(">H", len(self.cp))
        for e in self.cp[1:]:
            if e is not None: body += e[1]
        return bytes(body + self.b[self.cp_end:])

def patch_code(cf, code_off, pattern, repl, want):
    """Ganti pola di Code (panjang sama) lalu buang entri StackMap di offset (awal+13, awal+16). Mengembalikan bytes Code baru."""
    b = cf.b
    alen = u4(b, code_off + 2)
    attr = bytearray(b[code_off + 6:code_off + 6 + alen])
    clen = u4(attr, 4); code = bytearray(attr[8:8 + clen])
    starts = []; i = 0
    while True:
        j = code.find(pattern, i)
        if j < 0: break
        starts.append(j); i = j + 1
    assert len(starts) == want, ("jumlah pola", len(starts), want)
    for s in starts: code[s:s + len(repl)] = repl
    q = 8 + clen
    etl = u2(attr, q); q += 2 + 8 * etl
    for k in range(etl):                              # tak boleh ada handler/rentang yang jatuh di dalam pola
        a, e_, h = struct.unpack_from(">HHH", attr, 8 + clen + 2 + 8 * k)
        for s in starts:
            for x in (a, e_, h): assert not (s < x < s + 16), "exception table di dalam pola"
    sub_cnt = u2(attr, q); q += 2
    subs = []; drop = set()
    for s in starts: drop.update((s + 13, s + 16))
    removed = 0
    for _ in range(sub_cnt):
        nm = u2(attr, q); ln = u4(attr, q + 2); data = bytearray(attr[q + 6:q + 6 + ln]); q += 6 + ln
        if cf.utf(nm) == "StackMap":
            n = u2(data, 0); r = 2; keep = []
            def vt(r):
                t = data[r]; return r + (3 if t in (7, 8) else 1)
            for _ in range(n):
                st = r; off = u2(data, r); r += 2
                nl = u2(data, r); r += 2
                for _ in range(nl): r = vt(r)
                ns = u2(data, r); r += 2
                for _ in range(ns): r = vt(r)
                if off in drop: removed += 1; continue
                for s in starts: assert not (s < off < s + 16), ("frame di dalam pola", off)
                keep.append(bytes(data[st:r]))
            assert r == len(data)
            data = bytearray(struct.pack(">H", len(keep)) + b"".join(keep))
        elif cf.utf(nm) == "StackMapTable":
            raise SystemExit("StackMapTable tak diharapkan di e.class")
        subs.append(struct.pack(">HI", nm, len(data)) + bytes(data))
    assert removed == 2 * len(starts), ("frame terbuang", removed)
    new_attr = attr[:8] + code + attr[8 + clen:8 + clen + 2 + 8 * etl] + struct.pack(">H", len(subs)) + b"".join(subs)
    return bytes(b[code_off:code_off + 2]) + struct.pack(">I", len(new_attr)) + bytes(new_attr), alen + 6

def patch_e(data):
    cf = CF(data)
    rmn = cf.find_class("rmn")
    assert rmn, "e.class tanpa referensi rmn"
    if cf.find_utf("svn") and cf.find_utf("ldn"):
        return None                                     # sudah dipatch
    H = cf.find_field("e", "H", "I"); s1 = cf.find_string("1"); s4 = cf.find_string("4")
    assert H and s1 and s4
    pat = bytes([0x2a, 0xb4]) + struct.pack(">H", H) + bytes([0x9a, 0, 9, 0x13]) + struct.pack(">H", s1) \
        + bytes([0xa7, 0, 6, 0x13]) + struct.pack(">H", s4)
    assert len(pat) == 16
    sv = cf.add_methodref(rmn, "svn", "(Le;)Ljava/lang/String;")
    ld = cf.add_methodref(rmn, "ldn", "(Le;)Ljava/lang/String;")
    assert len(cf.cp) < 65535
    rep = lambda m: bytes([0x2a, 0xb8]) + struct.pack(">H", m) + bytes(12)
    edits = []
    for nm, ds, code in cf.methods():
        if ds != "()V" or nm not in ("an", "ao"): continue
        if nm == "an": edits.append((code, patch_code(cf, code, pat, rep(sv), 2)))
        else: edits.append((code, patch_code(cf, code, pat, rep(ld), 1)))
    assert sorted(len(e) for e in edits) == [2, 2] and len(edits) == 2, "an()/ao() tidak ketemu"
    for off, (new, oldlen) in sorted(edits, key=lambda x: -x[0]):   # dari belakang: offset depan tak bergeser
        cf.b[off:off + oldlen] = new
    return cf.serialize()

def main():
    IN, OUT = sys.argv[1:3]
    extra = {}
    if len(sys.argv) > 3: extra["rmn.class"] = open(sys.argv[3], "rb").read()
    if len(sys.argv) > 4: extra["crk/CCamp.class"] = open(sys.argv[4], "rb").read()
    z = zipfile.ZipFile(IN)
    e_new = patch_e(z.read("e.class"))
    s0 = z.read("0/s0"); parts = s0.split(b"|")
    assert parts[40] in (b"Delete Map", b"Random Map") and parts[128] == b"Random Map"
    parts[40] = b"Random Map"; s0_new = b"|".join(parts)
    assert len(s0_new) == len(s0)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as zo:
        for it in z.infolist():
            d = z.read(it)
            if it.filename == "e.class" and e_new is not None: d = e_new
            elif it.filename == "0/s0": d = s0_new
            elif it.filename in extra: d = extra.pop(it.filename)
            zo.writestr(it, d)
        assert not extra, ("class tak ada di jar", list(extra))
    print("OK", OUT, "e.class", "dipatch" if e_new else "sudah dipatch (tetap)")

if __name__ == "__main__":
    main()
