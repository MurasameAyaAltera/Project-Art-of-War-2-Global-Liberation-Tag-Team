#!/bin/sh
# Stage 5 (save terpisah per menu). Pakai: ./build_save.sh <jar masukan: AoW_2_GL.jar (Stage 4)> [hasil.jar]
# 1. kompilasi src/rmn.java + src/crk/CCamp.java (stub MIDP di stubs/), turunkan ke class v49 (tools/down49.py)
# 2. tools/savesplit.py: patch e.class (nama store SAVE/LOAD lewat rmn.svn/ldn), 0/s0 id 40 -> "Random Map", ganti rmn + CCamp
# Berkas lain (resource a, cc/*, h.class, sted/sfx, aowtool/*) tidak disentuh. savesplit.py idempoten pada e.class.
set -e
IN=$(realpath "$1"); OUT=$(realpath -m "${2:-AoW_2_GL_SaveSplit.jar}")
cd "$(dirname "$0")"
JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build && mkdir -p build/stubcls build/cls
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -d build/stubcls $(find stubs -name '*.java')
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -g:none -XDstringConcat=inline -cp "build/stubcls:$IN" -d build/cls src/crk/CCamp.java src/rmn.java
python3 -I - <<'PY'
import sys; sys.path.insert(0, 'tools'); import down49
for n in ('rmn', 'crk/CCamp'):
    d = down49.downgrade(open('build/cls/%s.class' % n, 'rb').read()); down49.check(d)
    open('build/%s49.class' % n.replace('/', '_'), 'wb').write(d)
PY
python3 -I tools/savesplit.py "$IN" "$OUT" build/rmn49.class build/crk_CCamp49.class
