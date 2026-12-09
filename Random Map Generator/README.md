RANDOM MAP mod - Art of War 2: Global Confederation
====================================================
src/crk/RGen.java   Generator peta acak (seed -> file peta lengkap). Integer-only, CLDC 1.0 safe.
src/crk/Maps.java   Hook di game: daftarkan slot 15 "RANDOM MAP", acak ulang tiap masuk peta,
                    seed disimpan agar game yang di-save tetap di peta yang sama saat di-load.
tools/Patcher.java  Menyisipkan hook ke class game (aow2.startApp, e.e(int), e.b(byte), e.an()).
test/Test.java      Uji massal: format, objek, bit blokir, keterjangkauan, jarak pemain-musuh.
test/Dump.java      Tulis peta acak ke file .map (bisa dirender dengan MapRender dari editor).
stubs/              Stub javax.microedition untuk kompilasi saja (tidak masuk jar).
build.sh            ./build.sh Art_Of_War_2_-_Global_Confederation.jar output.jar

PERUBAHAN (HQ ungu + map lebih padat)
-------------------------------------
RGen.java:
 - placeHQ(): memasang Headquarters ungu pemain (kind 8, group byte 0x80) di sebelah Command Center, tepat setelah Command Center.
 - sk(i): bangunan merah yang di-flip (bit 7) dihitung sebagai bangunan pemain; dipakai di sidesApart() dan connected().
 - Konstanta WATER_/DIRT_/FOREST_/ROCK_ MIN/MAX dan TREE_SCATTER_DIV di atas class: atur kepadatan map di sini.
   (asli: 5-20 / 8-22 / 8-20 / 3-8 / 20; sekarang: 12-30 / 8-22 / 22-38 / 8-16 / 6)
Butuh e.class dengan patch penanda pemilik (OWNER_FLIP) di jar, kalau tidak HQ ungu dibaca sebagai musuh.
test/Test.java: klasifikasi musuh memakai enemy() yang memeriksa bit 7 (butuh aowtool dari editor; belum dijalankan).

TAHAP 5: BANGUNAN MUSUH TIPE PEMAIN (produksi AI)
-------------------------------------------------
RGen.java:
 - ENEMY_PLAYER_TYPES (default true): basis musuh memuat bangunan tipe pemain (kind 0..7, byte grup 128+grup) lewat ENEMY_FLIP_MIX
   {kind, bobot, maks per basis}: Generator, Infantry Center (maks 3), Vehicle Factory (maks 3), Battle Bunker, Missile Turret,
   Command Center / Tech Research / Spy Satellite (maks 1). Jumlah bangunan per grup TIDAK bertambah (mengambil sebagian jatah).
 - isEnemy()/sk()/ek()/isDefence(): klasifikasi sisi memahami bit 7 dua arah (merah+flag = pemain, tipe pemain+flag = musuh); dipakai
   sidesApart, connected, bbox (zona dasar/pertahanan/wilayah). placeHQ/placeSpawns hanya memakai Command Center pemain.
 - Listrik: tipe pemain pemakai listrik hanya dipasang bila basis masih punya listrik cukup (Power Plant 9 dan Generator berflag = 6 per unit).
   Opsi mati: perilaku dan keluaran sama persis dengan versi lama (300 seed dites).
tools/Patcher.java + tools/EnemyProd.java: memasang patch produksi AI ke h.class (dilewati bila sudah ada). Jar yang sudah memuat crk/RPost
 (jar rm3+/Green Build): hook aow2/e dan crk/Maps dilewati, hanya RGen diganti.
PENTING: di jar rm3+ peta acak di game = crk/RPost -> RGen.make -> aowtool.RandomGen.generate (menimpa bangunan musuh). Agar opsi tampil
 di game, RPost harus mengisi o.enemyPlayerTypes = RGen.ENEMY_PLAYER_TYPES dan aowtool/* harus dari editor Tahap 5 (lihat paket Setting RGen).
 Urutan build: (1) build.sh di folder ini, (2) build.sh paket Setting RGen dengan REUSE=1 pada hasil (1).
test/Test.java: klasifikasi bit 7 dua arah; cek format, jarak, keterjangkauan, listrik per grup, event op 20 untuk grup berproduksi.
