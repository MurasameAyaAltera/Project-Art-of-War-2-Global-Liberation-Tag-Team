# sfx_tools - ADVANCED SFX untuk AoW2 Global Liberation (J2ME)

Butuh: Python 3 + JDK (javac). Tanpa pustaka tambahan.

## Perintah
| Tujuan | Perintah |
|---|---|
| Jar yang sudah ada hook-nya (mis. Tag Team): ubah `sfx` lalu build | `python3 sfx_build.py build AoW_2_GL_Tag_Team.jar src/sfx_TagTeam.java -o out.jar` |
| Hanya kompilasi + konversi CLDC | `python3 sfx_build.py compile src/sfx_TagTeam.java -o sfx.class` |
| Masukkan sfx.class jadi ke jar | `python3 sfx_build.py inject in.jar sfx.class -o out.jar` |
| Jar bersih (belum ada ADVANCED SFX): pasang semuanya | `python3 sfx_build.py patch AoW2_GL.jar src/sfx_simple.java -o out.jar` |

* `src/sfx_TagTeam.java` : versi dengan font bitmap game, Destroy / Unit Death, pilihan BGM.
  Butuh field `a.aj`, `a.x()`, `a.w()`, `a.z`, `a.A` milik jar Tag Team -> hanya untuk jar itu.
* `src/sfx_simple.java`  : versi mandiri (font sistem), cocok untuk `patch` ke jar bersih.
* `stubs/` : kerangka API MIDP & kelas game (a, d, e, k) hanya untuk kompilasi. Tidak ikut masuk jar.
  Kalau sfx.java memakai field/method baru milik game, tambahkan ke stub yang sesuai.

## Aturan menulis sfx.java (agar lolos CLDC)
* Pakai `StringBuffer`, bukan `StringBuilder`; jangan pakai `String.format`, generics, lambda, enum.
* Jangan pakai `long` / `double` (konverter StackMap tidak mendukungnya).
* Kelas harus bernama `sfx`, tanpa package.
* Hook yang dipanggil game: `ld()`, `sv()`, `vol(int,int)`, `op()`, `ky(int)`, `pt(Graphics,Canvas)`.

## Yang dilakukan konversi
javac (v52, StackMapTable) -> class v45.3 dengan atribut `StackMap` gaya CLDC, tanpa LineNumber/LocalVariable.
Hasilnya dicek hanya merujuk kelas CLDC/MIDP.
