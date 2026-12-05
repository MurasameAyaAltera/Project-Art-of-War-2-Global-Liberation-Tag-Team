Build ulang STATUS MODIFER lengkap (DAMAGE, ARMOR, SPEED, COOLDOWN) - SATU zip ini cukup (v1 dan v2 tidak diperlukan).
Dasar: JAR ASLI TANPA patch (contoh: AoW2_GL_Map.jar), diekstrak ke folder jar/.
Urutan ini sudah dicoba pada AoW2_GL_Map.jar dan menghasilkan kelas yang identik dengan AoW2_GL_STATUS_EDITOR_v2.jar.

0. Alat: javac = java -m jdk.compiler/com.sun.tools.javac.Main (+ -Xlint:-options) ; ASM internal JDK:
   EX="--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED"
1. Stub: python3 mkstubs.py ; find stubs -name '*.java' > stubs.txt ; javac -source 8 -target 8 -d stubcls @stubs.txt
   javac -source 8 -target 8 -cp stubcls -d stubappcls stubapp/*.java
2. javac -source 8 -target 8 -cp stubcls:stubappcls:jar -d out sted.java
   javac $EX -d out Patcher.java PatchPanel.java Patcher4.java
3. java $EX -cp out Patcher jar p1 out/sted.class          -> p1/{h,e,rmn,sfx,sted}.class   (damage/armor/speed, menu, tombol)
   python3 patchdata.py jar/a p1/a                          -> p1/a                          (baris menu Pause)
   java $EX -cp out PatchPanel p1 p2 out/sted.class         -> p2/{e,sted}.class             (angka di panel info unit)
   java $EX -cp out Patcher4 p1 p3 out/sted.class           -> p3/{h,sted}.class             (COOLDOWN: training/building/research)
4. Rakit jar: salin entri jar asli; ganti a (p1/a), e.class (p2/e.class), h.class (p3/h.class), rmn.class dan sfx.class (p1), tambah sted.class (p3).
5. Verifikasi: Ver.java (java -Xverify:all -cp vercls:stubcls Ver hasil.jar) ; tes logika: T4.java + testapp/ (kelas uji a,d,e) ->
   java -Xverify:all -cp tcls:<jar terekstrak>:stubcls T4
Catatan: Patcher/patchdata/PatchPanel berhenti dengan pesan CHECK FAILED bila jar dasar berbeda dari yang dikenali.
