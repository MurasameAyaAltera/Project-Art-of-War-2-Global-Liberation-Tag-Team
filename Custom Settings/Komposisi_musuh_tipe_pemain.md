# Komposisi bangunan musuh tipe pemain (Random Generate)

## Aturan yang diterapkan (berlaku untuk seluruh sisi musuh, bukan per base)
| Aturan | Implementasi |
|---|---|
| Infantry Center musuh (102) = Barracks (10) | pasangan, selalu sama (sisi musuh) |
| Vehicle Factory musuh (103) = Factory (11) | pasangan, selalu sama |
| Battle Bunker musuh (105) = Bunker (13) | pasangan, selalu sama |
| Missile Turret musuh (107) = Tower (14) | pasangan, selalu sama |
| Command Center (100) dan Tech Research (104) | selalu ada, minimal 1 |
| Satellite (106) | acak (boleh muncul atau tidak) |
| Generator musuh (101) : Power Plant (9) | 40 : 60 |

Listrik tetap dijaga: konsumen tidak melebihi daya pembangkit.

## Cara kerja
- `planEnemyBases`: merencanakan seluruh sisi musuh sekaligus, lalu membagi ke base berdasarkan porsi.
- `plantPick` menjaga rasio 40:60 saat `fixPower` menambah pembangkit.
- `reconcileEnemy` menyamakan pasangan (membuang kelebihan yang baru ditaruh) dan mencoba ulang tipe 0/4 bila hilang.
- Bila jumlah bangunan < 8, pakai komposisi lama (aturan tidak bisa dipenuhi di ruang sekecil itu).

## Verifikasi
- 900 peta (15 peta stok x 60 seed, jumlah bangunan 8-50): 0 gagal untuk pasangan, tipe 0/4, dan listrik.
- Rasio Generator : Power Plant = 3575 : 5360 (40,0 %).
- Opsi tipe pemain mati: output identik byte-per-byte dengan JAR Tahap 5.
- Hanya `aowtool/RandomGen*.class` yang berubah di JAR. Entri lain identik.

## Berkas yang berubah
- `aowtool/RandomGen.java` (source editor; salinan ada di outputs)
- `aowtool/RandomGen.class`, `RandomGen$1..$8.class`, `RandomGen$Base.class`, `RandomGen$Options.class`, `RandomGen$Theme.class` di JAR

## Catatan / belum diuji
- Belum diuji di emulator atau APK; sudah teruji aman. 
- Tipe 4 Tech Research berflag musuh tidak berfungsi. Sudah diperbaiki. 
- Penempatan ulang tipe 0/4 bisa gagal di peta yang sangat sempit; dalam uji tidak terjadi lagi.
- Komposisi acak pada RGen (crk) tetap ada, tetapi ditimpa oleh `RandomGen.generate` (replaceBuildings) seperti sebelumnya.
