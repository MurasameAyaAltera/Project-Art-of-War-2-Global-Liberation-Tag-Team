#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
jar_images.py  -  Ekstrak & Import gambar untuk file .jar (J2ME)
================================================================
Hanya memakai library standar Python 3 (tanpa pip install).

EKSTRAK  : semua gambar PNG / JPEG / GIF dari jar, termasuk
             * file gambar biasa (icon.png, dll.)
             * file TANPA ekstensi yang isinya gambar (mis. l1, l2, r00..r04)
             * file "pack" berisi banyak gambar yang digabung (mis. i0)
             * gambar yang tertanam di .class (byte mentah & string constant)

IMPORT   : masukkan kembali gambar hasil edit ke jar.
           Untuk file pack (mis. i0) skrip MENGHITUNG ULANG panjang tiap
           gambar (header 3 byte di depan setiap gambar), jadi ukuran file
           gambar boleh berubah (lebih besar / lebih kecil dari aslinya).

Pemakaian
---------
  # 1. ekstrak
  python jar_images.py extract game.jar              -> folder game_images/
  python jar_images.py extract game.jar -o hasil

  # 2. edit gambar di folder hasil (JANGAN ganti nama file)

  # 3. import kembali -> jar baru (PNG yang diganti otomatis dioptimalkan)
  python jar_images.py import game.jar hasil         -> game_new.jar
  python jar_images.py import game.jar hasil -o game_mod.jar
  python jar_images.py import game.jar hasil --jad game.jad   (update MIDlet-Jar-Size)

  python jar_images.py import game.jar hasil --optimize-all   (semua PNG di jar ikut dikecilkan)
  python jar_images.py import game.jar hasil --no-optimize    (tanpa optimasi)
  python jar_images.py import game.jar hasil --no-fix         (matikan perbaikan khusus Art of War 2)

  (Perintah lama  `python jar_images.py game.jar`  tetap jalan = extract.)

Optimasi PNG (lossless, piksel tidak berubah)
---------------------------------------------
  Buang chunk tambahan, ubah RGBA/RGB dengan <=256 warna jadi palette 8-bit,
  pilih filter terbaik, kompres zlib level 9. Hasil diverifikasi piksel demi
  piksel; kalau tidak lebih kecil, file asli dipakai.

Perbaikan otomatis khusus Art of War 2 (a.class / i.class)
----------------------------------------------------------
  Aktif sendiri kalau jar terdeteksi sebagai Art of War 2 (matikan: --no-fix).
  1. Buffer pembaca gambar game (a.class, 33000 byte) dinaikkan kalau ada gambar
     di pack i0 yang lebih besar dari itu. Tanpa ini pembacaan i0 bergeser dan
     game error / gambar rusak.
  2. Modul online game (i.class -> gear-games.com, server sudah mati) dibuat
     menangkap semua error. Tanpa ini balasan HTML dari server dibaca game
     sebagai panjang data (~1 GB) -> OutOfMemoryError -> game ditutup.
  Skrip juga memberi PERHATIAN kalau gambar slot mask (slot ganjil) di i0
  melebihi 17415 piksel (batas array game).

Catatan
-------
  * Import selalu dibaca dari jar ASLI + folder hasil ekstrak. Hanya file
    yang isinya berbeda dari aslinya yang diganti.
  * Penamaan file hasil ekstrak:
        file berisi 1 gambar  : <nama>.<png|jpg|gif>        mis. l1.png
        file pack             : <nama>/<nama>_NNN.<ext>      mis. i0/i0_008.png
    NNN = urutan gambar di dalam pack. Slot kosong di pack tetap dipertahankan.
  * Gambar di dalam .class hanya bisa diekstrak, belum bisa di-import.
"""

import argparse
import csv
import re
import struct
import sys
import zipfile
import zlib
from pathlib import Path

PNG_SIG = b"\x89PNG\r\n\x1a\n"
PNG_IEND = b"IEND\xaeB`\x82"
EXTS = ("png", "jpg", "gif")


# ==========================================================================
# Deteksi gambar (potong tepat sampai akhir gambar)
# ==========================================================================
def png_end(d, start):
    p = start + 8
    w = h = 0
    n = len(d)
    while p + 12 <= n:
        ln = struct.unpack(">I", d[p:p + 4])[0]
        t = d[p + 4:p + 8]
        if not t.isalpha():
            break
        if t == b"IHDR" and ln == 13:
            w, h = struct.unpack(">II", d[p + 8:p + 16])
        p += 12 + ln
        if t == b"IEND":
            if w and h and p <= n:
                return p, w, h
            break
    i = d.find(PNG_IEND, start)
    if i != -1 and d[start + 12:start + 16] == b"IHDR":
        w, h = struct.unpack(">II", d[start + 16:start + 24])
        return i + len(PNG_IEND), w, h
    return None


def jpeg_end(d, start):
    p = start + 2
    n = len(d)
    w = h = 0
    got_sof = False
    while p + 2 <= n:
        if d[p] != 0xFF:
            return None
        m = d[p + 1]
        if m == 0xFF:
            p += 1
            continue
        if m == 0xD9:
            return (p + 2, w, h) if got_sof else None
        if 0xD0 <= m <= 0xD7 or m == 0x01:
            p += 2
            continue
        if p + 4 > n:
            return None
        ln = struct.unpack(">H", d[p + 2:p + 4])[0]
        if m in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7,
                 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
            h, w = struct.unpack(">HH", d[p + 5:p + 9])
            got_sof = True
        p += 2 + ln
        if m == 0xDA:
            while p + 1 < n:
                if d[p] == 0xFF and d[p + 1] != 0x00 and not (0xD0 <= d[p + 1] <= 0xD7):
                    break
                p += 1
    return None


def gif_end(d, start):
    n = len(d)
    if start + 13 > n:
        return None
    w, h = struct.unpack("<HH", d[start + 6:start + 10])
    flags = d[start + 10]
    p = start + 13
    if flags & 0x80:
        p += 3 * (2 << (flags & 7))
    while p < n:
        b = d[p]
        if b == 0x3B:
            return p + 1, w, h
        if b == 0x21:
            p += 2
            while p < n and d[p] != 0:
                p += d[p] + 1
            p += 1
        elif b == 0x2C:
            if p + 10 > n:
                return None
            f = d[p + 9]
            p += 10
            if f & 0x80:
                p += 3 * (2 << (f & 7))
            p += 1
            while p < n and d[p] != 0:
                p += d[p] + 1
            p += 1
        else:
            return None
    return None


def next_signature(d, pos):
    best = None
    for kind, sig in (("png", PNG_SIG), ("jpg", b"\xff\xd8\xff"),
                      ("gif", b"GIF89a"), ("gif", b"GIF87a")):
        i = d.find(sig, pos)
        if i != -1 and (best is None or i < best[0]):
            best = (i, kind)
    return best


def find_images(d):
    """List (offset, end, ext, w, h) semua gambar di `d`."""
    found = []
    pos = 0
    while True:
        s = next_signature(d, pos)
        if not s:
            break
        i, kind = s
        r = {"png": png_end, "jpg": jpeg_end, "gif": gif_end}[kind](d, i)
        if r:
            end, w, h = r
            found.append((i, end, kind, w, h))
            pos = end
        else:
            pos = i + 1
    return found


# ==========================================================================
# .class : constant pool -> byte asli dari string Modified-UTF-8
# ==========================================================================
def class_utf8_constants(data):
    if data[:4] != b"\xca\xfe\xba\xbe":
        return []
    try:
        n = struct.unpack(">H", data[8:10])[0]
        p, i, out = 10, 1, []
        while i < n:
            t = data[p]
            if t == 1:
                ln = struct.unpack(">H", data[p + 1:p + 3])[0]
                out.append(data[p + 3:p + 3 + ln])
                p += 3 + ln
            elif t in (3, 4, 9, 10, 11, 12, 17, 18):
                p += 5
            elif t in (5, 6):
                p += 9
                i += 1
            elif t in (7, 8, 16, 19, 20):
                p += 3
            elif t == 15:
                p += 4
            else:
                break
            i += 1
        return out
    except Exception:
        return []


def mutf8_to_bytes(raw):
    try:
        s = raw.replace(b"\xc0\x80", b"\x00").decode("utf-8")
    except UnicodeDecodeError:
        return None
    if any(ord(c) > 0xFF for c in s):
        return None
    return s.encode("latin-1")


# ==========================================================================
# Format pack (mis. i0):   [len3][PNG] [len3][PNG] ... [trailer]
#   len3 = 3 byte big-endian = panjang gambar sesudahnya
#   len3 = 0  -> slot kosong (tetap dipertahankan apa adanya)
# ==========================================================================
def pack_layout(data, imgs):
    """Kembalikan layout pack, atau None kalau bukan pack yang valid."""
    prefixes = []
    pos = 0
    for (a, b, _e, _w, _h) in imgs:
        gap = data[pos:a]
        if len(gap) < 3 or int.from_bytes(gap[-3:], "big") != b - a:
            return None
        prefixes.append(gap[:-3])      # slot kosong (00 00 00 ...) dsb.
        pos = b
    return {"prefixes": prefixes, "trailer": data[pos:]}


def build_pack(prefixes, payloads, trailer):
    """Susun ulang pack; panjang tiap gambar DIHITUNG ULANG."""
    out = bytearray()
    for pre, pl in zip(prefixes, payloads):
        if len(pl) > 0xFFFFFF:
            raise ValueError("gambar terlalu besar untuk header 3 byte (>16 MB)")
        out += pre + len(pl).to_bytes(3, "big") + pl
    out += trailer
    return bytes(out)


def classify(name, data):
    """('none'|'single'|'pack'|'other', imgs, layout)"""
    imgs = find_images(data)
    if not imgs:
        return "none", imgs, None
    if name.endswith(".class"):
        return "other", imgs, None
    if len(imgs) == 1 and imgs[0][0] == 0 and imgs[0][1] == len(data):
        return "single", imgs, None
    lay = pack_layout(data, imgs)
    if lay:
        return "pack", imgs, lay
    return "other", imgs, None


# ==========================================================================
# Util
# ==========================================================================
def safe_name(name):
    return name.replace("\\", "/").strip("/").replace("/", "__")


def stem_of(base):
    return Path(base).stem if "." in base else base


def png_warnings(blob):
    """Peringatan kompatibilitas PNG untuk ponsel J2ME."""
    if blob[:8] != PNG_SIG or len(blob) < 29:
        return []
    bit_depth, color_type, _c, _f, interlace = blob[24], blob[25], blob[26], blob[27], blob[28]
    w = []
    if interlace:
        w.append("PNG interlaced (banyak ponsel J2ME gagal membacanya)")
    if bit_depth == 16:
        w.append("PNG 16-bit (sebaiknya 8-bit / palette)")
    return w


# ==========================================================================
# EXTRACT
# ==========================================================================
def cmd_extract(args):
    jar = Path(args.jar)
    if not jar.is_file():
        sys.exit("File tidak ditemukan: %s" % jar)
    out_root = Path(args.output) if args.output else jar.with_name(jar.stem + "_images")
    out_root.mkdir(parents=True, exist_ok=True)

    rows, total = [], 0
    with zipfile.ZipFile(jar) as zf:
        for info in zf.infolist():
            if info.is_dir():
                continue
            name = info.filename
            data = zf.read(info)
            is_class = name.endswith(".class")

            if is_class:
                sources = [("raw", data)]
                for k, c in enumerate(class_utf8_constants(data)):
                    b = mutf8_to_bytes(c)
                    if b and len(b) > 16:
                        sources.append(("const%d" % k, b))
                imgs = []
                for label, blob in sources:
                    for (a, b, ext, w, h) in find_images(blob):
                        imgs.append((label, a, b, ext, w, h, blob[a:b]))
                kind = "other"
            else:
                kind, raw_imgs, _lay = classify(name, data)
                imgs = [("raw", a, b, ext, w, h, data[a:b])
                        for (a, b, ext, w, h) in raw_imgs]

            if not imgs:
                continue

            base = safe_name(name)
            stem = stem_of(base)
            single = (kind == "single")
            folder = out_root if single else out_root / base
            if not single:
                folder.mkdir(parents=True, exist_ok=True)

            saved = 0
            # idx dihitung dari SEMUA gambar (agar cocok dengan posisi di pack)
            for idx, (label, a, b, ext, w, h, blob) in enumerate(imgs):
                if w < args.min_size or h < args.min_size:
                    continue
                fname = ("%s.%s" % (stem, ext)) if single else \
                        ("%s_%03d.%s" % (stem, idx, ext))
                (folder / fname).write_bytes(blob)
                rows.append([name, label, a, b - a, ext, w, h,
                             str((folder / fname).relative_to(out_root))])
                saved += 1
            total += saved
            note = {"pack": "pack (bisa di-import)", "single": "gambar tunggal (bisa di-import)",
                    "other": "tertanam/tidak standar (hanya ekstrak)"}.get(kind, "")
            print("%-22s -> %3d gambar   [%s]" % (name, saved, note))

    with open(out_root / "index.csv", "w", newline="", encoding="utf-8") as f:
        wr = csv.writer(f)
        wr.writerow(["sumber_di_jar", "bagian", "offset", "ukuran_byte",
                     "format", "lebar", "tinggi", "file_hasil"])
        wr.writerows(rows)
    print("\nSelesai: %d gambar -> %s" % (total, out_root.resolve()))


# ==========================================================================
# OPTIMASI PNG  (lossless, pure Python - piksel TIDAK berubah)
#   * buang chunk tambahan (tEXt "Software", gAMA, dll.)
#   * RGBA/RGB dengan <= 256 warna  -> palette 8-bit (+ tRNS bila perlu)
#   * RGBA yang semua alpha-nya 255 -> RGB
#   * palette dengan entri tak terpakai -> dirapikan
#   * pilih filter baris terbaik + kompres zlib level 9
#   Hasil diverifikasi piksel-per-piksel; kalau tidak lebih kecil / tidak
#   identik, file asli dipakai apa adanya.
# ==========================================================================
_CHANNELS = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}
_ABS = bytes(v if v < 128 else 256 - v for v in range(256))


def _png_parse(blob):
    if blob[:8] != PNG_SIG:
        return None
    p, ch = 8, []
    while p + 12 <= len(blob):
        ln = struct.unpack(">I", blob[p:p + 4])[0]
        t = blob[p + 4:p + 8]
        ch.append((t, blob[p + 8:p + 8 + ln]))
        p += 12 + ln
        if t == b"IEND":
            break
    ihdr = next((b for t, b in ch if t == b"IHDR"), None)
    if not ihdr or len(ihdr) != 13:
        return None
    w, h, bd, ct, comp, flt, il = struct.unpack(">IIBBBBB", ihdr)
    if comp or flt or ct not in _CHANNELS:
        return None
    try:
        raw = zlib.decompress(b"".join(b for t, b in ch if t == b"IDAT"))
    except zlib.error:
        return None
    return {"w": w, "h": h, "bd": bd, "ct": ct, "il": il, "raw": raw,
            "plte": next((b for t, b in ch if t == b"PLTE"), None),
            "trns": next((b for t, b in ch if t == b"tRNS"), None)}


def _geom(ct, bd, w):
    bits = _CHANNELS[ct] * bd
    return max(1, bits // 8), (w * bits + 7) // 8      # (bpp, rowbytes)


def _unfilter(raw, h, rowbytes, bpp):
    rows, prev, p = [], bytearray(rowbytes), 0
    for _ in range(h):
        if p + 1 + rowbytes > len(raw):
            return None
        f = raw[p]
        line = bytearray(raw[p + 1:p + 1 + rowbytes])
        p += 1 + rowbytes
        if f == 1:
            for i in range(bpp, rowbytes):
                line[i] = (line[i] + line[i - bpp]) & 255
        elif f == 2:
            for i in range(rowbytes):
                line[i] = (line[i] + prev[i]) & 255
        elif f == 3:
            for i in range(rowbytes):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 255
        elif f == 4:
            for i in range(rowbytes):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 255
        elif f != 0:
            return None
        rows.append(line)
        prev = line
    return rows


def _apply_filter(f, line, prev, bpp):
    n = len(line)
    if f == 0:
        return bytes(line)
    if f == 1:
        sh = (bytes(bpp) + bytes(line))[:n]
        return bytes((x - y) & 255 for x, y in zip(line, sh))
    if f == 2:
        return bytes((x - y) & 255 for x, y in zip(line, prev))
    out = bytearray(n)
    for i in range(n):
        a = line[i - bpp] if i >= bpp else 0
        b = prev[i]
        if f == 3:
            out[i] = (line[i] - ((a + b) >> 1)) & 255
        else:
            c = prev[i - bpp] if i >= bpp else 0
            pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
            pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
            out[i] = (line[i] - pr) & 255
    return bytes(out)


def _deflate_best(cands):
    best = None
    for c in cands:
        for strat in (zlib.Z_DEFAULT_STRATEGY, zlib.Z_FILTERED):
            co = zlib.compressobj(9, zlib.DEFLATED, 15, 9, strat)
            z = co.compress(c) + co.flush()
            if best is None or len(z) < len(best):
                best = z
    return best


def _encode_idat(rows, bpp):
    big = len(rows) * len(rows[0]) > 200000          # gambar besar: lewati filter lambat
    fl = [0, 1, 2] if big else [0, 1, 2, 3, 4]
    zero = bytes(len(rows[0]))
    filt = {f: [_apply_filter(f, rows[y], rows[y - 1] if y else zero, bpp)
                for y in range(len(rows))] for f in fl}
    cands = [b"".join(bytes([f]) + r for r in filt[f]) for f in fl]
    ad = bytearray()
    for y in range(len(rows)):
        best = min(fl, key=lambda f: sum(filt[f][y].translate(_ABS)))
        ad.append(best)
        ad += filt[best][y]
    cands.append(bytes(ad))
    return _deflate_best(cands)


def _png_pack(w, h, bd, ct, il, plte, trns, idat):
    def ch(t, b):
        return struct.pack(">I", len(b)) + t + b + struct.pack(">I", zlib.crc32(t + b) & 0xFFFFFFFF)
    out = PNG_SIG + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, bd, ct, 0, 0, il))
    if plte:
        out += ch(b"PLTE", plte)
    if trns:
        out += ch(b"tRNS", trns)
    return out + ch(b"IDAT", idat) + ch(b"IEND", b"")


def _unpack_bits(row, bd, w):
    if bd == 8:
        return list(row[:w])
    out, mask = [], (1 << bd) - 1
    for byte in row:
        for s in range(8 - bd, -1, -bd):
            out.append((byte >> s) & mask)
    return out[:w]


def _to_rgba_rows(info, rows):
    """Baris -> list of list (r,g,b,a); None kalau format tidak didukung."""
    ct, bd, w = info["ct"], info["bd"], info["w"]
    if ct == 6 and bd == 8:
        return [[tuple(r[i:i + 4]) for i in range(0, w * 4, 4)] for r in rows]
    if ct == 2 and bd == 8 and not info["trns"]:
        return [[(r[i], r[i + 1], r[i + 2], 255) for i in range(0, w * 3, 3)] for r in rows]
    if ct == 3 and info["plte"] and bd in (1, 2, 4, 8):
        pl, tr = info["plte"], info["trns"] or b""
        pal = [(pl[i], pl[i + 1], pl[i + 2], tr[i // 3] if i // 3 < len(tr) else 255)
               for i in range(0, len(pl) - 2, 3)]
        try:
            return [[pal[k] for k in _unpack_bits(r, bd, w)] for r in rows]
        except IndexError:
            return None
    return None


def _convert(info, rgba):
    """Konversi lossless ke format lebih ringkas, atau None."""
    from collections import Counter
    cnt = Counter()
    for row in rgba:
        cnt.update(row)
        if len(cnt) > 256:
            break
    if len(cnt) <= 256:
        if info["ct"] == 3 and len(cnt) >= len(info["plte"]) // 3:
            return None                       # palette sudah rapat
        order = sorted(cnt, key=lambda c: (c[3] == 255, -cnt[c]))
        idx = {c: i for i, c in enumerate(order)}
        plte = b"".join(bytes(c[:3]) for c in order)
        nt = sum(1 for c in order if c[3] != 255)
        trns = bytes(c[3] for c in order[:nt]) if nt else None
        return 3, 8, plte, trns, [bytes(idx[c] for c in row) for row in rgba]
    if info["ct"] == 6 and all(c[3] == 255 for row in rgba for c in row):
        return 2, 8, None, None, [bytes(v for c in row for v in c[:3]) for row in rgba]
    return None


def _optimize_png(blob):
    info = _png_parse(blob)
    if not info or not info["w"] or not info["h"]:
        return None
    w, h, bd, ct = info["w"], info["h"], info["bd"], info["ct"]
    bpp, rb = _geom(ct, bd, w)

    if info["il"]:                            # interlaced: hanya kompres ulang
        out = _png_pack(w, h, bd, ct, 1, info["plte"], info["trns"],
                        _deflate_best([info["raw"]]))
        i2 = _png_parse(out)
        return out if i2 and i2["raw"] == info["raw"] else None

    rows = _unfilter(info["raw"], h, rb, bpp)
    if rows is None:
        return None
    rgba = _to_rgba_rows(info, rows)
    conv = _convert(info, rgba) if rgba is not None and not (ct == 3 and bd < 8) else None

    cands = []
    if not (conv and ct in (2, 6)):           # truecolor -> palette hampir pasti menang
        cands.append(_png_pack(w, h, bd, ct, 0, info["plte"], info["trns"],
                               _encode_idat(rows, bpp)))
    if conv:
        nct, nbd, plte, trns, nrows = conv
        nbpp, _ = _geom(nct, nbd, w)
        cands.append(_png_pack(w, h, nbd, nct, 0, plte, trns, _encode_idat(nrows, nbpp)))
    best = min(cands, key=len)

    # ---- verifikasi: piksel harus identik ----
    i2 = _png_parse(best)
    if not i2:
        return None
    bpp2, rb2 = _geom(i2["ct"], i2["bd"], w)
    rows2 = _unfilter(i2["raw"], h, rb2, bpp2)
    if rows2 is None:
        return None
    if rgba is not None:
        if _to_rgba_rows(i2, rows2) != rgba:
            return None
    elif (i2["ct"], i2["bd"]) != (ct, bd) or rows2 != rows:
        return None
    return best


def optimize_png(blob):
    """Perkecil PNG tanpa mengubah piksel. Kembalikan versi lebih kecil, atau blob asli."""
    try:
        new = _optimize_png(blob)
    except Exception:
        return blob
    return new if new is not None and len(new) < len(blob) else blob



# ==========================================================================
# PERBAIKAN KHUSUS Art of War 2 (patch bytecode .class)
# ==========================================================================
AOW2_DEFAULT_BUF = 33000        # ukuran buffer baca gambar bawaan game (a.s())
AOW2_MASK_PIXELS = 17415        # batas piksel gambar slot mask (array int game)


def _u16(d, p):
    return struct.unpack(">H", d[p:p + 2])[0]


def _cp_parse(d):
    """(jumlah_cp, {idx: (tag, offset, nilai)}, offset_akhir_cp)"""
    if d[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("bukan .class")
    n = _u16(d, 8)
    p, i, ent = 10, 1, {}
    while i < n:
        t = d[p]
        if t == 1:
            ln = _u16(d, p + 1)
            ent[i] = (1, p, d[p + 3:p + 3 + ln])
            p += 3 + ln
        elif t == 3:
            ent[i] = (3, p, struct.unpack(">i", d[p + 1:p + 5])[0])
            p += 5
        elif t in (4, 9, 10, 11, 12, 17, 18):
            p += 5
        elif t in (5, 6):
            p += 9
            i += 1
        elif t in (7, 8, 16, 19, 20):
            ent[i] = (t, p, _u16(d, p + 1))
            p += 3
        elif t == 15:
            p += 4
        else:
            raise ValueError("tag constant pool tidak dikenal: %d" % t)
        i += 1
    return n, ent, p


def _cp_class_idx(ent, name):
    """Index constant pool untuk class `name` (bytes), atau None."""
    for i, (t, _o, v) in ent.items():
        if t == 7 and v in ent and ent[v][0] == 1 and ent[v][2] == name:
            return i
    return None


def _cp_has_utf8(ent, text):
    return any(t == 1 and v == text for (t, _o, v) in ent.values())


def _class_methods(d, end_cp):
    """Yield (nama, desc, offset_awal_Code, panjang_Code) tiap method yang punya Code."""
    n, ent, _ = _cp_parse(d)
    p = end_cp + 6
    p += 2 + 2 * _u16(d, p)                       # interfaces

    def skip_attrs(p):
        na = _u16(d, p)
        p += 2
        for _ in range(na):
            p += 6 + struct.unpack(">I", d[p + 2:p + 6])[0]
        return p

    nf = _u16(d, p)
    p += 2
    for _ in range(nf):
        p = skip_attrs(p + 6)
    nm = _u16(d, p)
    p += 2
    for _ in range(nm):
        name, desc = ent[_u16(d, p + 2)][2], ent[_u16(d, p + 4)][2]
        p += 6
        na = _u16(d, p)
        p += 2
        for _ in range(na):
            an = ent[_u16(d, p)][2]
            ln = struct.unpack(">I", d[p + 2:p + 6])[0]
            if an == b"Code":
                yield name, desc, p + 6, ln
            p += 6 + ln


def aow2_detect(zf):
    """True kalau jar ini Art of War 2 (a.class pemuat gambar + i.class modul online)."""
    names = set(zf.namelist())
    if "a.class" not in names or "i.class" not in names:
        return False
    try:
        _n, ent, _e = _cp_parse(zf.read("a.class"))
        if not _cp_has_utf8(ent, b"Load images "):
            return False
        return b"gear-games.com/srv/srv.php" in zf.read("i.class")
    except Exception:
        return False


def patch_aow2_buffer(d, needed):
    """Naikkan buffer baca gambar di a.s() jadi >= `needed` byte.
    Cara: tambah constant Integer baru di akhir constant pool lalu arahkan
    `ldc_w <angka>; newarray byte; astore 9` ke sana (constant lain tak berubah).
    Return (data_baru, pesan) ; data_baru None kalau tidak perlu / tidak bisa."""
    n, ent, end_cp = _cp_parse(d)
    hits = []
    for m in re.finditer(b"\x13(..)\xbc\x08\x3a\x09", d, re.S):
        idx = _u16(m.group(1), 0)
        if idx in ent and ent[idx][0] == 3 and ent[idx][2] >= 1000:
            hits.append((m.start(), idx, ent[idx][2]))
    if len(hits) != 1:
        return None, "pola buffer gambar tidak ditemukan / tidak unik (%d) - dilewati" % len(hits)
    pos, idx, cur = hits[0]
    if cur >= needed:
        return None, "buffer gambar sudah %d byte (cukup)" % cur
    if n >= 0xFFFF:
        return None, "constant pool penuh - dilewati"
    new_entry = b"\x03" + struct.pack(">i", needed)
    out = bytearray(d)
    out[end_cp:end_cp] = new_entry                      # sisip constant baru
    out[8:10] = struct.pack(">H", n + 1)                # jumlah constant +1
    out[pos + 5 + 1:pos + 5 + 3] = struct.pack(">H", n)  # operand ldc_w (offset geser +5)
    return bytes(out), "buffer gambar a.s(): %d -> %d byte" % (cur, needed)


def patch_aow2_network(d):
    """i.b(): catch (Exception) di sekitar pemanggilan i.e() jadi catch (Throwable),
    supaya OutOfMemoryError dari balasan server yang salah tidak mematikan game."""
    n, ent, end_cp = _cp_parse(d)
    exc, thr = _cp_class_idx(ent, b"java/lang/Exception"), _cp_class_idx(ent, b"java/lang/Throwable")
    if exc is None or thr is None:
        return None, "class Exception/Throwable tidak ada di constant pool - dilewati"
    out, changed, found = bytearray(d), 0, False
    for name, desc, off, ln in _class_methods(d, end_cp):
        if name != b"b" or desc != b"()V":
            continue
        found = True
        clen = struct.unpack(">I", d[off + 4:off + 8])[0]
        p = off + 8 + clen
        ne = _u16(d, p)
        p += 2
        for _ in range(ne):
            start, _end, _h, typ = struct.unpack(">HHHH", d[p:p + 8])
            if start == 0 and typ == exc:
                out[p + 6:p + 8] = struct.pack(">H", thr)
                changed += 1
            p += 8
    if not found:
        return None, "method i.b() tidak ditemukan - dilewati"
    if not changed:
        return None, "modul online sudah aman (tidak ada yang perlu diubah)"
    return bytes(out), "modul online i.b(): catch Exception -> Throwable (%d entri)" % changed

# ==========================================================================
# IMPORT
# ==========================================================================
def pick_replacement(folder, stem, orig_ext, orig_bytes, index=None):
    """Cari file hasil edit. Hanya yang isinya BERBEDA dari aslinya yang dipakai."""
    cands = []
    for ext in dict.fromkeys([orig_ext] + list(EXTS)):
        fn = "%s.%s" % (stem, ext) if index is None else "%s_%03d.%s" % (stem, index, ext)
        p = folder / fn
        if p.is_file():
            cands.append(p)
    changed = [p for p in cands if p.read_bytes() != orig_bytes]
    if not changed:
        return None
    return max(changed, key=lambda p: p.stat().st_mtime)


def load_valid_image(path):
    """Baca file gambar; kembalikan (bytes, ext, w, h) atau None kalau tidak valid."""
    blob = path.read_bytes()
    imgs = find_images(blob)
    if not imgs or imgs[0][0] != 0:
        return None
    a, b, ext, w, h = imgs[0]
    return blob[:b], ext, w, h        # buang sisa byte setelah akhir gambar


def update_jad(jad_in, jar_size, out_path):
    txt = Path(jad_in).read_bytes().decode("latin-1")
    pat = re.compile(r"(?im)^(MIDlet-Jar-Size\s*:\s*)\d+")
    if pat.search(txt):
        txt = pat.sub(lambda m: m.group(1) + str(jar_size), txt, count=1)
    else:
        nl = "\r\n" if "\r\n" in txt else "\n"
        if txt and not txt.endswith(("\n", "\r")):
            txt += nl
        txt += "MIDlet-Jar-Size: %d%s" % (jar_size, nl)
    Path(out_path).write_bytes(txt.encode("latin-1"))


def cmd_import(args):
    jar = Path(args.jar)
    folder = Path(args.folder)
    if not jar.is_file():
        sys.exit("File jar tidak ditemukan: %s" % jar)
    if not folder.is_dir():
        sys.exit("Folder gambar tidak ditemukan: %s" % folder)
    out_jar = Path(args.output) if args.output else jar.with_name(jar.stem + "_new.jar")
    if out_jar.resolve() == jar.resolve():
        sys.exit("Output tidak boleh sama dengan jar asli (supaya aslinya aman).")

    opt_replaced = not args.no_optimize      # optimasi gambar yang diganti
    opt_all = args.optimize_all              # optimasi juga PNG yang tidak diedit

    new_data = {}          # nama entry -> bytes baru
    expected = {}          # untuk verifikasi: nama -> (kind, jumlah gambar)
    stat = {"replaced": 0, "packs": 0, "skipped": 0, "opt_only": 0, "opt_saved": 0}
    max_ipack = [0]        # payload terbesar di pack i0/i1/... (untuk perbaikan AoW2)

    def process(label, orig, ext, w, h, p):
        """Tentukan payload akhir sebuah gambar. Return bytes (sama dgn orig = tidak berubah)."""
        blob, e2, w2, h2 = orig, ext, w, h
        was_replaced = False
        if p:
            res = load_valid_image(p)
            if res:
                blob, e2, w2, h2 = res
                was_replaced = True
            else:
                print("  [LEWATI] %s bukan gambar PNG/JPEG/GIF yang valid" % p.name)
                stat["skipped"] += 1
        edited = len(blob)
        if e2 == "png" and (opt_all or (was_replaced and opt_replaced)):
            blob = optimize_png(blob)
        if was_replaced:
            stat["replaced"] += 1
            extra = ""
            if e2 == "png" and opt_replaced and len(blob) != edited:
                extra = "   (optimasi: -%d byte dari file edit %d)" % (edited - len(blob), edited)
            print("  %-26s %7d -> %7d byte   %dx%d -> %dx%d%s"
                  % (label, len(orig), len(blob), w, h, w2, h2, extra))
            if (w, h) != (w2, h2):
                print("      PERHATIAN: ukuran piksel berubah (game bisa memakai ukuran tetap)")
            for msg in png_warnings(blob):
                print("      PERHATIAN: " + msg)
        elif blob != orig:
            stat["opt_only"] += 1
            stat["opt_saved"] += len(orig) - len(blob)
        return blob

    with zipfile.ZipFile(jar) as zf:
        aow2 = (not args.no_fix) and aow2_detect(zf)
        if aow2:
            print("Terdeteksi: Art of War 2 (perbaikan otomatis aktif; matikan dengan --no-fix)")
        for info in zf.infolist():
            if info.is_dir():
                continue
            name = info.filename
            data = zf.read(info)
            kind, imgs, lay = classify(name, data)
            if kind not in ("single", "pack"):
                continue
            base = safe_name(name)
            stem = stem_of(base)

            if kind == "single":
                a, b, ext, w, h = imgs[0]
                p = pick_replacement(folder, stem, ext, data)
                nb = process(name, data, ext, w, h, p)
                if nb != data:
                    new_data[name] = nb
                    expected[name] = ("single", 1)
                continue

            # ---- pack ----
            subdir = folder / base
            payloads, changed = [], 0
            for idx, (a, b, ext, w, h) in enumerate(imgs):
                orig = data[a:b]
                p = pick_replacement(subdir, stem, ext, orig, index=idx) if subdir.is_dir() else None
                nb = process("%s #%03d" % (name, idx), orig, ext, w, h, p)
                payloads.append(nb)
                changed += (nb != orig)
            if aow2 and re.fullmatch(r"i\d+", name):
                max_ipack[0] = max([max_ipack[0]] + [len(x) for x in payloads])
                slot = 0
                for idx, nb in enumerate(payloads):
                    slot += len(lay["prefixes"][idx]) // 3     # slot kosong sebelum gambar ini
                    r = find_images(nb)
                    if slot % 2 == 1 and r and r[0][3] * r[0][4] > AOW2_MASK_PIXELS:
                        print("  PERHATIAN: %s #%03d (slot mask) %dx%d = %d piksel > %d; game bisa error"
                              % (name, idx, r[0][3], r[0][4], r[0][3] * r[0][4], AOW2_MASK_PIXELS))
                    slot += 1
            if changed:
                new_data[name] = build_pack(lay["prefixes"], payloads, lay["trailer"])
                expected[name] = ("pack", len(imgs))
                stat["packs"] += 1
                print("  -> %s: panjang %d gambar dihitung ulang, ukuran file %d -> %d byte"
                      % (name, len(imgs), len(data), len(new_data[name])))

        # ---- perbaikan khusus Art of War 2 ----
        if aow2:
            print("\nPerbaikan Art of War 2:")
            fixes = []
            if max_ipack[0] > AOW2_DEFAULT_BUF:
                need = (max_ipack[0] * 5 // 4 + 1023) // 1024 * 1024
                fixes.append(("a.class", patch_aow2_buffer(zf.read("a.class"), need),
                              "gambar terbesar di i0 = %d byte" % max_ipack[0]))
            else:
                print("  - buffer gambar: gambar i0 terbesar %d byte (<= %d), tidak perlu diubah"
                      % (max_ipack[0], AOW2_DEFAULT_BUF))
            fixes.append(("i.class", patch_aow2_network(zf.read("i.class")), ""))
            for cname, (nd, msg), why in fixes:
                if nd is None:
                    print("  - %s: %s" % (cname, msg))
                    continue
                print("  + %s: %s%s" % (cname, msg, "  (%s)" % why if why else ""))
                new_data[cname] = nd
                k2, im2, _l = classify(cname, nd)
                expected[cname] = (k2, len(im2))
                stat["fixed"] = stat.get("fixed", 0) + 1

        if not new_data:
            print("Tidak ada gambar yang berubah / ditemukan di folder. Jar baru tidak dibuat.")
            return

        # ---- tulis jar baru (entry lain disalin apa adanya) ----
        with zipfile.ZipFile(out_jar, "w") as zo:
            for info in zf.infolist():
                zi = zipfile.ZipInfo(info.filename, info.date_time)
                zi.compress_type = info.compress_type
                zi.external_attr = info.external_attr
                zi.comment = info.comment
                zi.create_system = info.create_system
                if info.is_dir():
                    zo.writestr(zi, b"")
                else:
                    zo.writestr(zi, new_data.get(info.filename, zf.read(info)))

    # ---- verifikasi ----
    with zipfile.ZipFile(jar) as zo_old, zipfile.ZipFile(out_jar) as zn:
        if zn.testzip() is not None:
            sys.exit("Jar baru rusak (CRC gagal)!")
        for info in zo_old.infolist():
            if info.is_dir():
                continue
            nd = zn.read(info.filename)
            if info.filename not in new_data:
                if nd != zo_old.read(info):
                    sys.exit("Verifikasi GAGAL: %s berubah tanpa sengaja" % info.filename)
            else:
                kind, imgs, lay = classify(info.filename, nd)
                if (kind, len(imgs)) != expected[info.filename]:
                    sys.exit("Verifikasi GAGAL: struktur %s rusak" % info.filename)

    size = out_jar.stat().st_size
    print("\nSelesai: %d gambar diganti (%d pack dihitung ulang, %d dilewati)"
          % (stat["replaced"], stat["packs"], stat["skipped"]))
    if stat["opt_only"]:
        print("Optimasi PNG lain (tanpa edit): %d gambar, hemat %d byte"
              % (stat["opt_only"], stat["opt_saved"]))
    print("Jar baru : %s  (%d byte, jar asli %d byte)" % (out_jar, size, jar.stat().st_size))
    print("Verifikasi: OK (entry lain identik, struktur pack valid)")

    if args.jad:
        jad_out = out_jar.with_suffix(".jad")
        update_jad(args.jad, size, jad_out)
        print("JAD baru : %s  (MIDlet-Jar-Size: %d)" % (jad_out, size))
    else:
        print("Catatan  : kalau ada file .jad, pakai --jad game.jad agar MIDlet-Jar-Size ikut diperbarui.")


# ==========================================================================
def main():
    argv = sys.argv[1:]
    if argv and argv[0] not in ("extract", "import", "-h", "--help"):
        argv = ["extract"] + argv          # kompatibel dgn pemakaian lama

    ap = argparse.ArgumentParser(description="Ekstrak & import gambar JAR (J2ME).")
    sub = ap.add_subparsers(dest="cmd", required=True)

    e = sub.add_parser("extract", help="ekstrak semua gambar dari jar")
    e.add_argument("jar")
    e.add_argument("-o", "--output", help="folder output (default: <nama_jar>_images)")
    e.add_argument("--min-size", type=int, default=1,
                   help="lewati gambar yang lebar/tingginya lebih kecil dari ini (px)")
    e.set_defaults(func=cmd_extract)

    i = sub.add_parser("import", help="masukkan gambar hasil edit ke jar baru")
    i.add_argument("jar", help="jar ASLI")
    i.add_argument("folder", help="folder hasil ekstrak (yang sudah diedit)")
    i.add_argument("-o", "--output", help="jar hasil (default: <nama_jar>_new.jar)")
    i.add_argument("--jad", help="file .jad untuk diperbarui MIDlet-Jar-Size-nya")
    i.add_argument("--no-optimize", action="store_true",
                   help="matikan optimasi PNG otomatis (default: PNG yang diganti dioptimalkan)")
    i.add_argument("--optimize-all", action="store_true",
                   help="optimalkan juga semua PNG lain di jar yang tidak diedit")
    i.add_argument("--no-fix", action="store_true",
                   help="matikan perbaikan otomatis khusus Art of War 2 (buffer gambar & modul online)")
    i.set_defaults(func=cmd_import)

    args = ap.parse_args(argv)
    args.func(args)


if __name__ == "__main__":
    main()
