#!/bin/sh
# Pakai: ./build.sh <AoW2_GL_Final_v4.jar> [hasil.jar]   (REUSE=1 bila masukan sudah jar rm3)
set -e
cd "$(dirname "$0")"
IN=$(realpath "$1"); OUT=${2:-AoW2_GL_Final_v4_rm3.jar}
rm -rf build && mkdir -p build/midp build/cls
python3 -I tools/gen_midp.py
JV="--release 8"; javac -version >/dev/null 2>&1 && ! javac --release 8 -version >/dev/null 2>&1 && JV="-source 8 -target 8"   # fallback bila --release tak ada
javac -nowarn -Xlint:-options $JV -d build/midp $(find midp -name '*.java')
javac -nowarn -Xlint:-options $JV -g:none -XDstringConcat=inline -cp "build/midp:res:$IN" -d build/cls src/rmn.java src/crk/RSet.java src/crk/RPost.java
python3 -I tools/patch.py ${REUSE:+--reuse-patched} "$IN" build/cls "$OUT"
# Opsional: validasi seperti converter JL-Mod Plus (ASM). Pakai: ASM_JAR=/path/asm-9.x.jar ./build.sh ...
if [ -n "$ASM_JAR" ]; then
  mkdir -p build/chk && javac -nowarn -cp "$ASM_JAR" -d build/chk tools/AsmCheck.java
  java -cp "$ASM_JAR:build/chk" AsmCheck "$OUT"
fi
