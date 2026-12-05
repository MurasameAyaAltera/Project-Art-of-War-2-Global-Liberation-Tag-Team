# HANDOVER_STATE - AoW2_GL STATUS MODIFER (+ COOLDOWN)
```text
[HANDOVER_STATE]
proyek     : AoW2_GL.jar - STATUS MODIFER (PLAYER/ENEMY: DAMAGE, ARMOR, SPEED, COOLDOWN, RESET per sisi).
koreksi    : User menegaskan: COOLDOWN = nama SATU fungsi untuk Training + Building + Research, di dalam STATUS MODIFER.
             BUKAN menu TIME MODIFER terpisah, BUKAN cooldown senjata. Versi TIME MODIFER (id 81) dan percobaan cooldown senjata DIBUANG.
tahap      : 6 selesai kode + verifikasi statis/logika. BELUM diuji emulator.
output_jar : AoW2_GL_STATUS_EDITOR_v2.jar dan AoW2_GL_Map_STATUS_EDITOR.jar (basis: AoW2_GL_Map.jar). Rantai bangun: lihat README.txt (Patcher -> patchdata.py -> PatchPanel -> Patcher4) dari jar asli tanpa patch.
sumber     : status_editor_sources_v3.zip (sted.java, Patcher4.java, mkstubs.py, Ver.java, T4.java, testapp/, README.txt).
sted v[8]  : 0..3 PLAYER dmg,armor,speed,cooldown ; 4..7 ENEMY. MAX {127,127,9,9,127,127,9,9}. RMS aow2sted 8 byte (rekaman 6 byte lama dimigrasi: P 0..2, E 4..6).
hook       : h.p() -> sted.tp(F,gF,dur) ; h.n() lab -> sted.tr(F,gF) ; h.o() konstruksi -> sted.tb(F,gF,r,s). Semua memakai sted.cn(id) = v[3] (sisi PLAYER) / v[7] (ENEMY). N = N langkah ekstra/tick, kecepatan (N+1)x, dibatasi durasi/HP maks.
tabel game : F=a.el ; id 1..50 sisi 0, 51..100 sisi 1 ; PLAYER=a.fg. Tidak diubah: zU/zV (instan), zd.prod (kesulitan).
catatan    : data `a` bZ buffer 5500 byte; e.class tidak disentuh di tahap 6.
belum      : uji emulator (training/gedung/research cepat? ENEMY ikut? bar <=100%? layar 13 baris), mode instan lama, difficulty Ultimate/Impossible, panel produksi.
alat       : javac=java -m jdk.compiler/com.sun.tools.javac.Main ; javap=java -m jdk.jdeps/com.sun.tools.javap.Main ; Patcher4 butuh --add-exports ASM (lihat README).
```
