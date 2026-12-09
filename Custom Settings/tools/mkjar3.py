"""Rakit jar Custom Campaign: ganti rmn.class dan e.class, tambah crk/CCamp.class dan cc/* (bila ada).
Pakai: python3 -I mkjar3.py <jar masukan> <rmn.class> <CCamp.class> <e.class (sudah pubflag)> <jar hasil> [direktori berisi cc/]
rmn dan CCamp diturunkan ke class v49 tanpa StackMapTable (tools/down49.py).
h.class TIDAK diubah (hook RECORD sudah ada di jar masukan; jangan jalankan hookh.py lagi)."""
import zipfile, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import down49   # pengganti patch.downgrade49/check49 (patch.py tak ikut di zip Stage 2A)
IN, RMN, CC, EC, OUT = sys.argv[1:6]
CCDIR = sys.argv[6] if len(sys.argv) > 6 else None
rmn = down49.downgrade(open(RMN, 'rb').read()); down49.check(rmn)
cc = down49.downgrade(open(CC, 'rb').read()); down49.check(cc)
ec = open(EC, 'rb').read()                                   # e.class asli v45 (<= 49), hanya flag yang berubah
assert ec[4:8] == b'\x00\x00\x00\x2d' or ec[6:8] <= b'\x00\x31', 'versi e.class tak terduga'
extra = {}
if CCDIR:
    for r, _d, fs in os.walk(os.path.join(CCDIR, 'cc')):
        for f in sorted(fs): extra['cc/' + f] = open(os.path.join(r, f), 'rb').read()
repl = {'rmn.class': rmn, 'e.class': ec}
with zipfile.ZipFile(IN) as zi, zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as zo:
    names = set()
    for it in zi.infolist():
        if it.filename in extra or it.filename == 'crk/CCamp.class' or it.filename.startswith('cc/'): continue
        zo.writestr(it, repl.get(it.filename, zi.read(it))); names.add(it.filename)
    zo.writestr('crk/CCamp.class', cc)
    for k in sorted(extra): zo.writestr(k, extra[k])
assert {'rmn.class', 'e.class'} <= names
print('OK', OUT, 'rmn', len(rmn), 'CCamp', len(cc), 'cc/*', len(extra))
