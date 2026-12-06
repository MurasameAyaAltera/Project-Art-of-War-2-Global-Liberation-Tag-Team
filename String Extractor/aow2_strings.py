#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
aow2_strings.py - Export & import SEMUA string game Art of War 2 (J2ME .jar)

Dibuat untuk Art_of_War_2_-_Global_Liberation_ID.jar (dan jar AoW2 lain yang
strukturnya sama). Hanya memakai library bawaan Python 3.6+.

PEMAKAIAN
    python aow2_strings.py export "Art of War 2 - Global Liberation EN.jar" strings.txt
    (edit strings.txt dengan editor teks apa pun, simpan sebagai UTF-8)
    python aow2_strings.py import  game.jar  strings.txt  -o game_baru.jar

    Selalu import ke JAR ASLI (yang dipakai saat export), bukan ke hasil import
    sebelumnya. Jar asli tidak pernah ditimpa.

YANG DIEKSPOR
    TEXT      <n>/s0, <n>/t0, <n>/d0  menu & UI, bantuan, cerita/dialog
              (dipisah '|' di file; di sini jadi satu string per baris)
    MAP       teks briefing/dialog yang tertanam di file map*
              (map yang teksnya identik digabung jadi satu bagian)
    MAPNAMES  nama map di maps.idx
    MANIFEST  MIDlet-Name, MIDlet-Description, MIDlet-Delete-Confirm, MIDlet-1
    CLASS     string di dalam kode game (*.class): menu mod, SFX, Status
              Modifier, Random Map, dll.

FORMAT BARIS
    [id] teks          satu string per baris. Cukup ubah teks setelah "] ".
    # ...              komentar (diabaikan)
    === JENIS ... ===  awal bagian baru

    Escape di dalam teks:  \\\\ = backslash,  \\xNN = byte kontrol (mis. \\x1f),
    \\s = spasi di awal/akhir teks (supaya tidak hilang saat editor memangkas).
"""
import argparse
import hashlib
import os
import re
import struct
import sys
import zipfile

TEXT_RE = re.compile(r'^(\d+)/(s0|t0|d0)$')
TEXT_LIMIT = {'s0': 1200, 't0': 24000, 'd0': 17940}   # batas buffer di kelas d
MAP_RE = re.compile(r'^map\d+$')
MAX_MAP_BYTES = 20000                                  # batas ukuran map di game
MANIFEST_KEYS = ['MIDlet-Name', 'MIDlet-Description',
                 'MIDlet-Delete-Confirm', 'MIDlet-1']
MAP_CODEC = 'cp1251'   # font game dipetakan ke cp1251 (sama seperti editor map)
TEXT_CODEC = 'latin-1'  # file 0/* dibaca per byte


class Fail(Exception):
    pass


def u16(d, i):
    return (d[i] << 8) | d[i + 1]


def natural(s):
    return [int(t) if t.isdigit() else t for t in re.split(r'(\d+)', s)]


# --------------------------------------------------------------------------
# Escape teks <-> satu baris
# --------------------------------------------------------------------------
def esc(s):
    out = []
    for ch in s:
        o = ord(ch)
        if ch == '\\':
            out.append('\\\\')
        elif o < 0x20 or o == 0x7f:
            out.append('\\x%02x' % o)
        else:
            out.append(ch)
    t = ''.join(out)
    m = re.match(r'^( *)(.*?)( *)$', t, re.S)
    return '\\s' * len(m.group(1)) + m.group(2) + '\\s' * len(m.group(3))


def unesc(t, where=''):
    out = []
    i = 0
    while i < len(t):
        c = t[i]
        if c != '\\':
            out.append(c)
            i += 1
            continue
        d = t[i + 1:i + 2]
        if d == '\\':
            out.append('\\')
            i += 2
        elif d == 's':
            out.append(' ')
            i += 2
        elif d == 'x' and re.fullmatch(r'[0-9a-fA-F]{2}', t[i + 2:i + 4]):
            out.append(chr(int(t[i + 2:i + 4], 16)))
            i += 4
        else:
            raise Fail('%s: escape tidak dikenal "%s" (pakai \\\\ untuk backslash)'
                       % (where, t[i:i + 4]))
    return ''.join(out)


# --------------------------------------------------------------------------
# Modified UTF-8 (string di class file)
# --------------------------------------------------------------------------
def mutf8_decode(b):
    b = b.replace(b'\xc0\x80', b'\x00')
    s = b.decode('utf-8', 'surrogatepass')
    return s.encode('utf-16', 'surrogatepass').decode('utf-16')


def mutf8_encode(s):
    u = s.encode('utf-16-be', 'surrogatepass')
    out = bytearray()
    for k in range(0, len(u), 2):
        c = (u[k] << 8) | u[k + 1]
        if c == 0:
            out += b'\xc0\x80'
        elif c < 0x80:
            out.append(c)
        elif c < 0x800:
            out += bytes([0xC0 | (c >> 6), 0x80 | (c & 0x3F)])
        else:
            out += bytes([0xE0 | (c >> 12), 0x80 | ((c >> 6) & 0x3F), 0x80 | (c & 0x3F)])
    return bytes(out)


# --------------------------------------------------------------------------
# Class file: baca & patch string konstanta
# --------------------------------------------------------------------------
class ClassInfo:
    def __init__(self, data):
        if data[:4] != b'\xca\xfe\xba\xbe':
            raise Fail('bukan class file')
        self.data = data
        self.cp_count = u16(data, 8)
        self.utf8 = {}       # idx -> (start, end)
        self.str_pos = {}    # idx String -> posisi entri
        self.str_ref = {}    # idx String -> idx Utf8
        pos, i = 10, 1
        while i < self.cp_count:
            tag = data[pos]
            if tag == 1:
                n = u16(data, pos + 1)
                self.utf8[i] = (pos + 3, pos + 3 + n)
                pos += 3 + n
            elif tag == 8:
                self.str_pos[i] = pos
                self.str_ref[i] = u16(data, pos + 1)
                pos += 3
            elif tag in (7, 16, 19, 20):
                pos += 3
            elif tag == 15:
                pos += 4
            elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
                pos += 5
            elif tag in (5, 6):
                pos += 9
                i += 1
            else:
                raise Fail('tag constant pool tidak dikenal: %d' % tag)
            i += 1
        self.cp_end = pos

    def text(self, idx):
        s, e = self.utf8[self.str_ref[idx]]
        return mutf8_decode(self.data[s:e])

    def patched(self, changes):
        """changes {idx String: teks baru}. Utf8 lama tidak diubah (bisa dipakai
        nama class/method); Utf8 baru ditambahkan di akhir pool."""
        b = bytearray(self.data)
        add = bytearray()
        n = self.cp_count
        for idx, text in sorted(changes.items()):
            enc = mutf8_encode(text)
            if len(enc) > 65535:
                raise Fail('string terlalu panjang (>65535 byte)')
            if n >= 65535:
                raise Fail('constant pool penuh')
            add += b'\x01' + struct.pack('>H', len(enc)) + enc
            b[self.str_pos[idx] + 1:self.str_pos[idx] + 3] = struct.pack('>H', n)
            n += 1
        b[8:10] = struct.pack('>H', n)
        return bytes(b[:self.cp_end]) + bytes(add) + bytes(b[self.cp_end:])


def looks_technical(s, has_rms=False):
    if re.fullmatch(r'/[\w./-]*', s):
        return 'path resource'
    if re.search(r'\.(wav|png|mid|mp3|class|jar)$', s):
        return 'nama file'
    if s.startswith(('javax.', 'microedition.', 'MIDlet-', 'http', 'wap.')) or '://' in s:
        return 'properti/URL'
    if re.fullmatch(r'[A-Za-z0-9_.:-]+', s) and (s.islower() or '_' in s or '.' in s):
        return 'identifier'
    if has_rms and re.fullmatch(r'[A-Z ]{6,}', s):
        return 'bisa jadi nama record store/data simpanan; kalau dipakai untuk itu, jangan diubah'
    return None


# --------------------------------------------------------------------------
# Format file per jenis
# --------------------------------------------------------------------------
def split_text_file(data):
    ends = data.endswith(b'|')
    parts = data.decode(TEXT_CODEC).split('|')
    if ends:
        parts = parts[:-1]
    return parts, ends


def find_briefing(d):
    """Cari blok teks briefing di map: [u16 L][L byte teks] lalu ekor
    [u16][u16 n][u16 m][2n byte][1 byte][m byte] sampai akhir file."""
    n = len(d)
    out = []
    for p in range(0, n - 8):
        L = u16(d, p)
        if L == 0:
            continue
        q = p + 2 + L
        if q + 7 > n:
            continue
        if q + 6 + 2 * u16(d, q + 2) + 1 + u16(d, q + 4) != n:
            continue
        t = d[p + 2:q]
        if any(c < 0x20 or c == 0x7f for c in t) or not re.search(rb'[A-Za-z]', t):
            continue
        out.append((p, L))
    return out


def parse_idx(d):
    entries = []
    i = 6
    while i < len(d):
        a, b, n = u16(d, i), u16(d, i + 2), u16(d, i + 4)
        name = d[i + 6:i + 6 + n]
        i += 6 + n
        n2 = u16(d, i)
        fn = d[i + 2:i + 2 + n2]
        i += 2 + n2
        entries.append((a, b, name, fn))
    if i != len(d):
        raise Fail('maps.idx: struktur tidak dikenali')
    return d[:6], entries


def build_idx(head, entries):
    out = bytearray(head)
    for a, b, name, fn in entries:
        out += struct.pack('>HHH', a, b, len(name)) + name
        out += struct.pack('>H', len(fn)) + fn
    return bytes(out)


def manifest_logical(text):
    """-> (eol, daftar [key, value, baris_awal, baris_akhir]) dengan unfold."""
    eol = '\r\n' if '\r\n' in text else ('\n' if '\n' in text else '\r')
    lines = text.split(eol)
    res = []
    for i, ln in enumerate(lines):
        if ln.startswith(' ') and res:
            res[-1][1] += ln[1:]
            res[-1][3] = i
        elif ':' in ln:
            k, v = ln.split(':', 1)
            res.append([k, v[1:] if v.startswith(' ') else v, i, i])
    return eol, lines, res


# --------------------------------------------------------------------------
# Section
# --------------------------------------------------------------------------
class Sec:
    def __init__(self, kind, args, entries, notes=None):
        self.kind = kind
        self.args = args
        self.entries = entries      # [(id, text, note|None)]
        self.notes = notes or []


def structure(z):
    """Sidik jari struktur (tidak berubah walau teks diganti)."""
    h = hashlib.sha1()
    names = sorted(z.namelist(), key=natural)
    for n in names:
        if TEXT_RE.match(n):
            h.update(('T%s:%d;' % (n, len(split_text_file(z.read(n))[0]))).encode())
        elif MAP_RE.match(n):
            c = find_briefing(z.read(n))
            if len(c) == 1:
                d = z.read(n)
                p, L = c[0]
                h.update(('M%s:%d;' % (n, d[p + 2:p + 2 + L].count(b'|'))).encode())
        elif n == 'maps.idx':
            h.update(('I%s;' % ','.join(e[3].decode('latin-1') for e in parse_idx(z.read(n))[1])).encode())
        elif n.endswith('.class'):
            try:
                ci = ClassInfo(z.read(n))
            except Fail:
                continue
            h.update(('C%s:%s;' % (n, ','.join(str(i) for i in sorted(ci.str_pos)))).encode())
    return h.hexdigest()[:16]


def collect(z, all_classes=False, split_maps=False, warn=None):
    warn = warn or (lambda m: None)
    names = sorted(z.namelist(), key=natural)
    secs = []

    # --- TEXT
    for n in names:
        m = TEXT_RE.match(n)
        if not m:
            continue
        parts, ends = split_text_file(z.read(n))
        lim = TEXT_LIMIT[m.group(2)]
        secs.append(Sec('TEXT', [n], [(str(i), p, None) for i, p in enumerate(parts)], [
            'jumlah string harus tetap %d (game memakai nomor urut).' % len(parts),
            "kapasitas: maks %d karakter total (tanpa pemisah '|'); sekarang %d."
            % (lim, sum(len(p) for p in parts)),
            "'&' = baris baru di game. Karakter '|' dilarang di dalam teks.",
            r"\x14..\x1e / \x1f = kode kontrol/ikon/nama pemain, biarkan apa adanya.",
            'encoding: 1 karakter = 1 byte (latin-1); karakter di luar font game akan tampil kosong/salah.',
        ]))

    # --- MAP briefing
    groups, order = {}, []
    for n in names:
        if not MAP_RE.match(n):
            continue
        d = z.read(n)
        c = find_briefing(d)
        if len(c) != 1:
            warn('%s: blok teks briefing tidak ditemukan/ambigu (dilewati)' % n)
            continue
        p, L = c[0]
        strs = tuple(d[p + 2:p + 2 + L].decode(MAP_CODEC).split('|'))
        key = (n,) if split_maps else strs
        if key not in groups:
            groups[key] = (strs, [])
            order.append(key)
        groups[key][1].append(n)
    for key in order:
        strs, members = groups[key]
        secs.append(Sec('MAP', members, [(str(i), s, None) for i, s in enumerate(strs)], [
            'teks briefing/dialog di dalam file map (%d map memakai teks yang sama).' % len(members),
            'perubahan berlaku untuk SEMUA map di daftar header. Jumlah string harus tetap %d.' % len(strs),
            "';&' = baris baru di dalam teks map. Karakter '|' dilarang. Ukuran map maks %d byte." % MAX_MAP_BYTES,
            'encoding: cp1251.',
        ]))

    # --- MAPNAMES
    if 'maps.idx' in z.namelist():
        _, ents = parse_idx(z.read('maps.idx'))
        secs.append(Sec('MAPNAMES', [], [(e[3].decode('latin-1'), e[2].decode(MAP_CODEC), None) for e in ents],
                        ['nama map di daftar Custom Map; id = nama file map.']))

    # --- MANIFEST
    if 'META-INF/MANIFEST.MF' in z.namelist():
        text = z.read('META-INF/MANIFEST.MF').decode('utf-8', 'replace')
        _, _, logical = manifest_logical(text)
        ents = []
        for k, v, _, _ in logical:
            if k in MANIFEST_KEYS:
                note = 'format "Nama, ikon, kelas" - ubah hanya bagian nama' if k == 'MIDlet-1' else None
                ents.append((k, v, note))
        if ents:
            secs.append(Sec('MANIFEST', [], ents, ['bagian META-INF/MANIFEST.MF.']))

    # --- CLASS
    for n in names:
        if not n.endswith('.class'):
            continue
        if n.startswith('aowtool/') and not all_classes:
            continue
        try:
            ci = ClassInfo(z.read(n))
        except Fail as e:
            warn('%s: %s' % (n, e))
            continue
        ents = []
        has_rms = b'openRecordStore' in z.read(n)
        for idx in sorted(ci.str_pos):
            try:
                t = ci.text(idx)
            except Exception:
                continue
            if t == '':
                continue
            tech = looks_technical(t, has_rms)
            ents.append((str(idx), t, ('kemungkinan teknis (%s) - jangan diubah kecuali paham' % tech) if tech else None))
        if ents:
            secs.append(Sec('CLASS', [n], ents, [
                'string konstanta di kode. Ubah teks tampilan saja; path file, nama record store,',
                'nama properti, dsb. harus tetap. Id = nomor entri constant pool (jangan diubah).']))
    return secs


# --------------------------------------------------------------------------
# Tulis & baca file teks
# --------------------------------------------------------------------------
HEADER = """\
# ============================================================================
# AoW2 strings  |  jar: {jar}
# struktur: {fp}
# opsi: {opts}
# ----------------------------------------------------------------------------
# Edit teks setelah "[id] ". Jangan ubah id, jangan hapus/duplikat baris di
# bagian TEXT dan MAP (urutan = nomor string di game).
# Escape: \\\\ = backslash | \\xNN = byte kontrol | \\s = spasi awal/akhir teks
# Simpan sebagai UTF-8. Lalu:
#   python aow2_strings.py import {jar} <file ini> -o hasil.jar
# ============================================================================
"""


def write_export(secs, jar_name, fp, opts, path):
    lines = HEADER.format(jar=jar_name, fp=fp, opts=opts or '-').split('\n')
    for s in secs:
        lines.append('')
        lines.append('=== %s %s===' % (s.kind, (' '.join(s.args) + ' ') if s.args else ''))
        lines += ['# ' + n for n in s.notes]
        for i, t, note in s.entries:
            if note:
                lines.append('# ^ %s' % note)
            lines.append('[%s] %s' % (i, esc(t)))
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(lines) + '\n')


def read_export(path):
    with open(path, 'r', encoding='utf-8-sig', newline='') as f:
        raw = f.read()
    secs, cur, fp = [], None, None
    for no, ln in enumerate(raw.split('\n'), 1):
        if ln.endswith('\r'):
            ln = ln[:-1]
        if not ln.strip():
            continue
        if ln.startswith('#'):
            m = re.match(r'#\s*struktur:\s*(\w+)', ln)
            if m:
                fp = m.group(1)
            continue
        m = re.match(r'^===\s*(\w+)\s*(.*?)\s*===\s*$', ln)
        if m:
            cur = Sec(m.group(1), m.group(2).split(), [])
            secs.append(cur)
            continue
        m = re.match(r'^\[([^\]\s]+)\] ?(.*)$', ln)
        if m:
            if cur is None:
                raise Fail('baris %d: entri di luar bagian "=== ... ==="' % no)
            cur.entries.append((m.group(1), unesc(m.group(2), 'baris %d' % no), no))
            continue
        raise Fail('baris %d: tidak dikenali: %r' % (no, ln[:60]))
    return secs, fp


# --------------------------------------------------------------------------
# Import
# --------------------------------------------------------------------------
class Importer:
    def __init__(self, z, force=False):
        self.z = z
        self.force = force
        self.mods = {}
        self.log = []

    def cur(self, name):
        return self.mods[name] if name in self.mods else self.z.read(name)

    def need(self, name):
        if name not in self.z.namelist():
            raise Fail('"%s" tidak ada di jar' % name)

    @staticmethod
    def check_text(t, ident, codec, allow_pipe=False):
        if '|' in t and not allow_pipe:
            raise Fail('[%s] mengandung "|" (pemisah string): %r' % (ident, t[:40]))
        try:
            t.encode(codec)
        except UnicodeEncodeError as e:
            raise Fail('[%s] karakter %r tidak bisa dipakai (encoding %s): %r'
                       % (ident, t[e.start], codec, t[:40]))

    def indexed(self, sec, count):
        ids = []
        for i, t, no in sec.entries:
            if not i.isdigit():
                raise Fail('baris %s: id "%s" harus angka' % (no, i))
            ids.append(int(i))
        if sorted(ids) != list(range(count)):
            miss = sorted(set(range(count)) - set(ids))
            dup = sorted({i for i in ids if ids.count(i) > 1})
            raise Fail('bagian %s %s: harus berisi persis %d string (id 0..%d). Hilang: %s Ganda: %s'
                       % (sec.kind, ' '.join(sec.args), count, count - 1, miss[:10], dup[:10]))
        out = [None] * count
        for i, t, no in sec.entries:
            out[int(i)] = t
        return out

    def do_text(self, sec):
        path = sec.args[0]
        m = TEXT_RE.match(path)
        if not m:
            raise Fail('TEXT %s: bukan file teks yang dikenal' % path)
        self.need(path)
        orig = self.cur(path)
        parts, ends = split_text_file(orig)
        new = self.indexed(sec, len(parts))
        for i, t in enumerate(new):
            self.check_text(t, '%s#%d' % (path, i), TEXT_CODEC)
        total = sum(len(t) for t in new)
        lim = TEXT_LIMIT[m.group(2)]
        if total > lim and not self.force:
            raise Fail('%s: total %d karakter melebihi kapasitas game (%d). Pendekkan %d karakter.'
                       % (path, total, lim, total - lim))
        data = ('|'.join(new) + ('|' if ends else '')).encode(TEXT_CODEC)
        n = sum(1 for a, b in zip(parts, new) if a != b)
        if data != orig:
            self.mods[path] = data
            self.log.append('%-22s %3d string diubah (%d/%d karakter)' % (path, n, total, lim))

    def do_map(self, sec):
        if not sec.args:
            raise Fail('MAP: daftar map di header kosong')
        for name in sec.args:
            self.need(name)
            d = self.cur(name)
            c = find_briefing(d)
            if len(c) != 1:
                raise Fail('%s: blok teks briefing tidak ditemukan' % name)
            p, L = c[0]
            old = d[p + 2:p + 2 + L].decode(MAP_CODEC).split('|')
            new = self.indexed(sec, len(old))
            for i, t in enumerate(new):
                self.check_text(t, '%s#%d' % (name, i), MAP_CODEC)
            body = '|'.join(new).encode(MAP_CODEC)
            if len(body) > 65535:
                raise Fail('%s: teks briefing terlalu panjang' % name)
            nd = d[:p] + struct.pack('>H', len(body)) + body + d[p + 2 + L:]
            if len(nd) > MAX_MAP_BYTES and not self.force:
                raise Fail('%s: ukuran map jadi %d byte, melewati batas game %d. Pendekkan teks.'
                           % (name, len(nd), MAX_MAP_BYTES))
            if nd != d:
                self.mods[name] = nd
                self.log.append('%-22s %3d string diubah (%d byte)' % (name, sum(a != b for a, b in zip(old, new)), len(nd)))

    def do_mapnames(self, sec):
        self.need('maps.idx')
        orig = self.cur('maps.idx')
        head, ents = parse_idx(orig)
        byfn = {e[3].decode('latin-1'): k for k, e in enumerate(ents)}
        ents = [list(e) for e in ents]
        n = 0
        for i, t, no in sec.entries:
            if i not in byfn:
                raise Fail('baris %s: map "%s" tidak ada di maps.idx' % (no, i))
            self.check_text(t, 'maps.idx#' + i, MAP_CODEC)
            b = t.encode(MAP_CODEC)
            if len(b) > 65535:
                raise Fail('nama map terlalu panjang')
            if ents[byfn[i]][2] != b:
                ents[byfn[i]][2] = b
                n += 1
        data = build_idx(head, [tuple(e) for e in ents])
        if data != orig:
            self.mods['maps.idx'] = data
            self.log.append('%-22s %3d nama diubah' % ('maps.idx', n))

    def do_manifest(self, sec):
        name = 'META-INF/MANIFEST.MF'
        self.need(name)
        raw = self.cur(name)
        text = raw.decode('utf-8')
        eol, lines, logical = manifest_logical(text)
        have = {k: (v, a, b) for k, v, a, b in logical}
        edits, n = [], 0
        for k, t, no in sec.entries:
            if k not in have:
                raise Fail('baris %s: kunci manifest "%s" tidak ada' % (no, k))
            if '\n' in t or '\r' in t:
                raise Fail('manifest %s: tidak boleh ada baris baru' % k)
            if have[k][0] != t:
                edits.append((have[k][1], have[k][2], '%s: %s' % (k, t)))
                n += 1
        for a, b, newline in sorted(edits, reverse=True):
            lines[a:b + 1] = [newline]
        data = eol.join(lines).encode('utf-8')
        if data != raw:
            self.mods[name] = data
            self.log.append('%-22s %3d kunci diubah' % ('MANIFEST.MF', n))

    def do_class(self, sec):
        path = sec.args[0]
        self.need(path)
        ci = ClassInfo(self.cur(path))
        changes = {}
        for i, t, no in sec.entries:
            if not i.isdigit() or int(i) not in ci.str_pos:
                raise Fail('baris %s: id %s bukan string di %s (jar berbeda dari yang diekspor?)'
                           % (no, i, path))
            idx = int(i)
            if ci.text(idx) != t:
                changes[idx] = t
        if changes:
            self.mods[path] = ci.patched(changes)
            self.log.append('%-22s %3d string diubah' % (path, len(changes)))

    def run(self, secs):
        for s in secs:
            k = s.kind.upper()
            if k == 'TEXT':
                self.do_text(s)
            elif k == 'MAP':
                self.do_map(s)
            elif k == 'MAPNAMES':
                self.do_mapnames(s)
            elif k == 'MANIFEST':
                self.do_manifest(s)
            elif k == 'CLASS':
                self.do_class(s)
            else:
                raise Fail('jenis bagian tidak dikenal: %s' % s.kind)


def write_jar(src, dst, mods):
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, 'w') as zout:
        for zi in zin.infolist():
            data = mods.get(zi.filename)
            if data is None:
                data = zin.read(zi)
            ni = zipfile.ZipInfo(zi.filename, zi.date_time)
            ni.compress_type = zi.compress_type
            ni.external_attr = zi.external_attr
            ni.create_system = zi.create_system
            if ni.compress_type == zipfile.ZIP_DEFLATED:
                zout.writestr(ni, data, compresslevel=9)
            else:
                zout.writestr(ni, data)


def flat(secs):
    d = {}
    for s in secs:
        if s.kind == 'MAP':
            for m in s.args:
                for e in s.entries:
                    d[('MAP', m, e[0])] = e[1]
        else:
            for e in s.entries:
                d[(s.kind, ' '.join(s.args), e[0])] = e[1]
    return d


# --------------------------------------------------------------------------
# CLI
# --------------------------------------------------------------------------
def cmd_export(a):
    with zipfile.ZipFile(a.jar) as z:
        secs = collect(z, a.all_classes, a.split_maps, warn=lambda m: print('  ! ' + m))
        fp = structure(z)
    opts = ' '.join(o for o, on in (('split-maps', a.split_maps), ('all-classes', a.all_classes)) if on)
    write_export(secs, os.path.basename(a.jar), fp, opts, a.txt)
    tot = sum(len(s.entries) for s in secs)
    print('Diekspor %d string dalam %d bagian -> %s' % (tot, len(secs), a.txt))
    for s in secs:
        if s.kind in ('TEXT', 'MANIFEST', 'MAPNAMES') or s.kind == 'MAP':
            print('  %-9s %-28s %4d string' % (s.kind, (' '.join(s.args))[:28], len(s.entries)))
    print('  CLASS     %d class, %d string' % (sum(1 for s in secs if s.kind == 'CLASS'),
                                              sum(len(s.entries) for s in secs if s.kind == 'CLASS')))


def cmd_import(a):
    secs, fp = read_export(a.txt)
    with zipfile.ZipFile(a.jar) as z:
        now = structure(z)
        if fp and fp != now and not a.force:
            raise Fail('struktur jar berbeda dari saat export (%s vs %s). Pakai jar ASLI yang sama, '
                       'atau --force bila yakin.' % (now, fp))
        imp = Importer(z, a.force)
        imp.run(secs)
    if not imp.mods:
        print('Tidak ada perubahan - semua teks sama dengan jar.')
        return
    for l in imp.log:
        print('  ' + l)
    if a.dry_run:
        print('(dry-run) tidak ada file ditulis.')
        return
    out = a.output or re.sub(r'(\.jar)?$', '_new.jar', a.jar, count=1)
    if os.path.abspath(out) == os.path.abspath(a.jar):
        raise Fail('output tidak boleh sama dengan jar sumber')
    write_jar(a.jar, out, imp.mods)
    # verifikasi: baca ulang hasilnya dan cocokkan dengan isi file teks
    with zipfile.ZipFile(out) as z:
        zipfile.ZipFile.testzip(z)
        got = flat(collect(z, True, True))
    want = {}
    for s in secs:
        for k, v in flat([s]).items():
            want[k] = v
    bad = [k for k, v in want.items() if got.get(k) != v]
    if bad:
        raise Fail('verifikasi gagal untuk %d entri, contoh: %s' % (len(bad), bad[:3]))
    print('OK  %d berkas diubah -> %s (terverifikasi %d string)' % (len(imp.mods), out, len(want)))


def main():
    ap = argparse.ArgumentParser(description='Export/import semua string Art of War 2 (J2ME jar)')
    sub = ap.add_subparsers(dest='cmd', required=True)
    e = sub.add_parser('export', help='jar -> file teks')
    e.add_argument('jar')
    e.add_argument('txt', nargs='?', default='strings.txt')
    e.add_argument('--split-maps', action='store_true', help='jangan gabungkan map dengan teks sama')
    e.add_argument('--all-classes', action='store_true', help='sertakan class aowtool/ (alat PC, tidak dipakai di HP)')
    e.set_defaults(fn=cmd_export)
    i = sub.add_parser('import', help='file teks -> jar baru')
    i.add_argument('jar', help='jar ASLI')
    i.add_argument('txt')
    i.add_argument('-o', '--output')
    i.add_argument('--dry-run', action='store_true', help='hanya tampilkan perubahan')
    i.add_argument('--force', action='store_true', help='lewati cek struktur & batas kapasitas')
    i.set_defaults(fn=cmd_import)
    a = ap.parse_args()
    try:
        a.fn(a)
    except Fail as ex:
        print('GAGAL: %s' % ex, file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    main()
