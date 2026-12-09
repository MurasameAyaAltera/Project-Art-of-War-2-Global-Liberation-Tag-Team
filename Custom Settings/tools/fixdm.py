"""Stage 3.1: perbaiki hang CUSTOM GAME. Id item menu dibaca game sebagai byte BERTANDA (baload tanpa & 255),
sehingga id 128..130 (Random Map, Custom Campaign, Record) menjadi -128..-126 dan d.a(IIII) memakainya sebagai indeks
tabel teks -> ArrayIndexOutOfBounds di thread gambar -> hang. Perbaikan: awal e.dm(Ld;IIII)V diberi
    if (id < 0) id &= 255;
(13 byte disisipkan di pc 0; dm tak punya switch / exception table, jadi cabang relatif tak perlu direlokasi).
Pakai: python3 -I fixdm.py <jar masukan> <jar hasil>     Idempoten (jar yang sudah dipatch dibiarkan)."""
import sys, struct, zipfile

def u2(b, o): return struct.unpack_from('>H', b, o)[0]
def u4(b, o): return struct.unpack_from('>I', b, o)[0]

def cpool(b):
    n = u2(b, 8); p = 10; i = 1; utf = {}
    while i < n:
        t = b[p]
        size = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4}.get(t)
        if t == 1:
            size = 2 + u2(b, p + 1); utf[i] = b[p + 3:p + 3 + u2(b, p + 1)].decode('utf-8', 'replace')
        elif size is None: raise SystemExit('tag constant pool tak dikenal %d' % t)
        p += 1 + size; i += 2 if t in (5, 6) else 1
    return utf, p

INS = bytes([0x15, 0x04,              # 0  iload 4
             0x9C, 0x00, 0x0B,        # 2  ifge +11 -> pc 13 (kode asli)
             0x15, 0x04,              # 5  iload 4
             0x11, 0x00, 0xFF,        # 7  sipush 255
             0x7E,                    # 10 iand
             0x36, 0x04])             # 11 istore 4
assert len(INS) == 13
HEAD = bytes([0x15, 0x04, 0x10, 0x50, 0xA0])   # awal dm asli: iload 4; bipush 80; if_icmpne

def patch(b):
    utf, p = cpool(b)
    p += 6; p += 2 + 2 * u2(b, p)
    fc = u2(b, p); p += 2
    for _ in range(fc):
        ac = u2(b, p + 6); p += 8
        for _ in range(ac): p += 6 + u4(b, p + 2)
    cnt = u2(b, p); p += 2
    for _ in range(cnt):
        nm, ds = utf[u2(b, p + 2)], utf[u2(b, p + 4)]
        ac = u2(b, p + 6); q = p + 8
        for _ in range(ac):
            an = utf[u2(b, q)]; alen = u4(b, q + 2)
            if nm == 'dm' and ds == '(Ld;IIII)V' and an == 'Code':
                cs = q + 6                         # max_stack(2) max_locals(2) code_length(4) code ...
                assert u2(b, cs) >= 2 and u2(b, cs + 2) == 5
                cl = u4(b, cs + 4); code = cs + 8
                if b[code:code + 13] == INS: return None            # sudah dipatch
                assert b[code:code + 5] == HEAD, 'awal dm tak dikenal'
                exc = code + cl; assert u2(b, exc) == 0, 'dm punya exception table'
                assert u2(b, exc + 2) == 0, 'dm punya atribut (LineNumberTable dll)'
                assert alen == 12 + cl + 0, 'panjang atribut Code tak terduga'
                out = bytearray(b)
                out[code:code] = INS
                struct.pack_into('>I', out, cs + 4, cl + 13)
                struct.pack_into('>I', out, q + 2, alen + 13)
                return bytes(out)
            q += 6 + alen
        p = q
    raise SystemExit('method dm tak ditemukan')

if __name__ == '__main__':
    IN, OUT = sys.argv[1:3]
    z = zipfile.ZipFile(IN); e = z.read('e.class')
    ne = patch(e)
    with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as zo:
        for it in z.infolist():
            zo.writestr(it, (ne if (it.filename == 'e.class' and ne) else z.read(it)))
    print('OK fixdm', OUT, 'e.class', len(e), '->', len(ne) if ne else 'tak berubah')
