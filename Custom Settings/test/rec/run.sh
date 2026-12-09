#!/bin/sh
# Uji Record: test/rec/run.sh <jar>. RMS dalam memori (test/cc/rt), stub lcdui/midlet (stubs/), class jar diverifikasi (-Xverify:all).
set -e
cd "$(dirname "$0")/../.."
JAR=$(realpath "$1"); JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build/rec && mkdir -p build/rec/rt build/rec/stub build/rec/t
$JAVAC -nowarn -Xlint:-options -d build/rec/rt $(find test/cc/rt -name '*.java')
$JAVAC -nowarn -Xlint:-options -d build/rec/stub $(find stubs -name '*.java' ! -path '*rms*')
$JAVAC -nowarn -Xlint:-options -XDignore.symbol.file -cp build/rec/rt:build/rec/stub:"$JAR" -d build/rec/t test/rec/RecTest.java
exec java -Xverify:all -cp build/rec/rt:build/rec/stub:build/rec/t:"$JAR" RecTest
