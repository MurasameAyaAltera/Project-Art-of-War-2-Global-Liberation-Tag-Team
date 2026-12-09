"""Rakit direktori cc/ multi-campaign untuk build_cc.sh / mkjar3.py.
Pakai: python3 -I mkmulti.py <direktori keluaran> NAMA=sumber [NAMA=sumber ...]
  sumber = JAR atau ZIP/.aowcc yang berisi cc/c + peta-petanya (format satu campaign, seperti yang ditulis Map Editor).
Hasil (<out>/cc/):
  cc/i            : u8 1, u8 C, C x (UTF nama, UTF resource meta)
  campaign 1      : cc/c , cc/m1..mN            (nama lama: progres RMS aow2cc lama tetap terbaca)
  campaign k >= 2 : cc/c<k> , cc/m<k>_1..mN     (progres RMS aow2cc<k>)
Satu sumber saja tetap menulis cc/i (nama campaign dipakai sebagai judul; layar daftar dilewati oleh game bila C == 1).
Aturan ini WAJIB sama dengan yang dipakai Map Editor (aowtool.CustomCampaign.toMultiResources)."""
import sys, os, zipfile, struct

MAXCAMP = 8

def utf(s):
    b = s.encode('utf-8'); assert len(b) < 65536
    return struct.pack('>H', len(b)) + b

def rd_utf(b, p):
    n = struct.unpack('>H', b[p:p + 2])[0]
    return b[p + 2:p + 2 + n].decode('utf-8'), p + 2 + n

def parse_meta(meta):
    assert meta[0] == 1, 'versi cc/c tak dikenal'
    n = meta[1]; p = 2
    intro, p = rd_utf(meta, p)
    ms = []
    for _ in range(n):
        t, p = rd_utf(meta, p); b, p = rd_utf(meta, p); r, p = rd_utf(meta, p)
        ms.append((t, b, r))
    return intro, ms

def load_source(path):
    z = zipfile.ZipFile(path)
    names = set(z.namelist())
    intro, ms = parse_meta(z.read('cc/c'))
    maps = []
    for t, b, r in ms:
        r = r.lstrip('/')
        assert r in names, 'resource peta %s tidak ada di %s' % (r, path)
        d = z.read(r)
        assert struct.unpack('>H', d[:2])[0] + 2 == len(d) and len(d) - 2 <= 19900, r
        maps.append(d)
    return intro, ms, maps

def main():
    out = sys.argv[1]; specs = sys.argv[2:]
    assert 1 <= len(specs) <= MAXCAMP, 'campaign 1..%d' % MAXCAMP
    os.makedirs(os.path.join(out, 'cc'), exist_ok=True)
    idx = bytes([1, len(specs)])
    for k, sp in enumerate(specs):
        name, src = sp.split('=', 1)
        intro, ms, maps = load_source(src)
        meta_res = 'cc/c' if k == 0 else 'cc/c%d' % (k + 1)
        meta = bytes([1, len(ms)]) + utf(intro)
        for j, ((t, b, _r), d) in enumerate(zip(ms, maps), 1):
            res = 'cc/m%d' % j if k == 0 else 'cc/m%d_%d' % (k + 1, j)
            open(os.path.join(out, res), 'wb').write(d)
            meta += utf(t) + utf(b) + utf(res)
        open(os.path.join(out, meta_res), 'wb').write(meta)
        idx += utf(name) + utf(meta_res)
        print('campaign %d %-16s %2d misi  meta=%s' % (k + 1, name, len(ms), meta_res))
    open(os.path.join(out, 'cc', 'i'), 'wb').write(idx)

main()
