#!/bin/sh
# Uji Stage 5: test/save/run.sh <jar>. RMS dalam memori (test/cc/rt), stub lcdui/midlet (stubs/), class jar diverifikasi (-Xverify:all).
set -e
cd "$(dirname "$0")/../.."
JAR=$(realpath "$1"); JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build/save && mkdir -p build/save/rt build/save/stub build/save/t
$JAVAC -nowarn -Xlint:-options -d build/save/rt $(find test/cc/rt -name '*.java')
$JAVAC -nowarn -Xlint:-options -d build/save/stub $(find stubs -name '*.java' ! -path '*rms*')
$JAVAC -nowarn -Xlint:-options -XDignore.symbol.file -cp build/save/rt:build/save/stub:"$JAR" -d build/save/t test/save/SaveTest.java
exec java -Xverify:all -cp build/save/rt:build/save/stub:build/save/t:"$JAR" SaveTest
