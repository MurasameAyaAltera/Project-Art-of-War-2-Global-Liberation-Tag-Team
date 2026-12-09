# Laporan: Layout Forest pada Random Generator (AoW 2 GL)

Tanggal: 2026-12-07 (diperbarui: v3 hutan + ukuran peta mengikuti jumlah bangunan + menu RANDOM MAP di CUSTOM GAME + sorotan mengikuti teks + menu RECORD)

## Keluhan terakhir
Setelah ForestFix pertama: pohon tebal hanya di pinggir, jalan/area kosong terlalu lebar, tidak seperti peta referensi (gambar 3, 4, 5).

## Penyebab
- Zona basis lama (bangunan musuh yang toh diganti, ditambah margin dan zona tembok) dilarang ditanami, sehingga hutan hanya muat di tepi dan tengah.
- Pohon dibuat dari noise berambang batas, jadi terbentuk beberapa massa besar di tepi dan padang kosong lebar di antaranya.
- Jarak bersih di sekitar bangunan (3-6 sel) dan jalan terlalu besar.

## Perubahan (hanya `planWoods` di `RandomGen.java`)
1. Pohon = banyak rumpun sedang (kira-kira 7-9 sel lebar), disebar merata dengan "best-candidate sampling" (rumpun baru ditaruh di titik terjauh dari rumpun lain). Jarak antar rumpun mulai renggang (celah 2-3 sel), lalu dirapatkan bila kerapatan yang diminta belum tercapai.
2. Kerapatan target = `0.26 + forest * 0.0075` dari tanah yang boleh ditanami (slider 45 -> 60%, 60 -> 71%, 75 -> 82%; sebagian kembali terbuka karena jalan setapak dan glade).
3. Area bersih di sekitar bangunan dipersempit menjadi 2-4 sel; sisi jalan 1.4 sel.
4. Bekas basis musuh lama boleh ditanami (bangunannya diganti dan objek di bawah bangunan baru dibuang otomatis). Di dalam persegi basis musuh rumpunnya lebih jarang (faktor 0.88). Bangunan pemain, zona tembok, titik skrip, dan titik route tetap bersih.
5. Meadow dikecilkan (jari-jari 4-6.5 dari 5-8).
6. Jalan setapak, glade, saluran di massa besar, dan batu tetap dari kode sebelumnya.
7. Baris debug (`DBG`) sudah dibuang.

## Hasil uji
- 250 peta dibangkitkan (map 1, 4, 5, 7, 8, 12, 15, 19, 22, 30 x 25 seed): 0 error.
- Ukuran file peta terbesar 17.516 byte (map12 seed 9), batas 19.900.
- Jumlah bangunan musuh selalu terpenuhi; semua bangunan musuh terjangkau dari titik awal pemain (BFS 8 arah).
- Render dibandingkan dengan gambar 3: rumpun tersebar di seluruh peta dengan celah sempit berkelok.
- Jar baru: hanya `aowtool/RandomGen.class` yang berbeda dari ForestFix sebelumnya. BELUM diuji di game atau emulator.

## Keterbatasan yang diketahui
- Peta 40x40 (map1) masih agak jarang, karena basisnya memakan hampir seluruh peta.
- Bagian bawah peta (barisan basis musuh) sengaja tetap cukup terbuka agar bangunan baru muat.
- Rumput berbintik biru di gambar referensi belum bisa ditiru (butuh tile khusus).

## Pembaruan 2 (v3): hutan terlalu tebal dan jalan tertutup
Keluhan: masih banyak area pohon sangat tebal (layar penuh pohon) dan ada jalan yang tertutup.
- Kerapatan target diturunkan: `want = 0.18 + o.forest * 0.0072`.
- Massa pohon dibatasi sekitar 5 sel tebal: bagian dalam (jarak dari tanah kosong >= 2.4 + 1.2*noise sel) dibuka, tepinya bergerigi.
- Jaminan keterhubungan: setelah pohon dan batu ditempatkan, area terbuka selebar >= 3 sel (blok 3x3 bebas pohon/batu/air) dihitung; setiap bagian >= 6 sel yang terpisah dari yang terbesar disambung dengan jalan setapak 3 sel lewat pohon (sampai 6 putaran).
- Uji: 250 peta (10 ukuran x 25 seed): 0 error; bangunan musuh terjangkau; tanah kosong tak terjangkau < 3%; ukuran file maksimum 17.298 byte.

## Pembaruan 3: ukuran peta mengikuti jumlah bangunan musuh (setting BUILD)
Permintaan: ukuran peta minimal 40, maksimal 100, menyesuaikan jumlah bangunan agar tidak terlalu luas/sempit.
- `crk/RGen.java`: field baru `public static int wantBuildings` (0 = AUTO, ukuran acak seperti dulu). Bila > 0: luas = 200 x jumlah bangunan (dibatasi 8..50), bentuk diacak dari faktor {0.75, 0.87, 1.0, 1.15, 1.33}, tiap sisi dibulatkan ke 10 dan dibatasi 40..cap (cap tetap turun pada percobaan ulang: 70 lalu 50).
- `crk/RPost.java`: sebelum `RGen.make`, mengisi `RGen.wantBuildings` dari `RSet.snap[BUILD]` (AUTO -> 0).
- Hasil uji lewat `RPost.make` (12 seed per nilai, layout Forest): BUILD 4-8 -> 40x50/50x40; 15 -> 50-60; 25 -> 60-80; 35 -> 70-100; 50 -> 90x100/100x100. Jumlah bangunan selalu sama dengan setting; tidak ada peta > 19.900 byte.
- Map Editor tidak berubah (editor memakai peta yang ada, tanpa ubah ukuran).

## Pembaruan 4: RANDOM MAP dipindah ke menu NEW GAME (Custom Game)
Permintaan: menu RANDOM MAP dipindah dari daftar SELECT MAP ke menu Custom Game, di bawah SELECT MAP.

### Hasil analisis
- Alur layar (`e.di`): 0 = menu utama; **6 = NEW GAME** (SELECT / LOAD / DELETE MAP); **7 = daftar SELECT MAP**; 10 = memuat peta; 44 = pesan "tak ada peta" (tabel slot kosong); 57 = daftar DELETE MAP; 61 = LOAD MAP (internet).
- NEW GAME hanya mengenal 3 item. Definisinya ada di tabel data `a` di dalam jar (indeks string 14, 13, 40 = Select Map, Load Map, Delete Map; teks ada di `0/s0`) dan kode pilihan di `e.class`. Menambah item ke-4 lewat tabel itu berisiko tinggi (jumlah item, offset, aksi per kursor), jadi tidak dipakai.
- RANDOM MAP bukan item khusus: ia **slot 0** di tabel slot game (`e.I`, `short[100]`, nilai 16; nama di `e.J`). Daftar SELECT MAP dan DELETE MAP dibangun dari slot yang `I[n] >= 0`. Pilihan OK di daftar menghitung `u = indeks slot + 7`, sehingga RANDOM MAP = `u == 7` (dasar `rmn.gate`).
- Di `e.G()` untuk `di == 7`: bila `bp <= min(t, ah[ai[132]+C])` maka `u = bp`; bila tidak, `u` = slot valid ke-(`bp - min`) + 7. Pada daftar normal `t = -1`, jadi `bp = 0` = slot valid pertama.
- Uji di harness: mengosongkan `I[0]` membuat daftar hanya berisi slot lain, dan OK memilih peta yang benar (mis. slot 2 menghasilkan `u = 9`).

### Perubahan (hanya `rmn.java`, kelas `rmn.class`)
1. **NEW GAME digambar ulang** oleh `rmn.pt` bila `di == 6` dan mode OFF: latar dan sorotan dari panel SELECT MAP yang sama, judul "NEW GAME", 4 item (SELECT MAP, RANDOM MAP, LOAD MAP, DELETE MAP). Konstanta `NG_TOP = 144` (atas sorotan item 0), jarak `PITCH = 14`. `panel()` kini menerima y sorotan langsung.
2. **Tombol di NEW GAME** (`rmn.newGame`): atas/bawah (k = 2/8) digeser sendiri, melingkar 4 item, tidak diteruskan ke game. OK: SELECT/LOAD/DELETE menyamakan `e.bp` game (0/1/2) lalu OK diteruskan; RANDOM MAP membuka kotak START/SETTINGS (mode MAIN). Kursor `nsel` direset ke 0 saat kembali ke menu utama.
3. **START dari NEW GAME**: `restore()` slot 0, `e.di = 7`, `e.bp = min(t, ah[ai[132]+C]) + 1`, `e.u = 0`, lalu OK diteruskan; `e.G()` menghitung `u = 7`, `gate()` meloloskan seperti alur lama. Back dari kotak kembali ke NEW GAME dengan kursor tetap di RANDOM MAP.
4. **Random disembunyikan dari daftar**: `hide()` mengisi `I[0] = -1` (nilai asli disimpan di `orig`) saat `di == 6` atau `7` dan mode OFF, juga tepat sebelum tombol OK diteruskan; `restore()` dipanggil saat `di == 0` dan sebelum START random. Jalur DELETE MAP ikut menyembunyikan Random Map.
5. **Bug yang ditemukan dan diperbaiki**: `CV.A` (objek `e`) masih `null` di awal start game, sehingga `rmn.ky/pt` melempar NullPointerException. Sekarang ada `game()` dan pengaman `m.A == null`.
6. Jalur lama (RANDOM MAP di daftar SELECT MAP via `gate`) tetap utuh, hanya tak terpakai selama slot 0 tersembunyi.

### Hasil uji (headless, `Flow.java` + `Edge.java` lama)
- `Flow`: LULUS semua: NEW GAME `di = 6`, kursor melingkar 4 item, game tidak ikut bergerak; OK Random membuka kotak; Back kembali dengan kursor tetap; SETTINGS terbuka; SELECT MAP `di = 7` dengan daftar tanpa Random; DELETE menyamakan `bp = 2`; LOAD `di = 61`; START Random berakhir di `di = 10`, `u = 7`, kotak hilang, `I[0] = 16` dipulihkan.
- `Edge` (uji lama kotak RANDOM MAP): SEMUA LULUS.
- Jar baru: hanya `rmn.class` yang berbeda dari ForestFix4.
- **BELUM diuji di game atau emulator sungguhan.** Harness tidak menggambar teks font game (tangkapan layar hanya latar dan sorotan), jadi teks item NEW GAME belum pernah terlihat; hanya geometri sorotan yang dicek.

### Risiko yang diketahui
- Letak vertikal teks/sorotan (`NG_TOP = 144`) dihitung dari panel SELECT MAP; belum dilihat dengan teks asli. Bila terlalu atas/bawah, ubah `NG_TOP` (item ke-4 berakhir di y = 205; tepi bawah isi panel sekitar y = 213).
- Mengatur `e.di`, `e.bp`, `e.u` dari thread tombol dipakai untuk START random; alur yang sama dengan uji lama (`Edge.force`) lulus, tetapi belum dicoba di perangkat nyata.
- Bila game menyimpan tabel slot saat slot 0 tersembunyi (mis. sesudah menghapus peta), slot 0 tersimpan kosong; `Maps.install` memasangnya kembali saat game dibuka lagi.
- Tombol selain atas/bawah/OK di NEW GAME diteruskan apa adanya ke game.

## Pembaruan 5: sorotan menu mengikuti lebar teks
Keluhan: kotak seleksi putih sama panjang untuk semua item, tidak mengikuti panjang teks.

- Penyebab: `panel()` memakai lebar tetap `HW = 92` (hasil hitung dari teks SETTINGS 68 + 24) untuk semua item.
- Perbaikan: `panel(g, hy, tw)` kini menerima lebar teks; lebar sorotan = `tw + PAD` (PAD = 24, rumus panel bawaan). Sorotan digambar dari tengah x = 120.
- Lebar teks diukur dari tangkapan layar game asli (piksel putih per baris): SELECT MAP 86, RANDOM MAP 88, LOAD MAP 70, DELETE MAP 85. START 44 (perkiraan dari lebar huruf), SETTINGS 68 (dari kode lama). Dipakai konstanta `NG_W[]`, `W_START`, `W_SETTINGS`.
- Hasil ukur di tangkapan layar uji: lebar sorotan terlihat SELECT MAP 106, RANDOM MAP 108 (teks + sekitar 20).

## Pembaruan 6: menu RECORD, hapus LOAD MAP dan DELETE MAP, judul CUSTOM GAME

### Permintaan
- Menu RECORD di bawah RANDOM MAP: ENEMY KILL (total musuh dikalahkan), DESTROYING (total bangunan musuh dihancurkan), PLAY TIME (total waktu bermain).
- Hapus menu LOAD MAP dan DELETE MAP.
- Judul layar diganti dari NEW GAME menjadi CUSTOM GAME.
- Tiga item diseimbangkan atas-bawah seperti aslinya.

### Hasil analisis (cara menghitung)
- Kelas `h` = mesin pertempuran. Dua regu per 50 slot: unit `1..100` (regu = `(i-1)/50`), bangunan `1..100` sama. `a.fg` = regu pemain (dipakai game sendiri untuk `gy` dan `e.bl[9]`).
- Hanya ada SATU tempat yang mengisi health = -1:
  - unit: `h.a(BII)V`, offset 67-73 (`F[1616+i] = -1`), dijaga `F[1616+i] <= 0 -> return` di awal, jadi jalan sekali per unit;
  - bangunan: `h.a(BI)V`, offset 59-65 (`F[5454+i] = -1`), dijaga `(F[5454+i]+1)&255 > 1` di awal, jadi sekali per bangunan.
  Lokasi lain yang menyentuh array itu hanya mengosongkan (0) atau membaca.
- `h.b()V` = tick pertempuran per frame (dipanggil dari kelas `a`).
- Kelas `k` (suara) dan `zd` (pengubah kesulitan) tidak dipakai untuk penghitungan.

### Perubahan
1. **`hookh.py`** (baru): menyisipkan panggilan ke `rmn` di `h.class` (v45) dengan relokasi cabang, switch, dan exception table. Panjang sisipan kelipatan 4 supaya padding switch tetap. Tiga hook:
   - `h.a(BII)V` pc 74: `rmn.ku(Lh;I)V` (unit mati)
   - `h.a(BI)V` pc 66: `rmn.kb(Lh;I)V` (bangunan hancur)
   - `h.b()V` pc 0: `rmn.tk()V` (tick pertempuran)
   Diverifikasi: selisih disassembly dengan aslinya hanya berisi sisipan; semua target cabang tetap menunjuk instruksi yang sama; metode yang dipatch tak punya switch atau exception table.
2. **`rmn.java`**:
   - `ku/kb`: hitung bila `(i-1)/50 != h.a.fg` (regu lawan pemain). `tk`: tambah selisih waktu antar tick; selisih >= 3 detik (pause, jeda aplikasi) tidak dihitung.
   - Penyimpanan RMS `aow2rec`: 24 byte (3 long: kills, blds, playMs). Disimpan tiap 20 detik bermain bila ada perubahan, dan saat kembali ke menu utama (`di == 0`).
   - Mode baru `REC` (4): layar RECORD digambar di atas panel yang sama (tanpa sorotan). Baris label di atas, nilai di bawah, pitch 28 px, mulai y 130 (`REC_TOP`, `REC_PITCH`). Waktu ditulis `12H 05M 33S` (tanpa tanda baca). OK atau Back menutup; tombol lain diabaikan.
   - NEW GAME jadi 3 item: SELECT MAP, RANDOM MAP, RECORD (kursor melingkar `% 3`). Item LOAD MAP dan DELETE MAP tidak lagi digambar dan tidak bisa dipilih. SELECT MAP meneruskan OK dengan `e.bp = 0`.
   - Judul diganti "CUSTOM GAME".
   - `NG_TOP` = 144 (sebelumnya 155 terlalu rendah: jarak ke garis judul 38 px, ke tepi bawah 18 px; kini sekitar 21 dan 22).
3. **`mkjar2.py`**: seperti `mkjar.py`, ditambah argumen ke-4 (`h.class` baru) yang menggantikan `h.class` di jar.

### Hasil uji (headless, `Flow.java` versi baru)
- Menu: 3 item melingkar, kursor tidak menggerakkan game, kotak START/SETTINGS, SETTINGS, Back, layar RECORD (OK/Back menutup, atas/bawah diabaikan), SELECT MAP tanpa Random, START random sampai `di = 10` dan `I[0]` dipulihkan: LULUS.
- Hook: waktu bermain naik ~1100 ms untuk 12 tick x 100 ms; jeda 3,5 detik tidak dihitung; unit/bangunan musuh +1; unit/bangunan pemain tidak dihitung; tidak dihitung dua kali; isi RMS 24 byte dan nilai cocok: LULUS. SEMUA LULUS.
- Jar: hanya `rmn.class` dan `h.class` yang berbeda dari ForestFix5. Pembaruan 5 dan seterusnya dikonfirmasi pengguna: posisi menu "pas" di game (lihat tangkapan layar).

### Keterbatasan dan risiko
- Pertempuran penuh tidak berjalan di harness (RMS stub kosong); hook diuji dengan memanggil `h.a(...)` dan `h.b()` lewat refleksi. Hitungan dalam permainan nyata (mis. apakah tembok, unit yang mati karena sebab lain, atau mode kampanye terhitung wajar) belum diamati.
- Tembok dihitung sebagai bangunan musuh. Bila tidak ingin, filter berdasarkan tipe bangunan di `rmn.kb` (tipe di `F[5656+i]`).
- Lebar teks RECORD (52) hanya perkiraan; layar RECORD (posisi dan teks nilai) belum dilihat pengguna.
- Total mulai dari 0 pada jar ini. Bila game ditutup paksa saat bertempur, maksimal 20 detik terakhir tak tersimpan.
- Menghapus LOAD MAP berarti layar internet (`di = 61`) tak bisa dibuka dari menu ini; DELETE MAP berarti peta tak bisa dihapus dari menu.

## Pembaruan 7: Back di layar DIFFICULTY (Random Map)
Keluhan (dari video): memilih START di RANDOM MAP lalu menekan Back di layar DIFFICULTY malah kembali ke daftar SELECT MAP.
- Penyebab: layar DIFFICULTY adalah `di = 10`; Back-nya bawaan game kembali ke `di = 7` (daftar peta), karena START dari NEW GAME meniru pilihan di daftar itu.
- Perbaikan (`rmn.java`): bendera `rnd` dipasang saat START dari NEW GAME. Bila `rnd` aktif, `di == 10`, dan tombol Back (k = 11), `ky` mengarahkan ke kotak RANDOM MAP: slot Random disembunyikan lagi, `e.di = 6`, `e.bp = 0`, `nsel = 1`, mode MAIN. `rnd` dihapus saat kembali ke menu utama (`di == 0`).
- Peta biasa (SELECT MAP -> peta -> DIFFICULTY -> Back) tetap bawaan game (kembali ke daftar).
- Uji `Flow`: Back dari DIFFICULTY random kembali ke kotak (di=6, mode 1, kursor 1), Back lagi ke CUSTOM GAME, START ulang kembali ke DIFFICULTY; peta biasa tidak terpengaruh. SEMUA LULUS. Jar: `AoW_2_GL_ForestFix10.jar` (hanya `rmn.class` yang berbeda dari ForestFix9).

---

## [HANDOVER_STATE] (lama, era ForestFix10; yang terbaru di bagian paling bawah)

**Status:** Kode dan uji di komputer selesai. Tata letak menu CUSTOM GAME sudah dikonfirmasi pas oleh pengguna di game. Layar RECORD dan penghitungan dalam pertempuran nyata BELUM dicoba.

**Berkas hasil**
- `AoW_2_GL_ForestFix10.jar` - jar terbaru: hutan v3 + ukuran peta mengikuti BUILD + menu CUSTOM GAME (SELECT MAP, RANDOM MAP, RECORD) + sorotan mengikuti teks. Berbeda dari ForestFix5: `rmn.class` dan `h.class`.
- `rmn.java` - sumber `rmn` (paket Setting RGen, `src/rmn.java`).
- `hookh.py` - menyisipkan hook ke `h.class` (jalankan pada `h.class` ASLI dari ForestFix5/4: `python3 -I hookh.py <h.class asli> <h.class baru>`; JANGAN pada h.class yang sudah dipatch, karena hook akan dobel).
- `mkjar2.py` - merakit jar: `python3 -I mkjar2.py <jar masukan> <rmn.class> <jar hasil> [h.class baru]` (butuh `tools/patch.py` paket Setting di `/home/claude/w/src/tools/patch.py`).
- `Flow.java` - uji alur menu dan hook (versi baru, 3 item).
- Sumber lain tidak berubah: `RandomGen.java`, `RGen.java`, `RPost.java`, `EditorActivity.java`.

**Cara membangun ulang**
1. `javac` dan `javap` lewat modul JDK: `java -m jdk.compiler/com.sun.tools.javac.Main`, `java -m jdk.jdeps/com.sun.tools.javap.Main`; pakai `-source 8 -target 8`.
2. Stub MIDP: di `setting/src` jalankan `python3 -I tools/gen_midp.py`, kompilasi `midp/` ke `build/midp`.
3. `javac -nowarn -Xlint:-options -source 8 -target 8 -g:none -XDstringConcat=inline -cp build/midp:res:<ForestFix5.jar> -d build/cls src/rmn.java`.
4. `python3 -I hookh.py <h.class dari ForestFix5.jar> h_new.class`.
5. `python3 -I mkjar2.py <ForestFix5.jar> build/cls/rmn.class AoW_2_GL_ForestFix10.jar h_new.class`.
- **JANGAN** memakai `build.sh` atau `tools/patch.py --reuse-patched` paket Setting (menimpa `aowtool/*` dengan versi lama, hutan v3 bisa mundur).

**Cara uji**
- Harness headless seperti sebelumnya (Canvas stub dengan `probe/pre`, classpath stub t4, `build/midp`, jar). Jalankan `Flow`: harus berakhir "SEMUA LULUS".
- Kode tombol stub: -1 atas, -2 bawah, -5 OK, 35 = back. Kode di `rmn.ky`: 2 atas, 8 bawah, 5/10 OK, 11 back.

**Parameter yang bisa disetel (`rmn.java`)**
- `NG_TOP = 144`, `PITCH = 14`, `NG[]`, `NG_W[]` (lebar teks tiap item; RECORD 52 perkiraan), `PAD = 24`, `W_START = 44`, `W_SETTINGS = 68`.
- Layar RECORD: `REC_TOP = 130`, `REC_PITCH = 28`, `SAVE_MS = 20000`.
- Hook: kriteria musuh di `ku/kb` (`(i-1)/50 != H.a.fg`); filter tembok bila perlu.

**Langkah berikutnya**
1. Pengguna menguji ForestFix9 di game: CUSTOM GAME -> RECORD harus menampilkan tiga pasang label/nilai terbaca dan sejajar; OK/Back kembali.
2. Mainkan satu pertempuran: hancurkan unit dan bangunan musuh, lalu buka RECORD; angka harus naik. Periksa PLAY TIME naik hanya saat bertempur.
3. Tutup dan buka game: angka harus tetap (RMS `aow2rec`).
4. Periksa apakah SELECT MAP, RANDOM MAP (START/SETTINGS) masih normal dan simpan/Load permainan di peta acak tetap berjalan.
5. Bila angka bangunan terlalu tinggi karena tembok, atau RECORD meleset posisi, setel sesuai bagian parameter di atas.

**Catatan**
- Layout Forest di `RandomGen.java` milik Map Editor; ukuran peta di `RGen`; kotak START/SETTINGS, menu CUSTOM GAME, RECORD, dan penghitung ada di `rmn`; hook pertempuran di `h.class` lewat `hookh.py`.
- Forest memakai tileset 1 (seperti Desert). Batas buffer peta game 19.900 byte; `RPost` punya cadangan.
- Tabel slot game: `e.I[0] = 16` adalah RANDOM MAP (`Maps.RSLOT = 0`, `RID = 16`); `u = indeks slot + 7`.

---

## Pembaruan 8: CUSTOM CAMPAIGN (Stage 2)
Menu CUSTOM GAME kini 4 item: SELECT MAP, RANDOM MAP, CUSTOM CAMPAIGN, RECORD (`NG_TOP = 138`, sorotan dibatasi 145 px).
- `crk/CCamp.java` (kelas publik, tanpa referensi ke kelas game): data `cc/c` + `cc/m1..mN`, progres RMS `aow2cc` = [1][curIdx][maxUnlocked] (tamat: curIdx 0, max N), `stage()` menulis peta ke RMS `aow2199` rec 1, sanitasi teks (huruf besar, hanya A-Z 0-9 spasi `.,!?:-'/()`, `&` memecah baris), bungkus <= 20 huruf, halaman 10 baris (CARD: 10 - judul - 1), gulir 3 baris per tekan atas/bawah, mesin keadaan MSG/ASK/INTRO/CARD/RUN/WON/TBC.
- `rmn.java`: menggambar layar (kotak gaya MAP SETTINGS, lebar 216), memasang misi ke game. START memakai jalur yang sama dengan START RANDOM MAP (di = 7, teruskan OK, `gate()` mengambil alih): `H = 1, u = 106, s = 106`, lalu `a(10, true)` (layar DIFFICULTY). Menang (`di == 25 && u == 106`): `S` dipulihkan + `al()` sebelum progres naik. Back di DIFFICULTY misi dan keluar ke menu utama memulihkan `H`, `s`, `S`.
- `tools/pubflag.py`: `e.class` `al()V`, `c(B)V`, dan `a(I)V` private -> public (a(I)V tambahan: javac menolak `e.a(int)`).
- `tools/mkjar3.py`, `tools/mkcc.py`, `build_cc.sh`; uji `test/cc/CCFlow.java` + `run.sh`.
- Misi >= 2: bawaan memakai layar DIFFICULTY (jalur Misi 1). Jalur otomatis spesifikasi (`a(106)`, `c(-3)`, `c(-6)`) ada di `rmn.AUTO_NEXT = false`: di harness panggilan itu tidak mengubah `di` dan peta custom tak bisa dimuat headless, jadi belum terbukti.
- Byte S di `aow212`: offset 371 pada keadaan menu (diukur dengan dua nilai penanda); saat peta berjalan RANDOM MAP tidak lagi tersembunyi sehingga offset bergeser (382 di harness). Yang diuji: nilai S pada posisinya tetap sama dengan sebelum kampanye.
- Belum diuji di harness: teks (font game tak tergambar headless), pertempuran nyata, kemenangan asli (`di = 25` disimulasikan).


## STAGE 2B: hotfix hang DIFFICULTY + urutan alur Custom Campaign

### Hasil analisis bytecode (`e.class`, jar Stage 2A)
- Layar DIFFICULTY bawaan (`di == 10`): OK di `G()` mengisi `K = bp`, lalu `w = K` (H != 0) / `v = K` (H == 0) dan `al()`; sesudahnya `c(-3)` menjalankan `an()` (`Maps.onSave(u)`, **menghapus dan menulis ulang RMS `aow214` = save kampanye asli** bila H != 0), `s = u`, `al()`, `a(bw, true)`. Jalur ini dirancang untuk u kecil / H = 1 kampanye bawaan; dengan `u = s = 106` penyebab pasti hang BELUM terbukti (tak ada emulator di sini), tetapi seluruh jalur itu tidak lagi dilewati.
- **Saran slot 0 (`u = 7`) TIDAK dipakai**: `e.e(0)` memanggil `Maps.pre(0)` yang membangkitkan peta ACAK dan menimpa `aow210`, jadi peta misi yang dipasang di slot 0 akan hilang. Slot 99 (`u = 106`, RMS `aow2199`) tetap dipakai; `e.e(99)` membuka `aow2199` dan `Maps.pre(99)` langsung keluar.
- `c(-6)` (START) untuk H != 0 = `x = y = 0; s = -1; aj();` lalu `Q = -1; O = true; j(); a.eQ = 1; ar = 4`. `j()` memanggil `a(u)` -> `e(u - 7)`.

### Perubahan
1. `crk/CCamp.java`: keadaan baru `DIFF` (5 item `EASY, NORMAL, HARD, ULTIMATE, IMPOSSIBLE`, field `diff` 0..4, kursor awal = pilihan terakhir). Urutan: `open()` -> (`ASK` bila `cur > 0`) -> `DIFF` -> `INTRO` bila `cur == 0` (Misi 1) / kartu `MISSION cur+1` bila lanjut -> OK di kartu = `R_START`. Back di `DIFF` = `OFF` (kembali ke CUSTOM GAME). Sesudah `MISSION COMPLETE!`: kartu berikutnya, OK langsung main dengan `diff` yang sama (tanpa layar kesulitan). Tamat -> `TBC` -> `R_EXIT` -> CUSTOM GAME. Field `auto`/`chain` dihapus.
2. `rmn.java` `ccGo` (thread game, dari `gate()`): `H = 1; u = 106; w = K = diff; x = y = 0; s = -1; aj(); Q = -1; O = true; j(); h.eQ = 1; ar = 4`: pertempuran langsung dimulai, layar DIFFICULTY dan START bawaan tidak dibuka. `ccPrevW` menyimpan `w` kesulitan kampanye asli; `ccEnd` dan jalur menang memulihkannya bersama `S`. `AUTO_NEXT` dan handler Back-DIFFICULTY-misi dihapus. `ccBox` menggambar layar DIFF (panel 130 px).
3. `e.class`: `pubflag.py` kini juga mempublikkan `j()V` dan `aj()V` (`PUBFLAG_EXTRA`); `pubflag.py` idempoten bila method sudah public.
4. Alat build: `patch.py`, `gen_midp.py`, `midp/` dan `res/` TIDAK ada di zip Stage 2A, sehingga `build_cc.sh` lama tak bisa jalan. Diganti: `stubs/` (stub MIDP hanya-kompilasi), `tools/down49.py` (turun ke v49 tanpa StackMapTable), `mkjar3.py` memakainya. Jar masukan boleh `AoW_2_GL_cc.jar` hasil Stage 2A.

### Hasil uji
- `test/cc/unit.sh AoW_2_GL_cc.jar` (RMS dalam memori, `-Xverify:all`): **LULUS 32/32** untuk alur CCamp: DIFFICULTY pertama, kursor melingkar, Back, INTRO, kartu, staging `aow2199`, WON, kartu misi 2/3 tanpa DIFFICULTY, TBC, CONTINUE/NEW CAMPAIGN.
- `crk.CCamp` dan `rmn` lolos verifikasi + inisialisasi JVM (`-Xverify:all`, class v49).
- Hanya `rmn.class`, `crk/CCamp.class`, `e.class` yang berbeda dari jar Stage 2A.
- **BELUM diuji di emulator/game**: `ccGo` (memanggil `aj()` / `j()` langsung dari thread game), kesesuaian urutan indeks `w` dengan daftar kesulitan game (diasumsikan 0 Easy, 1 Normal, 2 Hard, 3 Ultimate, 4 Impossible), dan deteksi menang `di == 25` pada H = 1 masih asumsi Stage 2A. Harness `CCFlow` tak bisa dijalankan (runtime stub tak ikut zip).

### Perbaikan 2B.1: crash NoSuchMethodError di rmn.panel
Stub kompilasi Graphics.drawImage salah (boolean); MIDP asli/JL-Mod Plus: (Image,int,int,int)V. Stub dibetulkan; semua referensi javax/* di rmn dan CCamp sudah dicocokkan (hanya drawImage yang salah).


## STAGE 2D: DIFFICULTY bawaan, satu popup menang, tamat -> Menu Utama
Hasil analisis `e.class` (javap): `a.eQ` = mode render (0 = menu, `e.f()` menggambar latar; 1 = pertempuran). `e.ar = 4` memaksa `f()` menggambar ulang latar (sesudahnya -1). `e.m()` (akhir pertempuran) sudah mengatur `eQ = 0`, `ar = 4`, lalu `a(25 + gs - 1, true)` = popup MISSION COMPLETE! di atas bitmap medan terakhir (karena latar tidak digambar ulang). Pilihan DIFFICULTY bawaan: kursor `bp`; OK di `G()` mengisi `K = bp`, `w = K` (H != 0), `al()`.
1. **DIFFICULTY bawaan**: `ccMenuBg` (thread game, dari `ccPoll`): `H = 1; u = 7; h.eQ = 0; a(10, true); ar = 4; bp = diff`. Tombol di `rmn.ky` (st == DIFF, di == 10): atas/bawah diteruskan ke game; OK = `CCamp.pick(E.bp)` dan TIDAK diteruskan ke `c(-3)`; Back = `CCamp.cancel()` + `ccEnd` + `toCustomGame` (`a(6, true)`). Layar DIFFICULTY custom dihapus dari `rmn.ccBox` dan `CCamp.key`.
2. **Satu popup menang**: di `di == 25 && u == 106` `ccPoll` hanya memulihkan S, `CCamp.win()` (progres dinaikkan dan disimpan saat itu juga), dan tidak menggambar kotak; popup bawaan tampil sendiri. OK di popup dimakan `ky`: `bgPending` -> `ccMenuBg` (latar globe, peta tempur hilang) -> kartu `MISSION n+1` atau `TO BE CONTINUED...` (kotak kita, 232x144, menutup bingkai panel DIFFICULTY di bawahnya).
3. **Tamat -> Menu Utama**: OK di TBC = `R_EXIT` -> `ccEnd` + `toMainMenu` (`h.eQ = 0; a(0, true); ar = 4`, kursor menu 0).
- Back di Intro / kartu: kembali ke CUSTOM GAME lewat `toCustomGame` (`a(6, true)`).
- Hasil uji: `test/cc/unit.sh` LULUS semua (CCUnit disesuaikan: `pick`/`cancel`). Alur `rmn` (a(10,true), a(0,true), latar globe) BELUM diuji di emulator.
- Catatan: `CCamp.win()` memajukan dan menyimpan progres saat kemenangan terdeteksi (bukan saat OK), supaya progres aman bila game ditutup di popup.

### Stage 2D.1 (umpan balik emulator)
- Kedip satu frame layar `NEW GAME` bawaan saat OK di CUSTOM CAMPAIGN: `ccPoll` memasang DIFFICULTY lalu `return true` sehingga kotak CUSTOM GAME tidak digambar pada frame yang di-render game sebagai di = 6 asli. Kini `return false` (kotak tetap digambar).
- TBC memakai layar BAWAAN: tabel resource `/a` (139 potongan: u16 little-endian panjang + data; potongan 84 = di -> indeks teks, +12 bila di >= 19) memetakan **di = 47 -> t0[39] "To be continued..."** (di = 44 -> "No maps." cocok). `ccPoll` (st == TBC): `h.eQ = 0; a(47, true); ar = 4`; kotak TBC custom dihapus. OK/Back di sini tetap R_EXIT -> Menu Utama (`a(0, true)`).

### Stage 2D.2
- Kedip CUSTOM GAME antara CONTINUE/NEW CAMPAIGN dan DIFFICULTY: layar DIFFICULTY bawaan kini dipasang langsung di `rmn.ky` (`ccMenuBg(g, 10)`) pada saat OK di ASK, dan di `newGame` bila tanpa progres; `ccPoll` tinggal cadangan.
- Intro / kartu MISSION memakai UI bawaan: BELUM. Teks bawaan game dikompilasi dari resource `0/t0` oleh kelas `d` (`d.a(int)` mem-parse byte per karakter ke tabel v/w/x; jendela digambar `d.a(IIIIIII)` dengan indeks `dx`), bukan String yang bisa diganti saat runtime. Opsi: (A) tambahkan teks intro/misi sebagai entri baru di `0/t0` saat build (mkcc / patcher Stage 3) dan tampilkan lewat layar teks bawaan; (B) tiru bingkai bawaan pada kotak custom.

## STAGE 2E: kotak custom meniru bingkai bawaan, teks tengah, atas-bawah seimbang
Permintaan: kotak CUSTOM CAMPAIGN (ASK, MSG, INTRO, kartu MISSION) memakai bingkai bawaan; semua teks di tengah dan seimbang atas-bawah.
- `rmn.ccBox` ditulis ulang: bingkai ungu buatan sendiri dihapus; memakai `panel()` (bingkai + latar panel SELECT MAP bawaan, sama dengan CUSTOM GAME dan RECORD). Judul di y106, teks semua rata tengah (x 120).
- Keseimbangan: blok teks dipusatkan di area isi panel (y123 garis judul .. y213 tepi bawah, tinggi 90 px): `y0 = 123 + (90 - ((n-1)*14 + 11)) / 2`. Teks satu halaman dipusatkan menurut jumlah barisnya; teks banyak halaman memakai tinggi halaman penuh supaya posisi tetap saat gulir.
- ASK: CONTINUE / NEW CAMPAIGN dengan sorotan bawaan (`panel`, lebar mengikuti teks, perkiraan 8,9 px per huruf), baris "MISSION n OF N" di bawahnya. Atas sorotan item 0 = y142.
- Panah gulir: segitiga kecil di tengah, atas (y100..105) dan bawah (y217..222), tempat panah bawaan panel. Footer "OK: CONTINUE" dihapus (menu bawaan juga tanpa footer).
- `CCamp.W` 20 -> 15 (isi panel 149 px; 15 huruf kira-kira 133 px), `CCamp.PAGE` 10 -> 6 (baris 14 px). Kartu MISSION: 6 - judul - 1 baris isi.
- Latar: Intro / kartu kini berlatar layar CUSTOM GAME (di = 6) lewat `ccMenuBg(g, 6)`: dipasang di `rmn.ky` saat OK di DIFFICULTY dan oleh `ccPoll` sesudah popup MISSION COMPLETE! (bukan lagi di = 10). Tidak dipasang ulang selama `CCamp.pend` (START sedang berjalan).
- Uji: `test/cc/unit.sh` LULUS semua; `rmn` lolos verifikasi + inisialisasi JVM (-Xverify:all). Teks INTRO uji: 32 baris, terpanjang 15 huruf. BELUM dilihat di game: posisi teks, lebar sorotan ASK (perkiraan), panah gulir, dan pergantian latar DIFFICULTY -> CUSTOM GAME tanpa kedip.
- Jar: `AoW_2_GL_cc2.jar` (hanya `rmn.class` dan `crk/CCamp.class` yang berbeda dari AoW_2_GL_cc.jar; isi `cc/*` dipertahankan).

### Stage 2E.1 (umpan balik tangkapan layar)
- Teks isi Intro dan nama misi terlalu dekat dengan garis putih judul: tinggi huruf terlihat ternyata 7 px (bukan 11), area isi mulai y124. Konstanta `CB_TOP = 124, CB_H = 89, GLY = 7`; blok 6 baris kini mulai y130 (jarak atas dan bawah sama, 6 px), sebelumnya y127.
- Panah gulir dipindah ke bawah semua teks seperti bawaan game: dua segitiga berdampingan, bawah di kiri (x108..116) dan atas di kanan (x124..132), y218..222; yang tak berlaku diredupkan (warna LINE), tidak hilang.
- Jar: `AoW_2_GL_cc3.jar` (hanya `rmn.class` berbeda dari cc2). unit.sh LULUS; belum dilihat di game.

## STAGE 2F: kedip, efek sorotan CUSTOM GAME
Umpan balik (video XRecorder_20261207_07_612.mp4): kedip layar NEW GAME bawaan (SELECT MAP / LOAD MAP / DELETE MAP) satu frame saat OK di CUSTOM CAMPAIGN; menu CUSTOM GAME tidak punya efek sorotan meluncur seperti menu DIFFICULTY.
- Penyebab kedip: `ccMenuBg` / `toCustomGame` / `toMainMenu` dipanggil dari thread tombol (`rmn.ky`, `newGame`). Saat itu `e.di` sudah baru, tetapi bitmap hasil render game masih layar lama, sehingga `pt` menggambar/tak menggambar kotak menurut di baru di atas bitmap lama.
- Perbaikan: semua pindah layar dari thread tombol diantrekan (`queue(SW_*, ov)`) dan dikerjakan di akhir `pt` (thread game) lewat `doSwitch`. Frame pindah masih menggambar kotak lama (`swOv`: 1 = CUSTOM GAME, 2 = ASK), sesudahnya di diganti sehingga render berikutnya sudah layar baru. Tombol diabaikan (maks 1 detik) selama pindah layar menunggu. Pemasangan latar CUSTOM GAME untuk Intro/kartu sesudah DIFFICULTY kini hanya lewat `ccPoll` (thread game); panggilan di `ky` dihapus.
- Efek: `anim()` + `ease()`: posisi y dan lebar sorotan mendekati target 2/3 selisih per frame (snap bila selisih <= 2, atau layar baru muncul > 400 ms), dipakai di CUSTOM GAME, ASK, dan kotak START/SETTINGS RANDOM MAP.
- Uji: `unit.sh` LULUS, `rmn` lolos verifikasi. BELUM diuji di game. Jar: `AoW_2_GL_cc4.jar` (hanya `rmn.class` beda dari cc3).

### Stage 2F.1: teks ikut bergerak seperti menu DIFFICULTY
Pengukuran video (XRecorder_20261207_08_613.mp4, menu DIFFICULTY bawaan, posisi baris teks per frame): warna teks terpilih = tak terpilih (tidak ada perubahan warna); yang berubah posisi: item paling atas dan paling bawah tetap, tetangga item terpilih terdorong menjauh sekitar 2 px (mis. NORMAL terpilih: jarak 13/14, lainnya 11), dan bergeser halus sekitar 1 px per frame (15 fps) saat kursor pindah. Sorotan saat meluncur juga lebih pendek (belum ditiru).
- `anim(key, ty, tw, sel, n)` kini juga mengatur `hlO[]` (geser teks): item di atas yang dipilih -2 px, di bawahnya +2 px (`PUSH = 2`), bergerak 1 px per frame (`step1`). Dipakai di CUSTOM GAME, ASK (baris MISSION n OF N ikut), START/SETTINGS.
- Jar: `AoW_2_GL_cc5.jar` (hanya `rmn.class` beda dari cc4). unit.sh LULUS; belum diuji di game.

## STAGE 3: CUSTOM GAME kembali ke menu BAWAAN (jar `AoW_2_GL_cc6.jar`)
Keluhan (video XRecorder_20261207_10_614.mp4): menu CUSTOM GAME dan efek saat berpindah item tiruan (digambar `rmn.newGameBox` + `anim`), dan tombol arah ditahan tidak jalan.

### Penyebab
- Tombol atas/bawah di layar di = 6 diambil `rmn.ky` (return true), sehingga `a.keyPressed` tidak pernah mengisi `a.fZ` (tombol tertahan). Gerak berulang dan efek geser sorotan bawaan (`e.bz`, loop gambar item di `e`) hanya berjalan bila game sendiri yang memproses tombol.
- Menu digambar ulang sebagai panel tiruan di atas bitmap game.

### Cara kerja menu bawaan (hasil analisis `e.class`, resource `a`)
- Tiap layar (`di`) punya daftar item: potongan 80 = id item (indeks teks `0/s0`), potongan 81 = awal daftar tiap `di` (jumlah item `bq = P81[di+1] - P81[di]`), potongan 82 = id teks judul layar, potongan 83 = aksi per id item (>= 0: `a(aksi, true)`; negatif: kode khusus). Item digambar `dm` -> `d.a(x, y, rata, id)` = `s0[id]`.
- Atas/bawah (`e.E()`): mengubah `e.bp`; tombol tahan dan efek geser bawaan berjalan sendiri.

### Perubahan
1. Resource `a` (`tools/patch_res.py`): `di = 6` = [14 Select Map, 128, 129, 130] (4 item; Load Map dan Delete Map dihapus); potongan 81 untuk `di >= 7` +1; potongan 82[6] = 10 (judul "Custom Game"); potongan 83 ditambah 3 entri -1 (id 128..130). Total potongan 1..139 = 4925 byte (batas buffer `a.bZ` 5500). Verifikasi: item semua `di` lain identik dengan jar lama.
2. `0/s0`: ditambah "Random Map|Custom Campaign|Record|" (id 128, 129, 130). Muat: 1174 karakter (< 1200, `d.l/m`), 131 teks (< 140, `d.n`).
3. `rmn.java`: `newGameBox`, `NG`, `NG_W`, `NG_TOP`, `nsel` dihapus; di = 6 tidak digambar apa pun di mode OFF. `newGame`: hanya OK pada item 1..3 (RANDOM MAP, CUSTOM CAMPAIGN, RECORD, memakai `e.bp` bawaan) yang diambil alih; atas/bawah/Back dan OK pada SELECT MAP diteruskan ke game. Pindah layar ke CUSTOM GAME: `toCustomGame(E, bp)` (`a(6, true)` + kursor bp); Back dari DIFFICULTY random memakai `SW_RND` (di thread game, bukan mengubah `di` dari thread tombol).
4. Hanya `a`, `0/s0`, `rmn.class` yang berbeda dari `AoW_2_GL_cc5.jar`.

### Hasil uji
- `rmn.class` lolos `-Xverify:all` dan inisialisasi (stub MIDP); `test/cc/unit.sh` (CCamp) SEMUA LULUS; build reproducible (`build_native.sh`).
- BELUM diuji di game/emulator: tampilan 4 item di panel bawaan, lebar sorotan "CUSTOM CAMPAIGN", tombol tahan, dan alur OK pada item 1..3.

### Yang masih tiruan (sengaja tidak diubah)
- Kotak RANDOM MAP (START/SETTINGS), layar RECORD, dan kotak CONTINUE/NEW CAMPAIGN + kartu MISSION masih digambar `rmn` (bukan layar bawaan).


## STAGE 3.1: hotfix hang saat menekan CUSTOM GAME (jar `AoW_2_GL_cc7.jar`)
Keluhan: game hang saat menekan CUSTOM GAME (cc6).

### Penyebab (dibuktikan lewat bytecode + uji)
- Item menu di resource `a` (potongan 80) dibaca `e.h(IIIII)V` (loop gambar item, pc 1259-1297) dengan `baload` TANPA `& 255`, lalu dikirim ke `e.dm(Ld;IIII)V` -> `d.a(IIII)V`, yang memakai id sebagai indeks tabel teks `d.n[]`.
- Stage 3 memberi id 128, 129, 130 (Random Map, Custom Campaign, Record). Sebagai byte bertanda nilainya -128, -127, -126 -> `ArrayIndexOutOfBoundsException` di thread gambar saat layar di = 6 digambar -> hang.
- Uji: `e.dm` dipanggil dengan id -128/-127/-126 di jar cc6 -> `ArrayIndexOutOfBoundsException (Index -127 out of bounds for length 140)`; di jar cc7 id yang sama tidak lagi keluar dari batas tabel. Id normal (14, 127) tidak berubah.
- Tak ada 3 id <= 127 yang pasti bebas dipakai ulang (id 40 saja yang yatim), jadi id 128..130 dipertahankan dan pembacaan diperbaiki.

### Perubahan
- `tools/fixdm.py` (baru): menyisipkan 13 byte di awal `e.dm`: `if (id < 0) id &= 255;` (`iload 4; ifge +11; iload 4; sipush 255; iand; istore 4`). `dm` tak punya switch/exception table/atribut, jadi cabang relatif tak perlu direlokasi. `code_length` dan `attribute_length` +13. Idempoten.
- `build_native.sh`: sesudah `patch_res.py` menjalankan `fixdm.py`; hasil default `AoW_2_GL_cc7.jar`.
- Jar: hanya `e.class` yang berbeda dari cc6.

### Hasil uji
- Disassembly `dm` sesuai rencana; `e.class` lolos `-Xverify:all` + link + inisialisasi (stub MIDP).
- Id negatif tidak lagi keluar dari batas tabel teks (lihat uji di atas).
- BELUM diuji di game/emulator: tampilan 4 item CUSTOM GAME, lebar sorotan, tombol tahan, OK pada item 1..3.

### Risiko
- Jalur aksi (`ah[ai[83] + id]` pada tombol OK) masih memakai id bertanda; aman karena OK pada item 1..3 diambil `rmn.ky` lebih dulu. Bila ada tombol lain yang memicu aksi item di di = 6 (mis. tombol angka), nilai aksinya bisa salah baca; perlu dilihat di game.

## STAGE 3.2: Back di CUSTOM GAME masuk ke DIFFICULTY RANDOM MAP (jar `AoW_2_GL_cc8.jar`)
Keluhan (video XRecorder_20261207_12_615.mp4): CUSTOM CAMPAIGN -> DIFFICULTY -> Back -> CUSTOM GAME -> Back lagi -> muncul DIFFICULTY lalu (sesudah tombol) "EXTRA MISSION / RANDOM MAP" dan peta acak dimulai.

### Penyebab (dari bytecode `e.class`; video dicek bingkai demi bingkai)
- `e.a(int, boolean)` (pc 568-631): tiap pindah layar mencatat layar sebelumnya: `bw = di lama`, `bx = bp`, `by = bt` (bila di lama < 19 dan layar baru bukan 25..28; selain itu `bw = -1`). Back bawaan (`e.G`, pc 159-197): bila item tabel 85 untuk di ini >= -2 dan `bw >= 0` -> `a(bw, false)`.
- Alur kita: menu utama (0) -> CUSTOM GAME (6, `bw = 0`) -> `ccMenuBg(10)` (`bw = 6`) -> Back -> `toCustomGame` = `a(6, true)` dari di = 10 -> `bw = 10`.
- Back kedua di CUSTOM GAME dilewatkan ke game (`newGame` mengembalikan false untuk Back) -> `a(10)` -> DIFFICULTY bawaan dengan `H = 1`, `u = 7` (slot RANDOM MAP). `CCamp.st == OFF`, jadi `ky` tidak mengambil alih; OK di sana menjalankan alur bawaan dan memuat peta acak.
- Kursor DIFFICULTY ikut tersimpan (`bx`), sehingga bukan layar kampanye.

### Perubahan (`rmn.java`)
- `toCustomGame(E, bp)`: sesudah `a(6, true)` set `E.bw = 0; E.bx = 1; E.by = 0` (sama dengan masuk dari menu utama: Back -> menu utama, kursor di CUSTOM GAME). Berlaku juga untuk Back dari Intro/kartu MISSION dan Back dari DIFFICULTY RANDOM MAP (`SW_RND`).
- `toMainMenu(E)`: `E.bw = -1; E.bx = -1; E.by = 0` (keadaan awal menu utama).
- `build_rmn.sh` (baru): kompilasi `rmn.java`, turunkan ke v49, ganti `rmn.class` di jar; berkas lain tak disentuh.
- Jar: hanya `rmn.class` yang berbeda dari cc7.

### Hasil uji
- `rmn`, `crk.CCamp`, `e` lolos `-Xverify:all` + link + init (stub MIDP).
- Simulasi `e.a()` headless GAGAL dijalankan (runtime MIDP tidak ada di zip); perbaikan ini BELUM dibuktikan dengan uji jalan. Dasar perbaikan: pembacaan bytecode `e.a(IZ)` dan `e.G`.
- BELUM diuji di game/emulator.

### Yang perlu dicoba di game
1. Menu utama -> CUSTOM GAME -> CUSTOM CAMPAIGN -> Back -> Back: harus ke MENU UTAMA (kursor di CUSTOM GAME).
2. Ulangi 2-3 kali; juga dari ASK (CONTINUE/NEW CAMPAIGN) bila ada progres.
3. RANDOM MAP -> START -> DIFFICULTY -> Back -> Back: harus ke menu utama.
4. Back di Intro / kartu MISSION -> CUSTOM GAME -> Back: menu utama.

## STAGE 3.3: sisa kotak seleksi di CUSTOM CAMPAIGN + DIFFICULTY hanya sekali (jar `AoW_2_GL_cc9.jar`)
Keluhan (tangkapan layar 274571.png): (1) layar CONTINUE / NEW CAMPAIGN menyisakan kotak seleksi dari menu CUSTOM GAME; (2) CONTINUE membuka DIFFICULTY lagi.

### Penyebab
1. Sorotan BAWAAN item CUSTOM CAMPAIGN di menu CUSTOM GAME lebarnya teks 133 + 24 = 157 px, sedangkan latar panel (`rmbg.png`) hanya 149 px (x46..194). Ujung kiri (x41..45) dan kanan (x195..199) sorotan itu tertinggal di luar area yang ditimpa `panel()` (terukur dari piksel tangkapan layar, baris y168..186).
2. `CCamp.key` (ASK, OK pada CONTINUE) memanggil `difficulty()` seperti NEW CAMPAIGN.

### Perubahan
- `rmn.java`: `caps(g)` menggambar ulang lajur x40..45 (kiri) dan x195..199 (kanan) pada y167..187 dengan warna bingkai dalam + isi panel (pola garis-pindai genap/ganjil, warna dari baris bersih tangkapan layar). Dipanggil sesudah `panel()` di `ccBox` (ASK, MSG, INTRO, CARD). Memakai `Image.createRGBImage` (MIDP 2); bila gagal, dilewati.
- `CCamp.java`: CONTINUE -> `card()` (kartu MISSION cur+1) langsung; layar DIFFICULTY hanya untuk kampanye baru (tanpa progres, sesudah tamat, atau NEW CAMPAIGN). Kesulitan disimpan di RMS `aow2cc` byte ke-4 (`pick()` dan `win()`), dibaca `readProg()`. Data lama 3 byte tetap terbaca (diff tidak berubah).
- `stubs/.../Image.java`: tambah `createRGBImage`. `test/cc/CCUnit.java` + `RecordStore.poke`: uji CONTINUE tanpa DIFFICULTY, kesulitan tersimpan/terbaca, data lama.
- Hanya `rmn.class` dan `crk/CCamp.class` yang berbeda dari cc8.

### Hasil uji
- `unit.sh`: SEMUA LULUS. Simulasi `caps()` pada tangkapan layar: kotak sisa hilang.
- BELUM diuji di game/emulator.

## STAGE 3.4: NEW CAMPAIGN langsung kembali ke CUSTOM GAME lalu hang (jar `AoW_2_GL_Custom_fix.jar`)
Keluhan: CUSTOM CAMPAIGN -> NEW CAMPAIGN: DIFFICULTY tak pernah muncul, layar kembali ke CUSTOM GAME (kursor di CUSTOM CAMPAIGN) dan hang. CONTINUE normal.
### Penyebab
- `CCamp.difficulty()` memasang `sel = diff` (0..4). Kotak ASK pada frame pindah (`queue(SW_BG10, 2)` -> `ccBox(ASK)`) memakai `CCamp.sel` sebagai indeks `it[]` (2 item) -> `ArrayIndexOutOfBoundsException` bila `diff >= 2`. Sejak Stage 3.3 `diff` dibaca dari RMS (kesulitan terakhir), jadi mudah >= 2; sebelumnya default kecil sehingga tak terlihat.
- `pendSw` sudah dikosongkan sebelum `ccBox`, jadi pengecualian di thread game terjadi sebelum `doSwitch`: DIFFICULTY tak terpasang, `CCamp.st == DIFF` dengan `di == 6`, sedangkan `rmn.ky` menelan semua tombol (`g.di != 10 -> return true`) = hang. Layar terakhir = CUSTOM GAME bawaan dengan kursor 2.
### Perubahan
- `CCamp.difficulty()`: tidak lagi mengubah `sel` (kursor DIFFICULTY = `bp` game). `rmn.ccBox(ASK)`: indeks dijepit ke 0/1.
- `CCUnit`: uji baru (diff = 4, NEW CAMPAIGN: `sel` tetap 1); uji lama yang mengharuskan `sel == diff` dihapus.
### Hasil uji
- `unit.sh` hasil di bawah; BELUM diuji di game/emulator. Hanya `rmn.class` dan `crk/CCamp.class` yang berbeda dari `AoW_2_GL_Custom.jar`. (Sudah di Uji pengguna sudah Normal)

## STAGE 4: MULTI CUSTOM CAMPAIGN (daftar campaign di CUSTOM CAMPAIGN) (jar `AoW_2_GL_Custom_multi.jar`)
Permintaan: CUSTOM CAMPAIGN membuka menu daftar campaign (mis. MIRROR WAR = 10 misi saat ini, lalu campaign lain berjudul berbeda dengan misi sendiri).
### Format resource (kompatibel mundur)
- `cc/i` (BARU, opsional): `u8 1, u8 C (1..8), C x (UTF nama, UTF resource meta)`. Tanpa `cc/i` = satu campaign `cc/c`, layar daftar dilewati (perilaku Stage 3.4 persis).
- Campaign 1: `cc/c` + `cc/m1..mN` (nama lama, jadi progres RMS `aow2cc` yang sudah ada TETAP terbaca). Campaign ke-k (k >= 2): `cc/c<k>` + `cc/m<k>_1..mN`, progres RMS `aow2cc<k>`. Peta misi aktif tetap di-stage ke RMS `aow2199` (satu misi sekali jalan).
- Campaign yang resource metanya tidak ada dibuang dari daftar; `cc/i` terpotong memakai entri utuh saja.
### Perubahan
- `CCamp.java`: keadaan baru `LIST`; `loadIndex()`, `load(idx)`, `choose(k)`, `relist()`, `multi()`, `title()`, `name(k)`; `progName()` per campaign; jendela daftar 5 baris (`LV`) + kursor putar. Back di ASK kembali ke LIST; Back di LIST kembali ke CUSTOM GAME.
- `rmn.java`: `ccBox` menggambar LIST (bingkai/sorotan/animasi yang sama dengan ASK; panah gulir bila > 5 campaign); judul layar ASK/INTRO/MSG = nama campaign bila ada beberapa; `SW_LIST` (Back dari DIFFICULTY / Intro / kartu kembali ke daftar, bukan ke CUSTOM GAME); LIST -> DIFFICULTY memakai `queue(SW_BG10, 3)`; `hlO` 4 -> 8 slot.
- `tools/mkmulti.py` (BARU): merakit direktori `cc/` dari beberapa sumber (`NAMA=jar/.aowcc`) lalu `build_cc.sh <jar> <hasil> <dir>`.
- Map Editor: aset `rmn.class` + `crk/CCamp.class` diganti versi baru; `CustomCampaignPatcher` hanya membuang `cc/c` + `cc/m<angka>` (campaign 1), sehingga `cc/i` dan campaign 2.. tidak terhapus saat editor menulis ke JAR. Editor SAAT INI hanya mengedit campaign 1 (UI campaign kedua belum ada).
### Hasil uji
- `test/cc/multi.sh` (CCMulti, BARU): 27 uji LULUS (LIST, putar kursor, progres terpisah aow2cc/aow2cc2, ASK per campaign, Back, TBC, NEW CAMPAIGN, `cc/i` dengan resource hilang).
- `test/cc/unit.sh` (CCUnit, jar satu campaign): SEMUA LULUS dengan CCamp lama maupun baru (perbaikan urutan uji: NEW CAMPAIGN mereset progres sebelum uji CONTINUE).
- Uji guard patcher editor (cc/i, cc/c2, cc/m2_* tetap; cc/m10 terhapus saat campaign 1 diubah ke 9 misi): LULUS.
- BELUM diuji di game/emulator (tampilan LIST, posisi sorotan 2..5 item, animasi).
### Catatan
- Jar contoh berisi campaign 2 sementara `DEMO CAMPAIGN` (3 misi dari map2..map4 bawaan) hanya untuk memeriksa menu. Ganti dengan campaign sungguhan: simpan proyek `.aowcc` dari editor, lalu `mkmulti.py out "MIRROR WAR=<jar>" "NAMA=<campaign2>.aowcc"`.
- Nama campaign: maks 15 huruf, hanya A-Z 0-9 spasi dan .,!?:-'/() (sama dengan teks lain di game).
## [HANDOVER_STATE] STAGE 4 (lama)

**Status:** Multi Custom Campaign selesai di kode dan lulus uji headless. BELUM diuji di game/emulator (tampilan layar daftar). Dasar: Stage 3.4 (`AoW_2_GL_Custom_fix.jar`), yang sudah dikonfirmasi pengguna berjalan normal; progres MIRROR WAR lama tetap terbaca.

**Berkas hasil**
- `AoW_2_GL_Custom_multi.jar`: MIRROR WAR (10 misi) + `DEMO CAMPAIGN` (3 misi dari map2..4 bawaan, hanya placeholder). Beda dari jar dasar: `rmn.class`, `crk/CCamp.class`, + resource `cc/i`, `cc/c2`, `cc/m2_1..3`. `e.class`, `h.class` tidak berubah.
- `AoW_2_GL_Custom_src.zip`: `src/crk/CCamp.java`, `src/rmn.java`, `tools/mkmulti.py` (baru), `test/cc/CCMulti.java` + `multi.sh` (baru), `CCUnit.java` (urutan uji diperbaiki), `Laporan.md`.
- `Map-Editor-v1_9_2_src.zip`: aset `rmn.class` + `crk/CCamp.class` diganti versi baru; `CustomCampaignPatcher.java` hanya membuang `cc/c` + `cc/m<angka>`.

**Format resource**
- `cc/i` (opsional): `u8 1, u8 C (1..8), C x (UTF nama, UTF resource meta)`. Tanpa `cc/i` = satu campaign `cc/c`, layar daftar dilewati.
- Campaign 1: `cc/c` + `cc/m<j>`, progres RMS `aow2cc`. Campaign k>=2: `cc/c<k>` + `cc/m<k>_<j>`, progres RMS `aow2cc<k>`. Peta misi aktif di-stage ke RMS `aow2199`.
- Nama campaign: maks 15 huruf, hanya A-Z 0-9 spasi .,!?:-'/().

**Cara membangun ulang**
1. Kumpulkan sumber campaign (`.aowcc` dari Map Editor: Proyek... > Simpan proyek, atau jar berisi `cc/c`).
2. `python3 -I tools/mkmulti.py <dir> "MIRROR WAR=<jar>" "NAMA2=<campaign2>.aowcc"` (urutan = urutan di daftar; campaign 1 harus yang memakai `cc/c` lama).
3. `./build_cc.sh <jar dasar AoW2_GL.jar> <hasil.jar> <dir>` (JDK 21 + python3; kompilasi rmn/CCamp, turunkan ke v49, rakit jar). JANGAN jalankan `hookh.py`/`build.sh`/`build_rm.sh` pada jar hasil.
4. Salin `out/rmn.class` dan `out/crk/CCamp.class` ke `app/src/main/assets/` (dan `assets/crk/`) Map Editor bila kode game berubah lagi.

**Cara uji**
- `test/cc/unit.sh <jar satu campaign tanpa cc/i, 3 misi>` (buat dengan `build_cc.sh <jar> out.jar` tanpa argumen ke-3) -> "SEMUA LULUS".
- `test/cc/multi.sh <jar multi>` -> 27 LULUS; `test/cc/multi.sh <jar dgn cc/i berisi resource hilang> bad` -> LULUS.
- `CCFlow` (`test/cc/run.sh`) butuh runtime stub `midp/` yang tidak ikut zip; tidak dijalankan di Stage 4.
- Guard patcher editor: uji dengan jar multi (cc/i, cc/c2, cc/m2_* tetap; cc/m10 terhapus saat campaign 1 jadi 9 misi) -> LULUS.

**Keterbatasan / risiko**
- Layar LIST belum dilihat di game: periksa posisi sorotan untuk 2..5 item, animasi, panah gulir (> 5 campaign), judul 15 huruf muat di panel.
- Map Editor hanya memuat dan menulis campaign 1; campaign 2.. aman di JAR tetapi belum bisa diedit di UI. `cc/i` tidak ditulis oleh editor.
- Aplikasi Android belum di-build (tidak ada Android SDK di lingkungan ini); hanya paket `aowtool` yang dikompilasi dengan javac.
- Batas peta 19.900 byte per misi, maks 20 misi per campaign, maks 8 campaign.

**Langkah berikutnya**
1. Pengguna menguji `AoW_2_GL_Custom_multi.jar`: CUSTOM GAME > CUSTOM CAMPAIGN harus menampilkan daftar MIRROR WAR / DEMO CAMPAIGN; OK ke campaign; Back di tiap layar; progres terpisah; MIRROR WAR lama melanjutkan progres yang ada.
2. Kirim `.aowcc` campaign kedua + judul untuk menggantikan DEMO CAMPAIGN.
3. Opsional: UI Map Editor untuk beberapa campaign (daftar campaign, nama, tulis `cc/i`).

## STAGE 5: SAVE terpisah per menu (jar `AoW_2_GL_SaveSplit.jar`)
Permintaan: SELECT MAP dan RANDOM MAP memakai save sendiri; CONTINUE / NEW GAME muncul saat masuk ke menu itu (bukan di CUSTOM GAME); Save/Load di Pause hanya menyimpan/memuat save menu yang sedang dimainkan. Cek Campaign vs Custom Campaign.

### Hasil analisis (`e.class`)
- SAVE di Pause: layar 1 item Save -> layar 21 (Attention) -> `c(-3)` -> `an()`; LOAD: layar 22 -> `b(-2)` -> (H != 0, `s >= 0`) `u = s`, `j()` muat peta, `ao()` muat save.
- Nama store di `an()`/`ao()`: `"aow21" + (H == 0 ? "1" : "4")`. **H = 0 = CAMPAIGN bawaan** (`a(4)` mengisi H = 0, save `aow211`, penanda `q/r`); **H = 1 = CUSTOM GAME** (`a(5)`, save `aow214`, penanda `s` = u peta tersimpan).
- Akibatnya sebelum Stage 5: Campaign bawaan memang terpisah (aow211), tetapi **SELECT MAP, RANDOM MAP, dan CUSTOM CAMPAIGN (H = 1, u = 106) berbagi satu save `aow214`** dan satu penanda `s`. Save di misi Custom Campaign menimpa save Select/Random Map dan sebaliknya.
- CONTINUE / NEW GAME di CUSTOM GAME = layar bawaan di 5 (item Continue aksi -2, New Game aksi 6); `a(5)` melompat ke di 6 bila `s < 0`.
- Judul layar dibaca bertanda (`baload`, `iflt` = tanpa judul), jadi id 128 (Random Map) tak bisa jadi judul. Id 40 ("Delete Map") yatim sejak Stage 3 (hanya judul layar 57 yang tak terjangkau; tidak ada kode yang memakai 40 sebagai id teks).

### Perubahan
1. `tools/savesplit.py` (BARU) patch `e.class`: di `an()` (2 tempat) dan `ao()` (1 tempat) pola 16 byte `aload_0; getfield H; ifne; ldc "1"; goto; ldc "4"` diganti `aload_0; invokestatic rmn.svn(Le;)Ljava/lang/String;` / `rmn.ldn(...)` + 12 `nop` (panjang sama, offset lain tak bergeser). Enam entri StackMap milik cabang yang hilang (an: 33, 36, 76, 79; ao: 27, 30) dibuang. Juga `0/s0` id 40 -> "Random Map". Idempoten.
2. Store save: Campaign bawaan `aow211` (tetap), SELECT MAP `aow214` (tetap; save lama terbaca), RANDOM MAP `aow21r` (seed+setting tetap di `aow2rnd` lewat `Maps.onSave`), CUSTOM CAMPAIGN ke-k `aow21c<k>`. u peta save SELECT MAP di RMS `aow2sv` (`[1][u]`).
3. `rmn.java`:
   - `svn/ldn`: akhiran menurut H dan u (H 0 -> "1", u 106 -> `CCamp.saveSuffix()`, u 7 -> "r", lainnya "4"); `svn` mencatat u SELECT MAP.
   - Menu utama: `e.s = -1` (CUSTOM GAME langsung ke menunya). Sekali saat pertama: migrasi save lama (`s == 7` -> salin `aow214` ke `aow21r`; `s` 8..105 -> dicatat sebagai save SELECT MAP; `s == 106` tidak dipindah).
   - CUSTOM GAME: OK di SELECT MAP / RANDOM MAP bila menu itu punya save -> layar bawaan di 5 (CONTINUE / NEW GAME) berjudul SELECT MAP (id 14) / RANDOM MAP (id 40), dipasang di thread game (`SW_CONT`). CONTINUE = `b(-2)` bawaan (rmn mengisi `H = 1`, `s`). NEW GAME: SELECT MAP -> daftar peta (di 7, Back -> CUSTOM GAME); RANDOM MAP -> kotak START/SETTINGS. Back -> CUSTOM GAME (kursor di menu asal). Tanpa save: perilaku lama. Judul layar 5 dikembalikan ke Custom Game saat keluar.
   - Pause (di 1) dan konfirmasi LOAD (di 22), H != 0: `e.s` = save menu yang sedang dimainkan (`-1` bila menu itu belum punya save: LOAD hanya kembali ke permainan).
4. `CCamp.java`: `saveSuffix()` (`c<k>`), `dropSave()` dipanggil saat misi menang dan saat NEW CAMPAIGN (save hanya berlaku untuk misi yang sedang dimainkan; peta `aow2199` berganti tiap misi).
5. `build_save.sh` (BARU): kompilasi rmn + CCamp, turunkan ke v49, jalankan `savesplit.py`. Uji: `test/save/SaveTest.java` + `run.sh` (BARU); stub RMS uji kini menolak `openRecordStore(n, false)` untuk store yang tak ada (seperti MIDP).

### Perilaku save yang dipilih
- NEW GAME tidak menghapus save menu itu; save diganti saat SAVE berikutnya. LOAD di Pause memuat save menu itu walau sedang memainkan peta lain (SELECT MAP: peta save ikut dimuat).
- Custom Campaign: save per campaign, hanya untuk misi yang sedang berjalan (dibuang saat menang / NEW CAMPAIGN). Lanjut lewat Pause > LOAD sesudah memulai misi dari CONTINUE.

### Hasil uji
- `test/save/run.sh AoW_2_GL_SaveSplit.jar`: 35/35 LULUS (`-Xverify:all`). Termasuk menjalankan `e.an()`/`e.ao()` hasil patch (objek e tanpa konstruktor; badan berhenti di NPE yang ditangkap catch-all bawaan sesudah store dibuka) untuk H 0, u 7, u 8, u 106.
- `test/cc/multi.sh`: SEMUA LULUS.
- Disassembly: selisih `e.class` dengan aslinya hanya tiga pola dan enam frame StackMap.
- Jar: hanya `e.class`, `rmn.class`, `crk/CCamp.class`, `0/s0` yang berbeda dari jar Stage 4 (unggahan pengguna).
- BELUM diuji di game/emulator.

### Yang perlu dicoba di game
1. CUSTOM GAME: tidak ada CONTINUE/NEW GAME saat masuk. SELECT MAP tanpa save -> daftar peta langsung.
2. Main peta SELECT MAP, Pause > SAVE, keluar. CUSTOM GAME > SELECT MAP -> CONTINUE / NEW GAME (judul SELECT MAP); CONTINUE memuat; NEW GAME -> daftar; Back -> CUSTOM GAME.
3. RANDOM MAP: sama; NEW GAME -> kotak START/SETTINGS; CONTINUE memuat peta acak yang sama.
4. Pause > LOAD di RANDOM MAP tidak memuat save SELECT MAP, dan sebaliknya; di menu tanpa save LOAD hanya kembali ke permainan.
5. Custom Campaign: SAVE di misi lalu LOAD; Campaign bawaan: Continue/Load tetap save kampanye sendiri.

### Map Editor
Bila Map Editor menulis class ke JAR, aset `rmn.class`, `crk/CCamp.class` **dan** `e.class` harus diganti bersama (`out/`). `e.class` baru tanpa `rmn.class` baru = NoSuchMethodError saat SAVE.

## [HANDOVER_STATE] STAGE 5 (lama)
- Jar: `AoW_2_GL_SaveSplit.jar` (dasar: jar Stage 4 unggahan pengguna, multi campaign + sted/sfx). Beda: `e.class`, `rmn.class`, `crk/CCamp.class`, `0/s0`.
- Build: `./build_save.sh <jar Stage 4> <hasil.jar>`. Uji: `test/save/run.sh <jar>`, `test/cc/multi.sh <jar>`.
- Store: aow211 Campaign, aow214 SELECT MAP (+ aow2sv u peta), aow21r RANDOM MAP (+ aow2rnd seed), aow21c<k> Custom Campaign k.
- Status: kode + uji headless selesai; BELUM diuji di game/emulator.

## STAGE 5.1: hang saat Pause > Restart di Custom Campaign + layar Restart salah (jar `AoW_2_GL_RestartFix2.jar`)

### Gejala
1. Custom Campaign: Pause (`#`) > Restart > OK ("Restart the mission?") membuat game hang (layar beku).
2. Sesudah perbaikan pertama, Restart jalan, tetapi layar sesudah OK selalu "EXTRA MISSION / SHADOW CONVOY" untuk semua misi. Seharusnya kartu misi (mis. MISSION 10 / FINAL UNITY).

### Akar masalah (dari analisis bytecode `e.class`)
- Alur Restart: `di = 24` (konfirmasi) -> OK -> `a(9, true)` -> `di = 9` (layar misi) -> `di = 16` -> `a(16)` -> `c(-6)` -> `j()` / `aj()`.
- Layar `di = 9` digambar oleh `e.j(5 int)`: mode 0 menggambar judul dari teks tetap id `79 + (H == 0 ? u : 7)` = "Extra Mission" (untuk H != 0); mode 1 menggambar `e.J[u - 7]` (nama peta). Untuk `u <= 6` memakai id `87 + u` (Mission 1..6).
- Custom Campaign memakai `H = 1`, `u = 106` -> `J[99]`. Slot itu bisa `null` (NullPointerException tak tertangani di `a.run()` = hang), atau berisi nama peta slot lama (mis. "Shadow Convoy"). Judul "Extra Mission" tidak bisa diganti lewat data: ia teks resource.
- Misi pertama tidak melewati `di = 9` (`rmn.ccGo` langsung memulai pertempuran), sebab itu bug hanya muncul saat Restart.

### Perbaikan (`rmn.java`, `crk/CCamp.java`; `e.class` tidak berubah)
1. `rmn.ccName(e)`: bila `H == 1`, `u == 106`, dan `J[99]` null/kosong, isi dengan judul misi (`CCamp.head[0]`, atau `CCamp.title()`). Dipanggil di `ccGo` dan tiap frame di `pt` (pengaman: tak pernah NPE). Idempoten, tak menimpa nilai yang ada.
2. `CCamp.restartCard()` (BARU): bila `st == RUN` dan data campaign termuat, pasang kartu MISSION misi yang sedang jalan (`card()`, `cur` tidak berubah).
3. `rmn.ccPoll` (`st == RUN`): bila `di == 9` dan `u == 106`, panggil `CCamp.restartCard()` lalu `ccMenuBg(E, 6)` (latar CUSTOM GAME, keluar dari pertempuran). Selanjutnya alur sama dengan awal misi: kartu -> OK -> `stage()` -> `R_START` -> `gate` -> `ccGo` (peta dan pertempuran dimulai ulang). Back di kartu = kembali ke CUSTOM GAME.

### Hasil uji
- `test/restart/NameTest.java` 7/7 dan `CardTest.java` 6/6 (headless, `-Xverify:all`); `test/save/run.sh` lulus semua.
- Jar: hanya `rmn.class` dan `crk/CCamp.class` yang berbeda dari `AoW_2_GL_SaveSplit.jar`.
- **Uji di perangkat (J2ME Loader) oleh pengguna:** perbaikan 1 (hang) berhasil, Restart berjalan dan peta ter-restart. Setelah perbaikan 2 (kartu misi) pengguna melapor "masalah hilang".
- Harness headless penuh (`midp/` stub) tidak ikut zip sumber; alur `di 24 -> 9 -> kartu -> OK -> restart` diuji pengguna di perangkat, bukan di harness.

## Map Editor v1.9.4 (disesuaikan dengan game Stage 5.1)
Map Editor menanamkan Custom Campaign lewat `CustomCampaignPatcher` yang menimpa `rmn.class` dan `crk/CCamp.class` di setiap JAR hasil simpan. Sebelumnya aset itu versi Stage 4, dan patcher tidak mengenal perubahan Stage 5. Akibat: JAR yang disimpan editor kehilangan perbaikan Restart dan save terpisah, dan `e.class` bisa tak cocok dengan `rmn.class` (`NoSuchMethodError` saat SAVE).

### Perubahan
1. `assets/rmn.class` dan `assets/crk/CCamp.class` diganti dengan hasil Stage 5.1 (identik byte dengan isi `AoW_2_GL_RestartFix2.jar`; v49).
2. `CustomCampaignPatcher.patchEClass` kini juga menerapkan patch Stage 5 (port Java `tools/savesplit.py`): `e.an()` / `e.ao()` memanggil `rmn.svn` / `rmn.ldn` untuk nama store SAVE / LOAD per menu (constant pool +2 Methodref, 3 pola 16 byte diganti, 6 frame StackMap dibuang). Idempoten.
3. `patchS0`: id 40 "Delete Map" -> "Random Map" (judul layar CONTINUE / NEW GAME RANDOM MAP). Idempoten.
4. `versionName 1.9.4` (versionCode 51). Kode UI editor tidak berubah. `PatcherTest` diperbaiki (`new CustomCampaignPatcher(null,...)` ambigu sejak konstruktor multi).

### Uji (desktop, `tools/test/`)
- `Stage5Test` (BARU) 8/8: `e.class` sebelum Stage 5 -> identik byte dengan `e.class` jar Stage 5.1; patch dua kali tak berubah; `0/s0` mentah dan Stage 4 -> identik dengan jar; class rusak ditolak.
- `Stage5JarTest` (BARU) 4/4: hook pada JAR Stage 5.1 tidak mengubah satu byte pun (urutan entri sama); JAR dengan `e.class` pra-Stage 5 + id 40 Delete Map -> identik dengan JAR Stage 5.1; patch kedua tak berubah. JAR hasil lulus `test/save/run.sh` (`-Xverify:all`).
- `CampaignSetTest` lulus semua (2 campaign, 13 misi dari jar).
- Catatan uji: `classes/e.class` di zip game adalah `e.class` lama dan beda satu operand (`bipush 21` vs `22`) dari `e.class` jar; operand itu dikoreksi di berkas uji agar patch bisa dibandingkan byte-demi-byte. Tak ada hubungannya dengan patch Stage 5.
- BELUM: build APK (tidak ada Android SDK di sini; hanya kode pure Java `aowtool` yang dikompilasi dan diuji) dan uji di perangkat.

## [HANDOVER_STATE] STAGE 5.1 (terbaru)
- Jar game: `AoW_2_GL_RestartFix2.jar` (dasar: `AoW_2_GL_SaveSplit.jar`). Beda: `rmn.class`, `crk/CCamp.class`. Build: `./build_save.sh <jar Stage 4> <hasil.jar>` (idempoten pada jar Stage 5). Uji: `test/save/run.sh`, `test/restart/{NameTest,CardTest}.java`.
- Status: Restart Custom Campaign teruji di perangkat (J2ME Loader): tidak hang, peta ter-restart. Kartu misi pada Restart: kartu menggantikan layar "Extra Mission".
- Map Editor v1.9.4: aset dan patcher sudah Stage 5.1 (lihat bagian di atas). Menulis ke JAR harus mengganti `rmn.class`, `crk/CCamp.class` dan `e.class` bersama (sudah dilakukan patcher).
- Store: aow211 Campaign, aow214 SELECT MAP (+ aow2sv), aow21r RANDOM MAP (+ aow2rnd), aow21c<k> Custom Campaign k.
- Berikutnya (bila perlu): build APK editor v1.9.4 dan uji simpan JAR dari editor di perangkat (Custom Campaign + Restart + SAVE/LOAD per menu); `midp/` stub tidak ikut zip, ikutkan bila harness headless penuh dibutuhkan lagi.


## STAGE 6: save SELECT MAP tidak hilang saat menang + soft kanan sesudah CONTINUE (jar `AoW_2_GL_Save2.jar`)
Keluhan (video XRecorder_20261208_03_618.mp4, hanya di save SELECT MAP):
1. Sesudah menang, CUSTOM GAME > SELECT MAP masih menampilkan CONTINUE / NEW GAME (save menempel). Seharusnya hilang dan mulai baru.
2. Sesudah CONTINUE, tombol soft kanan di pertempuran kembali ke CUSTOM GAME, bukan menu Pause.

### Penyebab (bytecode `e.class` + `rmn.java`)
- Soft kanan: `e.b(-2)` (CONTINUE, H != 0) hanya mengisi `u = s`, memuat peta (`j()`), memuat save (`ao()`), lalu `h.eQ = 1; ar = 4`. **`di` tidak berubah** (tetap 5). `rmn.cctx` (pemilik layar di 5) juga tetap terisi, sehingga `rmn.ky` memanggil `contKey` untuk tombol Back (k = 11) di tengah pertempuran: `SW_CBACK` -> `toCustomGame`.
- Save menempel: tidak ada kode yang menghapus `aow214` / `aow2sv` saat menang. Hanya CUSTOM CAMPAIGN yang punya `CCamp.dropSave()`. `e.m()` mengatur `di = 25 + gs - 1` (`gs == 1` = menang -> di 25).

### Perubahan (hanya `rmn.java`; hasil: hanya `rmn.class` yang berbeda dari jar Stage 5.1)
1. `contKey`: pada CONTINUE, `cctx = 0` (layar di 5 dilepas begitu pertempuran dimulai). Berlaku juga untuk RANDOM MAP.
2. `ky`: `contKey` hanya dipanggil bila `g.h.eQ == 0` (layar menu); di pertempuran (`eQ == 1`) Back milik game = Pause.
3. `pt`: saat `di == 25` (sekali per kemenangan, bendera `winSeen`) memanggil `onWin(E)`. `onWin`: bila `H != 0`, `8 <= u < 106` (SELECT MAP) dan `u == selU` (peta save-nya), hapus RMS `aow214`, `selU = -1`, tulis `aow2sv`. Menang di peta SELECT MAP lain, RANDOM MAP, CUSTOM CAMPAIGN, atau CAMPAIGN bawaan tidak menyentuh save SELECT MAP.
4. `stubs/.../Displayable.java` (baru) dan `Canvas extends Displayable` (hanya stub uji/kompilasi) supaya uji bisa membuat objek kanvas `a`.

### Hasil uji
- `test/save/run.sh AoW_2_GL_Save2.jar`: SEMUA LULUS (`-Xverify:all`), termasuk uji baru: `onWin` (peta tersimpan terhapus, peta lain / RANDOM / CUSTOM CAMPAIGN / CAMPAIGN tidak), idempoten, `cctx` dilepas pada CONTINUE, `rmn.ky(11)` di pertempuran (di 5, eQ 1) diteruskan ke game tanpa pindah layar, di layar CONTINUE / NEW GAME (eQ 0) tetap `SW_CBACK`. Satu uji lama (NEW GAME) disesuaikan: `cctx` diisi ulang seperti `showCont` lakukan.
- `test/cc/multi.sh`: SEMUA LULUS. Build ulang identik byte-demi-byte.
- BELUM diuji di game/emulator. Jar unggahan punya 10 byte sisa sesudah akhir arsip (javac menolaknya); jar hasil ditulis ulang bersih.

### Catatan
- RANDOM MAP: save-nya TIDAK dihapus saat menang (tidak diminta; keluhan hanya untuk SELECT MAP). Bila ingin sama, tambahkan cabang `u == 7` di `onWin` yang menghapus `aow21r`.
- Map Editor: ganti aset `rmn.class` dengan `out/rmn.class` (`e.class` dan `CCamp.class` tidak berubah).


### Stage 6.1: save RANDOM MAP ikut dihapus saat menang (jar `AoW_2_GL_Save4.jar`)
Permintaan: save RANDOM MAP juga hilang saat menang.
- `rmn.onWin`: bila `H != 0` dan `u == 7`, hapus RMS `aow21r`. `aow2rnd` (seed + setting) tidak disentuh (ditimpa saat SAVE berikutnya). Cabang SELECT MAP tidak berubah.
- Uji `test/save/run.sh` dan `test/cc/multi.sh`: SEMUA LULUS (uji baru: menang di u 7 menghapus aow21r, save SELECT MAP / Custom Campaign / Campaign tetap; `rndSaved` false sesudahnya). Hanya `rmn.class` yang berbeda dari jar Stage 5.1. BELUM diuji di game.

## STAGE 7: Custom Campaign menampilkan statistik pertempuran sebelum misi berikutnya (jar `AoW_2_GL_Save4.jar`)
Keluhan (video XRecorder_20261208_05_620.mp4): sesudah popup MISSION COMPLETE! Custom Campaign langsung ke kartu misi berikutnya; layar statistik (ROGERS / JEANNET, TIME, DESTROYED, LOST) tidak muncul. Di SELECT MAP urutannya: popup -> OK -> statistik -> OK -> menu.
### Penyebab
`rmn.ky` (CCamp.WON) memakan OK di popup dan langsung memanggil `CCamp.key` (kartu / TBC), jadi OK tidak pernah sampai ke game dan layar statistik bawaan tidak dipasang.
### Perubahan (hanya `rmn.java`; hasil: hanya `rmn.class` berbeda dari Stage 5.1)
1. `ky` (WON): di popup (`di == 25`) OK diteruskan ke game (`winOk = true`, return false) sehingga game memasang layar statistik sendiri; tombol lain dimakan. Di layar statistik (`di` bukan 25 / -1, `winOk`), OK atau Back = `bgPending` + `CCamp.key(5)` -> kartu MISSION berikutnya atau TO BE CONTINUED. Tombol lain dan transisi (`di == -1`) dimakan.
2. `ccPoll` (WON): `S` / `w` dipulihkan + `al()` tiap frame bila berubah (pengaman: layar statistik tidak menambah skor profil dari misi kampanye).
3. `winOk` direset di luar keadaan WON. Progres tetap naik dan disimpan saat kemenangan terdeteksi (`CCamp.win()`), jadi aman bila game ditutup di layar statistik.
### Hasil uji
`test/save/run.sh` SEMUA LULUS (uji baru: OK popup diteruskan, `st` tetap WON, di -1 / tombol lain dimakan, OK / Back di statistik -> TBC + `bgPending`, OK statistik tanpa OK popup tidak melompat); `test/cc/multi.sh` SEMUA LULUS. BELUM diuji di game.
### Risiko
- Nomor `di` layar statistik tidak diketahui pasti (dideteksi dinamis: layar apa pun sesudah popup). Bila OK di popup ternyata langsung ke menu utama (tanpa statistik), kampanye keluar ke menu utama (progres sudah tersimpan).

## STAGE 8: Custom Campaign: CONTINUE memuat SAVE, perbaikan tombol Back dan blink (jar akhir `AoW_2_GL_fixrestart.jar`)
Tanggal: 2026-12-08. Berkas yang berubah dibanding Stage 7: `src/crk/CCamp.java`, `src/rmn.java`, `build_cc.sh` (PUBFLAG_EXTRA + `ao()V`), tes baru `test/cc/CCSave.java`. `e.class` hanya bertambah flag public pada `ao()`.

### 8.1 CONTINUE memuat save per judul Custom Campaign
Keluhan: load tidak bisa langsung (harus masuk battle dulu); CONTINUE selalu mengulang misi dari awal, bukan dari save.
- Penyebab: `CCamp.choose()` hanya menampilkan layar ASK (CONTINUE / NEW CAMPAIGN) bila `cur > 0`, jadi save di Misi 1 (cur = 0) tidak pernah ditawarkan. CONTINUE selalu memanggil `card()` (`stage(cur)` + battle baru) tanpa memeriksa save.
- `CCamp`: `hasSave()` (store `aow21c<k>` ada dan berisi record), bendera `pendLoad` + `takeLoad()`. `choose()` menampilkan ASK bila `cur > 0 || hasSave()`. CONTINUE: bila ada save, `stage(cur)` memasang ulang peta misi lalu `pend + pendLoad` dan `R_START` (tanpa kartu); bila tidak ada save, kartu MISSION seperti biasa. `fillCard()` dipisah dari `card()` supaya nama misi (`e.J[99]`) terisi pada jalur load.
- `rmn.ccGo`: cabang load meniru jalur LOAD bawaan `e.b(-2)` (hasil bedah bytecode): `u = 106`, `s = 106`, `O = false`, `Maps.loadMode()`, `j()`, `Maps.loadDone()`, `ao()`, `h.eQ = 1`, `ar = 4`. Jalur mulai baru tidak berubah. `e.ao()` dijadikan public (`PUBFLAG_EXTRA="j()V,aj()V,ao()V"`).
- Aturan hasil: save di misi N -> CONTINUE memuat save; misi N menang -> save dihapus (`dropSave` di `win()`, sudah ada) -> CONTINUE membuka kartu misi N+1 dari awal; NEW CAMPAIGN menghapus progres dan save. Save mode lain (Campaign, SELECT MAP, RANDOM MAP) tidak diubah.
- PENTING saat build: berikan direktori data ke argumen ke-3 `build_cc.sh` (ekstrak `cc/*` dari jar pengguna), kalau tidak data campaign diganti data uji `mkcc.py`.

### 8.2 Tombol Back (soft kanan) dan blink
- Blink Back di Intro / kartu: `st` langsung OFF sedangkan perpindahan layar dikerjakan satu tick kemudian, sehingga 1-2 frame menu CUSTOM GAME bawaan terlihat. Kotak layar asal kini tetap digambar pada frame pindah (`queue(..., 10 + cs)`, `ccBox(m, g, ov - 10)`, `CCamp.rowsFor(s)`).
- Back di kartu MISSION sesudah CONTINUE jatuh ke CUSTOM GAME karena kondisi `ccHad` salah (layar di = 6 sudah aktif, `ccMenuBg` tak dipanggil). Kondisi kini mencakup INTRO / CARD; lalu diubah menurut permintaan: kartu yang dibuka dari CONTINUE kembali ke layar CONTINUE / NEW CAMPAIGN (`fromAsk`). Intro tetap kembali ke daftar campaign.
- Kartu Restart (Pause > Restart) dan kartu misi berikutnya sesudah menang: Back = OK (`quick`): teks ditutup dan misi langsung (re)start. Awalnya Back asli ikut diteruskan ke game dan membuangnya ke CUSTOM GAME; kini `rmn.ky` memberi game tombol OK (`a.fZ = 5`, `ga = false`, `gb = 0`) dan tidak meneruskan Back.
- Blink Restart: layar bawaan "Extra Mission" tampil beberapa frame sebelum kartu. `ccPoll` kini langsung menggambar kartu (`ccBox(m, g, CCamp.CARD)`) pada frame deteksi restart.
- Sesudah SELECT MAP > peta > DIFFICULTY > Back > daftar > Back, kursor CUSTOM GAME mendarat di RANDOM MAP (DIFFICULTY bawaan menimpa `bw/bx`). `ky`: Back di daftar (di = 7, bukan random) mengisi `bw = 6, bx = 0, by = 0`; `onScreen`: dari di 7 ke 6 `bp = 0` sebagai pengaman.

### Hasil uji
- `test/cc/CCSave.java` (baru, dua campaign): save di misi 1 -> ASK + CONTINUE memuat save; menang menghapus save; misi 2 tanpa save -> kartu; save di misi 2 dimuat; NEW CAMPAIGN membersihkan; Back kartu -> ASK; Back kartu Restart / misi berikutnya = R_START: SEMUA LULUS.
- `test/cc/unit.sh` dengan data uji `mkcc.py`: 36 butir lulus. Dengan jar multi-campaign pengguna suite lama gagal 29 butir karena mengira satu campaign (juga gagal pada jar sebelum perubahan; bukan regresi).
- Pengguna mengonfirmasi di perangkat lewat rekaman: load save, Back di semua kartu, kursor SELECT MAP, dan blink Restart selesai. Jar akhir: hanya `rmn.class`, `crk/CCamp.class`, `e.class` berbeda dari jar Stage 7; `out/` berisi tiga class itu untuk Map Editor.

## STAGE 9: layar RECORD: Units Lost + Total Score, nama label diubah (jar `AoW_2_GL_Record.jar`)
Permintaan: tambah UNITS LOST dan TOTAL SCORE di bawah DESTROYED; `ENEMY KILL` -> `ENEMY KILLS`, `DESTROYING` -> `DESTROYED`.
- Hanya `rmn.java` yang berubah (jar hasil: hanya `rmn.class` berbeda dari jar Stage 8).
- RMS `aow2rec` kini 40 byte (5 long: kills, blds, playMs, lost, score). Rekaman lama 24 byte tetap terbaca (lost = score = 0).
- UNITS LOST = unit + bangunan milik pemain yang hancur: `ku` / `kb` (hook yang sama dengan kills/blds); regu pemain = `(i-1)/50 == H.a.fg`, selain itu musuh.
- TOTAL SCORE = jumlah SCORE tiap kemenangan: `recWin(e)` dipanggil sekali per kemenangan (di 25, bersama `onWin`) menambahkan `a.eM[fg][9]` (SCORE pertempuran, dihitung `e.m()` sebelum di 25). Berlaku untuk semua mode (CAMPAIGN, SELECT MAP, RANDOM MAP, CUSTOM CAMPAIGN); kalah tidak menambah.
- Tata letak (revisi): label di atas, nilai di bawah, semua di tengah (seperti semula); 3 butir per layar, digulir tombol atas/bawah satu butir (panah gulir seperti layar intro: bawah kiri, atas kanan, diredupkan bila tak berlaku). Urutan: ENEMY KILLS, DESTROYED, UNITS LOST, TOTAL SCORE, PLAY TIME. `recTop` direset 0 saat RECORD dibuka.
- Uji: `test/rec/run.sh <jar>` (7 butir, `-Xverify:all`) LULUS; `test/save/run.sh` SEMUA LULUS. BELUM diuji tampilannya di game: periksa apakah baris muat di panel dan nilai besar tidak menabrak label.
- Map Editor: ganti aset `rmn.class` dengan `out/rmn.class`.
