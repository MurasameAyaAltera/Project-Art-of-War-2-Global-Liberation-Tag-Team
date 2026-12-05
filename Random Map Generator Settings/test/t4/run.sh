#!/bin/sh
# Uji T4 headless (kedip START / MAP SETTINGS + jalur tepi). Pakai: test/t4/run.sh <jar rm3> [measure|edge]
# Jalankan sesudah ./build.sh (butuh build/midp). Stub Canvas diberi probe di build/t4 saja; jar tak berubah.
set -e
cd "$(dirname "$0")/../.."
JAR=$(realpath "$1"); WHAT=${2:-edge}
rm -rf build/t4 && mkdir -p build/t4/stub/javax/microedition/lcdui build/t4/cls
python3 -I - <<'PY'
s = open("midp/javax/microedition/lcdui/Canvas.java").read()
s = s.replace("public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ paint(screen.getGraphics()); } }catch(Throwable t){t.printStackTrace();} }); }",
 "public static volatile java.util.function.Consumer<java.awt.image.BufferedImage> probe; public static volatile java.util.function.Consumer<Canvas> pre;\n"
 " public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ java.util.function.Consumer<Canvas> q=pre; if(q!=null)q.accept(this); paint(screen.getGraphics()); java.util.function.Consumer<java.awt.image.BufferedImage> p=probe; if(p!=null)p.accept(screen.img); } }catch(Throwable t){t.printStackTrace();} }); }")
assert "probe" in s
open("build/t4/stub/javax/microedition/lcdui/Canvas.java", "w").write(s)
PY
javac -nowarn -Xlint:-options -cp build/midp -d build/t4/stubcls build/t4/stub/javax/microedition/lcdui/Canvas.java
case $WHAT in measure) C=Measure ;; *) C=Edge ;; esac
javac -nowarn -cp build/t4/stubcls:build/midp:"$JAR" -d build/t4/cls test/t4/$C.java
exec java -Djava.awt.headless=true -cp build/t4/stubcls:build/midp:build/t4/cls:"$JAR" $C
