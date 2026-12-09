#!/bin/sh
# Pakai: ./build_cc.sh <jar masukan> [hasil.jar] [direktori data berisi cc/]
# Jar masukan = jar yang sudah ber-hook RECORD (AoW_2_GL.jar / ForestFix10) ATAU hasil build_cc sebelumnya (AoW_2_GL_cc.jar; pubflag idempoten,
# cc/* dan crk/CCamp.class lama diganti). Tanpa argumen ke-3 data uji dibuat oleh tools/mkcc.py.
# Hasil: hasil.jar + out/rmn.class, out/crk/CCamp.class, out/e.class (3 class siap bundel untuk Map Editor).
# Butuh: java (JDK 21 dengan modul jdk.compiler) dan python3. JANGAN jalankan hookh.py / build.sh / build_rm.sh pada jar hasil.
# Stage 2B: kompilasi memakai stubs/ (stub MIDP hanya-kompilasi, ikut di zip). tools/gen_midp.py + midp/ (runtime stub uji headless) TIDAK ikut zip Stage 2A.
set -e
IN=$(realpath "$1"); OUT=$(realpath -m "${2:-AoW_2_GL_cc.jar}")
cd "$(dirname "$0")"
JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build && mkdir -p build/stubcls build/cls build/pub build/v49/crk out/crk
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -d build/stubcls $(find stubs -name '*.java')
python3 -I -c "import zipfile,sys; open('build/e_orig.class','wb').write(zipfile.ZipFile(sys.argv[1]).read('e.class'))" "$IN"
PUBFLAG_EXTRA="j()V,aj()V,ao()V" python3 -I tools/pubflag.py build/e_orig.class build/pub/e.class
$JAVAC -nowarn -Xlint:-options -source 8 -target 8 -g:none -XDstringConcat=inline -cp "build/stubcls:build/pub:$IN" -d build/cls src/crk/CCamp.java src/rmn.java
if [ -n "$3" ]; then CCD=$(realpath "$3"); else CCD=build/ccdata; rm -rf $CCD; python3 -I tools/mkcc.py "$IN" $CCD; fi
python3 -I tools/mkjar3.py "$IN" build/cls/rmn.class build/cls/crk/CCamp.class build/pub/e.class "$OUT" "$CCD"
# class v49 hasil downgrade untuk dibundel (ekstrak dari jar hasil)
python3 -I -c "
import zipfile,sys
z=zipfile.ZipFile(sys.argv[1])
for n in ('rmn.class','crk/CCamp.class','e.class'): open('out/'+n,'wb').write(z.read(n))" "$OUT"
echo "Selesai: $OUT"
