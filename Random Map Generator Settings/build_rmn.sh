#!/bin/sh
# Pakai: ./build_rmn.sh <jar masukan: AoW_2_GL_cc7.jar> [hasil.jar]
# Hanya mengompilasi src/rmn.java (stub MIDP di stubs/), menurunkan ke class v49 (tools/down49.py), dan MENGGANTI rmn.class di jar.
# Berkas lain tak disentuh (resource a, 0/s0, e.class hasil fixdm, crk/CCamp.class, cc/*). Untuk perubahan yang hanya di rmn.java.
set -e
IN=$(realpath "$1"); OUT=$(realpath -m "${2:-AoW_2_GL_cc8.jar}")
cd "$(dirname "$0")"
JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build && mkdir -p build/stubcls build/cls
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -d build/stubcls $(find stubs -name '*.java')
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -g:none -XDstringConcat=inline -cp "build/stubcls:$IN" -d build/cls src/rmn.java
python3 -I - "$IN" "$OUT" <<'PY'
import sys, zipfile
sys.path.insert(0, 'tools'); import down49
IN, OUT = sys.argv[1:3]
d = down49.downgrade(open('build/cls/rmn.class', 'rb').read()); down49.check(d)
with zipfile.ZipFile(IN) as zi, zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as zo:
    for it in zi.infolist(): zo.writestr(it, d if it.filename == 'rmn.class' else zi.read(it))
print('OK', OUT, 'rmn', len(d))
PY
