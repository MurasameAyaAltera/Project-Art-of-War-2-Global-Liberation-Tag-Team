"""Ubah tabel menu bawaan: CUSTOM GAME (di = 6) = SELECT MAP, RANDOM MAP, CUSTOM CAMPAIGN, RECORD.
Pakai: python3 patch_res.py <jar masukan> <jar hasil> <rmn.class (sudah v49)>
Resource a: potongan 80 (id item), 81 (awal item per layar), 82 (id judul per layar), 83 (aksi per id item).
Resource 0/s0: tiga teks baru (id 128, 129, 130)."""
import sys, struct, zipfile

IN, OUT, RMN = sys.argv[1:4]
z = zipfile.ZipFile(IN)
a = z.read('a')

# offset byte tiap potongan (u16 LE panjang + data); hanya 80..83 diubah, sisa byte dipertahankan persis
pos = []; p = 0
for i in range(139):
    n = struct.unpack('<H', a[p:p+2])[0]
    pos.append((p, n)); p += 2 + n
assert sum(n for _, n in pos) <= 5500                    # bZ = byte[5500]
def piece(i): s, n = pos[i]; return bytearray(a[s+2:s+2+n])

P80, P81, P82, P83 = piece(80), piece(81), piece(82), piece(83)
assert list(P80[23:26]) == [14, 13, 40]                   # di 6: Select Map, Load Map, Delete Map
assert P81[6] == 23 and P81[7] == 26 and len(P81) == 66
assert P82[6] == 12                                       # judul "New Game"
assert len(P83) == 128

NEW = [128, 129, 130]                                     # Random Map, Custom Campaign, Record
P80[23:26] = bytes([14] + NEW)                            # SELECT MAP tetap id 14 (aksi bawaan: daftar peta)
for i in range(7, len(P81)): P81[i] += 1                  # layar sesudah di 6 bergeser satu
P82[6] = 10                                               # judul "Custom Game"
P83 += bytes([0xFF] * len(NEW))                           # aksi -1: tidak ada (OK ditangani rmn.ky)
assert len(P80) == 93 and sum(n for _, n in pos) + 4 <= 5500

new_a = bytearray()
last = 0
for i, buf in ((80, P80), (81, P81), (82, P82), (83, P83)):
    s, n = pos[i]
    new_a += a[last:s] + struct.pack('<H', len(buf)) + buf
    last = s + 2 + n
new_a += a[last:]

s0 = z.read('0/s0')
assert s0.endswith(b'|') and s0.count(b'|') == 128 and len(s0) - 128 + 31 < 1200   # d.v/w = byte[1200], d.x = short[140]
new_s0 = s0 + b'Random Map|Custom Campaign|Record|'
assert new_s0.count(b'|') == 131 <= 139

with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as zo:
    for it in z.infolist():
        d = z.read(it)
        if it.filename == 'a': d = bytes(new_a)
        elif it.filename == '0/s0': d = new_s0
        elif it.filename == 'rmn.class': d = open(RMN, 'rb').read()
        zo.writestr(it, d)
print('OK', OUT, 'a', len(a), '->', len(new_a), 's0', len(s0), '->', len(new_s0))
