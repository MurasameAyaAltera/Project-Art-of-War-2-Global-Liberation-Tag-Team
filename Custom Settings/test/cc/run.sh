#!/bin/sh
# Uji headless Custom Campaign. Pakai: test/cc/run.sh <jar cc> [none]    (none = jar tanpa cc/, uji "NO CUSTOM CAMPAIGN")
# Jalankan sesudah ./build_cc.sh (butuh build/midp). Stub Canvas diberi probe di build/cc saja; jar tak berubah.
set -e
cd "$(dirname "$0")/../.."
JAR=$(realpath "$1"); WHAT=${2:-full}
rm -rf build/ccx && mkdir -p build/ccx/stub/javax/microedition/lcdui build/ccx/cls build/ccx/stubcls
python3 -I - <<'PY'
s = open("midp/javax/microedition/lcdui/Canvas.java").read()
s = s.replace("public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ paint(screen.getGraphics()); } }catch(Throwable t){t.printStackTrace();} }); }",
 "public static volatile java.util.function.Consumer<java.awt.image.BufferedImage> probe;\n"
 " public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ paint(screen.getGraphics()); java.util.function.Consumer<java.awt.image.BufferedImage> p=probe; if(p!=null)p.accept(screen.img); } }catch(Throwable t){t.printStackTrace();} }); }")
assert "probe" in s
open("build/ccx/stub/javax/microedition/lcdui/Canvas.java", "w").write(s)
PY
JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"
$JAVAC -nowarn -Xlint:-options -cp build/midp -d build/ccx/stubcls build/ccx/stub/javax/microedition/lcdui/Canvas.java
$JAVAC -nowarn -Xlint:-options -cp build/ccx/stubcls:build/midp:"$JAR" -d build/ccx/cls test/cc/CCFlow.java
mkdir -p out/shots
exec java -Djava.awt.headless=true -Dshots=out/shots -cp build/ccx/stubcls:build/midp:build/ccx/cls:"$JAR" CCFlow $WHAT
