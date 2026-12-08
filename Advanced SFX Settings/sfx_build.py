#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
sfx_build.py - build & konversi kelas ADVANCED SFX untuk jar J2ME Art of War 2 - Global Liberation.

Perintah:
  compile  <sfx.java> -o sfx.class
        Kompilasi Java -> konversi ke format CLDC (class v45.3 + StackMap CLDC).
  build    <input.jar> <sfx.java> -o out.jar
        compile + ganti/tambah sfx.class di jar (untuk jar yang SUDAH punya hook ADVANCED SFX,
        mis. AoW_2_GL_Tag_Team.jar).
  inject   <input.jar> <sfx.class> -o out.jar
        ganti/tambah sfx.class (sudah CLDC) ke jar.
  patch    <jar_bersih.jar> <sfx_simple.java> -o out.jar
        pasang SELURUH fitur ke jar yang belum punya: hook di k/a/e.class, item menu
        "ADVANCED SFX" (data menu 'a' + string 0/s0) dan sfx.class.
        Pakai src/sfx_simple.java (tidak butuh field a.aj/a.x/a.w/a.z milik mod lain).

Syarat: Python 3 dan JDK (javac, atau JRE dengan modul jdk.compiler). Tidak butuh pustaka lain.
"""
import argparse, os, shutil, struct, subprocess, sys, tempfile, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cf


# ------------------------------------------------------------------ kompilasi
def _javac_cmd():
    if shutil.which('javac'):
        return ['javac']
    java = shutil.which('java')
    if java:
        return [java, '-m', 'jdk.compiler/com.sun.tools.javac.Main']
    sys.exit('javac / java tidak ditemukan. Pasang JDK (mis. openjdk-17).')


def compile_java(src):
    """Kompilasi src (satu file .java, kelas 'sfx') memakai stub MIDP di stubs/. Kembalikan bytes class CLDC."""
    tmp = tempfile.mkdtemp(prefix='sfxb_')
    try:
        stubs = []
        for r, _, fs in os.walk(os.path.join(HERE, 'stubs')):
            stubs += [os.path.join(r, f) for f in fs if f.endswith('.java')]
        out = os.path.join(tmp, 'out'); os.makedirs(out)
        work = os.path.join(tmp, 'sfx.java'); shutil.copyfile(src, work)   # javac: nama file harus = nama kelas
        base = _javac_cmd() + ['-nowarn', '-g:none', '-d', out]
        for opt in (['--release', '8'], ['-source', '8', '-target', '8']):
            r = subprocess.run(base + opt + stubs + [work], capture_output=True, text=True)
            if r.returncode == 0:
                break
        else:
            sys.exit('Kompilasi gagal:\n' + r.stderr)
        data = open(os.path.join(out, 'sfx.class'), 'rb').read()
        return to_cldc(data)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def to_cldc(data):
    c = cf.to_cldc(data)
    b = c.to_bytes()
    # sanity: hanya boleh merujuk kelas CLDC/MIDP atau kelas game
    ok = ('java/lang/', 'java/io/InputStream', 'java/util/', 'javax/microedition/')
    c2 = cf.ClassFile(b)
    for i, e in enumerate(c2.cp):
        if e and e[0] == 7:
            n = c2.class_name(i)
            if '/' in n and not n.startswith(ok) and not n.startswith('['):
                sys.exit('Kelas non-CLDC dirujuk: ' + n)
    return b


# ------------------------------------------------------------------ jar
def read_jar(path):
    z = zipfile.ZipFile(path)
    files = {i.filename: z.read(i.filename) for i in z.infolist()}
    return files, [i.filename for i in z.infolist()]


def write_jar(path, files, order):
    zo = zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED)
    for n in order:
        zi = zipfile.ZipInfo(n, (2026, 11, 29, 12, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        zi.external_attr = 25165824
        zi.create_system = 3
        zo.writestr(zi, files[n])
    zo.close()


def put_sfx(files, order, data):
    files['sfx.class'] = data
    if 'sfx.class' not in order:
        order.insert(order.index('k.class') + 1 if 'k.class' in order else len(order), 'sfx.class')


# ------------------------------------------------------------------ patch penuh
NEWID = 126


def patch_all(files, order):
    # --- data menu: blok 80/81/83 di resource "a" + string di 0/s0 ---
    raw = files['a']; p = 0; blocks = []
    for i in range(139):
        ln = raw[p] + (raw[p + 1] << 8); p += 2
        blocks.append(bytearray(raw[p:p + ln])); p += ln
    tail = raw[p:]
    b80, b81, b83 = blocks[80], blocks[81], blocks[83]
    if not (list(b80[29:32]) == [121, 117, 22] and b81[11] == 29 and b81[12] == 32 and len(b81) == 66 and len(b83) == 125):
        sys.exit('Data menu tidak cocok (jar ini bukan AoW2 GL yang diharapkan, atau sudah dipatch).')
    b80.insert(32, NEWID)
    for i in range(12, 66): b81[i] += 1
    b83.append(255)      # id 125 tetap "kosong" seperti semula
    b83.append(248)      # id 126 -> aksi -8 (handler SFX di e.a(B)V)
    out = bytearray()
    for b in blocks: out += struct.pack('<H', len(b)) + bytes(b)
    files['a'] = bytes(out) + tail
    s0 = files['0/s0']
    if not (s0.endswith(b'Sound MAX|') and s0.count(b'|') == 125):
        sys.exit('String 0/s0 tidak cocok.')
    files['0/s0'] = s0 + b'|ADVANCED SFX|'

    def load(n): return cf.ClassFile(files[n + '.class'])
    def chk(cond, msg):
        if not cond: sys.exit('Pola bytecode tidak cocok: ' + msg)

    # k.a : volume per unit
    c = load('k'); P = cf.Patcher(c, 'a', '(La;I)V'); x = P.at(335); chk(x.op == 29, 'k.a@335')
    P.insert_before(x, [P.op(29), P.op(27), P.invokestatic('sfx', 'vol', '(II)I'), P.op(62)])
    P.build(max_stack=3); P.validate(); files['k.class'] = c.to_bytes()

    # a.class
    c = load('a')
    P = cf.Patcher(c, '<clinit>', '()V'); r = P.at(5); chk(r.op == 177, 'a.<clinit>')
    P.insert_before(r, [P.invokestatic('sfx', 'ld', '()V')]); P.build()
    P = cf.Patcher(c, 'f', '()V'); a6 = P.at(6); chk(a6.op == 6 and P.at(7).op == 179, 'a.f')
    P.remove(a6, 2); P.build()
    P = cf.Patcher(c, 'paint', '(Ljavax/microedition/lcdui/Graphics;)V'); x = P.at(54); chk(x.op == 42, 'a.paint')
    P.insert_before(x, [P.op(43), P.op(42), P.invokestatic('sfx', 'pt', '(Ljavax/microedition/lcdui/Graphics;Ljavax/microedition/lcdui/Canvas;)V')])
    P.build(max_stack=2); P.validate()
    P = cf.Patcher(c, 'keyPressed', '(I)V'); x = P.at(0)
    cref = c.add_methodref('a', 'c', '(I)B')
    blk = [P.op(42), P.op(27), cf.Ins(183, bytes([183]) + struct.pack('>H', cref)),
           P.invokestatic('sfx', 'ky', '(I)Z'), P.branch(153, x), P.op(177)]
    P.insert_before(x, blk); P.set_frame(x, P.frame_raw(['a', 'I'], []))
    P.build(max_stack=3); P.validate(); files['a.class'] = c.to_bytes()

    # e.class
    c = load('e')
    P = cf.Patcher(c, 'a', '(B)V'); r = P.at(636); chk(r.op == 177, 'e.a@636')
    P.insert_before(r, [P.invokestatic('sfx', 'sv', '()V')])
    x = P.at(637); chk(x.op == 27, 'e.a@637'); raw637 = P.frames[x]
    P.insert_before(x, [P.op(27), P.pushi(NEWID), P.branch(160, x), P.invokestatic('sfx', 'op', '()V'), P.op(177)])
    P.set_frame(x, raw637); P.build(max_stack=3); P.validate()
    P = cf.Patcher(c, 'zC', '(I)I'); x = P.at(0)
    P.insert_before(x, [P.op(27), P.op(6), P.branch(160, x), P.op(3), P.op(172)])
    P.set_frame(x, P.frame_raw(['e', 'I'], [])); P.build(max_stack=2); P.validate()
    files['e.class'] = c.to_bytes()


# ------------------------------------------------------------------ SFX Player (jumlah Player per suara)
def patch_players(files):
    """k.a(a,I)V: modulus pemutar `(n[id]+1) % 4` (iconst_4 di offset 420) diganti sfx.pc()I (1..4).
    Stride array (id*4) dan ukuran array (116) tetap, jadi aman. Dilewati jika sudah dipatch."""
    c = cf.ClassFile(files['k.class'])
    P = cf.Patcher(c, 'a', '(La;I)V'); x = P.at(420)
    if x.op == 184:
        print('k.class sudah dipatch (sfx.pc)'); return
    if x.op != 7 or P.ins[P.ins.index(x) + 1].op != 112:
        sys.exit('Pola bytecode tidak cocok: k.a@420 (iconst_4/irem)')
    P.insert_before(x, [P.invokestatic('sfx', 'pc', '()I')])
    P.remove(x, 1)
    P.build(max_stack=5); P.validate(); files['k.class'] = c.to_bytes()

    # e.zC(I)I: tampilan nomor BGM membaca sfx.lv[21]; BGM kini di indeks N = 22
    c = cf.ClassFile(files['e.class'])
    P = cf.Patcher(c, 'zC', '(I)I'); x = P.at(8)
    if x.op == 16 and x.raw[1] == 21:
        x.raw = bytearray([16, 22]); P.build(); P.validate(); files['e.class'] = c.to_bytes()
    elif not (x.op == 16 and x.raw[1] == 22):
        sys.exit('Pola bytecode tidak cocok: e.zC@8 (bipush 21)')


# ------------------------------------------------------------------ main
def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sp = ap.add_subparsers(dest='cmd', required=True)
    a = sp.add_parser('compile'); a.add_argument('java'); a.add_argument('-o', default='sfx.class')
    a = sp.add_parser('build'); a.add_argument('jar'); a.add_argument('java'); a.add_argument('-o', required=True)
    a = sp.add_parser('inject'); a.add_argument('jar'); a.add_argument('cls'); a.add_argument('-o', required=True)
    a = sp.add_parser('patch'); a.add_argument('jar'); a.add_argument('java'); a.add_argument('-o', required=True)
    g = ap.parse_args()
    if g.cmd == 'compile':
        open(g.o, 'wb').write(compile_java(g.java)); print('OK:', g.o)
    elif g.cmd == 'build':
        files, order = read_jar(g.jar); patch_players(files); put_sfx(files, order, compile_java(g.java)); write_jar(g.o, files, order); print('OK:', g.o)
    elif g.cmd == 'inject':
        files, order = read_jar(g.jar); put_sfx(files, order, open(g.cls, 'rb').read()); write_jar(g.o, files, order); print('OK:', g.o)
    elif g.cmd == 'patch':
        files, order = read_jar(g.jar)
        if 'sfx.class' in files: sys.exit('Jar ini sudah punya sfx.class - pakai "build".')
        patch_all(files, order); put_sfx(files, order, compile_java(g.java)); write_jar(g.o, files, order); print('OK:', g.o)


if __name__ == '__main__':
    main()
