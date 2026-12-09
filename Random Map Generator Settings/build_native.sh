#!/bin/sh
# Stage 3 (CUSTOM GAME bawaan). Pakai: ./build_native.sh <jar masukan: AoW_2_GL_cc5.jar> [hasil.jar]
# Kompilasi src/rmn.java (stub MIDP di stubs/), turunkan ke class v49, lalu tools/patch_res.py mengubah resource a + 0/s0 dan memasang rmn.class.
# Berkas lain di jar (cc/*, crk/CCamp.class, e.class, dst.) tidak disentuh. JANGAN jalankan mkjar3.py / build_cc.sh pada jar ini
# kecuali Anda memberi direktori cc/ (tanpa itu cc/* dibuang).
set -e
IN=$(realpath "$1"); OUT=$(realpath -m "${2:-AoW_2_GL_cc7.jar}")
cd "$(dirname "$0")"
JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build && mkdir -p build/stubcls build/cls
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -d build/stubcls $(find stubs -name '*.java')
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -g:none -XDstringConcat=inline -cp "build/stubcls:$IN" -d build/cls src/rmn.java
python3 -I -c "
import sys; sys.path.insert(0,'tools'); import down49
d=down49.downgrade(open('build/cls/rmn.class','rb').read()); down49.check(d); open('build/rmn49.class','wb').write(d)"
python3 -I tools/patch_res.py "$IN" build/stage3.jar build/rmn49.class
# Stage 3.1: id item 128..130 terbaca bertanda oleh game -> e.dm dipatch (&255) agar tidak hang
python3 -I tools/fixdm.py build/stage3.jar "$OUT"
