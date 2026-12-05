# Laporan: COOLDOWN di STATUS MODIFER (AoW2_GL_STATUS_EDITOR_v2.jar)

Status: **kode selesai, lolos verifikasi bytecode dan tes logika. Belum diuji di emulator/HP.**

## Permintaan (tafsiran final)
Training, Building, dan Research dijadikan **satu** fungsi bernama **COOLDOWN**, diletakkan di dalam **STATUS MODIFER**.
Tidak ada menu terpisah. Tidak ada cooldown senjata.

## Tampilan
STATUS MODIFER sekarang: PLAYER lalu DAMAGE, ARMOR, SPEED, **COOLDOWN**, RESET; garis; ENEMY lalu DAMAGE, ARMOR, SPEED, **COOLDOWN**, RESET.
Tombol sama (2/8 pindah, 4/6 +-1, 1/3 +-10, 5/OK pada RESET = reset sisi, 11 = kembali).

## Cara kerja COOLDOWN
Nilai 0..9, satu nilai per sisi. 0 = normal. N = tambahan N langkah progres tiap tick, jadi kecepatan (N+1)x (maks sekitar 10x), untuk ketiganya sekaligus:
| Fungsi | Fungsi game | Progres |
|---|---|---|
| Training unit | `h.p()` | `F[6565+id]` sampai durasi |
| Create Building | `h.o()` | HP `F[5454+id]` sampai HP maks |
| Research | `h.n()` (lab) | `F[6565+id]` sampai `F[6767+id]` |
Progres dibatasi sampai durasi / HP maks, jadi bar tidak melewati 100%. Penahan saat batas unit tercapai tetap berlaku (hook berada sebelum penahan). Mode instan lama dan faktor kesulitan tidak diubah.
PLAYER = sisi `a.fg`; ENEMY ikut nilai ENEMY.

## Perubahan di JAR
Hanya 2 berkas yang berbeda dari AoW2_GL_STATUS_EDITOR.jar: `h.class` (3 panggilan disisipkan: p, n, o) dan `sted.class`. Data `a` dan `e.class` TIDAK diubah (menu Pause tidak bertambah).
Simpanan RMS `aow2sted` kini 8 byte; save lama (6 byte) otomatis dibaca, COOLDOWN = 0.

## Verifikasi
- Patcher4: tiap titik hook terdeteksi tepat satu kali.
- `Ver.java -Xverify:all`: 41 kelas OK, 0 gagal (kegagalan sebelumnya hanya karena stub Form/TextField belum ada).
- Diff disassembly h.class terhadap jar tahap 5: hanya sisipan 3 panggilan.
- Tes logika T4 (jalan pada sted.class yang dikirim): 84 cek lolos (arah sisi, batas, tidak bocor ke SPEED/DAMAGE, migrasi save, tombol, render berbagai tinggi layar).

## Belum diuji / risiko
1. Emulator: kecepatan training/gedung/research, sisi ENEMY, bar progres.
2. Layar STATUS MODIFER 2 baris lebih panjang (13 baris); pada layar pendek ada scroll (diuji di logika render, belum dilihat langsung).
3. Interaksi dengan mode instan lama belum diuji.
4. Item lama tahap 5: difficulty Ultimate/Impossible, panel produksi belum diuji emulator.
