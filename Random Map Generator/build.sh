#!/bin/bash
# Usage: ./build.sh <Art_Of_War_2_-_Global_Confederation.jar> <output.jar>
# Needs a JDK 17+ (javac + jdk.internal ASM). Compiles RGen/Maps, patches the game classes, writes the new jar.
# Jar stok (belum ada crk/RPost): pasang hook Maps + RGen + patch produksi AI h.class.
# Jar rm3+ (sudah ada crk/RPost, mis. Green Build): hanya RGen diganti, h.class dipatch bila belum.
set -e
IN="$1"; OUT="$2"
export JAVA_TOOL_OPTIONS="-XX:+IgnoreUnrecognizedVMOptions"
JC() { java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }
X="--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"
rm -rf build && mkdir -p build/gen build/tools build/orig
(cd build/orig && unzip -oq "../../$IN" 2>/dev/null || unzip -oq "$IN")
JC -nowarn -source 8 -target 8 -cp build/orig:stubs -sourcepath stubs -d build/gen src/crk/Maps.java src/crk/RGen.java
JC $X -nowarn -d build/tools tools/Patcher.java tools/EnemyProd.java
java $X -cp build/tools Patcher "$IN" build/gen "$OUT"
