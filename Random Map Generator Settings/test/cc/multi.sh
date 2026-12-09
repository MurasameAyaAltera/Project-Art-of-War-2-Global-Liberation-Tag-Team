#!/bin/sh
# Uji multi campaign: test/cc/multi.sh <jar multi> [bad]. Sama dengan unit.sh tetapi menjalankan CCMulti.
set -e
cd "$(dirname "$0")/../.."
JAR=$(realpath "$1"); JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
rm -rf build/unit && mkdir -p build/unit/rt build/unit/t
$JAVAC -nowarn -Xlint:-options -d build/unit/rt $(find test/cc/rt -name '*.java')
$JAVAC -nowarn -Xlint:-options -cp build/unit/rt:"$JAR" -d build/unit/t test/cc/CCMulti.java
exec java -Xverify:all -cp build/unit/rt:build/unit/t:"$JAR" CCMulti $2
